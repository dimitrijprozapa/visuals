package com.ultravisuals;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Own particles with simple physics: hot sparks, soft smoke, light flashes and shockwaves. Bounded. */
public final class Sparks {
    private enum Kind { SPARK, SMOKE, FLASH, WAVE, SLASH, STAR }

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
                Vec3 from = at.add(direction().scale(0.2 * power)), drift = direction().scale(0.02).add(0, 0.025, 0);
                if (!puff(from, drift)) {
                    add(Kind.SMOKE, from, drift, Art.mix(Art.color(m, 0), 0xFF808088, 0.75f),
                            18 + RANDOM.nextInt(14), 0.18f * power);
                }
            }
        }
    }

    /** A hit: blade arc, star flash, sparks of several shades and twinkles. */
    static void impact(Vec3 at, Module m, int count, float power, boolean critical) {
        if (Modules.GFX.on("flashes")) {
            add(Kind.FLASH, at, new Vec3(0, 0, 0), Art.color(m, 0.5f), 4, 0.45f * power);
            // speed.x holds the angle of the shape on the screen.
            add(Kind.STAR, at, new Vec3(RANDOM.nextDouble(), 0, 0), Art.color(m, 0), 6, 0.75f * power);
        }
        if (m.on("slash")) {
            double angle = 0.5 + RANDOM.nextDouble() * 0.6;
            add(Kind.SLASH, at, new Vec3(angle, 0, 0), Art.color(m, 0.15f), 7, 0.85f * power);
            if (critical) add(Kind.SLASH, at, new Vec3(Math.PI - angle, 0, 0), Art.color(m, 0.6f), 8, 0.95f * power);
        }
        if (Modules.GFX.on("sparks")) {
            int n = Math.round(count * Modules.GFX.get("amount") * Perf.scale);
            for (int i = 0; i < n; i++) {
                double v = (0.1 + RANDOM.nextDouble() * 0.3) * power;
                add(Kind.SPARK, at, direction().scale(v).add(0, 0.08 * power, 0), Art.color(m, (float) i / n),
                        10 + RANDOM.nextInt(18), 0.008f + RANDOM.nextFloat() * 0.018f);
            }
        }
        if (m.on("stars")) {
            int n = Math.round((critical ? 9 : 5) * Perf.scale);
            for (int i = 0; i < n; i++) {
                Vec3 out = direction();
                add(Kind.STAR, at.add(out.scale(0.25)), new Vec3(RANDOM.nextDouble(), 0, 0),
                        Art.color(m, RANDOM.nextFloat()), 12 + RANDOM.nextInt(14), 0.07f + RANDOM.nextFloat() * 0.08f);
            }
        }
    }

    /** Right and up directions of the screen at the given point. */
    private static Vec3[] screen(Vec3 at) {
        Vec3 view = Art.camera.subtract(at).normalize();
        Vec3 right = Art.perpendicular(view);
        return new Vec3[]{right, view.cross(right).normalize()};
    }

    /** Four thin rays with a bright middle; short-lived twinkles blink while they last. */
    private static void star(Bit b, Vec3 at, float t, float left) {
        Vec3[] s = screen(at);
        float blink = b.size < 0.3f ? 0.55f + 0.45f * (float) Math.sin((b.age + t * 4) * 2.2) : 1;
        double turn = b.speed.x * Math.PI;
        float length = b.size * (0.35f + 0.65f * (float) Math.sin(Math.min(1, t * 1.4f) * Math.PI));
        for (int i = 0; i < 4; i++) {
            double a = turn + i * Math.PI / 2;
            Vec3 out = s[0].scale(Math.cos(a)).add(s[1].scale(Math.sin(a)));
            Vec3 side = s[0].scale(-Math.sin(a)).add(s[1].scale(Math.cos(a))).scale(length * 0.09);
            double reach = i % 2 == 0 ? length : length * 0.55;
            Art.quad(at.add(side), at.add(out.scale(reach)), at.subtract(side), at,
                    Module.alpha(b.color, left * blink), false);
        }
        Art.disc(at, length * 0.13f, Module.alpha(0xFFFFFFFF, left * blink), 8);
    }

    /** A crescent that sweeps across the target, thick in the middle and sharp at both ends. */
    private static void slash(Bit b, Vec3 at, float t, float left) {
        Vec3[] s = screen(at);
        double tilt = b.speed.x, head = Math.min(1, t * 2.2), tail = Math.max(0, t * 1.8 - 0.8);
        Vec3 along = s[0].scale(Math.cos(tilt)).add(s[1].scale(Math.sin(tilt)));
        Vec3 across = s[0].scale(-Math.sin(tilt)).add(s[1].scale(Math.cos(tilt)));
        int parts = 20;
        Vec3 outerBefore = null, innerBefore = null;
        for (int i = 0; i <= parts; i++) {
            double f = tail + (head - tail) * i / parts, x = (f * 2 - 1) * b.size;
            double bend = Math.sin(f * Math.PI);
            Vec3 outer = at.add(along.scale(x)).add(across.scale(bend * b.size * 0.42 - b.size * 0.2));
            Vec3 inner = outer.subtract(across.scale(bend * b.size * 0.2));
            if (outerBefore != null) {
                float alpha = left * (0.35f + 0.65f * i / parts);
                Art.quad(innerBefore, inner, outer, outerBefore, Module.alpha(b.color, alpha * 0.8f), false);
                Art.line(outerBefore, outer, Module.alpha(Art.mix(b.color, 0xFFFFFFFF, 0.85f), alpha), 3, false);
                Art.line(innerBefore, inner, Module.alpha(b.color, alpha * 0.4f), 6, false);
            }
            outerBefore = outer;
            innerBefore = inner;
        }
    }

    static void shockwave(Vec3 at, int color, float radius) {
        add(Kind.WAVE, at, new Vec3(0, 0, 0), color, 10, radius);
    }

    /** A textured puff from the game itself; false if the player prefers the drawn one. */
    private static boolean puff(Vec3 at, Vec3 speed) {
        if (!Modules.GFX.on("vanilla") || lastLevel == null) return false;
        lastLevel.addParticle(ParticleTypes.POOF, at.x, at.y, at.z, speed.x, speed.y, speed.z);
        return true;
    }

    /** Dust kicked up from the ground when jumping. */
    static void dust(Vec3 at, float radius) {
        if (!Modules.GFX.on("smoke")) return;
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * i / 14 + RANDOM.nextDouble() * 0.3;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 from = at.add(out.scale(radius * 0.25)), drift = out.scale(0.05 * radius).add(0, 0.008, 0);
            if (!puff(from, drift)) add(Kind.SMOKE, from, drift, 0xFFB8AC98, 12 + RANDOM.nextInt(8), 0.11f);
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
            if (b.kind == Kind.SPARK) {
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
            if (at.distanceToSqr(Art.camera) > 96 * 96) continue; // too far to be seen
            switch (b.kind) {
                case SPARK -> {
                    // White hot at birth, then the module colour, then fading out.
                    int c = Art.mix(0xFFFFFFFF, b.color, Math.min(1f, t * 2.5f));
                    Vec3 tail = at.subtract(b.speed.scale(1.6));
                    Art.line(tail, at, Module.alpha(c, left * 0.3f), 7 * left + 1, false);
                    Art.line(tail, at, Module.alpha(c, left), 2.5f * left + 1, false);
                    Art.disc(at, b.size * (0.5f + left), Module.alpha(c, left), 6);
                }
                case SLASH -> slash(b, at, t, left);
                case STAR -> star(b, at, t, left);
                case SMOKE -> Art.glow(at, b.size * (0.6f + t * 1.6f), Module.alpha(b.color, left * 0.4f));
                case FLASH -> {
                    Art.glow(at, b.size * (0.5f + t), Module.alpha(b.color, left * left));
                    Art.glow(at, b.size * 0.35f, Module.alpha(0xFFFFFFFF, left * left * left));
                }
                case WAVE -> {
                    float r = b.size * (1 - left * left * left * left);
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
