package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Block finder, spawn spots, trajectory, items, wings, snow and death marker. */
public final class Finder {
    private record Found(BlockPos pos, int color) {
    }

    private static List<Found> found = new ArrayList<>(), scanning = new ArrayList<>();
    private static final List<BlockPos> DARK = new ArrayList<>();
    private static int slice, ticks;
    private static Vec3 death;
    private static ClientLevel lastLevel;

    static void tick(Minecraft client) {
        ClientLevel level = client.level;
        LocalPlayer player = client.player;
        if (level != lastLevel) {
            // The death marker survives respawn, but not leaving the world or changing dimension.
            death = null;
            found = new ArrayList<>();
            scanning = new ArrayList<>();
            DARK.clear();
            slice = 0;
            lastLevel = level;
        }
        if (level == null || player == null || client.isPaused()) return;
        ticks++;
        if (player.isDeadOrDying()) death = player.position();

        if (Modules.SNOW.enabled) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < (int) Modules.SNOW.get("density"); i++) {
                var particle = switch (Modules.SNOW.pick("style")) {
                    case 1 -> ParticleTypes.END_ROD;
                    case 2 -> ParticleTypes.SOUL_FIRE_FLAME;
                    case 3 -> ParticleTypes.HEART;
                    case 4 -> ParticleTypes.FIREWORK;
                    default -> ParticleTypes.SNOWFLAKE;
                };
                level.addParticle(particle, player.getX() + r.nextDouble(-10, 10),
                        player.getY() + r.nextDouble(2, 8), player.getZ() + r.nextDouble(-10, 10), 0, -0.05, 0);
            }
        }
        if (!Targets.throughWalls(client)) {
            found.clear();
            DARK.clear();
            return;
        }
        if (Modules.ORES.enabled || Modules.CHESTS.enabled) scan(level, player);
        else found.clear();
        if (!Modules.LIGHT.enabled) DARK.clear();
        else if (ticks % 10 == 0) scanDark(level, player);
    }

    /** One vertical slice per tick, so the search never stalls a frame. */
    private static void scan(ClientLevel level, LocalPlayer player) {
        int radius = (int) Modules.ORES.get("radius");
        if (slice > radius * 2) {
            found = scanning;
            scanning = new ArrayList<>();
            slice = 0;
        }
        int x = player.getBlockX() - radius + slice++;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = player.getBlockY() - radius; y <= player.getBlockY() + radius; y++) {
            for (int z = player.getBlockZ() - radius; z <= player.getBlockZ() + radius; z++) {
                pos.set(x, y, z);
                int color = colorOf(level.getBlockState(pos));
                if (color != 0 && scanning.size() < 300) scanning.add(new Found(pos.immutable(), color));
            }
        }
    }

    private static int colorOf(BlockState s) {
        if (Modules.ORES.enabled) {
            Module o = Modules.ORES;
            if (o.on("diamond") && (s.is(Blocks.DIAMOND_ORE) || s.is(Blocks.DEEPSLATE_DIAMOND_ORE))) return 0xFF40F0FF;
            if (o.on("diamond") && s.is(Blocks.ANCIENT_DEBRIS)) return 0xFFB06A50;
            if (o.on("emerald") && (s.is(Blocks.EMERALD_ORE) || s.is(Blocks.DEEPSLATE_EMERALD_ORE))) return 0xFF30FF60;
            if (o.on("gold") && (s.is(Blocks.GOLD_ORE) || s.is(Blocks.DEEPSLATE_GOLD_ORE))) return 0xFFFFD020;
            if (o.on("iron") && (s.is(Blocks.IRON_ORE) || s.is(Blocks.DEEPSLATE_IRON_ORE))) return 0xFFE0B090;
        }
        if (Modules.CHESTS.enabled && (s.is(Blocks.CHEST) || s.is(Blocks.TRAPPED_CHEST)
                || s.is(Blocks.ENDER_CHEST) || s.is(Blocks.BARREL))) {
            return Modules.CHESTS.argb(0);
        }
        return 0;
    }

    private static void scanDark(ClientLevel level, LocalPlayer player) {
        DARK.clear();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -10; x <= 10; x++) {
            for (int y = -4; y <= 3; y++) {
                for (int z = -10; z <= 10; z++) {
                    pos.set(player.getBlockX() + x, player.getBlockY() + y, player.getBlockZ() + z);
                    if (DARK.size() < 150 && level.getBlockState(pos).isAir()
                            && level.getBrightness(LightLayer.BLOCK, pos) == 0
                            && level.getBlockState(pos.below()).isSolidRender()) {
                        DARK.add(pos.immutable());
                    }
                }
            }
        }
    }

    static void world(Minecraft client, float partial) {
        LocalPlayer player = client.player;
        boolean xray = Targets.throughWalls(client);
        if (xray) {
            for (Found f : found) {
                Gizmos.cuboid(new AABB(f.pos()), GizmoStyle.stroke(f.color(), 2)).setAlwaysOnTop();
            }
            for (BlockPos p : DARK) {
                Vec3 a = new Vec3(p.getX() + 0.2, p.getY() + 0.02, p.getZ() + 0.2);
                Gizmos.line(a, a.add(0.6, 0, 0.6), Modules.LIGHT.argb(0), 2);
                Gizmos.line(a.add(0.6, 0, 0), a.add(0, 0, 0.6), Modules.LIGHT.argb(0), 2);
            }
            if (Modules.PATH.enabled) trajectory(client, partial);
        }
        if (Modules.ITEMS.enabled) items(client, partial, xray);
        if (Modules.WINGS.enabled && !client.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
            wings(player, partial);
        }
        if (Modules.DEATH.enabled && death != null && !player.isDeadOrDying()) {
            Gizmos.line(death, death.add(0, 60, 0), Modules.DEATH.argb(0), 6).setAlwaysOnTop();
        }
    }

    private static void items(Minecraft client, float partial, boolean xray) {
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item) || client.player.distanceToSqr(item) > 32 * 32) continue;
            if (!xray && !client.player.hasLineOfSight(item)) continue;
            Vec3 at = item.getPosition(partial);
            var box = Gizmos.cuboid(new AABB(at.x - 0.2, at.y, at.z - 0.2, at.x + 0.2, at.y + 0.4, at.z + 0.2),
                    GizmoStyle.stroke(Modules.ITEMS.argb(0), 2));
            ItemStack stack = item.getItem();
            var text = Gizmos.billboardText(stack.getHoverName().getString() + " x" + stack.getCount(),
                    at.add(0, 0.7, 0), TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(0.4f));
            if (xray) {
                box.setAlwaysOnTop();
                text.setAlwaysOnTop();
            }
        }
    }

    private static void trajectory(Minecraft client, float partial) {
        LocalPlayer p = client.player;
        ItemStack held = p.getMainHandItem();
        double speed, gravity;
        if (p.isUsingItem() && p.getUseItem().is(Items.BOW)) {
            float power = Math.min(1f, p.getTicksUsingItem() / 20f);
            speed = 3 * (power * power + power * 2) / 3;
            gravity = 0.05;
        } else if (held.is(Items.ENDER_PEARL) || held.is(Items.SNOWBALL) || held.is(Items.EGG)) {
            speed = 1.5;
            gravity = 0.03;
        } else {
            return;
        }
        Vec3 pos = p.getEyePosition(partial).add(0, -0.1, 0);
        Vec3 velocity = p.getViewVector(partial).scale(speed);
        for (int i = 0; i < 100; i++) {
            Vec3 next = pos.add(velocity);
            HitResult hit = client.level.clip(new ClipContext(pos, next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
            if (i > 0) Gizmos.line(pos, end, Modules.PATH.argb(i / 40f), 2.5f);
            if (hit.getType() != HitResult.Type.MISS) {
                Gizmos.cuboid(new AABB(end, end).inflate(0.2), GizmoStyle.stroke(Modules.PATH.argb(0), 3));
                return;
            }
            pos = next;
            velocity = velocity.scale(0.99).add(0, -gravity, 0);
        }
    }

    private static void wings(LocalPlayer p, float partial) {
        double yaw = Math.toRadians(p.getPreciseBodyRotation(partial));
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        Vec3 root = p.getPosition(partial).add(0, p.getBbHeight() * 0.72, 0).subtract(forward.scale(0.25));
        double flap = Math.sin((ticks + partial) * 0.18 * Modules.WINGS.get("speed")) * 0.25;
        float size = Modules.WINGS.get("size");
        double[][] shape = switch (Modules.WINGS.pick("style")) {
            case 1 -> new double[][]{{0.45, 0.6}, {1.3, 0.75}, {0.9, 0.2}, {1.15, -0.35}, {0.6, -0.05}, {0.45, -0.55}};
            case 2 -> new double[][]{{0.55, 0.7}, {1.0, 0.55}, {0.8, 0.05}, {0.25, 0}, {0.75, -0.5}, {0.3, -0.55}};
            default -> new double[][]{{0.5, 0.45}, {1.0, 0.6}, {1.15, 0.2}, {0.9, -0.15}, {0.55, -0.4}, {0.2, -0.3}};
        };
        for (int s = -1; s <= 1; s += 2) {
            Vec3 previous = root;
            for (int i = 0; i < shape.length; i++) {
                Vec3 point = root.add(side.scale(s * shape[i][0] * size))
                        .add(0, shape[i][1] * size, 0)
                        .subtract(forward.scale(shape[i][0] * (0.35 + flap)));
                int color = Modules.WINGS.argb(i / 8f);
                Gizmos.line(previous, point, color, 3);
                Gizmos.line(root, point, Module.alpha(color, 0.5f), 2);
                previous = point;
            }
            Gizmos.line(previous, root, Modules.WINGS.argb(0), 3);
        }
    }

    static void hud(Minecraft client, GuiGraphicsExtractor g) {
        if (!Modules.DEATH.enabled || death == null) return;
        String text = String.format("Місце смерті: %d %d %d (%.0f м)", (int) Math.floor(death.x),
                (int) Math.floor(death.y), (int) Math.floor(death.z),
                client.player.position().distanceTo(death));
        g.centeredText(client.font, text, g.guiWidth() / 2, 18, Modules.DEATH.argb(0) | 0xFF000000);
    }

    private Finder() {
    }
}
