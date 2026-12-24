package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Kill effects, damage numbers, target circle, hat and notifications. */
public final class Combat {
    private static final class Tracked {
        float health, gold;
        int ticks = 200;
    }

    private record Number(Vec3 pos, String text, int born) {
    }

    private record Note(String text, int color, int born) {
    }

    private record Burst(Vec3 pos, int style, int born) {
    }

    private static final ArrayDeque<Burst> BURSTS = new ArrayDeque<>();
    private static final Map<LivingEntity, Tracked> ATTACKED = new HashMap<>();
    private static final ArrayDeque<Number> NUMBERS = new ArrayDeque<>();
    private static final ArrayDeque<Note> NOTES = new ArrayDeque<>();
    private static final Map<Module, Boolean> STATES = new HashMap<>();
    private static ClientLevel lastLevel;
    private static LivingEntity target;
    private static int time, targetTime, kills;
    private static float flash;

    static void track(LivingEntity e) {
        Tracked t = ATTACKED.computeIfAbsent(e, k -> new Tracked());
        if (t.health <= 0) {
            t.health = e.getHealth();
            t.gold = e.getAbsorptionAmount();
        }
        t.ticks = 200;
        target = e;
        targetTime = time;
    }

    static void tick(Minecraft client) {
        time++;
        flash *= 0.82f;
        if (client.level != lastLevel) {
            ATTACKED.clear();
            NUMBERS.clear();
            BURSTS.clear();
            target = null;
            kills = 0;
            lastLevel = client.level;
        }
        for (Module m : Modules.ALL) {
            Boolean before = STATES.put(m, m.enabled);
            if (before != null && before != m.enabled) {
                note(Lang.t(m.name) + (m.enabled ? Lang.t(": увімкнено") : Lang.t(": вимкнено")), m.enabled ? 0xFF6CFF9A : 0xFFFF6C7A);
            }
        }
        if (pending != null) {
            note(pending.text(), pending.color());
            pending = null;
        }
        BURSTS.removeIf(b -> time - b.born() > Modules.KILL.get("time"));
        NOTES.removeIf(n -> time - n.born() > 50);
        NUMBERS.removeIf(n -> time - n.born() > 20);
        LocalPlayer player = client.player;
        if (player == null || client.level == null) return;

        for (Iterator<Map.Entry<LivingEntity, Tracked>> it = ATTACKED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Tracked> entry = it.next();
            LivingEntity e = entry.getKey();
            Tracked t = entry.getValue();
            float health = e.getHealth(), gold = e.getAbsorptionAmount();
            // A totem leaves exactly 1 HP and grants gold hearts: that drop is not the damage of the hit.
            boolean totem = health > 0 && health <= 1.01f && t.health > 1.5f && gold > t.gold;
            float lost = Math.max(0, t.health - health) + Math.max(0, t.gold - gold);
            if (Modules.NUMBERS.enabled && (totem || lost > 0.05f)) {
                if (NUMBERS.size() >= 20) NUMBERS.pollFirst();
                Vec3 pos = e.position().add(ThreadLocalRandom.current().nextDouble(-0.4, 0.4),
                        e.getBbHeight() * 0.8, ThreadLocalRandom.current().nextDouble(-0.4, 0.4));
                String text = totem ? Lang.t("ТОТЕМ!") : Modules.NUMBERS.pick("unit") == 0
                        ? String.format("-%.1f ❤", lost / 2) : String.format("-%.1f HP", lost);
                NUMBERS.addLast(new Number(pos, text, time));
            }
            t.health = health;
            t.gold = gold;
            if (e.isDeadOrDying()) {
                killed(client, e);
                it.remove();
            } else if (--t.ticks <= 0 || e.isRemoved()) {
                it.remove();
            }
        }
    }

    private static void killed(Minecraft client, LivingEntity e) {
        kills++;
        Module m = Modules.KILL;
        note(Lang.t("Вбито: ") + e.getName().getString(), 0xFFFFD060);
        if (!m.enabled) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        int style = m.pick("style");
        if (style == 7) style = r.nextInt(7);
        float size = m.get("size");
        if (BURSTS.size() >= 8) BURSTS.pollFirst();
        BURSTS.addLast(new Burst(e.position(), style, time));
        int count = (int) m.get("count");
        Sparks.burst(c, m, count, 1.4f * size);
        Sparks.shockwave(e.position().add(0, 0.05, 0), Art.color(m, 0.3f), 3 * size);
        for (int i = 0; i < count; i++) {
            double vx = r.nextGaussian() * 0.08 * size, vz = r.nextGaussian() * 0.08 * size;
            if (style == 3) client.level.addParticle(ParticleTypes.SOUL, c.x, c.y, c.z, vx / 3, 0.07, vz / 3);
            else if (style == 4 && i % 3 == 0) client.level.addParticle(ParticleTypes.HEART,
                    c.x + vx * 8, c.y + r.nextDouble(), c.z + vz * 8, 0, 0.1, 0);
            else if (style == 5) client.level.addParticle(ParticleTypes.FIREWORK, c.x, c.y + 1.5 * size, c.z,
                    vx * 2, r.nextGaussian() * 0.16 * size, vz * 2);
        }
        var sound = switch (m.pick("sound")) {
            case 1 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case 2 -> SoundEvents.PLAYER_LEVELUP;
            case 3 -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case 4 -> SoundEvents.LIGHTNING_BOLT_THUNDER;
            case 5 -> SoundEvents.ANVIL_LAND;
            default -> null;
        };
        if (sound != null) client.player.playSound(sound, 0.7f, 1f);
        if (m.on("flash")) flash = 1f;
    }

    private static void bursts(float partial) {
        Module m = Modules.KILL;
        float size = m.get("size");
        for (Burst b : BURSTS) {
            float t = Math.min(1f, (time - b.born() + partial) / m.get("time"));
            if (b.style() == 1) { // lightning: a jagged bolt that changes every few ticks
                java.util.Random r = new java.util.Random(b.born() * 31L + time / 2);
                Art.lightning(b.pos().add(0, 8 * size, 0), b.pos(), Art.color(m, 0), 1 - t, r, 4);
                Art.glow(b.pos().add(0, 0.4, 0), 1.3f * size, Module.alpha(Art.color(m, 0), 1 - t));
            } else if (b.style() == 2) { // double spiral
                for (int arm = 0; arm < 2; arm++) {
                    List<Vec3> path = new ArrayList<>();
                    for (int i = 0; i <= 40 * t + 8; i++) {
                        double a = i * 0.45 + arm * Math.PI + t * 6;
                        path.add(b.pos().add(Math.cos(a) * size * 0.8, i * 0.07 * size, Math.sin(a) * size * 0.8));
                    }
                    Art.stroke(m, path, 0.035f * size, false, 1 - t, 1 - t);
                }
            } else if (b.style() == 6) { // shockwave
                for (int k = 0; k < 3; k++) {
                    float u = t * 1.6f - k * 0.25f;
                    if (u > 0 && u < 1) circle(b.pos().add(0, 0.1 + k * 0.05, 0), u * 4 * size, m, 1 - u);
                }
            } else {
                circle(b.pos().add(0, t * 2 * size, 0), (0.3f + t) * size, m, 1 - t);
            }
        }
    }

    private static void circle(Vec3 center, float radius, Module style, float alpha) {
        Art.ring(style, center, radius, false, alpha);
    }

    private static Note pending;

    /** Shown on the next tick, after the "on/off" notes, so they cannot push it out. */
    static void announce(String text, int color) {
        pending = new Note(text, color, 0);
    }

    private static void note(String text, int color) {
        if (NOTES.size() >= 5) NOTES.pollFirst();
        NOTES.addLast(new Note(text, color, time));
    }

    static void world(Minecraft client, float partial) {
        for (Number n : NUMBERS) {
            float age = time - n.born() + partial;
            Gizmos.billboardText(n.text(), n.pos().add(0, age * 0.03, 0),
                    TextGizmo.Style.forColorAndCentered(Modules.NUMBERS.argb(0) | 0xFF000000)
                            .withScale(Modules.NUMBERS.get("scale")));
        }
        LocalPlayer player = client.player;
        if (Modules.CIRCLE.enabled && target != null && target.isAlive() && !target.isRemoved()
                && !target.isInvisible() && time - targetTime < 100 && player.hasLineOfSight(target)) {
            Module c = Modules.CIRCLE;
            float phase = (time + partial) * 0.2f * c.get("speed");
            double wave = (Math.sin(phase) + 1) / 2;
            Vec3 feet = target.getPosition(partial);
            float radius = target.getBbWidth() * 0.9f;
            double height = target.getBbHeight();
            if (c.pick("style") == 2) {
                for (int i = 0; i < 4; i++) {
                    double a = phase + i * Math.PI / 2;
                    Vec3 p = feet.add(Math.cos(a) * radius, height / 2, Math.sin(a) * radius);
                    Art.crystal(p, 0.09f, 0.18f, phase * 2, Art.color(c, i / 4f), false);
                }
            } else {
                circle(feet.add(0, wave * height, 0), radius, c, 1);
                if (c.pick("style") == 1) circle(feet.add(0, (1 - wave) * height, 0), radius, c, 1);
            }
        }
        bursts(partial);
        if (Modules.HAT.enabled && !client.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
            Cosmetics.hat(player, partial);
        }
    }

    static void hud(Minecraft client, GuiGraphicsExtractor g, int accent) {
        int w = g.guiWidth(), h = g.guiHeight();
        if (flash > 0.03f) g.fill(0, 0, w, h, Module.alpha(Modules.KILL.argb(0), flash * 0.25f));
        LocalPlayer p = client.player;
        int y = h - 14;
        if (Modules.SPEED.enabled) {
            double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
            String text = String.format(Lang.t("%.1f б/с  |  %s"), Math.sqrt(dx * dx + dz * dz) * 20,
                    p.getDirection().getName());
            HudEdit.begin(g, Modules.SPEED, 6, y - 4, client.font.width(text) + 12, 15);
            Hud.panel(g, 6, y - 4, client.font.width(text) + 12, 15, accent);
            g.text(client.font, text, 12, y, 0xFFFFFFFF);
            HudEdit.end(g);
        }
        if (Modules.KILLS.enabled && kills > 0) {
            g.centeredText(client.font, Lang.t("Вбивств: ") + kills, w / 2, 6, accent);
        }
        if (Modules.NOTIFY.enabled) {
            int ny = h - 40;
            for (Note n : NOTES) {
                int width = client.font.width(n.text()) + 14;
                int slide = Math.max(0, 5 - (time - n.born())) * width / 5;
                Hud.panel(g, w - width - 4 + slide, ny, width, 16, n.color());
                g.text(client.font, n.text(), w - width + 3 + slide, ny + 4, 0xFFFFFFFF);
                ny -= 18;
            }
        }
    }

    private Combat() {
    }
}
