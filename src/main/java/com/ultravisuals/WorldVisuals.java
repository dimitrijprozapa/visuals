package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
        if (Freelook.active) {
            Art.camera = eye.add(Vec3.directionFromRotation(Freelook.pitch, Freelook.yaw).scale(-4));
        }
        if (Freecam.active) Art.camera = Freecam.position(partial);
        blockOutline(client);
        entities(client, partial);
        friends(client, partial);
        trail(client, partial);
        rings(partial);
        Sparks.render(partial);
        Weather.render(partial);
        if (!client.options.getCameraType().isFirstPerson() && !client.player.isInvisible()) {
            if (Modules.AURA.enabled && Modules.AURA.pick("style") > 0) Cosmetics.aura(client.player, partial);
        }
        Combat.world(client, partial);
        NewFx.world(client, partial);
        Sky.world(client, partial);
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

        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity e)) continue;
            boolean targetForOtherEsp = Targets.visible(client, e);
            boolean tracerTarget = e != client.player && e.isAlive() && !e.isSpectator()
                    && (e instanceof Player || e instanceof net.minecraft.world.entity.Mob)
                    && client.player.distanceToSqr(e) <= Modules.TARGETS.get("range") * Modules.TARGETS.get("range")
                    && (Modules.TRACERS.pick("targets") == 0
                        || (Modules.TRACERS.pick("targets") == 1 && e instanceof Player)
                        || (Modules.TRACERS.pick("targets") == 2 && e instanceof net.minecraft.world.entity.Mob));
            if (!targetForOtherEsp && !(Modules.TRACERS.enabled && tracerTarget)) continue;
            Vec3 at = e.getPosition(partial);
            AABB box = e.getBoundingBox().move(at.subtract(e.position()));

            boolean friend = isFriend(e);
            if (!friend && Modules.BOX.enabled) {
                Module m = Modules.BOX;
                int c = m.argb(0);
                int fill = ((int) m.get("fill") << 24) | (c & 0xFFFFFF);
                AABB shown = m.on("pulse")
                        ? box.inflate(0.05 + 0.05 * Math.sin(System.nanoTime() / 1.5e8)) : box;
                top(Gizmos.cuboid(shown, GizmoStyle.fill(fill)), xray);
                Art.edges(m, shown, 0.01f * m.get("width"), xray, false);
            }
            if (!friend && Modules.OUTLINE.enabled) {
                Module m = Modules.OUTLINE;
                AABB outer = box.inflate(0.06);
                Art.edges(m, outer, 0.01f * m.get("width"), xray, true);
            }
            if (Modules.NAMES.enabled) {
                String text = e.getName().getString();
                if (Modules.NAMES.on("distance")) text += String.format(Lang.t(" [%.1fм]"), client.player.distanceTo(e));
                // World-space text shrinks with distance, so grow it to compensate.
                float distance = client.player.distanceTo(e);
                float factor = 1;
                if (Modules.NAMES.on("auto") && distance > 6) {
                    factor = distance / 6 * (1 + Modules.NAMES.get("boost") * Math.min(1f, (distance - 6) / 40));
                }
                top(Gizmos.billboardText(text, at.add(0, e.getBbHeight() + 0.5 + (factor - 1) * 0.12, 0),
                        TextGizmo.Style.forColorAndCentered(friend ? FRIEND : 0xFFFFFFFF)
                                .withScale(Modules.NAMES.get("scale") * factor)), xray);
            }
            if (Modules.TRACERS.enabled && tracerTarget) {
                int origin = Modules.TRACERS.pick("from");
                Vec3 from = origin == 1 ? client.player.getPosition(partial) : tracerStart;
                // Tracers are deliberately drawn on top so targets remain visible through walls.
                Art.segment(Modules.TRACERS, from, box.getCenter(),
                        0.01f * Modules.TRACERS.get("width"), true, 1);
                if (origin == 2) {
                    Vec3 feet = client.player.getPosition(partial);
                    Vec3 head = client.player.getEyePosition(partial);
                    Art.segment(Modules.TRACERS, feet, box.getCenter(),
                            0.01f * Modules.TRACERS.get("width"), true, 1);
                    Art.segment(Modules.TRACERS, head, box.getCenter(),
                            0.01f * Modules.TRACERS.get("width"), true, 1);
                }
            }
        }
    }

    private static final int FRIEND = 0xFF40FF60;

    private static boolean isFriend(Entity e) {
        return e instanceof Player p && AutoTpa.isFriend(p.getName().getString());
    }

    /** A green box around friends from the auto-accept list; never drawn through walls on servers. */
    private static void friends(Minecraft client, float partial) {
        boolean xray = Targets.throughWalls(client);
        for (Entity e : client.level.entitiesForRendering()) {
            if (e == client.player || !isFriend(e) || !e.isAlive() || e.isSpectator()) continue;
            if (!xray && (e.isInvisible() || e.isDiscrete() || !client.player.hasLineOfSight(e))) continue;
            AABB box = e.getBoundingBox().move(e.getPosition(partial).subtract(e.position())).inflate(0.05);
            top(Gizmos.cuboid(box, GizmoStyle.stroke(FRIEND, 2.5f)), xray);
        }
    }

    private static void top(GizmoProperties gizmo, boolean xray) {
        if (xray) gizmo.setAlwaysOnTop();
    }

    private static void trail(Minecraft client, float partial) {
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
        // Points are saved once per tick, but the player is drawn between two ticks.
        // Without this the newest point runs ahead and the line shows up in front.
        Vec3 now = client.player.position().add(0, 0.1, 0);
        if (!run.isEmpty() && run.get(run.size() - 1).distanceToSqr(now) < 1.0e-6) {
            run.set(run.size() - 1, client.player.getPosition(partial).add(0, 0.1, 0));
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
