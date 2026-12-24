package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

/** Hits the mob under the crosshair at the moment a jump can land a critical hit.
 * Server mode can target mobs; an explicit player toggle allows normal client attacks on server players. Server validation remains authoritative. */
public final class AutoCrit {
    private static int calmTicks;

    static void tick(Minecraft client) {
        Module m = Modules.AUTO_CRIT;
        LocalPlayer player = client.player;
        if (!m.enabled || player == null || client.level == null || client.gameMode == null
                || client.isPaused() || client.gui.screen() != null) {
            return;
        }
        boolean server = !Targets.throughWalls(client);
        // The friend prank: players only in a world hosted by this game (opened to LAN).
        boolean friends = m.on("friend") && client.getSingleplayerServer() != null;
        boolean serverPlayers = server && m.on("server") && m.on("players");
        if (server && !m.on("server") && !friends) {
            return;
        }
        calmTicks = player.isSprinting() ? 0 : calmTicks + 1;

        // Only what the crosshair is already on, so reach and aim stay vanilla.
        if (!(client.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)
                || !target.isAlive()) {
            return;
        }
        if (target instanceof Player) {
            // Uses ordinary client attack packets and normal crosshair reach; the server remains authoritative.
            if (!friends && !serverPlayers) return;
        } else if (!(target instanceof Mob mob) || (server && !m.on("server"))
                || (m.on("hostile") && !(target instanceof Enemy))
                // On a server, leave other people's pets and name-tagged mobs alone.
                || (server && (mob.hasCustomName() && !(target instanceof Enemy)
                        || target instanceof TamableAnimal pet && pet.isTame()))) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (m.on("weapon") && !held.is(ItemTags.SWORDS) && !held.is(ItemTags.AXES)) return;

        boolean falling = player.fallDistance > 0 && !player.onGround() && !player.onClimbable()
                && !player.isInWater() && !player.isPassenger() && !player.isUsingItem() && !player.isSpectator();
        boolean standing = m.on("ground") && player.onGround() && !player.isUsingItem() && !player.isSpectator();
        if ((!falling && !standing) || player.getAttackStrengthScale(0.5f) < m.get("charge") / 100f) return;

        if (falling && player.isSprinting()) {
            // A sprinting hit is never critical: stop first, strike once the game has registered it.
            if (m.on("unsprint")) {
                client.options.keySprint.setDown(false);
                player.setSprinting(false);
            }
            return;
        }
        if (falling && calmTicks < 2) return;
        client.gameMode.attack(player, target);
        player.swing(InteractionHand.MAIN_HAND);
    }

    private AutoCrit() {
    }
}
