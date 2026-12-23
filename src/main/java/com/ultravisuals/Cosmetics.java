package com.ultravisuals;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Wings, hat and aura drawn as 3D geometry (third person only). */
public final class Cosmetics {
    /** Maps flat wing coordinates (out, up, back) into the world, including the flap. */
    private record Wing(Vec3 root, Vec3 side, Vec3 forward, double sign, double angle, double flex, float size) {
        Vec3 at(double out, double up, double back) {
            double bend = angle + flex * Math.max(0, out - 0.5);
            return root.add(side.scale(sign * out * Math.cos(bend) * size))
                    .add(0, up * size, 0)
                    .subtract(forward.scale((out * Math.sin(bend) + back) * size));
        }

        Vec3 normal() {
            Vec3 n = at(1, 0, 0).subtract(at(0, 0, 0)).cross(new Vec3(0, 1, 0)).normalize();
            return sign > 0 ? n : n.scale(-1);
        }
    }

    static void wings(LocalPlayer p, float partial) {
        Module m = Modules.WINGS;
        double yaw = Math.toRadians(p.getPreciseBodyRotation(partial));
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        Vec3 root = p.getPosition(partial)
                .add(0, p.getBbHeight() * 0.72 + m.get("height"), 0)
                .subtract(forward.scale(m.get("back")));
        float beat = Art.time() * 3.6f * m.get("speed");
        double angle = Math.toRadians(m.get("spread")) + Math.sin(beat) * m.get("flap");
        double flex = Math.sin(beat - 1.1) * m.get("flap") * 0.7;
        for (int s = -1; s <= 1; s += 2) {
            Wing w = new Wing(root.add(side.scale(s * 0.1)), side, forward, s, angle, flex, m.get("size"));
            switch (m.pick("style")) {
                case 1 -> demon(w, m);
                case 2 -> butterfly(w, m);
                case 3 -> crystals(w, m);
                case 4 -> energy(w, m);
                default -> angel(w, m);
            }
        }
    }

    /** Quadratic curve in wing coordinates. */
    private static List<Vec3> curve(Wing w, double x0, double y0, double x1, double y1, double x2, double y2) {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0, u = 1 - t;
            out.add(w.at(u * u * x0 + 2 * u * t * x1 + t * t * x2, u * u * y0 + 2 * u * t * y1 + t * t * y2, 0));
        }
        return out;
    }

    /** One leaf-shaped feather: two shaded halves folded along the quill. */
    private static void feather(Wing w, Module m, double bx, double by, double angle, double length,
                                double width, double back, float t, float light) {
        double dx = Math.cos(angle), dy = Math.sin(angle);
        double[] along = {0, 0.3, 0.65, 0.88, 1}, half = {0.35, 0.95, 1, 0.62, 0};
        int base = Art.mix(Art.color(m, t), 0xFFFFFFFF, light);
        Vec3 normal = w.normal();
        Vec3 spine = null, one = null, two = null;
        for (int i = 0; i < along.length; i++) {
            double x = bx + dx * length * along[i], y = by + dy * length * along[i];
            double h = width * half[i] / 2;
            Vec3 s = w.at(x, y, back + 0.025);
            Vec3 a = w.at(x - dy * h, y + dx * h, back);
            Vec3 b = w.at(x + dy * h, y - dx * h, back);
            if (spine != null) {
                Art.quad(spine, s, a, one, Art.shade(base, normal.add(0, 0.5, 0).normalize()), false);
                Art.quad(spine, two, b, s, Art.shade(base, normal.add(0, -0.5, 0).normalize()), false);
                Art.line(spine, s, Art.mix(base, 0xFFFFFFFF, 0.6f), 1.2f, false);
                if (m.on("edge")) {
                    Art.line(one, a, Art.mix(base, 0xFFFFFFFF, 0.35f), 1, false);
                    Art.line(two, b, Art.mix(base, 0xFF000000 | base, 0.5f), 1, false);
                }
            }
            spine = s;
            one = a;
            two = b;
        }
    }

    private static void angel(Wing w, Module m) {
        int count = (int) m.get("feathers");
        // Three layers: long flight feathers behind, shorter coverts on top.
        for (int layer = 0; layer < 3; layer++) {
            int n = Math.max(4, count - layer * 2);
            double scale = layer == 0 ? 1 : layer == 1 ? 0.62 : 0.34;
            for (int i = 0; i < n; i++) {
                double f = (i + 0.5) / n, u = 1 - f;
                double bx = 2 * u * f * 0.55 + f * f * 1.2;
                double by = 2 * u * f * 0.75 + f * f * 0.5;
                double angle = Math.toRadians(-105 + 100 * Math.pow(f, 1.6));
                double length = (0.5 + 0.55 * Math.sin(f * 2.3)) * scale;
                feather(w, m, bx, by, angle, length, 0.22 - layer * 0.03, 0.05 * layer + 0.004 * i,
                        (float) f, layer * 0.3f);
            }
        }
        Art.tube(curve(w, 0, 0, 0.55, 0.75, 1.2, 0.5), 0.06f * w.size(), 0.015f * w.size(), m, 1, 1, Art.sides(), false);
    }

    private static void demon(Wing w, Module m) {
        double[] elbow = {0.55, 0.55};
        double[][] tips = {{1.55, 0.75}, {1.45, 0.05}, {1.05, -0.45}, {0.55, -0.65}, {0.08, -0.35}};
        Vec3 normal = w.normal();
        for (int i = 0; i + 1 < tips.length; i++) {
            double[] a = tips[i], b = tips[i + 1];
            Vec3 previous = w.at(a[0], a[1], 0.01);
            for (int k = 1; k <= 6; k++) {
                double f = k / 6.0, sag = Math.sin(f * Math.PI) * 0.28;
                // The trailing edge is scalloped: it sags towards the elbow.
                double x = a[0] + (b[0] - a[0]) * f, y = a[1] + (b[1] - a[1]) * f;
                Vec3 next = w.at(x + (elbow[0] - x) * sag, y + (elbow[1] - y) * sag, 0.01);
                Vec3 hub = w.at(elbow[0], elbow[1], 0.01);
                Vec3 mid1 = hub.add(previous.subtract(hub).scale(0.55));
                Vec3 mid2 = hub.add(next.subtract(hub).scale(0.55));
                float t = (float) ((i + f) / tips.length);
                Art.quad(hub, mid1, mid2, hub, Module.alpha(Art.shade(Art.mix(Art.color(m, t), 0xFF000000, 0.55f), normal), 0.95f), false);
                Art.quad(mid1, previous, next, mid2, Module.alpha(Art.shade(Art.color(m, t), normal), 0.8f), false);
                if (m.on("edge")) Art.line(previous, next, Art.mix(Art.color(m, t), 0xFFFFFFFF, 0.45f), 2, false);
                previous = next;
            }
        }
        float r = 0.065f * w.size();
        Art.tube(curve(w, 0, 0, 0.2, 0.45, elbow[0], elbow[1]), r, r * 0.8f, m, 1, 1, Art.sides(), false);
        for (double[] tip : tips) {
            Art.tube(curve(w, elbow[0], elbow[1], (elbow[0] + tip[0]) / 2, (elbow[1] + tip[1]) / 2 + 0.14,
                    tip[0], tip[1]), r * 0.7f, 0.004f, m, 1, 1, Art.sides(), false);
        }
        Art.crystal(w.at(elbow[0], elbow[1] + 0.12, 0), 0.04f * w.size(), 0.13f * w.size(), 0, 0xFFF4EEE0, false);
    }

    private static void butterfly(Wing w, Module m) {
        Vec3 normal = w.normal();
        double[][] lobes = {{0.72, 0.42, 0.72, 0.5, 35}, {0.55, -0.4, 0.5, 0.36, -40}};
        for (double[] lobe : lobes) {
            double turn = Math.toRadians(lobe[4]);
            int n = 24;
            Vec3[][] p = new Vec3[4][n + 1];
            double[] scale = {0.12, 0.5, 0.82, 1};
            for (int i = 0; i <= n; i++) {
                double a = Math.PI * 2 * i / n;
                double wavy = 1 + 0.06 * Math.sin(a * 7);
                double x = Math.cos(a) * lobe[2] * wavy, y = Math.sin(a) * lobe[3] * wavy;
                for (int k = 0; k < 4; k++) {
                    p[k][i] = w.at(lobe[0] + scale[k] * (x * Math.cos(turn) - y * Math.sin(turn)),
                            lobe[1] + scale[k] * (x * Math.sin(turn) + y * Math.cos(turn)), 0.02 * k);
                }
            }
            for (int i = 0; i < n; i++) {
                float t = (float) i / n;
                int c = Art.shade(Art.color(m, t), normal);
                Art.quad(p[0][i], p[1][i], p[1][i + 1], p[0][i + 1], Art.mix(c, 0xFFFFFFFF, 0.45f), false);
                Art.quad(p[1][i], p[2][i], p[2][i + 1], p[1][i + 1], Module.alpha(c, 0.85f), false);
                Art.quad(p[2][i], p[3][i], p[3][i + 1], p[2][i + 1], Art.mix(c, 0xFF101020, 0.7f), false);
                if (m.on("edge")) Art.line(p[3][i], p[3][i + 1], Art.mix(c, 0xFFFFFFFF, 0.6f), 2, false);
                if (i % 3 == 0) Art.line(p[0][i], p[2][i], 0xB0101020, 1.5f, false);
                if (i % 3 == 1) Art.crystal(p[2][i].add(p[3][i]).scale(0.5), 0.018f * w.size(), 0.025f * w.size(), 0, 0xF0FFFFFF, false);
            }
        }
    }

    private static void crystals(Wing w, Module m) {
        int count = (int) m.get("feathers");
        float now = Art.time();
        for (int row = 0; row < 2; row++) {
            for (int i = 0; i < count; i++) {
                double f = (i + 0.5) / count;
                double x = 0.2 + f * (1.35 - row * 0.45);
                double y = 0.65 * Math.sin(f * 2.4) - row * 0.38 + Math.sin(now * 2 + i + row) * 0.03;
                float big = (float) (0.55 + 0.45 * Math.sin(f * 2.8)) * w.size() * (row == 0 ? 1 : 0.7f);
                Vec3 c = w.at(x, y, 0.03 * row);
                Art.crystal(c, 0.055f * big, 0.24f * big, now * m.get("speed") + i,
                        Module.alpha(Art.color(m, (float) f), 0.9f), false);
                Art.line(w.at(0.05, 0, 0), c, Module.alpha(Art.color(m, (float) f), 0.18f), 2, false);
            }
        }
    }

    private static void energy(Wing w, Module m) {
        int count = (int) m.get("feathers");
        float now = Art.time();
        for (int i = 0; i < count; i++) {
            double f = (double) i / Math.max(1, count - 1);
            double wave = Math.sin(now * 3 + i * 0.8) * 0.07;
            List<Vec3> path = curve(w, 0, 0, 0.45 + 0.25 * (1 - f), 1.0 - f * 0.85 + wave,
                    1.55 - f * 0.55, 0.9 - f * 1.6 + wave);
            float r = 0.04f * w.size();
            Art.tube(path, r, 0.003f, m, 0.95f, 0.5f, 5, false);
            for (int k = 1; k < path.size(); k++) {
                float a = 1 - (float) k / path.size();
                Art.line(path.get(k - 1), path.get(k), Module.alpha(Art.color(m, (float) f), 0.3f * a), 12 * a, false);
            }
        }
    }

    static void hat(LocalPlayer player, float partial) {
        Module m = Modules.HAT;
        float radius = m.get("size"), height = m.get("height"), turn = Art.time() * m.get("spin");
        Vec3 base = player.getPosition(partial).add(0, player.getBbHeight() + 0.05, 0);
        int style = m.pick("style"), n = Art.ringSegments();
        if (style == 1) { // halo
            Art.ring(m, base.add(0, height, 0), radius * 0.7, false, 1);
            return;
        }
        if (style == 2) { // crown of gems
            Art.ring(m, base, radius * 0.6, false, 1);
            for (int i = 0; i < 7; i++) {
                double a = turn + Math.PI * 2 * i / 7;
                Art.crystal(base.add(Math.cos(a) * radius * 0.6, height * 0.45, Math.sin(a) * radius * 0.6),
                        0.05f, height * 0.45f, a, Art.color(m, i / 7f), false);
            }
            return;
        }
        Vec3 tip = base.add(0, height, 0);
        for (int i = 0; i < n; i++) {
            double a = turn + Math.PI * 2 * i / n, b = turn + Math.PI * 2 * (i + 1) / n;
            Vec3 p = base.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            Vec3 q = base.add(Math.cos(b) * radius, 0, Math.sin(b) * radius);
            Vec3 normal = new Vec3(Math.cos((a + b) / 2) * height, radius, Math.sin((a + b) / 2) * height).normalize();
            Art.quad(p, q, tip, tip, Module.alpha(Art.shade(Art.color(m, (float) i / n), normal), 0.85f), false);
        }
        Art.ring(m, base, radius, false, 1);
        Art.crystal(tip.add(0, 0.05, 0), 0.04f, 0.07f, turn * 2, Art.mix(Art.color(m, 0), 0xFFFFFFFF, 0.5f), false);
    }

    /** Aura variants drawn as geometry; the particle variant lives in Extras. */
    static void aura(LocalPlayer player, float partial) {
        Module m = Modules.AURA;
        int count = (int) m.get("count"), style = m.pick("style");
        float radius = m.get("radius"), turn = Art.time() * 1.6f * m.get("speed");
        Vec3 center = player.getPosition(partial).add(0, 0.9, 0);
        for (int i = 0; i < count; i++) {
            double a = turn + Math.PI * 2 * i / count;
            float t = (float) i / count;
            if (style == 1) { // orbiting gems with tails
                Vec3 p = center.add(Math.cos(a) * radius, Math.sin(turn + i) * 0.5, Math.sin(a) * radius);
                Art.crystal(p, 0.07f, 0.14f, turn * 2, Art.color(m, t), false);
                List<Vec3> tail = new ArrayList<>();
                for (int k = 8; k >= 0; k--) {
                    double back = a - k * 0.09;
                    tail.add(center.add(Math.cos(back) * radius, Math.sin(turn - k * 0.09 + i) * 0.5,
                            Math.sin(back) * radius));
                }
                Art.stroke(m, tail, 0.02f, false, 0, 0.8f);
            } else if (style == 2) { // tilted rings
                double tilt = Math.PI * i / count + turn * 0.3;
                List<Vec3> ring = new ArrayList<>();
                for (int k = 0; k <= Art.ringSegments(); k++) {
                    double b = Math.PI * 2 * k / Art.ringSegments();
                    ring.add(center.add(Math.cos(b) * Math.cos(tilt) * radius, Math.sin(b) * radius * 0.8,
                            Math.cos(b) * Math.sin(tilt) * radius));
                }
                Art.stroke(m, ring, 0.02f, false, 0.9f, 0.9f);
            }
        }
    }

    private Cosmetics() {
    }
}
