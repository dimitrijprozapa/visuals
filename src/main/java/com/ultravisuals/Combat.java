package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Kill effects, damage numbers, target circle, hat and notifications. */
public final class Combat {
    private static final class Tracked {
        float health;
        int ticks = 200;
    }

    private record Number(Vec3 pos, String text, int born) {
    }

    private record Note(String text, int color, int born) {
    }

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
        if (t.health <= 0) t.health = e.getHealth();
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
            target = null;
            kills = 0;
            lastLevel = client.level;
        }
        for (Module m : Modules.ALL) {
            Boolean before = STATES.put(m, m.enabled);
            if (before != null && before != m.enabled) {
                note(m.name + (m.enabled ? ": увімкнено" : ": вимкнено"), m.enabled ? 0xFF6CFF9A : 0xFFFF6C7A);
            }
        }
        NOTES.removeIf(n -> time - n.born() > 50);
        NUMBERS.removeIf(n -> time - n.born() > 20);
        LocalPlayer player = client.player;
        if (player == null || client.level == null) return;

        for (Iterator<Map.Entry<LivingEntity, Tracked>> it = ATTACKED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<LivingEntity, Tracked> entry = it.next();
            LivingEntity e = entry.getKey();
            Tracked t = entry.getValue();
            float health = e.getHealth();
            if (Modules.NUMBERS.enabled && t.health - health > 0.05f) {
                if (NUMBERS.size() >= 20) NUMBERS.pollFirst();
                Vec3 pos = e.position().add(ThreadLocalRandom.current().nextDouble(-0.4, 0.4),
                        e.getBbHeight() * 0.8, ThreadLocalRandom.current().nextDouble(-0.4, 0.4));
                NUMBERS.addLast(new Number(pos, String.format("-%.1f", t.health - health), time));
            }
            t.health = health;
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
        note("Вбито: " + e.getName().getString(), 0xFFFFD060);
        if (!m.enabled) return;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
        int count = (int) m.get("count");
        for (int i = 0; i < count; i++) {
            DustParticleOptions dust = new DustParticleOptions(m.argb(i / (float) count) & 0xFFFFFF, 1.4f);
            client.level.addParticle(dust, c.x + r.nextGaussian() * 0.5, c.y + r.nextGaussian() * 0.6,
                    c.z + r.nextGaussian() * 0.5, 0, 0, 0);
            // A pillar of light rising from the target.
            client.level.addParticle(ParticleTypes.END_ROD, c.x, c.y + i * 0.08, c.z,
                    r.nextGaussian() * 0.02, 0.08, r.nextGaussian() * 0.02);
        }
        if (m.on("sound")) client.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 0.7f);
        if (m.on("flash")) flash = 1f;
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
            double wave = (Math.sin((time + partial) * 0.2) + 1) / 2;
            circle(target.getPosition(partial).add(0, wave * target.getBbHeight(), 0),
                    target.getBbWidth() * 0.9f, Modules.CIRCLE);
        }
        if (Modules.HAT.enabled && !client.options.getCameraType().isFirstPerson() && !player.isInvisible()) {
            Vec3 base = player.getPosition(partial).add(0, player.getBbHeight() + 0.05, 0);
            Vec3 tip = base.add(0, 0.35, 0);
            float radius = Modules.HAT.get("size");
            circle(base, radius, Modules.HAT);
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                Gizmos.line(base.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), tip,
                        Module.alpha(Modules.HAT.argb(i / 24f), 0.7f), 2);
            }
        }
    }

    private static void circle(Vec3 center, float radius, Module style) {
        Vec3 previous = center.add(radius, 0, 0);
        for (int i = 1; i <= 32; i++) {
            double a = Math.PI * 2 * i / 32;
            Vec3 next = center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            Gizmos.line(previous, next, style.argb(i / 32f), 3);
            previous = next;
        }
    }

    static void hud(Minecraft client, GuiGraphicsExtractor g, int accent) {
        int w = g.guiWidth(), h = g.guiHeight();
        if (flash > 0.03f) g.fill(0, 0, w, h, Module.alpha(Modules.KILL.argb(0), flash * 0.25f));
        LocalPlayer p = client.player;
        int y = h - 14;
        if (Modules.SPEED.enabled) {
            double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
            String text = String.format("%.1f б/с  |  %s", Math.sqrt(dx * dx + dz * dz) * 20,
                    p.getDirection().getName());
            Hud.panel(g, 6, y - 4, client.font.width(text) + 12, 15, accent);
            g.text(client.font, text, 12, y, 0xFFFFFFFF);
        }
        if (Modules.KILLS.enabled && kills > 0) {
            g.centeredText(client.font, "Вбивств: " + kills, w / 2, 6, accent);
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
