package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Projectile trails, landing dust, block effects and the cape. */
public final class NewFx {
    private static final class Flight {
        final ArrayDeque<Vec3> points = new ArrayDeque<>();
        Entity entity;
        boolean seen;
    }

    private static final Map<Integer, Flight> FLIGHTS = new HashMap<>();
    private static final Random RANDOM = new Random();
    private static ClientLevel lastLevel;
    private static double peak;
    private static boolean airborne;
    private static float capeLift;

    static void tick(Minecraft client) {
        ClientLevel level = client.level;
        LocalPlayer p = client.player;
        if (level != lastLevel) {
            FLIGHTS.clear();
            airborne = false;
            lastLevel = level;
        }
        if (level == null || p == null || client.isPaused()) return;
        flights(level);
        landing(p);
        double speed = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
        float want = (float) Math.min(1, speed * 3.2 + Math.max(0, p.yo - p.getY()) * 1.5);
        capeLift += (want - capeLift) * 0.25f;
    }

    private static void flights(ClientLevel level) {
        for (Flight f : FLIGHTS.values()) f.seen = false;
        if (Modules.PROJECTILES.enabled) {
            for (Entity e : level.entitiesForRendering()) {
                String type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
                if (!type.equals("arrow") && !type.equals("spectral_arrow") && !type.equals("trident")
                        && !type.equals("ender_pearl")) continue;
                if (FLIGHTS.size() >= 24 && !FLIGHTS.containsKey(e.getId())) continue;
                Flight f = FLIGHTS.computeIfAbsent(e.getId(), k -> new Flight());
                f.entity = e;
                f.seen = true;
                if (e.position().distanceToSqr(e.xo, e.yo, e.zo) > 0.01) {
                    f.points.addLast(e.position());
                    Sparks.ember(e.position(), Art.color(Modules.PROJECTILES, 0.5f));
                } else {
                    f.points.pollFirst(); // stuck in a block: the trail fades away
                }
                while (f.points.size() > (int) Modules.PROJECTILES.get("length")) f.points.pollFirst();
            }
        }
        // Trails of projectiles that are gone shrink quickly and are then forgotten.
        FLIGHTS.values().removeIf(f -> {
            if (!f.seen) {
                f.points.pollFirst();
                f.points.pollFirst();
            }
            return !f.seen && f.points.isEmpty();
        });
    }

    private static void landing(LocalPlayer p) {
        if (p.onGround()) {
            double drop = peak - p.getY();
            if (airborne && drop > 1.2 && Modules.LANDING.enabled && !p.isInWater()) {
                Module m = Modules.LANDING;
                float size = (float) Math.min(3, 0.6 + drop * 0.18) * m.get("size");
                Vec3 at = p.position().add(0, 0.05, 0);
                Sparks.dust(at, size);
                Sparks.shockwave(at, Art.color(m, 0), size);
                if (drop > 4) {
                    Sparks.dust(at.add(0, 0.1, 0), size * 1.6f);
                    for (int i = 0; i < 18 * Perf.scale; i++) {
                        double a = RANDOM.nextDouble() * Math.PI * 2;
                        Sparks.chip(at, new Vec3(Math.cos(a) * 0.16, 0.12 + RANDOM.nextDouble() * 0.18,
                                Math.sin(a) * 0.16), 0xFF8A7A66, 20, 0.04f);
                    }
                }
            }
            airborne = false;
        } else if (!airborne || p.getY() > peak) {
            airborne = true;
            peak = p.getY();
        }
        if (p.getAbilities().flying) airborne = false;
    }

    /** Chips in the colour of the broken block. */
    static void broke(ClientLevel level, BlockPos pos, BlockState state) {
        if (!Modules.BLOCKFX.enabled) return;
        Module m = Modules.BLOCKFX;
        int own = 0xFF000000 | state.getMapColor(level, pos).col;
        Vec3 center = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        int count = Math.round(m.get("count") * Perf.scale);
        for (int i = 0; i < count; i++) {
            Vec3 out = new Vec3(RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5, RANDOM.nextDouble() - 0.5);
            int color = Art.mix(own, i % 4 == 0 ? Art.color(m, RANDOM.nextFloat()) : 0xFFFFFFFF,
                    i % 4 == 0 ? 1f : RANDOM.nextFloat() * 0.25f);
            Sparks.chip(center.add(out.scale(0.6)), out.scale(0.25).add(0, 0.1, 0), color,
                    16 + RANDOM.nextInt(14), 0.025f + RANDOM.nextFloat() * 0.035f);
        }
    }

    static void placed(BlockPos pos) {
        if (!Modules.BLOCKFX.enabled) return;
        Vec3 bottom = new Vec3(pos.getX() + 0.5, pos.getY() + 0.02, pos.getZ() + 0.5);
        Sparks.shockwave(bottom, Art.color(Modules.BLOCKFX, 0), 0.9f);
    }

    static void world(Minecraft client, float partial) {
        if (Modules.PROJECTILES.enabled) {
            Module m = Modules.PROJECTILES;
            for (Flight f : FLIGHTS.values()) {
                List<Vec3> path = new ArrayList<>(f.points);
                if (f.seen && !path.isEmpty()) {
                    path.set(path.size() - 1, f.entity.getPosition(partial));
                }
                if (path.size() < 2) continue;
                Art.stroke(m, Art.smooth(path, 3), 0.014f * m.get("width"), false, 0.02f, 1);
                Art.glow(path.get(path.size() - 1), 0.18f, Module.alpha(Art.color(m, 1), 0.6f));
            }
        }
        LocalPlayer p = client.player;
        if (Modules.CAPE.enabled && !client.options.getCameraType().isFirstPerson() && !p.isInvisible()) {
            cape(p, partial);
        }
    }

    /** A waving cloth behind the back, built from shaded strips. */
    private static void cape(LocalPlayer p, float partial) {
        Module m = Modules.CAPE;
        double yaw = Math.toRadians(p.getPreciseBodyRotation(partial));
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        Vec3 top = p.getPosition(partial).add(0, p.getBbHeight() * 0.79, 0).subtract(forward.scale(0.17));
        float length = m.get("length"), now = Art.time() * 3.2f * m.get("speed");
        int rows = 14, cols = 8;
        Vec3[][] at = new Vec3[rows + 1][cols + 1];
        for (int r = 0; r <= rows; r++) {
            double t = (double) r / rows;
            double swing = capeLift * 1.15; // angle away from the body
            double down = Math.cos(swing) * length * t, back = Math.sin(swing) * length * t + 0.05 * t;
            double width = 0.25 + 0.11 * t;
            for (int c = 0; c <= cols; c++) {
                double u = (double) c / cols * 2 - 1;
                double wave = Math.sin(now - t * 5 + u * 1.3) * (0.025 + 0.06 * capeLift) * t;
                double fold = Math.cos(u * Math.PI * 2.5) * 0.022 * t;
                at[r][c] = top.add(side.scale(u * width)).add(0, -down, 0)
                        .subtract(forward.scale(back + wave + fold));
            }
        }
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Vec3 a = at[r][c], b = at[r][c + 1], d = at[r + 1][c], e = at[r + 1][c + 1];
                Vec3 normal = b.subtract(a).cross(d.subtract(a)).normalize();
                if (normal.dot(forward) > 0) normal = normal.scale(-1);
                int color = Art.mix(Art.color(m, (float) r / rows * 0.6f), 0xFF0A0812, 0.35f * r / rows);
                Art.quad(a, b, e, d, Art.shade(color, normal), false);
            }
        }
        int trim = 0xFFFFD060;
        for (int r = 0; r < rows; r++) {
            Art.line(at[r][0], at[r + 1][0], trim, 2.5f, false);
            Art.line(at[r][cols], at[r + 1][cols], trim, 2.5f, false);
        }
        for (int c = 0; c < cols; c++) {
            Art.line(at[0][c], at[0][c + 1], trim, 3, false);
            Art.line(at[rows][c], at[rows][c + 1], trim, 3, false);
        }
        if (m.on("emblem")) {
            Vec3 mid = at[rows / 3][cols / 2].subtract(forward.scale(0.04));
            Art.crystal(mid, 0.045f, 0.09f, Art.time(), Art.mix(Art.color(m, 0.5f), 0xFFFFFFFF, 0.4f), false);
            Art.glow(mid, 0.14f, Module.alpha(Art.color(m, 0.5f), 0.6f));
        }
    }

    private NewFx() {
    }
}
