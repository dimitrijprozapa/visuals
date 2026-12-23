package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** All world drawing goes through vanilla gizmos, so it works on OpenGL and Vulkan. */
public final class WorldVisuals {
    static void render(Minecraft client) {
        if (client.player == null || client.level == null) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 eye = client.player.getEyePosition(partial), view = client.player.getViewVector(partial);
        var cameraType = client.options.getCameraType();
        Art.camera = cameraType.isFirstPerson() ? eye : eye.add(view.scale(cameraType.isMirrored() ? 4 : -4));
        blockOutline(client);
        entities(client, partial);
        trail();
        rings(partial);
        Sparks.render(partial);
        Weather.render(partial);
        if (!client.options.getCameraType().isFirstPerson() && !client.player.isInvisible()) {
            if (Modules.AURA.enabled && Modules.AURA.pick("style") > 0) Cosmetics.aura(client.player, partial);
        }
        Combat.world(client, partial);
        Finder.world(client, partial);
    }

    private static void blockOutline(Minecraft client) {
        Module m = Modules.BLOCK;
        if (!m.enabled || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        VoxelShape shape = client.level.getBlockState(pos).getShape(client.level, pos);
        if (shape.isEmpty()) return;
        AABB box = shape.bounds().move(pos).inflate(0.003);
        int color = m.argb(0);
        int fill = ((int) m.get("fill") << 24) | (color & 0xFFFFFF);
        Gizmos.cuboid(box, GizmoStyle.fill(fill));
        Art.edges(m, box, 0.006f * m.get("width"), false, false);
    }

    private static void entities(Minecraft client, float partial) {
        boolean xray = Targets.throughWalls(client);
        Vec3 look = client.player.getViewVector(partial);
        Vec3 tracerStart = client.player.getEyePosition(partial).add(look.scale(0.7));
        Vec3 right = new Vec3(-look.z, 0, look.x).normalize();

        LivingEntity aimed = Modules.HEALTH.enabled ? aimed(client, partial) : null;

        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity e) || !Targets.visible(client, e)) continue;
            Vec3 at = e.getPosition(partial);
            AABB box = e.getBoundingBox().move(at.subtract(e.position()));

            if (Modules.BOX.enabled) {
                Module m = Modules.BOX;
                int c = m.argb(0);
                int fill = ((int) m.get("fill") << 24) | (c & 0xFFFFFF);
                AABB shown = m.on("pulse")
                        ? box.inflate(0.05 + 0.05 * Math.sin(System.nanoTime() / 1.5e8)) : box;
                top(Gizmos.cuboid(shown, GizmoStyle.fill(fill)), xray);
                Art.edges(m, shown, 0.01f * m.get("width"), xray, false);
            }
            if (Modules.OUTLINE.enabled) {
                Module m = Modules.OUTLINE;
                AABB outer = box.inflate(0.06);
                Art.edges(m, outer, 0.01f * m.get("width"), xray, true);
            }
            boolean showHp = showsHealth(client, e, aimed);
            if (showHp) {
                Module m = Modules.HEALTH;
                float health = Targets.health(client, e), gold = e.getAbsorptionAmount();
                float far = m.on("auto") ? Math.max(1, client.player.distanceTo(e) / 8) : 1;
                float scale = m.get("size") * far;
                Vec3 above = at.add(0, e.getBbHeight() + 0.22 + 0.04 * far, 0);
                Hearts.world(above, health, Math.max(health, e.getMaxHealth()), gold, scale, xray);
                if (m.on("number") || Hearts.style() == 3) {
                    String hp = String.format("%.1f", health) + (gold > 0 ? String.format(" +%.1f", gold) : "");
                    top(Gizmos.billboardText(hp, above.subtract(0, 0.13 * scale, 0),
                            TextGizmo.Style.forColorAndCentered(gold > 0 ? 0xFFFFD040 : 0xFFFFFFFF)
                                    .withScale(0.3f * scale)), xray);
                }
            }
            if (Modules.NAMES.enabled) {
                String text = e.getName().getString();
                if (Modules.NAMES.on("distance")) text += String.format(" [%.1fм]", client.player.distanceTo(e));
                // World-space text shrinks with distance, so grow it to compensate.
                float distance = client.player.distanceTo(e);
                float factor = 1;
                if (Modules.NAMES.on("auto") && distance > 6) {
                    factor = distance / 6 * (1 + Modules.NAMES.get("boost") * Math.min(1f, (distance - 6) / 40));
                }
                top(Gizmos.billboardText(text, at.add(0, e.getBbHeight() + 0.5 + (factor - 1) * 0.12
                        + (showHp ? heartsLift(client, e) : 0), 0),
                        TextGizmo.Style.forColorAndCentered(0xFFFFFFFF)
                                .withScale(Modules.NAMES.get("scale") * factor)), xray);
            }
            if (Modules.TRACERS.enabled) {
                Vec3 from = Modules.TRACERS.pick("from") == 1 ? client.player.getPosition(partial) : tracerStart;
                Art.segment(Modules.TRACERS, from, box.getCenter(), 0.01f * Modules.TRACERS.get("width"), xray, 1);
            }
        }
    }

    /** The closest visible entity under the crosshair, at any distance up to the setting. */
    private static LivingEntity aimed(Minecraft client, float partial) {
        Vec3 from = client.player.getEyePosition(partial);
        Vec3 to = from.add(client.player.getViewVector(partial).scale(Modules.HEALTH.get("aim")));
        LivingEntity best = null;
        double closest = Double.MAX_VALUE;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity e) || !Targets.visible(client, e)
                    || !client.player.hasLineOfSight(e)) continue;
            AABB box = e.getBoundingBox().move(e.getPosition(partial).subtract(e.position())).inflate(0.15);
            var hit = box.clip(from, to);
            if (hit.isEmpty() && !box.contains(from)) continue;
            double distance = hit.map(from::distanceToSqr).orElse(0.0);
            if (distance < closest) {
                closest = distance;
                best = e;
            }
        }
        return best;
    }

    private static boolean showsHealth(Minecraft client, LivingEntity e, LivingEntity aimed) {
        Module m = Modules.HEALTH;
        if (!m.enabled) return false;
        boolean near = client.player.distanceTo(e) <= m.get("near");
        return switch (m.pick("when")) {
            case 0 -> e == aimed;
            case 1 -> near;
            case 2 -> near || e == aimed;
            default -> true;
        };
    }

    /** Room taken by the heart rows, so that the name stays above them. */
    private static double heartsLift(Minecraft client, LivingEntity e) {
        Module m = Modules.HEALTH;
        float scale = m.get("size") * (m.on("auto") ? Math.max(1, client.player.distanceTo(e) / 8) : 1);
        if (Hearts.style() > 0) return 0.14 * scale;
        int rows = Math.max(1, Hearts.hudHeight(e.getMaxHealth(), e.getAbsorptionAmount()) / 8);
        return 0.116 * scale * rows;
    }

    private static void top(GizmoProperties gizmo, boolean xray) {
        if (xray) gizmo.setAlwaysOnTop();
    }

    private static void trail() {
        Module m = Modules.TRAIL;
        int style = m.pick("style");
        if (!m.enabled || style >= 2) return;
        List<Vec3> run = new ArrayList<>();
        Vec3 previous = null;
        int i = 0, size = Effects.TRAIL.size();
        for (Vec3 p : Effects.TRAIL) {
            i++;
            if (previous != null && previous.distanceToSqr(p) >= 16) { // skip teleports
                run.clear();
            }
            run.add(p);
            previous = p;
        }
        if (run.size() < 2) return;
        float radius = 0.014f * m.get("width");
        run = Art.smooth(run, run.size() > 30 ? 2 : 3);
        Art.stroke(m, run, radius, false, 0.05f, 1);
        if (Modules.GFX.on("flashes")) Art.glow(run.get(run.size() - 1), radius * 4, Module.alpha(Art.color(m, 1), 0.7f));
        if (style == 1) {
            List<Vec3> upper = new ArrayList<>();
            for (Vec3 p : run) upper.add(p.add(0, 1.2, 0));
            Art.stroke(m, upper, radius, false, 0.05f, 1);
        }
    }

    private static void rings(float partial) {
        for (Effects.Ring ring : Effects.RINGS) {
            float t = Math.min(1f, (ring.age + partial) / Effects.RING_LIFE);
            float radius = ring.radius * (1 - (1 - t) * (1 - t) * (1 - t));
            Art.ring(ring.style, ring.center, radius, false, 1 - t);
        }
    }

    private WorldVisuals() {
    }
}
