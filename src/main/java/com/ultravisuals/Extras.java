package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;

public final class Extras {
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static boolean leftDown, rightDown;
    private static MobEffectInstance nightVision;
    private static int normalFov = -1;
    private static float currentFov;
    private static long lastFrame;
    private static float angle;

    static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null) {
            nightVision = null;
            return;
        }
        boolean bright = Modules.BRIGHT.enabled && Targets.throughWalls(client);
        if (bright && !player.hasEffect(MobEffects.NIGHT_VISION)) {
            nightVision = new MobEffectInstance(MobEffects.NIGHT_VISION,
                    MobEffectInstance.INFINITE_DURATION, 0, false, false, false);
            player.addEffect(nightVision);
        } else if (!bright && nightVision != null) {
            // Remove only our own effect, never a real potion.
            if (player.getEffect(MobEffects.NIGHT_VISION) == nightVision) {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }
            nightVision = null;
        }
        if (Modules.AURA.enabled && Modules.AURA.pick("style") == 0 && !client.isPaused() && !client.options.getCameraType().isFirstPerson()
                && !player.isInvisible()) {
            angle += 0.35f * Modules.AURA.get("speed");
            int count = (int) Modules.AURA.get("count");
            float radius = Modules.AURA.get("radius");
            for (int i = 0; i < count; i++) {
                double a = angle + i * Math.PI * 2 / count;
                client.level.addParticle(new DustParticleOptions(Modules.AURA.argb(i / (float) count) & 0xFFFFFF, 0.8f),
                        player.getX() + Math.cos(a) * radius,
                        player.getY() + 0.9 + Math.sin(angle * 0.5 + i) * 0.7,
                        player.getZ() + Math.sin(a) * radius, 0, 0, 0);
            }
        }
    }

    static void zoom(Minecraft client, boolean held) {
        long now = System.nanoTime();
        float seconds = Math.min(0.1f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        boolean active = held && Modules.ZOOM.enabled && client.player != null && client.gui.screen() == null;
        if (!active && normalFov < 0) return;
        if (normalFov < 0) {
            normalFov = client.options.fov().get();
            currentFov = normalFov;
        }
        float target = active ? Math.min(normalFov, Modules.ZOOM.get("fov")) : normalFov;
        // Frame-rate independent easing.
        currentFov += (target - currentFov) * (1 - (float) Math.exp(-seconds * Modules.ZOOM.get("smooth")));
        if (!active && Math.abs(target - currentFov) < 0.6f) {
            restoreFov(client);
        } else {
            client.options.fov().set(Math.round(currentFov));
        }
    }

    static void restoreFov(Minecraft client) {
        if (normalFov >= 0) {
            client.options.fov().set(normalFov);
            normalFov = -1;
        }
    }

    static void tint(GuiGraphicsExtractor g) {
        if (!Modules.TINT.enabled) return;
        int rgb = Modules.TINT.argb(0) & 0xFFFFFF;
        int edge = ((int) Modules.TINT.get("strength") << 24) | rgb;
        g.fillGradient(0, 0, g.guiWidth(), g.guiHeight() / 2, edge, rgb);
        g.fillGradient(0, g.guiHeight() / 2, g.guiWidth(), g.guiHeight(), rgb, edge);
    }

    static void crosshair(GuiGraphicsExtractor g) {
        Module m = Modules.CROSSHAIR;
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2, c = m.argb(0);
        int size = (int) m.get("size"), gap = (int) m.get("gap");
        int style = m.pick("style"), r = gap + size;
        if (style == 1) { // square
            g.fill(x - r, y - r, x + r + 1, y - r + 1, c);
            g.fill(x - r, y + r, x + r + 1, y + r + 1, c);
            g.fill(x - r, y - r + 1, x - r + 1, y + r, c);
            g.fill(x + r, y - r + 1, x + r + 1, y + r, c);
        } else if (style == 2) { // corners
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    int cx = x + sx * r, cy = y + sy * r, arm = Math.max(2, size / 2);
                    g.fill(Math.min(cx, cx - sx * arm), cy, Math.max(cx, cx - sx * arm) + 1, cy + 1, c);
                    g.fill(cx, Math.min(cy, cy - sy * arm), cx + 1, Math.max(cy, cy - sy * arm) + 1, c);
                }
            }
        } else {
            g.fill(x - r, y, x - gap, y + 1, c);
            g.fill(x + gap + 1, y, x + r + 1, y + 1, c);
            if (style == 0) g.fill(x, y - r, x + 1, y - gap, c);
            g.fill(x, y + gap + 1, x + 1, y + r + 1, c);
        }
        if (m.on("dot")) g.fill(x, y, x + 1, y + 1, c);
    }

    static void hud(Minecraft client, GuiGraphicsExtractor g, int accent) {
        long now = System.currentTimeMillis();
        boolean playing = client.gui.screen() == null;
        boolean l = playing && client.options.keyAttack.isDown();
        boolean r = playing && client.options.keyUse.isDown();
        if (l && !leftDown) LEFT.addLast(now);
        if (r && !rightDown) RIGHT.addLast(now);
        leftDown = l;
        rightDown = r;
        while (!LEFT.isEmpty() && now - LEFT.peekFirst() > 1000) LEFT.pollFirst();
        while (!RIGHT.isEmpty() && now - RIGHT.peekFirst() > 1000) RIGHT.pollFirst();

        if (Modules.KEYS.enabled) {
            int x = 6, y = 30;
            var o = client.options;
            HudEdit.begin(g, Modules.KEYS, x, y, 64, 86);
            key(client, g, "W", x + 22, y, 20, o.keyUp.isDown(), accent);
            key(client, g, "A", x, y + 22, 20, o.keyLeft.isDown(), accent);
            key(client, g, "S", x + 22, y + 22, 20, o.keyDown.isDown(), accent);
            key(client, g, "D", x + 44, y + 22, 20, o.keyRight.isDown(), accent);
            key(client, g, Lang.t("ЛКМ ") + LEFT.size(), x, y + 44, 31, l, accent);
            key(client, g, Lang.t("ПКМ ") + RIGHT.size(), x + 33, y + 44, 31, r, accent);
            key(client, g, Lang.t("Пробіл"), x, y + 66, 64, o.keyJump.isDown(), accent);
            HudEdit.end(g);
        }
        if (Modules.ARMOR.enabled) {
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                    EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
            int y = g.guiHeight() - 100;
            HudEdit.begin(g, Modules.ARMOR, 6, y, 40, 90);
            for (EquipmentSlot slot : slots) {
                ItemStack stack = client.player.getItemBySlot(slot);
                if (stack.isEmpty()) continue;
                g.item(stack, 6, y);
                g.itemDecorations(client.font, stack, 6, y);
                if (stack.isDamageableItem()) {
                    int left = stack.getMaxDamage() - stack.getDamageValue();
                    float part = (float) left / Math.max(1, stack.getMaxDamage());
                    // Green when whole, yellow in the middle, red when nearly broken.
                    int color = part > 0.5f ? Art.mix(0xFFFFD030, 0xFF50F080, part * 2 - 1)
                            : Art.mix(0xFFFF3040, 0xFFFFD030, part * 2);
                    g.text(client.font, Integer.toString(left), 26, y + 4, color);
                }
                y += 18;
            }
            HudEdit.end(g);
        }
    }

    private static void key(Minecraft client, GuiGraphicsExtractor g, String text, int x, int y, int w,
                            boolean down, int accent) {
        Hud.round(g, x, y, w, 20, down ? accent : 0xB0101018);
        g.centeredText(client.font, text, x + w / 2, y + 6, down ? 0xFF101018 : 0xFFFFFFFF);
    }

    private Extras() {
    }
}
