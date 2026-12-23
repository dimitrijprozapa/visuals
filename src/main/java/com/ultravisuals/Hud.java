package com.ultravisuals;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;

public final class Hud {
    private static float healthAnim;

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        int w = g.guiWidth(), h = g.guiHeight();
        int accent = Modules.THEME.argb(0) | 0xFF000000;

        Extras.tint(g);
        Extras.hud(client, g, accent);
        Combat.hud(client, g, accent);
        Finder.hud(client, g);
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
            int cx = w / 2, cy = h / 2;
            int c = Module.alpha(accent, Effects.hitMarker / 6f);
            for (int i = 4; i < 8; i++) {
                g.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, c);
                g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, c);
                g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, c);
                g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, c);
            }
        }
        if (Modules.INFO.enabled) {
            String text = String.format("UltraVisuals  |  %d FPS  |  %d %d %d", client.getFps(),
                    client.player.getBlockX(), client.player.getBlockY(), client.player.getBlockZ());
            panel(g, 6, 6, client.font.width(text) + 12, 18, accent);
            g.text(client.font, text, 12, 11, 0xFFFFFFFF);
        }
        if (Modules.LIST.enabled) {
            int y = 6, i = 0;
            for (Module m : Modules.ALL) {
                if (!m.enabled || m == Modules.THEME || m == Modules.TARGETS || m == Modules.LIST || m == Modules.GFX) continue;
                int c = Modules.THEME.argb(i++ * 0.03f) | 0xFF000000;
                int x = w - client.font.width(m.name) - 10;
                g.fill(x - 4, y, w, y + 11, 0x90101018);
                g.fill(w - 2, y, w, y + 11, c);
                g.text(client.font, m.name, x, y + 2, c);
                y += 11;
            }
        }
        if (Modules.TARGET_HUD.enabled && client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity e && !e.isInvisible()) {
            float hp = Math.max(0, Math.min(1, e.getHealth() / e.getMaxHealth()));
            healthAnim += (hp - healthAnim) * Math.min(1f, delta.getGameTimeDeltaTicks() * 0.3f);
            int x = w / 2 + 16, y = h / 2 + 12;
            panel(g, x, y, 130, 30, accent);
            g.text(client.font, client.font.plainSubstrByWidth(e.getName().getString(), 118), x + 6, y + 6, 0xFFFFFFFF);
            g.fill(x + 6, y + 19, x + 124, y + 23, 0xFF2A2A36);
            g.fill(x + 6, y + 19, x + 6 + (int) (118 * healthAnim), y + 23, accent);
        }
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
