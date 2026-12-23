package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

import java.util.Random;

/** Northern lights, shooting stars, fireflies and screen moods. Nothing here is stored between frames. */
public final class Sky {
    static void world(Minecraft client, float partial) {
        Vec3 eye = client.player.getEyePosition(partial);
        if (Modules.NIGHT.enabled) night(eye);
        if (Modules.AURORA.enabled) aurora(eye);
        if (Modules.METEORS.enabled) meteors(eye);
        if (Modules.FIREFLIES.enabled) fireflies(client, eye);
    }

    private static final double DOME = 90;
    private static final int[] STAR_TINTS = {0xFFFFFFFF, 0xFFBFD4FF, 0xFFFFE9B8, 0xFFFFC4E6};

    private static Vec3 dome(Vec3 eye, double x, double y, double z) {
        return eye.add(new Vec3(x, y, z).normalize().scale(DOME));
    }

    /** Point of the Milky Way band: a tilted arch across the sky. */
    private static Vec3 band(Vec3 eye, double a, double off) {
        return dome(eye, Math.cos(a), Math.sin(a) * 0.85 + off * 0.5, Math.sin(a) * 0.5 - off);
    }

    /** A very faint cloud of light; thinner than Art.glow, for huge shapes. */
    private static void haze(Vec3 at, float radius, int color, float alpha) {
        for (int i = 0; i < 6; i++) {
            Art.disc(at, radius * (1 - i / 6f), Module.alpha(color, alpha), 16);
        }
    }

    /** Stars, Milky Way, nebulae and a moon. The same seed gives the same sky every frame. */
    private static void night(Vec3 eye) {
        Module m = Modules.NIGHT;
        float bright = m.get("strength"), time = Art.time();
        Random r = new Random(2026);
        if (m.on("nebula")) {
            double[][] places = {{-0.8, 0.55, -0.4}, {0.6, 0.4, 0.75}, {0.2, 0.8, -0.65}};
            for (int n = 0; n < places.length; n++) {
                int color = n == 1 ? 0xFFFF5FB0 : n == 2 ? 0xFF3A8CFF : Art.color(m, 0);
                for (int i = 0; i < 7; i++) {
                    Vec3 at = dome(eye, places[n][0] + r.nextGaussian() * 0.13,
                            places[n][1] + r.nextGaussian() * 0.08, places[n][2] + r.nextGaussian() * 0.13);
                    haze(at, 8 + r.nextFloat() * 10, color, 0.03f * bright);
                }
            }
        }
        if (m.on("milky")) {
            for (int i = 0; i < 26; i++) {
                double a = Math.PI * (i + 0.5) / 26;
                haze(band(eye, a, r.nextGaussian() * 0.05), 7 + r.nextFloat() * 5,
                        i % 3 == 0 ? Art.color(m, 0.3f) : 0xFFB8C8FF, 0.022f * bright);
            }
            int dust = (int) (260 * Perf.scale);
            for (int i = 0; i < dust; i++) {
                Vec3 at = band(eye, r.nextDouble() * Math.PI, r.nextGaussian() * 0.09);
                Art.disc(at, 0.07f + r.nextFloat() * 0.08f, Module.alpha(0xFFDDE4FF, bright * 0.55f), 4);
            }
        }
        int count = (int) (m.get("stars") * Perf.scale);
        for (int i = 0; i < count; i++) {
            double angle = r.nextDouble() * Math.PI * 2, height = 0.08 + r.nextDouble() * 0.92;
            double flat = Math.sqrt(1 - height * height);
            Vec3 at = dome(eye, Math.cos(angle) * flat, height, Math.sin(angle) * flat);
            float size = 0.09f + (float) Math.pow(r.nextDouble(), 5) * 0.35f;
            int color = STAR_TINTS[r.nextInt(STAR_TINTS.length)];
            float twinkle = 0.65f + 0.35f * (float) Math.sin(time * (1 + r.nextFloat() * 2) + i);
            Art.disc(at, size, Module.alpha(color, bright * twinkle), 4);
            if (size > 0.32f) haze(at, size * 3, color, 0.05f * bright * twinkle);
        }
        if (m.on("moon")) {
            Vec3 at = dome(eye, 0.55, 0.6, -0.58);
            haze(at, 17, Art.color(m, 0), 0.035f * bright);
            haze(at, 9, 0xFFD8D0FF, 0.06f * bright);
            Art.disc(at, 5, Module.alpha(0xFFFFF4E0, bright), 40);
        }
        if (m.on("photo")) SkyPhoto.draw(eye, m.get("strength"), m.pick("quality"));
    }

    /** Three waving curtains of light high above the player. */
    private static void aurora(Vec3 eye) {
        Module m = Modules.AURORA;
        float time = Art.time() * 0.35f * m.get("speed"), bright = m.get("strength");
        int parts = Math.max(20, (int) (56 * Perf.scale));
        for (int ribbon = 0; ribbon < 3; ribbon++) {
            Vec3 previous = null;
            double previousHeight = 0;
            for (int i = 0; i <= parts; i++) {
                double f = (double) i / parts, x = (f - 0.5) * 120;
                double z = -30 + ribbon * 24 + Math.sin(f * 9 + time + ribbon * 2) * 7
                        + Math.sin(f * 23 - time * 1.7) * 2.5;
                double y = 38 + ribbon * 5 + Math.sin(f * 6 - time + ribbon) * 3;
                Vec3 at = eye.add(x, y, z);
                double height = 9 + 6 * Math.sin(f * 31 + time * 3 + ribbon * 4) * Math.sin(f * 7 - time);
                if (previous != null) {
                    float fade = (float) Math.sin(f * Math.PI) * bright;
                    int low = Art.color(m, (float) f * 0.4f), high = Art.color(m, (float) f * 0.4f + 0.5f);
                    int layers = 7;
                    for (int k = 0; k < layers; k++) {
                        double a = (double) k / layers, b = (double) (k + 1) / layers;
                        float alpha = fade * 0.42f * (float) Math.pow(1 - a, 1.6);
                        Art.quad(previous.add(0, previousHeight * a, 0), at.add(0, height * a, 0),
                                at.add(0, height * b, 0), previous.add(0, previousHeight * b, 0),
                                Module.alpha(Art.mix(low, high, (float) a), alpha), false);
                    }
                    Art.line(previous, at, Module.alpha(Art.mix(low, 0xFFFFFFFF, 0.5f), fade * 0.7f), 3, false);
                }
                previous = at;
                previousHeight = height;
            }
        }
    }

    private static void meteors(Vec3 eye) {
        Module m = Modules.METEORS;
        int count = (int) m.get("count");
        for (int i = 0; i < count; i++) {
            double clock = Art.time() / 2.6 + i * 0.37;
            long cycle = (long) Math.floor(clock);
            double t = (clock - cycle) * 2.2; // flies for less than half of the cycle
            if (t > 1) continue;
            Random r = new Random(cycle * 7919 + i);
            double a = r.nextDouble() * Math.PI * 2, d = 20 + r.nextDouble() * 35;
            Vec3 start = eye.add(Math.cos(a) * d, 35 + r.nextDouble() * 15, Math.sin(a) * d);
            Vec3 way = new Vec3(r.nextDouble() - 0.5, -0.45, r.nextDouble() - 0.5).normalize().scale(28);
            Vec3 head = start.add(way.scale(t));
            float alpha = (float) Math.sin(t * Math.PI);
            int color = Art.color(m, r.nextFloat());
            for (int k = 0; k < 8; k++) {
                Vec3 from = head.subtract(way.scale(0.03 * (k + 1))), to = head.subtract(way.scale(0.03 * k));
                Art.line(from, to, Module.alpha(color, alpha * (1 - k / 8f)), 5 - k * 0.5f, false);
            }
            Art.glow(head, 0.6f, Module.alpha(Art.mix(color, 0xFFFFFFFF, 0.6f), alpha));
        }
    }

    /** Lights that stay in their own places in the world and drift slowly. */
    private static void fireflies(Minecraft client, Vec3 eye) {
        Module m = Modules.FIREFLIES;
        int cell = 6, cx = (int) Math.floor(eye.x / cell), cz = (int) Math.floor(eye.z / cell);
        float time = Art.time(), many = m.get("density") * Perf.scale;
        for (int x = cx - 3; x <= cx + 3; x++) {
            for (int z = cz - 3; z <= cz + 3; z++) {
                Random r = new Random(x * 341873128712L + z * 132897987541L);
                if (r.nextFloat() > many) continue;
                double phase = r.nextDouble() * 6.28;
                Vec3 at = new Vec3((x + r.nextDouble()) * cell + Math.sin(time * 0.5 + phase) * 1.2,
                        eye.y - 1 + r.nextDouble() * 2 + Math.sin(time * 0.9 + phase * 2) * 0.4,
                        (z + r.nextDouble()) * cell + Math.cos(time * 0.4 + phase) * 1.2);
                if (!client.level.getBlockState(net.minecraft.core.BlockPos.containing(at)).isAir()) continue;
                float shine = 0.35f + 0.65f * (float) Math.pow(0.5 + 0.5 * Math.sin(time * 2 + phase * 3), 2);
                int color = Art.color(m, r.nextFloat());
                Art.glow(at, 0.16f, Module.alpha(color, shine * 0.8f));
                Art.disc(at, 0.022f, Module.alpha(Art.mix(color, 0xFFFFFFFF, 0.7f), shine), 8);
            }
        }
    }

    /** Colour grading of the whole screen with soft darkened edges. */
    static void mood(GuiGraphicsExtractor g) {
        Module m = Modules.MOOD;
        if (!m.enabled) return;
        int[][] moods = {{0xFF7A30, 0x702060}, {0x101850, 0x081030}, {0xFFB0C0, 0xFFE0A0},
                {0x80D0FF, 0x205080}, {0x701020, 0x100008}};
        int[] c = moods[m.pick("style")];
        float s = m.get("strength");
        int w = g.guiWidth(), h = g.guiHeight();
        g.fillGradient(0, 0, w, h * 2 / 3, Module.alpha(0xFF000000 | c[0], s * 0.45f), c[0]);
        g.fillGradient(0, h / 3, w, h, c[1], Module.alpha(0xFF000000 | c[1], s * 0.4f));
        if (!m.on("vignette")) return;
        for (int i = 0; i < 16; i++) {
            int shade = Module.alpha(0xFF000000, s * (16 - i) / 40f);
            g.fill(i * 3, 0, i * 3 + 3, h, shade);
            g.fill(w - i * 3 - 3, 0, w - i * 3, h, shade);
        }
    }

    private Sky() {
    }
}
