package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Small, configurable camera nudge while the player is actively holding attack. */
public final class AimAssist {
    private AimAssist() {}

    public static void tick(Minecraft client) {
        Module m = Modules.AIM_ASSIST;
        if (!m.enabled || client.player == null || client.level == null || client.gui.screen() != null
                || client.isPaused() || !client.options.keyAttack.isDown()) return;

        var player = client.player;
        LivingEntity best = null;
        double bestAngle = Double.MAX_VALUE;
        double range = m.get("range");
        double cone = m.get("cone");
        Vec3 eye = player.getEyePosition();

        for (var raw : client.level.entitiesForRendering()) {
            if (!(raw instanceof LivingEntity entity)) continue;
            if (entity == player || !entity.isAlive() || entity.isSpectator() || entity.isInvisible()) continue;
            if (entity instanceof Player && !m.on("players")) continue;
            if (!(entity instanceof Player) && !m.on("mobs")) continue;
            if (player.distanceTo(entity) > range) continue;

            Vec3 aim = entity.getBoundingBox().getCenter();
            double dx = aim.x - eye.x, dy = aim.y - eye.y, dz = aim.z - eye.z;
            double horizontal = Math.sqrt(dx * dx + dz * dz);
            float targetYaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float targetPitch = (float)-Math.toDegrees(Math.atan2(dy, horizontal));
            double yawDiff = Math.abs(wrap(targetYaw - player.getYRot()));
            double pitchDiff = Math.abs(wrap(targetPitch - player.getXRot()));
            double angle = Math.hypot(yawDiff, pitchDiff);
            if (angle <= cone && angle < bestAngle) {
                bestAngle = angle;
                best = entity;
            }
        }
        if (best == null) return;
        Vec3 aim = best.getBoundingBox().getCenter();
        double dx = aim.x - eye.x, dy = aim.y - eye.y, dz = aim.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, horizontal));
        float strength = m.get("strength") / 100f;
        player.setYRot(player.getYRot() + wrap(yaw - player.getYRot()) * strength);
        player.setXRot(player.getXRot() + wrap(pitch - player.getXRot()) * strength);
    }

    private static float wrap(float angle) {
        angle %= 360f;
        if (angle >= 180f) angle -= 360f;
        if (angle < -180f) angle += 360f;
        return angle;
    }
}
