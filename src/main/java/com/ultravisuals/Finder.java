package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Block finder, spawn spots, trajectory, items, wings, snow and death marker. */
public final class Finder {
    private record Found(BlockPos pos, int color) {
    }

    private record Chest(BlockPos pos, String name, int color, double distance) {
    }

    private static List<Found> found = new ArrayList<>(), scanning = new ArrayList<>();
    private static final List<BlockPos> DARK = new ArrayList<>();
    private static final List<Chest> CHESTS = new ArrayList<>();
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
            CHESTS.clear();
            slice = 0;
            lastLevel = level;
        }
        if (level == null || player == null || client.isPaused()) return;
        ticks++;
        if (player.isDeadOrDying()) death = player.position();

        // Ores and dark spawn spots are deliberately singleplayer-only because they
        // inspect ordinary world blocks through walls. Chest ESP is different: on a
        // server it only uses block entities already synchronized to this client.
        boolean localXray = Targets.throughWalls(client);
        if (!localXray) {
            found.clear();
            DARK.clear();
        }

        // Do not gate this scan on singleplayer. Multiplayer clients can identify
        // only containers in chunks/block-entity data that the server has sent.
        if (!Modules.CHESTS.enabled) CHESTS.clear();
        else if (ticks % 5 == 0) scanChests(level, player);

        if (localXray && Modules.ORES.enabled) scan(level, player);
        else found.clear();
        if (!localXray || !Modules.LIGHT.enabled) DARK.clear();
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
        return 0;
    }

    /** Chests are block entities, so only those need checking, even at a long range. */
    private static void scanChests(ClientLevel level, LocalPlayer player) {
        CHESTS.clear();
        Module m = Modules.CHESTS;
        double range = m.get("range");
        int reach = (int) Math.ceil(range / 16), px = player.getBlockX() >> 4, pz = player.getBlockZ() >> 4;
        for (int cx = px - reach; cx <= px + reach; cx++) {
            for (int cz = pz - reach; cz <= pz + reach; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    String key, name;
                    int typed;
                    if (be instanceof TrappedChestBlockEntity) {
                        key = "trapped";
                        name = Lang.t("Пастка");
                        typed = 0xFF4040;
                    } else if (be instanceof ChestBlockEntity) {
                        key = "chest";
                        name = Lang.t("Скриня");
                        typed = 0xFFAA28;
                    } else if (be instanceof EnderChestBlockEntity) {
                        key = "ender";
                        name = Lang.t("Ендер-скриня");
                        typed = 0xB050FF;
                    } else if (be instanceof BarrelBlockEntity) {
                        key = "barrel";
                        name = Lang.t("Бочка");
                        typed = 0xC8905A;
                    } else if (be instanceof ShulkerBoxBlockEntity) {
                        key = "shulker";
                        name = Lang.t("Шалкер");
                        typed = 0xFF70D0;
                    } else {
                        continue;
                    }
                    if (!m.on(key)) continue;
                    BlockPos p = be.getBlockPos();
                    double distance = Math.sqrt(player.distanceToSqr(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
                    if (distance > range) continue;
                    int color = m.on("types") ? typed | ((int) m.get("alpha") << 24) : m.argb(0);
                    CHESTS.add(new Chest(p.immutable(), name, color, distance));
                }
            }
        }
        // Chest minecarts are entities rather than block entities, so scan loaded
        // entity data separately and draw a marker at their current block position.
        if (m.on("minecart")) {
            for (Entity entity : level.entitiesForRendering()) {
                if (!(entity instanceof MinecartChest)) continue;
                BlockPos p = entity.blockPosition();
                double distance = Math.sqrt(player.distanceToSqr(entity));
                if (distance > range) continue;
                int color = m.on("types") ? 0xFF50D0FF | ((int) m.get("alpha") << 24) : m.argb(0);
                CHESTS.add(new Chest(p, Lang.t("Вагонетка зі скринею"), color, distance));
            }
        }
        CHESTS.sort(Comparator.comparingDouble(Chest::distance)); // nearest ones survive the limit
        int limit = (int) m.get("limit");
        if (CHESTS.size() > limit) CHESTS.subList(limit, CHESTS.size()).clear();
    }

    private static void chests(Minecraft client, float partial) {
        Module m = Modules.CHESTS;
        float width = m.get("width"), now = Art.time();
        int style = m.pick("style");
        Vec3 view = client.player.getViewVector(partial);
        Vec3 eye = client.player.getEyePosition(partial);
        for (Chest chest : CHESTS) {
            BlockPos p = chest.pos();
            AABB box = new AABB(p).deflate(0.06);
            Vec3 center = box.getCenter();
            int color = chest.color();
            double distance = eye.distanceTo(center);
            int fill = ((int) m.get("fill") << 24) | (color & 0xFFFFFF);
            if (m.on("glow")) {
                Gizmos.cuboid(box.inflate(0.05), GizmoStyle.stroke(Module.alpha(color, 0.25f), width * 3))
                        .setAlwaysOnTop();
            }
            if (style == 0 || style == 3) {
                Gizmos.cuboid(box, style == 0 ? GizmoStyle.strokeAndFill(color, width, fill)
                        : GizmoStyle.stroke(color, width)).setAlwaysOnTop();
            } else if (style == 1) {
                corners(box, color, width);
            } else {
                Art.crystal(center, 0.4f, 0.45f, now, Module.alpha(color, 0.75f), true);
            }
            // A marker that keeps about the same size on screen however far the chest is.
            float grow = (float) Math.max(1, distance / 14);
            if (m.on("marker") && distance > 14) {
                Art.crystal(center.add(0, 0.8 + 0.3 * grow, 0), 0.13f * grow, 0.22f * grow, now * 2, color, true);
            }
            if (m.on("label")) {
                Gizmos.billboardText(String.format(Lang.t("%s %.0fм"), chest.name(), distance),
                        center.add(0, 0.75 + (distance > 14 && m.on("marker") ? 0.65 * grow : 0), 0),
                        TextGizmo.Style.forColorAndCentered(color | 0xFF000000)
                                .withScale(m.get("text") * (float) Math.max(1, distance / 7))).setAlwaysOnTop();
            }
            if (m.on("beam")) {
                Art.line(center, center.add(0, 40, 0), Module.alpha(color, 0.3f), width * 3, true);
                Art.line(center, center.add(0, 40, 0), color, width * 0.6f, true);
            }
            if (m.on("tracer")) Art.line(eye.add(view.scale(0.7)), center, color, width * 0.5f, true);
        }
    }

    private static void corners(AABB b, int color, float width) {
        double[] xs = {b.minX, b.maxX}, ys = {b.minY, b.maxY}, zs = {b.minZ, b.maxZ};
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                for (int k = 0; k < 2; k++) {
                    Vec3 p = new Vec3(xs[i], ys[j], zs[k]);
                    Art.line(p, p.add(i == 0 ? 0.25 : -0.25, 0, 0), color, width, true);
                    Art.line(p, p.add(0, j == 0 ? 0.25 : -0.25, 0), color, width, true);
                    Art.line(p, p.add(0, 0, k == 0 ? 0.25 : -0.25), color, width, true);
                }
            }
        }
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
        // Container markers work in multiplayer too, limited to server-synchronized
        // block entities and entities currently tracked by the client.
        if (Modules.CHESTS.enabled) chests(client, partial);
        if (Modules.ITEMS.enabled) items(client, partial, xray);
        if (Modules.WINGS.enabled && !client.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
            Cosmetics.wings(player, partial);
        }
        if (Modules.DEATH.enabled && death != null && !player.isDeadOrDying()) {
            Art.line(death, death.add(0, 60, 0), Module.alpha(Modules.DEATH.argb(0), 0.12f), 42, true);
            Art.line(death, death.add(0, 60, 0), Module.alpha(Modules.DEATH.argb(0), 0.25f), 20, true);
            Art.line(death, death.add(0, 60, 0), 0xC0FFFFFF, 2, true);
            float spin = Art.time();
            for (int i = 0; i < 3; i++) {
                float rise = (spin * 0.35f + i / 3f) % 1;
                Sparks.halo(death.add(0, rise * 3, 0), 0.9 - rise * 0.4, Module.alpha(Modules.DEATH.argb(0), 1 - rise));
            }
            Art.line(death, death.add(0, 60, 0), Modules.DEATH.argb(0), 6, true);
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
        List<Vec3> path = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            Vec3 next = pos.add(velocity);
            HitResult hit = client.level.clip(new ClipContext(pos, next,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 end = hit.getType() == HitResult.Type.MISS ? next : hit.getLocation();
            if (i > 0) path.add(pos);
            if (hit.getType() != HitResult.Type.MISS) {
                path.add(end);
                Art.stroke(Modules.PATH, path, 0.025f, false, 1, 1);
                Gizmos.cuboid(new AABB(end, end).inflate(0.2), GizmoStyle.stroke(Modules.PATH.argb(0), 3));
                return;
            }
            pos = next;
            velocity = velocity.scale(0.99).add(0, -gravity, 0);
        }
        path.add(pos);
        Art.stroke(Modules.PATH, path, 0.025f, false, 1, 1);
    }

    static void hud(Minecraft client, GuiGraphicsExtractor g) {
        if (!Modules.DEATH.enabled || death == null) return;
        String text = String.format(Lang.t("Місце смерті: %d %d %d (%.0f м)"), (int) Math.floor(death.x),
                (int) Math.floor(death.y), (int) Math.floor(death.z),
                client.player.position().distanceTo(death));
        g.centeredText(client.font, text, g.guiWidth() / 2, 18, Modules.DEATH.argb(0) | 0xFF000000);
    }

    private Finder() {
    }
}
