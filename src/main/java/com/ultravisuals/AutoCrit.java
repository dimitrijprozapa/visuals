package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** Simple AutoCrit target modes. Friend-list players are always excluded. */
public final class AutoCrit {
    private static int calmTicks;
    private static boolean attackSentThisCharge;

    static void tick(Minecraft client) {
        Module module = Modules.AUTO_CRIT;
        LocalPlayer player = client.player;
        if (!module.enabled || player == null || client.level == null || client.gameMode == null
                || client.isPaused() || client.gui.screen() != null) return;

        calmTicks = player.isSprinting() ? 0 : calmTicks + 1;
        // Wait for a complete vanilla attack cooldown, and send only one attack
        // for each charge cycle. This is an attack action, not simulated mouse spam.
        float charge = player.getAttackStrengthScale(0.0f);
        if (charge < 1.0f) attackSentThisCharge = false;
        if (!(client.hitResult instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()) return;

        // Mode 0: mobs only. Mode 1: any living entity under the crosshair.
        if (module.pick("targets") == 0 && !(target instanceof Mob)) return;
        // The same nickname list that paints friends green is used as a permanent protection.
        if (target instanceof Player other && AutoTpa.isFriend(other.getName().getString())) return;
        if (target == player || player.isSpectator() || player.isUsingItem()) return;

        boolean falling = player.fallDistance > 0 && !player.onGround() && !player.onClimbable()
                && !player.isInWater() && !player.isPassenger();
        // Option 0: critical hits only. Option 1: critical hits when possible,
        // otherwise perform a regular fully charged hit.
        if (module.pick("attack_mode") == 0 && !falling) return;
        if (charge < 1.0f || attackSentThisCharge) return;
        if (player.isSprinting() || calmTicks < 2) return;

        // Ordinary crosshair attack; server reach and hit validation remain in control.
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
        attackSentThisCharge = true;
    }

    private AutoCrit() {}
}
