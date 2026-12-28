package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** Responsive crosshair trigger with vanilla attack-cooldown and friend protections. */
public final class AutoCrit {
    private static boolean attackSentThisCharge;

    static void tick(Minecraft client) {
        Module module = Modules.AUTO_CRIT;
        LocalPlayer player = client.player;

        // Clear stale state while disabled or outside a playable world. Otherwise
        // re-enabling the module could inherit an old "already attacked" flag.
        if (!module.enabled || player == null || client.level == null || client.gameMode == null) {
            attackSentThisCharge = false;
            return;
        }

        // Reset as soon as the vanilla cooldown begins a new charge cycle.
        float charge = player.getAttackStrengthScale(0.0f);
        if (charge < 1.0f) attackSentThisCharge = false;

        if (client.isPaused() || client.gui.screen() != null) return;

        if (!(client.hitResult instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()) return;

        // Mode 0: mobs only. Mode 1: any living entity under the crosshair.
        if (module.pick("targets") == 0 && !(target instanceof Mob)) return;
        // The same nickname list that paints friends green is used as a permanent protection.
        if (target instanceof Player other && AutoTpa.isFriend(other.getName().getString())) return;
        if (target == player || player.isSpectator() || player.isUsingItem()) return;

        // Critical hits are only valid on the falling part of a jump. When the
        // player is sprinting and holding jump (or is already airborne), wait for
        // that window instead of spending the cooldown on a normal ground hit.
        // The sprint flag is briefly toggled in packet order around the attack,
        // while local movement stays untouched.
        boolean criticalWindow = player.fallDistance > 0.0f && !player.onGround()
                && !player.onClimbable() && !player.isInWater() && !player.isPassenger();
        boolean sprinting = player.isSprinting();
        boolean preparingSprintJump = sprinting && (client.options.keyJump.isDown() || !player.onGround());
        boolean waitForCritical = module.pick("attack_mode") == 0 || preparingSprintJump;
        if (waitForCritical && !criticalWindow) return;

        // Respect the full vanilla cooldown. If sprinting, send STOP -> ATTACK ->
        // START in order so the server sees the critical hit without interrupting
        // the client's running momentum or jump input.
        if (charge < 1.0f || attackSentThisCharge) return;

        if (sprinting) {
            player.connection.send(new ServerboundPlayerCommandPacket(
                    player, ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        if (sprinting) {
            player.connection.send(new ServerboundPlayerCommandPacket(
                    player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));
        }
        attackSentThisCharge = true;
    }

    private AutoCrit() {}
}
