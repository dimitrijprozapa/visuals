package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** Potion effects, warnings, item counters and the damage direction indicator. */
public final class NewHud {
    private static final EquipmentSlot[] WORN = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final Item[] COUNTED = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE,
            Items.ENCHANTED_GOLDEN_APPLE, Items.ARROW, Items.ENDER_PEARL};
    private static final Identifier FRAME = Identifier.withDefaultNamespace("hud/effect_background");
    private static boolean warned;
    private static int lastHurt;
    private static Vec3 damageFrom;
    private static long damageAt;

    static void tick(Minecraft client) {
        LocalPlayer p = client.player;
        if (p == null || client.level == null) {
            warned = false;
            damageFrom = null;
            lastHurt = 0;
            return;
        }
        if (p.hurtTime > lastHurt) {
            var source = p.getLastDamageSource();
            Vec3 from = source == null ? null : source.getSourcePosition();
            if (from != null) {
                damageFrom = from;
                damageAt = System.currentTimeMillis();
            }
        }
        lastHurt = p.hurtTime;

        boolean danger = Modules.WARN.enabled && (lowHealth(p) || worn(p) != null);
        if (danger && !warned && Modules.WARN.on("sound")) p.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.6f);
        warned = danger;
    }

    /** Extra text of the info panel. */
    static String info(Minecraft client) {
        String text = "";
        if (Modules.INFO.on("ping") && client.getConnection() != null) {
            PlayerInfo info = client.getConnection().getPlayerInfo(client.player.getUUID());
            if (info != null) text += "  |  " + info.getLatency() + Lang.t(" мс");
        }
        if (Modules.INFO.on("clock")) {
            LocalTime now = LocalTime.now();
            text += String.format("  |  %02d:%02d", now.getHour(), now.getMinute());
        }
        return text;
    }

    static void hud(Minecraft client, GuiGraphicsExtractor g, int accent) {
        boolean editing = client.gui.screen() instanceof ChatScreen;
        if (Modules.POTIONS.enabled) potions(client, g, editing);
        if (Modules.COUNTER.enabled) counters(client, g, accent, editing);
        if (Modules.DIRECTION.enabled) direction(client, g);
        if (Modules.WARN.enabled) warnings(client, g);
    }

    private static void potions(Minecraft client, GuiGraphicsExtractor g, boolean editing) {
        List<MobEffectInstance> list = new ArrayList<>();
        for (MobEffectInstance e : client.player.getActiveEffects()) {
            if (e.showIcon()) list.add(e);
        }
        if (list.isEmpty() && !editing) return;
        list.sort((a, b) -> Integer.compare(a.getDuration(), b.getDuration()));
        int x = 6, y = g.guiHeight() / 2 - 20, rows = Math.max(1, list.size());
        HudEdit.begin(g, Modules.POTIONS, x + 80, y, 122, rows * 26);
        x += 80;
        if (list.isEmpty()) {
            Hud.panel(g, x, y, 122, 24, 0xFF888899);
            g.text(client.font, Lang.t("Зілля"), x + 8, y + 8, 0xFFFFFFFF);
        }
        long now = System.currentTimeMillis();
        for (MobEffectInstance e : list) {
            var effect = e.getEffect().value();
            int color = 0xFF000000 | effect.getColor();
            boolean ending = !e.isInfiniteDuration() && e.getDuration() < 200;
            boolean blink = ending && now / 250 % 2 == 0;
            Hud.round(g, x + 25, y, 97, 24, 0xC8101018);
            // The same frame and picture the game itself uses; it blinks before running out.
            g.blitSprite(RenderPipelines.GUI_TEXTURED, FRAME, x, y, 24, 24);
            if (!blink) {
                Identifier icon = BuiltInRegistries.MOB_EFFECT.getKey(effect).withPrefix("mob_effect/");
                g.blitSprite(RenderPipelines.GUI_TEXTURED, icon, x + 3, y + 3, 18, 18);
            }
            String name = effect.getDisplayName().getString();
            if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
            g.text(client.font, client.font.plainSubstrByWidth(name, 90), x + 29, y + 4, 0xFFFFFFFF);
            int seconds = e.getDuration() / 20;
            String time = e.isInfiniteDuration() ? "∞" : String.format("%d:%02d", seconds / 60, seconds % 60);
            g.text(client.font, time, x + 29, y + 14, ending ? 0xFFFF6C7A : 0xFFB0B0C0);
            // The thin bar empties during the last minute.
            float left = e.isInfiniteDuration() ? 1 : Math.min(1f, e.getDuration() / 1200f);
            g.fill(x + 27, y + 23, x + 27 + (int) (93 * left), y + 24, color);
            y += 26;
        }
        HudEdit.end(g);
    }

    private static void counters(Minecraft client, GuiGraphicsExtractor g, int accent, boolean editing) {
        var inventory = client.player.getInventory();
        int[] counts = new int[COUNTED.length];
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            for (int k = 0; k < COUNTED.length; k++) {
                if (stack.is(COUNTED[k])) counts[k] += stack.getCount();
            }
        }
        int shown = 0;
        for (int c : counts) {
            if (c > 0 || editing) shown++;
        }
        if (shown == 0) return;
        int w = shown * 22 + 4, x = g.guiWidth() / 2 + 98, y = g.guiHeight() - 22;
        HudEdit.begin(g, Modules.COUNTER, x, y, w, 20);
        Hud.round(g, x, y, w, 20, 0xB0101018);
        g.fill(x + 2, y + 19, x + w - 2, y + 20, accent);
        int at = x + 3;
        for (int k = 0; k < COUNTED.length; k++) {
            if (counts[k] == 0 && !editing) continue;
            g.item(new ItemStack(COUNTED[k]), at, y + 1);
            String n = Integer.toString(counts[k]);
            g.text(client.font, n, at + 19 - client.font.width(n), y + 11, 0xFFFFFFFF);
            at += 22;
        }
        HudEdit.end(g);
    }

    private static boolean lowHealth(LocalPlayer p) {
        return p.getHealth() > 0 && p.getHealth() <= Modules.WARN.get("health");
    }

    /** The first nearly broken item, or null. */
    private static ItemStack worn(LocalPlayer p) {
        for (EquipmentSlot slot : WORN) {
            ItemStack stack = p.getItemBySlot(slot);
            if (stack.isEmpty() || !stack.isDamageableItem()) continue;
            int left = stack.getMaxDamage() - stack.getDamageValue();
            if (left * 100 <= stack.getMaxDamage() * Modules.WARN.get("durability")) return stack;
        }
        return null;
    }

    private static void warnings(Minecraft client, GuiGraphicsExtractor g) {
        LocalPlayer p = client.player;
        int w = g.guiWidth(), h = g.guiHeight(), y = h / 2 - 50;
        float pulse = 0.5f + 0.5f * (float) Math.sin(Art.time() * 6);
        if (lowHealth(p)) {
            // Soft red frame that beats like a heart.
            for (int i = 0; i < 14; i++) {
                int c = Module.alpha(0xFFE01830, (14 - i) / 14f * (0.12f + 0.2f * pulse));
                g.fill(i * 3, 0, i * 3 + 3, h, c);
                g.fill(w - i * 3 - 3, 0, w - i * 3, h, c);
                g.fill(42, i * 2, w - 42, i * 2 + 2, c);
                g.fill(42, h - i * 2 - 2, w - 42, h - i * 2, c);
            }
            g.centeredText(client.font, Lang.t("❤ Мало здоров'я!"), w / 2, y, Art.mix(0xFFFF4050, 0xFFFFFFFF, pulse * 0.5f));
            y -= 12;
        }
        ItemStack stack = worn(p);
        if (stack != null) {
            int left = stack.getMaxDamage() - stack.getDamageValue();
            String text = Lang.t("Майже зламано: ") + stack.getHoverName().getString() + " (" + left + ")";
            int tw = client.font.width(text);
            g.item(stack, w / 2 - tw / 2 - 20, y - 4);
            g.text(client.font, text, w / 2 - tw / 2, y, Art.mix(0xFFFFB030, 0xFFFFFFFF, pulse * 0.4f));
        }
    }

    /** A curved arrow around the crosshair pointing to where the damage came from. */
    private static void direction(Minecraft client, GuiGraphicsExtractor g) {
        if (damageFrom == null) return;
        float age = (System.currentTimeMillis() - damageAt) / 1500f;
        if (age >= 1) return;
        LocalPlayer p = client.player;
        double dx = damageFrom.x - p.getX(), dz = damageFrom.z - p.getZ();
        if (dx * dx + dz * dz < 0.01) return;
        double angle = Math.atan2(-dx, dz) - Math.toRadians(p.getYRot());
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        int color = Module.alpha(Modules.DIRECTION.argb(0), 1 - age * age);
        double radius = Modules.DIRECTION.get("radius");
        for (int i = -14; i <= 14; i++) {
            double a = angle + i * 0.028;
            int thick = 1 + (14 - Math.abs(i)) / 3;
            for (int k = 0; k < thick + 3; k++) {
                double r = radius + k;
                int x = cx + (int) Math.round(Math.sin(a) * r), y = cy - (int) Math.round(Math.cos(a) * r);
                g.fill(x, y, x + 2, y + 2, Module.alpha(color, k < thick ? 0.8f : 0.25f));
            }
        }
    }

    private NewHud() {
    }
}
