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

/** All world drawing goes through vanilla gizmos, so it works on OpenGL and Vulkan. */
public final class WorldVisuals {
    static void render(Minecraft client) {
        if (client.player == null || client.level == null) return;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        blockOutline(client);
        entities(client, partial);
        trail();
        rings(partial);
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
        Gizmos.cuboid(box, GizmoStyle.strokeAndFill(color, m.get("width"), fill));
    }

    private static void entities(Minecraft client, float partial) {
        boolean xray = Targets.throughWalls(client);
        Vec3 look = client.player.getViewVector(partial);
        Vec3 tracerStart = client.player.getEyePosition(partial).add(look.scale(0.7));
        Vec3 right = new Vec3(-look.z, 0, look.x).normalize();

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
                top(Gizmos.cuboid(shown, GizmoStyle.strokeAndFill(c, m.get("width"), fill)), xray);
            }
            if (Modules.OUTLINE.enabled) {
                Module m = Modules.OUTLINE;
                AABB outer = box.inflate(0.06);
                if (m.on("glow")) corners(outer, Module.alpha(m.argb(0), 0.25f), m.get("width") * 3, xray);
                corners(outer, m.argb(0), m.get("width"), xray);
            }
            if (Modules.HEALTH.enabled) {
                float hp = Math.max(0, Math.min(1, e.getHealth() / e.getMaxHealth()));
                Vec3 left = at.add(0, e.getBbHeight() + 0.2, 0).subtract(right.scale(0.45));
                top(Gizmos.line(left, left.add(right.scale(0.9)), 0x90000000, 5), xray);
                if (hp > 0) {
                    int c = 0xFF000000 | java.awt.Color.HSBtoRGB(hp / 3f, 0.85f, 1f);
                    top(Gizmos.line(left, left.add(right.scale(0.9 * hp)), c, 5), xray);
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
                top(Gizmos.billboardText(text, at.add(0, e.getBbHeight() + 0.5 + (factor - 1) * 0.12, 0),
                        TextGizmo.Style.forColorAndCentered(0xFFFFFFFF)
                                .withScale(Modules.NAMES.get("scale") * factor)), xray);
            }
            if (Modules.TRACERS.enabled) {
                top(Gizmos.line(Modules.TRACERS.pick("from") == 1
                                ? client.player.getPosition(partial) : tracerStart, box.getCenter(), Modules.TRACERS.argb(0),
                        Modules.TRACERS.get("width")), xray);
            }
        }
    }

    private static void top(GizmoProperties gizmo, boolean xray) {
        if (xray) gizmo.setAlwaysOnTop();
    }

    private static void corners(AABB b, int color, float width, boolean xray) {
        double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
        double lx = b.getXsize() * 0.28, ly = b.getYsize() * 0.2, lz = b.getZsize() * 0.28;
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                for (int k = 0; k < 2; k++) {
                    Vec3 p = new Vec3(xs[i], ys[j], zs[k]);
                    top(Gizmos.line(p, p.add(i == 0 ? lx : -lx, 0, 0), color, width), xray);
                    top(Gizmos.line(p, p.add(0, j == 0 ? ly : -ly, 0), color, width), xray);
                    top(Gizmos.line(p, p.add(0, 0, k == 0 ? lz : -lz), color, width), xray);
                }
            }
        }
    }

    private static void trail() {
        int style = Modules.TRAIL.pick("style");
        if (!Modules.TRAIL.enabled || style >= 2) return;
        Vec3 previous = null;
        int i = 0, size = Effects.TRAIL.size();
        for (Vec3 p : Effects.TRAIL) {
            if (previous != null && previous.distanceToSqr(p) < 16) { // skip teleports
                float f = (float) i / size;
                Gizmos.line(previous, p, Module.alpha(Modules.TRAIL.argb(f * 0.4f), f),
                        Math.max(1f, Modules.TRAIL.get("width") * f));
                if (style == 1) {
                    Gizmos.line(previous.add(0, 1.2, 0), p.add(0, 1.2, 0),
                            Module.alpha(Modules.TRAIL.argb(f * 0.4f + 0.5f), f),
                            Math.max(1f, Modules.TRAIL.get("width") * f));
                }
            }
            previous = p;
            i++;
        }
    }

    private static void rings(float partial) {
        for (Effects.Ring ring : Effects.RINGS) {
            float t = Math.min(1f, (ring.age + partial) / Effects.RING_LIFE);
            float radius = ring.radius * (1 - (1 - t) * (1 - t) * (1 - t));
            int segments = 32;
            Vec3 previous = ring.center.add(radius, 0, 0);
            for (int i = 1; i <= segments; i++) {
                double a = Math.PI * 2 * i / segments;
                Vec3 next = ring.center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
                Gizmos.line(previous, next, Module.alpha(ring.style.argb(i / 32f), 1 - t), 3);
                previous = next;
            }
        }
    }

    private WorldVisuals() {
    }
}
