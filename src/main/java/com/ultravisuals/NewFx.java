package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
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
    private record PendingPlacement(ClientLevel level, Block block, long expiresAt) {}
    private static final Map<BlockPos, PendingPlacement> PENDING_PLACEMENTS = new HashMap<>();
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
            PENDING_PLACEMENTS.clear();
            airborne = false;
            lastLevel = level;
        }
        if (level == null || p == null || client.isPaused()) return;
        PENDING_PLACEMENTS.entrySet().removeIf(entry -> entry.getValue().level() != level
                || level.getGameTime() > entry.getValue().expiresAt());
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
                    Sparks.ember(new Vec3(e.xo, e.yo, e.zo), Art.color(Modules.PROJECTILES, 0.5f));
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
                if (drop > 4) Sparks.dust(at.add(0, 0.1, 0), size * 1.6f);
                BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
                BlockState ground = p.level().getBlockState(under);
                if (!ground.isAir()) {
                    ring((ClientLevel) p.level(), ground, at, size * 0.5,
                            Math.round((float) Math.min(48, 8 + drop * 5) * Perf.scale));
                }
            }
            airborne = false;
        } else if (!airborne || p.getY() > peak) {
            airborne = true;
            peak = p.getY();
        }
        if (p.getAbilities().flying) airborne = false;
    }

    /** Real pieces of the block, with its own texture, flying apart. */
    static void broke(ClientLevel level, BlockPos pos, BlockState state) {
        if (!Modules.BLOCKFX.enabled || state.isAir()) return;
        BlockParticleOption piece = new BlockParticleOption(ParticleTypes.BLOCK, state);
        int count = Math.round(Modules.BLOCKFX.get("count") * Perf.scale);
        for (int i = 0; i < count; i++) {
            double dx = RANDOM.nextDouble() - 0.5, dy = RANDOM.nextDouble() - 0.5, dz = RANDOM.nextDouble() - 0.5;
            level.addParticle(piece, pos.getX() + 0.5 + dx * 0.8, pos.getY() + 0.5 + dy * 0.8,
                    pos.getZ() + 0.5 + dz * 0.8, dx * 0.4, 0.15 + dy * 0.3, dz * 0.4);
        }
    }

    /** Remember a local placement attempt; no particles are shown until the server confirms it. */
    static void expectPlacement(ClientLevel level, BlockPos pos, BlockState expected) {
        if (!Modules.BLOCKFX.enabled || expected.isAir()) return;
        BlockPos key = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
        PENDING_PLACEMENTS.put(key, new PendingPlacement(level, expected.getBlock(), level.getGameTime() + 20));
    }

    /** Called after the server's block update has been applied on the client. */
    public static void confirmPlacement(BlockPos pos, BlockState serverState) {
        Minecraft client = Minecraft.getInstance();
        ClientLevel level = client.level;
        PendingPlacement pending = PENDING_PLACEMENTS.remove(pos);
        if (pending == null || level == null || pending.level() != level || !Modules.BLOCKFX.enabled) return;
        if (!serverState.isAir() && serverState.getBlock() == pending.block()) {
            placed(level, pos, serverState);
        }
    }

    /** A few pieces jump out around a block only after authoritative confirmation. */
    private static void placed(ClientLevel level, BlockPos pos, BlockState state) {
        if (!Modules.BLOCKFX.enabled || state.isAir()) return;
        ring(level, state, new Vec3(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5), 0.6,
                Math.round(Modules.BLOCKFX.get("count") * 0.6f * Perf.scale));
    }

    private static void ring(ClientLevel level, BlockState state, Vec3 center, double radius, int count) {
        BlockParticleOption piece = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * (i + RANDOM.nextDouble()) / count;
            double x = Math.cos(a), z = Math.sin(a);
            level.addParticle(piece, center.x + x * radius, center.y, center.z + z * radius,
                    x * 0.15, 0.1 + RANDOM.nextDouble() * 0.15, z * 0.15);
        }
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
