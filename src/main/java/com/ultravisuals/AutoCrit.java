package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** Responsive triggerbot with a strict server-side critical-only path. */
public final class AutoCrit {
    private static boolean attackSentThisCharge;
    private static boolean restoreSprintNextTick;
    private static boolean waitingForCriticalSprintStop;
    private static LivingEntity sprintStopTarget;

    static void tick(Minecraft client) {
        Module module = Modules.AUTO_CRIT;
        LocalPlayer player = client.player;

        if (player == null) {
            resetState();
            return;
        }

        // Restore the player's toggled sprint one tick after a critical attack.
        // The client sprint state is intentionally left alone while the server
        // receives STOP_SPRINTING -> ATTACK in a reliable packet order.
        if (restoreSprintNextTick) {
            if (player.isSprinting()) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING);
            restoreSprintNextTick = false;
        }

        if (!module.enabled || client.level == null || client.gameMode == null) {
            cancelPendingSprintStop(player);
            attackSentThisCharge = false;
            return;
        }

        float charge = player.getAttackStrengthScale(0.0f);
        if (charge < 1.0f) attackSentThisCharge = false;

        if (client.isPaused() || client.gui.screen() != null) {
            cancelPendingSprintStop(player);
            return;
        }

        if (!(client.hitResult instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()) {
            cancelPendingSprintStop(player);
            return;
        }

        // Mode 0: mobs only. Mode 1: any living entity under the crosshair.
        if (module.pick("targets") == 0 && !(target instanceof Mob)) {
            cancelPendingSprintStop(player);
            return;
        }
        if (target instanceof Player other && AutoTpa.isFriend(other.getName().getString())) {
            cancelPendingSprintStop(player);
            return;
        }
        if (target == player || player.isSpectator() || player.isUsingItem()) {
            cancelPendingSprintStop(player);
            return;
        }

        int attackMode = module.pick("attack_mode");
        boolean criticalOnly = attackMode == 0;
        boolean criticalWindow = player.fallDistance > 0.12f && !player.onGround()
                && player.getDeltaMovement().y < -0.08
                && !player.onClimbable() && !player.isInWater() && !player.isPassenger();

        if (criticalOnly) {
            // A critical strike is impossible while grounded. Never spend the
            // cooldown on a fallback/ordinary hit: simply wait for a valid
            // descending jump window, even while toggle-sprint is enabled and
            // the player is circling a target.
            if (!criticalWindow || charge < 1.0f || attackSentThisCharge) {
                cancelPendingSprintStop(player);
                return;
            }

            if (!waitingForCriticalSprintStop) {
                // Always explicitly stop sprinting on the server, even when the
                // local sprint-toggle keeps the client flag active. Wait until
                // the next client tick before attacking so STOP_SPRINTING is
                // processed before the attack packet arrives.
                sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING);
                waitingForCriticalSprintStop = true;
                sprintStopTarget = target;
                return;
            }

            if (sprintStopTarget != target) {
                cancelPendingSprintStop(player);
                return;
            }

            // The critical window and target are checked again on this tick.
            // Only this branch can attack in critical-only mode.
            client.gameMode.attack(player, target);
            player.swing(InteractionHand.MAIN_HAND);
            attackSentThisCharge = true;
            waitingForCriticalSprintStop = false;
            sprintStopTarget = null;
            restoreSprintNextTick = player.isSprinting();
            return;
        }

        // Mixed mode keeps its previous responsive behavior: ordinary hits are
        // allowed unless a sprint-jump is being prepared or is already airborne.
        cancelPendingSprintStop(player);
        boolean sprinting = player.isSprinting();
        boolean preparingSprintJump = sprinting && (client.options.keyJump.isDown() || !player.onGround());
        if (preparingSprintJump && !criticalWindow) return;
        if (charge < 1.0f || attackSentThisCharge) return;

        if (sprinting) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING);
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        if (sprinting) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING);
        attackSentThisCharge = true;
    }

    private static void cancelPendingSprintStop(LocalPlayer player) {
        if (waitingForCriticalSprintStop) {
            // If the player still has sprint enabled locally, undo the pending
            // server-side stop. Do not force sprint back on after the user turns it off.
            if (player.isSprinting()) {
                sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING);
            }
            waitingForCriticalSprintStop = false;
            sprintStopTarget = null;
        }
    }

    private static void sendSprintCommand(LocalPlayer player, ServerboundPlayerCommandPacket.Action action) {
        player.connection.send(new ServerboundPlayerCommandPacket(player, action));
    }

    private static void resetState() {
        attackSentThisCharge = false;
        restoreSprintNextTick = false;
        waitingForCriticalSprintStop = false;
        sprintStopTarget = null;
    }

    private AutoCrit() {}
}
