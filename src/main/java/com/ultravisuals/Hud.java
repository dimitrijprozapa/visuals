package com.ultravisuals;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Hud {
    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        int w = g.guiWidth(), h = g.guiHeight();
        int accent = Modules.THEME.argb(0) | 0xFF000000;

        HudEdit.newFrame();
        Sky.mood(g);
        Extras.tint(g);
        Extras.hud(client, g, accent);
        Combat.hud(client, g, accent);
        Finder.hud(client, g);
        NewHud.hud(client, g, accent);
        if (Modules.DAMAGE.enabled && Effects.damageFlash > 0.02f) {
            int edge = Module.alpha(Modules.DAMAGE.argb(0), Effects.damageFlash * 0.7f);
            int clear = edge & 0xFFFFFF;
            g.fillGradient(0, 0, w, h / 4, edge, clear);
            g.fillGradient(0, h - h / 4, w, h, clear, edge);
            for (int i = 0; i < 12; i++) {
                int c = Module.alpha(edge, (12 - i) / 16f);
                g.fill(i * 3, 0, i * 3 + 3, h, c);
                g.fill(w - i * 3 - 3, 0, w - i * 3, h, c);
            }
        }
        if (Effects.hitMarker > 0) {
            // Fixed colors, so the three kinds stay different in every style.
            int kind = Effects.hitKind;
            int cx = w / 2, cy = h / 2, end = kind == 2 ? 12 : kind == 1 ? 8 : 6, thick = kind == 2 ? 2 : 1;
            int base = kind == 2 ? 0xFFFFB020 : kind == 1 ? 0xFFFFFFFF : 0xFF8A8F99;
            int c = Module.alpha(base, Math.min(1f, Effects.hitMarker / 6f));
            for (int i = 4; i < end; i++) {
                g.fill(cx - i, cy - i, cx - i + thick, cy - i + thick, c);
                g.fill(cx + i, cy - i, cx + i + thick, cy - i + thick, c);
                g.fill(cx - i, cy + i, cx - i + thick, cy + i + thick, c);
                g.fill(cx + i, cy + i, cx + i + thick, cy + i + thick, c);
            }
        }
        if (Modules.INFO.enabled) {
            String text = String.format("UltraVisuals  |  %d FPS  |  %d %d %d", client.getFps(),
                    client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ()) + NewHud.info(client);
            HudEdit.begin(g, Modules.INFO, 6, 6, client.font.width(text) + 12, 18);
            panel(g, 6, 6, client.font.width(text) + 12, 18, accent);
            g.text(client.font, text, 12, 11, 0xFFFFFFFF);
            HudEdit.end(g);
        }
        if (Modules.LIST.enabled) {
            int y = 6, i = 0, widest = 0, rowsShown = 0;
            for (Module m : Modules.ALL) {
                if (!listed(m)) continue;
                widest = Math.max(widest, client.font.width(m.name));
                rowsShown++;
            }
            HudEdit.begin(g, Modules.LIST, w - widest - 14, 6, widest + 14, rowsShown * 11);
            for (Module m : Modules.ALL) {
                if (!listed(m)) continue;
                int c = Modules.THEME.argb(i++ * 0.03f) | 0xFF000000;
                int x = w - client.font.width(m.name) - 10;
                g.fill(x - 4, y, w, y + 11, 0x90101018);
                g.fill(w - 2, y, w, y + 11, c);
                g.text(client.font, m.name, x, y + 2, c);
                y += 11;
            }
            HudEdit.end(g);
        }
        LivingEntity e = Modules.HEALTH.enabled
                ? target(client, delta.getGameTimeDeltaPartialTick(false)) : null;
        // With the chat open, show yourself as a sample so the panel can be moved.
        if (e == null && Modules.HEALTH.enabled && client.gui.screen() instanceof ChatScreen) e = client.player;
        if (e != null) {
            int x = w / 2 + 16, y = h / 2 + 12;
            float gold = e.getAbsorptionAmount();
            float health = Targets.health(client, e), max = Math.max(health, e.getMaxHealth());
            int style = Hearts.style();
            boolean number = Modules.HEALTH.on("number") || style == 3;
            int rows = style == 0 ? Hearts.hudHeight(max, gold) : style == 3 ? 0 : 8;
            HudEdit.begin(g, Modules.HEALTH, x, y, 130, 22 + rows + (number ? 11 : 0));
            panel(g, x, y, 130, 22 + rows + (number ? 11 : 0), accent);
            g.text(client.font, client.font.plainSubstrByWidth(e.getName().getString(), 118), x + 6, y + 6, 0xFFFFFFFF);
            if (style == 0) Hearts.hud(g, x + 6, y + 18, health, max, gold);
            else if (style < 3) Hearts.hudBar(g, x + 6, y + 18, health, max, gold, style == 2);
            if (number) {
                String hp = String.format("%.1f", health) + (gold > 0 ? String.format(" +%.1f", gold) : "");
                g.text(client.font, hp + " HP", x + 6, y + 19 + rows, gold > 0 ? 0xFFFFD040 : 0xFFFFFFFF);
            }
            HudEdit.end(g);
        }
    }

    private static boolean listed(Module m) {
        return m.enabled && m != Modules.THEME && m != Modules.TARGETS && m != Modules.LIST && m != Modules.GFX
                && !m.category.equals(Styles.CATEGORY);
    }

    /** The visible entity under the crosshair; otherwise, in the second mode, the closest one nearby. */
    private static LivingEntity target(Minecraft client, float partial) {
        Vec3 from = client.player.getEyePosition(partial);
        Vec3 to = from.add(client.player.getViewVector(partial).scale(Modules.HEALTH.get("aim")));
        boolean nearby = Modules.HEALTH.pick("show") == 1;
        LivingEntity aimed = null, near = null;
        double aimedAt = Double.MAX_VALUE, nearAt = Modules.HEALTH.get("near");
        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity e) || !Targets.visible(client, e)
                    || !client.player.hasLineOfSight(e)) continue;
            AABB box = e.getBoundingBox().inflate(0.15);
            var hit = box.clip(from, to);
            if (hit.isPresent() || box.contains(from)) {
                double distance = hit.map(from::distanceToSqr).orElse(0.0);
                if (distance < aimedAt) {
                    aimedAt = distance;
                    aimed = e;
                }
            }
            double around = client.player.distanceTo(e);
            if (nearby && around <= nearAt) {
                nearAt = around;
                near = e;
            }
        }
        return aimed != null ? aimed : near;
    }

    /** Rectangle with softened 2px corners. */
    static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        if (h < 4 || w < 4) return;
        g.fill(x + 2, y, x + w - 2, y + 1, color);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent) {
        g.fill(x, y, x + w, y + h, 0xC8101018);
        g.fill(x, y, x + 2, y + h, accent);
    }

    private Hud() {
    }
}
