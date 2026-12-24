package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Remembers the predicted impact point of an enemy pearl and assists the player's next pearl throw. */
public final class TargetPearl {
    private static Vec3 targetPoint;
    private static long lastSeenTick;\n    private static boolean autoThrown;

    public static void tick(Minecraft client) {
        Module module = Modules.TARGET_PEARL;
        if (!module.enabled || client.player == null || client.level == null || client.isPaused()) {
            targetPoint = null;
            return;
        }

        // Track the newest pearl thrown by another player and predict its block impact.
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof ThrownEnderpearl pearl) || pearl.isRemoved()) continue;
            Entity owner = pearl.getOwner();
            if (owner == null || owner == client.player || !module.on("players")) continue;
            if (owner instanceof net.minecraft.world.entity.player.Player other
                    && AutoTpa.isFriend(other.getName().getString())) continue;
            Vec3 predicted = predictImpact(client, pearl);
            if (predicted != null) {
                targetPoint = predicted;
                lastSeenTick = client.level.getGameTime();
            }
        }

        if (targetPoint == null || client.level.getGameTime() - lastSeenTick > (long) module.get("memory")) {
            targetPoint = null;
            return;
        }

        boolean holdingPearl = client.player.getMainHandItem().is(Items.ENDER_PEARL)
                || client.player.getOffhandItem().is(Items.ENDER_PEARL);
        if (!holdingPearl || client.gui.screen() != null) return;

        Vec3 start = client.player.getEyePosition().add(0, -0.1, 0);
        double dx = targetPoint.x - start.x;
        double dz = targetPoint.z - start.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < 0.5) return;

        float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        // Solve the vanilla pearl's approximate ballistic path; pick the pitch that
        // passes closest to the remembered impact point rather than aiming flat.
        float bestPitch = 0;
        double bestError = Double.MAX_VALUE;
        for (float pitch = -80; pitch <= 80; pitch += 0.5f) {
            double error = trajectoryError(start, targetPoint, yaw, pitch);
            if (error < bestError) {
                bestError = error;
                bestPitch = pitch;
            }
        }
        client.player.setYRot(yaw);
        client.player.setXRot(bestPitch);
    }

    private static Vec3 predictImpact(Minecraft client, ThrownEnderpearl pearl) {
        Vec3 pos = pearl.position();
        Vec3 velocity = pearl.getDeltaMovement();
        for (int i = 0; i < 120; i++) {
            Vec3 next = pos.add(velocity);
            var hit = client.level.clip(new net.minecraft.world.level.ClipContext(
                    pos, next, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, pearl));
            if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) return hit.getLocation();
            pos = next;
            velocity = velocity.scale(0.99).add(0, -0.03, 0);
        }
        return pos;
    }

    private static double trajectoryError(Vec3 start, Vec3 target, float yaw, float pitch) {
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
        Vec3 velocity = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr),
                Math.cos(yr) * Math.cos(pr)).scale(1.5);
        Vec3 pos = start;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < 100; i++) {
            pos = pos.add(velocity);
            best = Math.min(best, pos.distanceToSqr(target));
            if (best < 0.25) return best;
            velocity = velocity.scale(0.99).add(0, -0.03, 0);
        }
        return best;
    }

    private TargetPearl() {}
}
