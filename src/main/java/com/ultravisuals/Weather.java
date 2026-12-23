package com.ultravisuals;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Custom things falling from the sky: snowflakes, hearts, gems, swords and more, all drawn by the mod. */
public final class Weather {
    public static final String[] TYPES = {"Сніжинки", "Зірки", "Вогники", "Сердечка", "Іскри",
            "Алмази", "Смарагди", "Мечі", "Яблука", "Мікс"};

    private static final class Flake {
        Vec3 pos, old;
        int type, age, life;
        float size, speed, phase;
    }

    // Own pixel art. K outline, W shine, M main, D dark, B brown, G gold.
    private static final String[] DIAMOND = {"..KKKKK..", ".KWWMMMK.", "KWMMMMMDK", "KMMMMMDDK",
            ".KMMMDDK.", "..KMDDK..", "...KDK...", "....K...."};
    private static final String[] EMERALD = {"...KKK...", "..KWMMK..", ".KWMMMDK.", ".KMWMMDK.",
            ".KMMMMDK.", ".KMMMDDK.", "..KMDDK..", "...KKK..."};
    private static final String[] SWORD = {".......KK", "......KWK", ".....KWMK", "....KWMK.", "K..KWMK..",
            "KGKWMK...", ".KGMK....", ".KBGK....", "KBKKGK...", "KK..KK..."};
    private static final String[] APPLE = {"....B....", "..KKBKK..", ".KWWMMMK.", "KWMMMMMDK", "KWMMMMMDK",
            "KMMMMMMDK", "KMMMMMDDK", ".KDDKDDK.", "..KK.KK.."};

    private static final List<Flake> FLAKES = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static ClientLevel lastLevel;

    static void tick(ClientLevel level, LocalPlayer player, boolean paused) {
        Module m = Modules.SNOW;
        if (level != lastLevel || !m.enabled) {
            FLAKES.clear();
            lastLevel = level;
        }
        if (!m.enabled || level == null || player == null || paused) return;
        float fall = m.get("fall"), radius = m.get("radius");
        for (Iterator<Flake> it = FLAKES.iterator(); it.hasNext(); ) {
            Flake f = it.next();
            f.old = f.pos;
            double sway = m.get("sway") * 0.025;
            f.pos = f.pos.add(Math.sin(f.age * 0.07 + f.phase) * sway, -0.06 * fall * f.speed,
                    Math.cos(f.age * 0.05 + f.phase) * sway);
            if (++f.age >= f.life) it.remove();
        }
        int wanted = (int) m.get("density") * 7, born = 0;
        while (FLAKES.size() < wanted && born++ < 4) {
            Flake f = new Flake();
            int type = m.pick("style");
            f.type = type == 9 ? RANDOM.nextInt(9) : type;
            f.life = 90 + RANDOM.nextInt(90);
            f.size = 0.7f + RANDOM.nextFloat() * 0.6f;
            f.speed = 0.7f + RANDOM.nextFloat() * 0.6f;
            f.phase = RANDOM.nextFloat() * 6.28f;
            f.pos = f.old = player.position().add((RANDOM.nextDouble() - 0.5) * radius * 2,
                    1.5 + RANDOM.nextDouble() * 7, (RANDOM.nextDouble() - 0.5) * radius * 2);
            FLAKES.add(f);
        }
        while (FLAKES.size() > wanted) FLAKES.remove(FLAKES.size() - 1);
    }

    static void render(float partial) {
        Module m = Modules.SNOW;
        if (!m.enabled) return;
        float scale = m.get("size");
        for (Flake f : FLAKES) {
            float age = f.age + partial;
            // Grow in and fade out, so nothing pops into or out of the air.
            float fade = Math.min(1f, Math.min(age / 12f, (f.life - age) / 15f));
            if (fade <= 0) continue;
            Vec3 at = f.old.add(f.pos.subtract(f.old).scale(partial));
            draw(f.type, at, 0.11f * f.size * scale, age * 0.07 * m.get("spin") + f.phase, fade);
        }
    }

    static void draw(int type, Vec3 at, float size, double turn, float fade) {
        Vec3 right = new Vec3(Math.cos(turn), 0, Math.sin(turn)), up = new Vec3(0, 1, 0);
        switch (type) {
            case 1 -> star(at, right, up, size, turn, fade);
            case 2 -> {
                Art.glow(at, size * 1.8f, Module.alpha(0xFF46E8FF, fade));
                Art.disc(at, size * 0.35f, Module.alpha(0xFFFFFFFF, fade), 8);
            }
            case 3 -> Hearts.solid(at, right, up, size, Module.alpha(0xFFFF3560, fade));
            case 4 -> {
                Art.glow(at, size, Module.alpha(0xFFFF9A30, fade));
                Art.line(at, at.add(0, size * 1.6, 0), Module.alpha(0xFFFFD070, fade * 0.7f), 2, false);
                Art.disc(at, size * 0.25f, Module.alpha(0xFFFFFFE0, fade), 6);
            }
            case 5 -> sprite(DIAMOND, at, right, size, 0xFF4AE8E0, fade);
            case 6 -> sprite(EMERALD, at, right, size, 0xFF2FD660, fade);
            case 7 -> sprite(SWORD, at, right, size * 1.3f, 0xFF62DDE8, fade);
            case 8 -> sprite(APPLE, at, right, size, 0xFFFFC52E, fade);
            default -> snowflake(at, right, up, size, turn, fade);
        }
    }

    private static void snowflake(Vec3 c, Vec3 right, Vec3 up, float size, double turn, float fade) {
        int white = Module.alpha(0xFFFFFFFF, fade), ice = Module.alpha(0xFFBFE6FF, fade * 0.9f);
        Art.glow(c, size * 0.9f, Module.alpha(0xFFCDEBFF, fade * 0.35f));
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * i / 3 + turn * 0.4;
            Vec3 arm = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Art.line(c, c.add(arm.scale(size)), white, 1.6f, false);
            for (double along : new double[]{0.45, 0.72}) {
                for (int side = -1; side <= 1; side += 2) {
                    double b = a + side * 0.8;
                    Vec3 barb = right.scale(Math.cos(b)).add(up.scale(Math.sin(b)));
                    Vec3 from = c.add(arm.scale(size * along));
                    Art.line(from, from.add(barb.scale(size * (0.45 - along * 0.3))), ice, 1.1f, false);
                }
            }
        }
    }

    private static void star(Vec3 c, Vec3 right, Vec3 up, float size, double turn, float fade) {
        Vec3[] p = new Vec3[10];
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * i / 5 + Math.PI / 2, r = i % 2 == 0 ? size : size * 0.42;
            p[i] = c.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
        }
        Art.glow(c, size * 1.3f, Module.alpha(0xFFFFE060, fade * 0.5f));
        for (int i = 0; i < 10; i++) {
            Art.quad(c, p[i], p[(i + 1) % 10], c, Module.alpha(i % 2 == 0 ? 0xFFFFF0A0 : 0xFFFFC020, fade), false);
        }
    }

    /** A flat pixel picture that always faces the camera; spinning only narrows it a little. */
    private static void sprite(String[] art, Vec3 c, Vec3 turned, float size, int main, float fade) {
        int rows = art.length, cols = art[0].length();
        double pixel = size * 2.0 / rows;
        Vec3 view = Art.camera.subtract(c);
        Vec3 flat = new Vec3(view.z, 0, -view.x);
        if (flat.lengthSqr() < 1e-6) return;
        double narrow = Modules.SNOW.get("spin") > 0 ? 0.6 + 0.4 * Math.abs(turned.x) : 1;
        Vec3 right = flat.normalize().scale(narrow);
        for (int y = 0; y < rows; y++) {
                for (int x = 0; x < cols; ) {
                    char ch = art[y].charAt(x);
                    int end = x + 1;
                    while (end < cols && art[y].charAt(end) == ch) end++; // one quad per run of a colour
                    if (ch != '.') {
                        int color = switch (ch) {
                            case 'K' -> 0xFF101820;
                            case 'W' -> Art.mix(main, 0xFFFFFFFF, 0.65f);
                            case 'D' -> Art.mix(main, 0xFF000000, 0.4f);
                            case 'B' -> 0xFF7A4A22;
                            case 'G' -> 0xFFE8B830;
                            default -> main;
                        };
                        double top = (rows / 2.0 - y) * pixel;
                        Vec3 a = c.add(right.scale((x - cols / 2.0) * pixel));
                        Vec3 b = c.add(right.scale((end - cols / 2.0) * pixel));
                        Art.quad(a.add(0, top, 0), b.add(0, top, 0), b.add(0, top - pixel, 0),
                                a.add(0, top - pixel, 0), Module.alpha(color, fade), false);
                    }
                    x = end;
                }
            }
    }

    private Weather() {
    }
}
