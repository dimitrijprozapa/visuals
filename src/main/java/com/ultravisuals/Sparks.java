package com.ultravisuals;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Own particles with simple physics: hot sparks, soft smoke, light flashes and shockwaves. Bounded. */
public final class Sparks {
    private enum Kind { SPARK, SMOKE, FLASH, WAVE, CHIP }

    private static final class Bit {
        Kind kind;
        Vec3 pos, old, speed;
        int color, age, life;
        float size;
    }

    private static final int MAX = 700;
    private static final List<Bit> BITS = new ArrayList<>();
    private static final Random RANDOM = new Random();
    private static ClientLevel lastLevel;

    private static void add(Kind kind, Vec3 pos, Vec3 speed, int color, int life, float size) {
        if (BITS.size() >= MAX) BITS.remove(0);
        Bit b = new Bit();
        b.kind = kind;
        b.pos = b.old = pos;
        b.speed = speed;
        b.color = color;
        b.life = Math.max(1, life);
        b.size = size;
        BITS.add(b);
    }

    private static Vec3 direction() {
        return new Vec3(RANDOM.nextGaussian(), RANDOM.nextGaussian(), RANDOM.nextGaussian()).normalize();
    }

    /** Flash, flying sparks, a little smoke: used for hits and kills. */
    static void burst(Vec3 at, Module m, int count, float power) {
        if (Modules.GFX.on("flashes")) {
            add(Kind.FLASH, at, new Vec3(0, 0, 0), Art.color(m, 0), 5, 0.7f * power);
        }
        if (Modules.GFX.on("sparks")) {
            int n = Math.round(count * Modules.GFX.get("amount") * Perf.scale);
            for (int i = 0; i < n; i++) {
                double v = (0.12 + RANDOM.nextDouble() * 0.28) * power;
                add(Kind.SPARK, at, direction().scale(v).add(0, 0.08 * power, 0), Art.color(m, RANDOM.nextFloat()),
                        12 + RANDOM.nextInt(18), 0.012f + RANDOM.nextFloat() * 0.012f);
            }
        }
        if (Modules.GFX.on("smoke")) {
            for (int i = 0; i < 4 + (int) (power * 3); i++) {
                add(Kind.SMOKE, at.add(direction().scale(0.2 * power)), direction().scale(0.02).add(0, 0.025, 0),
                        Art.mix(Art.color(m, 0), 0xFF808088, 0.75f), 18 + RANDOM.nextInt(14), 0.18f * power);
            }
        }
    }

    /** A solid little piece that falls and bounces. */
    static void chip(Vec3 at, Vec3 speed, int color, int life, float size) {
        add(Kind.CHIP, at, speed, color, life, size);
    }

    static void shockwave(Vec3 at, int color, float radius) {
        add(Kind.WAVE, at, new Vec3(0, 0, 0), color, 10, radius);
    }

    /** Dust kicked up from the ground when jumping. */
    static void dust(Vec3 at, float radius) {
        if (!Modules.GFX.on("smoke")) return;
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * i / 14 + RANDOM.nextDouble() * 0.3;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            add(Kind.SMOKE, at.add(out.scale(radius * 0.25)), out.scale(0.05 * radius).add(0, 0.008, 0),
                    0xFFB8AC98, 12 + RANDOM.nextInt(8), 0.11f);
        }
    }

    /** A few glowing embers left behind a moving player. */
    static void ember(Vec3 at, int color) {
        if (!Modules.GFX.on("sparks") || RANDOM.nextFloat() > 0.5f * Modules.GFX.get("amount")) return;
        add(Kind.SPARK, at.add(direction().scale(0.15)), direction().scale(0.025).add(0, 0.03, 0), color,
                14 + RANDOM.nextInt(10), 0.01f);
    }

    static void halo(Vec3 at, double radius, int color) {
        List<Vec3> points = Art.circlePoints(at, radius);
        for (int i = 1; i < points.size(); i++) {
            Art.line(points.get(i - 1), points.get(i), Module.alpha(color, 0.3f), 9, true);
            Art.line(points.get(i - 1), points.get(i), color, 2.5f, true);
        }
    }

    static void tick(ClientLevel level, boolean paused) {
        if (level != lastLevel) {
            BITS.clear();
            lastLevel = level;
        }
        if (level == null || paused) return;
        for (Iterator<Bit> it = BITS.iterator(); it.hasNext(); ) {
            Bit b = it.next();
            if (++b.age >= b.life) {
                it.remove();
                continue;
            }
            b.old = b.pos;
            if (b.kind == Kind.SPARK || b.kind == Kind.CHIP) {
                b.speed = b.speed.scale(0.93).add(0, -0.022, 0);
                Vec3 next = b.pos.add(b.speed);
                BlockPos block = BlockPos.containing(next);
                if (!level.getBlockState(block).getCollisionShape(level, block).isEmpty()) {
                    b.speed = new Vec3(b.speed.x * 0.6, -b.speed.y * 0.45, b.speed.z * 0.6); // bounce
                } else {
                    b.pos = next;
                }
            } else if (b.kind == Kind.SMOKE) {
                b.speed = b.speed.scale(0.9).add(0, 0.002, 0);
                b.pos = b.pos.add(b.speed);
            }
        }
    }

    static void render(float partial) {
        for (Bit b : BITS) {
            float t = Math.min(1f, (b.age + partial) / b.life), left = 1 - t;
            Vec3 at = b.old.add(b.pos.subtract(b.old).scale(partial));
            switch (b.kind) {
                case SPARK -> {
                    // White hot at birth, then the module colour, then fading out.
                    int c = Art.mix(0xFFFFFFFF, b.color, Math.min(1f, t * 2.5f));
                    Vec3 tail = at.subtract(b.speed.scale(1.6));
                    Art.line(tail, at, Module.alpha(c, left * 0.3f), 7 * left + 1, false);
                    Art.line(tail, at, Module.alpha(c, left), 2.5f * left + 1, false);
                    Art.disc(at, b.size * (0.5f + left), Module.alpha(c, left), 6);
                }
                case CHIP -> Art.crystal(at, b.size, b.size, b.age * 0.4 + partial * 0.4,
                        Module.alpha(b.color, Math.min(1f, left * 2)), false);
                case SMOKE -> Art.glow(at, b.size * (0.6f + t * 1.6f), Module.alpha(b.color, left * 0.4f));
                case FLASH -> {
                    Art.glow(at, b.size * (0.5f + t), Module.alpha(b.color, left));
                    Art.glow(at, b.size * 0.35f, Module.alpha(0xFFFFFFFF, left));
                }
                case WAVE -> {
                    float r = b.size * (1 - left * left * left);
                    List<Vec3> outer = Art.circlePoints(at, r), inner = Art.circlePoints(at, r * 0.7);
                    List<Vec3> middle = Art.circlePoints(at, r * 0.87);
                    for (int i = 1; i < outer.size(); i++) {
                        Art.quad(middle.get(i - 1), middle.get(i), outer.get(i), outer.get(i - 1),
                                Module.alpha(b.color, left * 0.55f), false);
                        Art.quad(inner.get(i - 1), inner.get(i), middle.get(i), middle.get(i - 1),
                                Module.alpha(b.color, left * 0.2f), false);
                        Art.line(outer.get(i - 1), outer.get(i),
                                Module.alpha(Art.mix(b.color, 0xFFFFFFFF, 0.6f), left), 2, false);
                    }
                }
            }
        }
    }

    private Sparks() {
    }
}
