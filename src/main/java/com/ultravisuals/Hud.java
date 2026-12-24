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
    private static LivingEntity healthOwner;
    private static float shownHealth, lostHealth;
    private static long healthTime, lostAt;

    /** Moves the drawn health towards the real one, independently of the frame rate. */
    private static void animateHealth(LivingEntity e, float health) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - healthTime) / 1.0e9f);
        boolean fresh = e != healthOwner || now - healthTime > 500_000_000L;
        healthTime = now;
        if (fresh) {
            healthOwner = e;
            shownHealth = lostHealth = health;
            return;
        }
        if (health < shownHealth - 0.01f) lostAt = now;
        shownHealth += (health - shownHealth) * (1 - (float) Math.exp(-14 * dt));
        if (lostHealth < shownHealth) lostHealth = shownHealth;
        else if (now - lostAt > 400_000_000L) {
            lostHealth += (shownHealth - lostHealth) * (1 - (float) Math.exp(-5 * dt));
        }
    }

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
        EnemyInfo.hud(client, g, accent);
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
        if (Modules.MARKER.enabled && Effects.hitMarker > 0) marker(client, g, w / 2, h / 2);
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
                widest = Math.max(widest, client.font.width(Lang.t(m.name)));
                rowsShown++;
            }
            HudEdit.begin(g, Modules.LIST, w - widest - 14, 6, widest + 14, rowsShown * 11);
            for (Module m : Modules.ALL) {
                if (!listed(m)) continue;
                int c = Modules.THEME.argb(i++ * 0.03f) | 0xFF000000;
                int x = w - client.font.width(Lang.t(m.name)) - 10;
                g.fill(x - 4, y, w, y + 11, 0x90101018);
                g.fill(w - 2, y, w, y + 11, c);
                g.text(client.font, Lang.t(m.name), x, y + 2, c);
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
            animateHealth(e, health);
            if (style == 0) Hearts.hud(g, x + 6, y + 18, health, lostHealth, max, gold);
            else if (style < 3) Hearts.hudBar(g, x + 6, y + 18, shownHealth, lostHealth, max, gold, style == 2);
            if (number) {
                String hp = String.format("%.1f", health) + (gold > 0 ? String.format(" +%.1f", gold) : "");
                g.text(client.font, hp + " HP", x + 6, y + 19 + rows, gold > 0 ? 0xFFFFD040 : 0xFFFFFFFF);
            }
            HudEdit.end(g);
        }
    }

    /** Four strokes around the crosshair: grey for a weak hit, white for a normal one, gold for a critical. */
    private static void marker(Minecraft client, GuiGraphicsExtractor g, int cx, int cy) {
        // Fixed colors, so the three kinds stay different in every style.
        int kind = Effects.hitKind, life = kind == 2 ? 12 : 9;
        int base = kind == 2 ? 0xFFFFB020 : kind == 1 ? 0xFFFFFFFF : 0xFFAAB2C0;
        float fade = Math.min(1f, Effects.hitMarker / 5f);
        // The strokes jump outwards at the moment of the hit.
        int push = Math.max(0, Effects.hitMarker - (life - 3));
        float size = Modules.MARKER.get("size");
        int from = Math.round(4 * size) + push;
        int to = from + Math.round((kind == 2 ? 8 : kind == 1 ? 6 : 4) * size);
        int thick = kind == 0 ? 1 : 2;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                // Dark shadow first, so the mark is visible on snow and sky too.
                for (int i = from; i < to; i++) {
                    int x = cx + sx * i, y = cy + sy * i;
                    g.fill(x, y, x + thick + 1, y + thick + 1, Module.alpha(0xB0000000, fade));
                }
                for (int i = from; i < to; i++) {
                    int x = cx + sx * i, y = cy + sy * i;
                    g.fill(x, y, x + thick, y + thick, Module.alpha(base, fade));
                }
            }
        }
        if (Modules.MARKER.on("text")) {
            String text = kind == 2 ? Lang.t("КРИТ!") : kind == 1 ? Lang.t("Удар") : Lang.t("Слабкий");
            g.centeredText(client.font, text, cx, cy + to + 4, Module.alpha(base, fade));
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
        round(g, x + 1, y + 2, w, h, 0x38000000); // drop shadow
        round(g, x, y, w, h, 0xD0101018);
        g.fill(x, y + 3, x + 2, y + h - 3, accent);
        g.fill(x + 3, y, x + w - 3, y + 1, Module.alpha(accent, 0.35f));
    }

    private Hud() {
    }
}
