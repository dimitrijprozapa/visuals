package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** Crosshair-based triggerbot with a strict critical-only path. */
public final class AutoCrit {
    private static boolean attackSentThisCharge;
    private static boolean restoreSprintNextTick;
    private static boolean waitingForCriticalSprintStop;
    private static LivingEntity sprintStopTarget;
    private static boolean serverSprintStoppedForCurrentAttack;

    static boolean serverSprintStoppedForCurrentAttack() {
        return serverSprintStoppedForCurrentAttack;
    }

    static void tick(Minecraft client) {
        Module module = Modules.AUTO_CRIT;
        LocalPlayer player = client.player;

        if (player == null) {
            resetState();
            return;
        }

        // Restore the player's toggled sprint one tick after a critical attack.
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

        // Triggerbot only attacks the living entity currently under the crosshair.
        LivingEntity target = client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity living ? living : null;
        if (target == null || !target.isAlive()) {
            cancelPendingSprintStop(player);
            return;
        }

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

        boolean criticalOnly = module.pick("attack_mode") == 0;
        boolean criticalWindow = player.fallDistance > 0.12f && !player.onGround()
                && player.getDeltaMovement().y < -0.08
                && !player.onClimbable() && !player.isInWater() && !player.isPassenger();

        if (criticalOnly) {
            // Never spend the cooldown on a normal hit: wait for a valid critical window.
            if (!criticalWindow || charge < 1.0f || attackSentThisCharge) {
                cancelPendingSprintStop(player);
                return;
            }

            if (!waitingForCriticalSprintStop) {
                // Explicitly stop server-side sprinting and allow one tick for ordering.
                sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING);
                waitingForCriticalSprintStop = true;
                sprintStopTarget = target;
                return;
            }

            if (sprintStopTarget != target) {
                cancelPendingSprintStop(player);
                return;
            }

            serverSprintStoppedForCurrentAttack = true;
            try {
                client.gameMode.attack(player, target);
            } finally {
                serverSprintStoppedForCurrentAttack = false;
            }
            player.swing(InteractionHand.MAIN_HAND);
            attackSentThisCharge = true;
            waitingForCriticalSprintStop = false;
            sprintStopTarget = null;
            restoreSprintNextTick = player.isSprinting();
            return;
        }

        // Mixed mode permits normal hits, except while preparing a sprint-jump.
        cancelPendingSprintStop(player);
        boolean sprinting = player.isSprinting();
        boolean preparingSprintJump = sprinting && (client.options.keyJump.isDown() || !player.onGround());
        if (preparingSprintJump && !criticalWindow) return;
        if (charge < 1.0f || attackSentThisCharge) return;

        if (sprinting) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING);
        serverSprintStoppedForCurrentAttack = sprinting;
        try {
            client.gameMode.attack(player, target);
        } finally {
            serverSprintStoppedForCurrentAttack = false;
        }
        player.swing(InteractionHand.MAIN_HAND);
        if (sprinting) sendSprintCommand(player, ServerboundPlayerCommandPacket.Action.START_SPRINTING);
        attackSentThisCharge = true;
    }

    private static void cancelPendingSprintStop(LocalPlayer player) {
        if (waitingForCriticalSprintStop) {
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
        serverSprintStoppedForCurrentAttack = false;
    }

    private AutoCrit() {}
}
