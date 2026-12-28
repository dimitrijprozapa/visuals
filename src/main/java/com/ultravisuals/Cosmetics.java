package com.ultravisuals;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Wings, hat and aura drawn as 3D geometry (third person only). */
public final class Cosmetics {
    /** Maps flat wing coordinates (out, up, back) into the world, including the flap. */
    private record Wing(Vec3 root, Vec3 side, Vec3 upAxis, Vec3 depthAxis,
                        double sign, double angle, double flex, float size) {
        Vec3 at(double out, double up, double back) {
            double bend = angle + flex * Math.max(0, out - 0.5);
            return root.add(side.scale(sign * out * Math.cos(bend) * size))
                    .add(upAxis.scale(up * size))
                    .subtract(depthAxis.scale((out * Math.sin(bend) + back) * size));
        }

        Vec3 normal() {
            Vec3 n = at(1, 0, 0).subtract(at(0, 0, 0)).cross(upAxis).normalize();
            return sign > 0 ? n : n.scale(-1);
        }
    }

    static void wings(LocalPlayer p, float partial) {
        Module m = Modules.WINGS;
        double yaw = Math.toRadians(p.getPreciseBodyRotation(partial));
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        // While swimming, the player's torso is horizontal. Rotate the wing
        // basis with it so the wings stay attached to the back instead of
        // appearing down by the legs.
        boolean swimming = p.isVisuallySwimming();
        Vec3 upAxis = swimming ? forward : new Vec3(0, 1, 0);
        Vec3 depthAxis = swimming ? new Vec3(0, -1, 0) : forward;
        Vec3 root = p.getPosition(partial)
                .add(0, p.getBbHeight() * (swimming ? 0.48 : 0.72) + m.get("height"), 0)
                .subtract(depthAxis.scale(m.get("back")));
        float beat = Art.time() * 3.6f * m.get("speed");
        double angle = Math.toRadians(m.get("spread")) + Math.sin(beat) * m.get("flap");
        double flex = Math.sin(beat - 1.1) * m.get("flap") * 0.7;
        for (int s = -1; s <= 1; s += 2) {
            Wing w = new Wing(root.add(side.scale(s * 0.1)), side, upAxis, depthAxis,
                    s, angle, flex, m.get("size"));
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

    /** One curved feather: two shaded halves, light at the root and deeper towards the tip. */
    private static void feather(Wing w, Module m, double bx, double by, double angle, double length,
                                double width, double back, int root, int tip) {
        double[] half = {0.3, 0.7, 0.95, 1, 0.92, 0.75, 0.48, 0};
        Vec3 normal = w.normal();
        Vec3 spine = null, one = null, two = null;
        for (int i = 0; i < half.length; i++) {
            double t = i / (half.length - 1.0);
            double bent = angle - 0.22 * t * t; // the tip droops a little
            double x = bx + Math.cos(bent) * length * t, y = by + Math.sin(bent) * length * t;
            double h = width * half[i] / 2;
            double dx = Math.cos(bent), dy = Math.sin(bent);
            Vec3 s = w.at(x, y, back + 0.022);
            Vec3 a = w.at(x - dy * h, y + dx * h, back);
            Vec3 b = w.at(x + dy * h, y - dx * h, back);
            if (spine != null) {
                int base = Art.mix(root, tip, (float) (t * t));
                Art.quad(spine, s, a, one, Art.shade(base, normal.add(0, 0.55, 0).normalize()), false);
                Art.quad(spine, two, b, s, Art.shade(Art.mix(base, 0xFF202030, 0.12f),
                        normal.add(0, -0.35, 0).normalize()), false);
                Art.line(spine, s, Art.mix(base, 0xFFFFFFFF, 0.7f), 1.1f, false);
                if (m.on("edge")) Art.line(one, a, Art.mix(base, 0xFFFFFFFF, 0.45f), 1, false);
            }
            spine = s;
            one = a;
            two = b;
        }
    }

    private static void angel(Wing w, Module m) {
        int count = (int) m.get("feathers");
        boolean real = m.on("real");
        float now = Art.time() * m.get("speed");
        // Flight feathers, two rows of coverts and soft down on top.
        double[] scales = {1, 0.68, 0.44, 0.24}, widths = {0.21, 0.18, 0.15, 0.12};
        for (int layer = 0; layer < 4; layer++) {
            int n = count + 3 - layer;
            for (int i = 0; i < n; i++) {
                double f = (i + 0.5) / n, u = 1 - f;
                double bx = 2 * u * f * 0.55 + f * f * 1.2;
                double by = 2 * u * f * 0.75 + f * f * 0.5;
                double sway = Math.sin(now * 2.4 - f * 3 + layer) * 0.025;
                double angle = Math.toRadians(-108 + 108 * Math.pow(f, 1.7)) + sway;
                double length = (0.5 + 0.62 * Math.sin(f * 2.25)) * scales[layer];
                int color = real ? 0xFFF3F1EC : Art.color(m, (float) f);
                int root = Art.mix(color, 0xFFFFFFFF, 0.15f + layer * 0.2f);
                int tip = real ? 0xFFB9C2D8 : Art.mix(color, 0xFF101028, 0.3f);
                feather(w, m, bx, by, angle, length, widths[layer], 0.045 * layer + 0.003 * i, root, tip);
            }
        }
        Art.tube(curve(w, 0, 0, 0.55, 0.78, 1.2, 0.5), 0.065f * w.size(), 0.014f * w.size(), m, 1, 1, Art.sides(), false);
        Art.glow(w.at(0.6, 0.15, 0.1), 0.45f * w.size(), real ? 0x40FFF6E0 : Module.alpha(Art.color(m, 0.5f), 0.25f));
    }

    private static void demon(Wing w, Module m) {
        double[] elbow = {0.55, 0.6};
        double[][] tips = {{1.65, 0.85}, {1.55, 0.1}, {1.15, -0.45}, {0.62, -0.7}, {0.08, -0.38}};
        boolean real = m.on("real");
        Vec3 normal = w.normal();
        Vec3 hub = w.at(elbow[0], elbow[1], 0.01);
        for (int i = 0; i + 1 < tips.length; i++) {
            double[] a = tips[i], b = tips[i + 1];
            Vec3 previous = w.at(a[0], a[1], 0.01);
            for (int k = 1; k <= 8; k++) {
                double f = k / 8.0, sag = Math.sin(f * Math.PI) * 0.3;
                double x = a[0] + (b[0] - a[0]) * f, y = a[1] + (b[1] - a[1]) * f;
                Vec3 next = w.at(x + (elbow[0] - x) * sag, y + (elbow[1] - y) * sag, 0.01);
                int color = real ? 0xFF8E1F2C : Art.color(m, (float) ((i + f) / tips.length));
                // Three bands of skin: thick and dark near the joint, thinner at the edge.
                double[] at = {0, 0.4, 0.72, 1};
                float[] dark = {0.72f, 0.45f, 0.15f};
                float[] alpha = {0.98f, 0.9f, 0.76f};
                for (int band = 0; band < 3; band++) {
                    Art.quad(hub.add(previous.subtract(hub).scale(at[band])),
                            hub.add(previous.subtract(hub).scale(at[band + 1])),
                            hub.add(next.subtract(hub).scale(at[band + 1])),
                            hub.add(next.subtract(hub).scale(at[band])),
                            Module.alpha(Art.shade(Art.mix(color, 0xFF07040A, dark[band]), normal), alpha[band]), false);
                }
                if (k == 4) Art.line(hub, next, Art.mix(color, 0xFF07040A, 0.6f), 1.5f, false); // vein
                if (m.on("edge")) Art.line(previous, next, Art.mix(color, 0xFFFFB0A0, 0.4f), 2, false);
                previous = next;
            }
        }
        float r = 0.07f * w.size();
        Art.tube(curve(w, 0, 0, 0.18, 0.5, elbow[0], elbow[1]), r, r * 0.75f, m, 1, 1, Art.sides(), false);
        for (double[] tip : tips) {
            Art.tube(curve(w, elbow[0], elbow[1], (elbow[0] + tip[0]) / 2, (elbow[1] + tip[1]) / 2 + 0.17,
                    tip[0], tip[1]), r * 0.65f, 0.003f, m, 1, 1, Art.sides(), false);
            Art.crystal(w.at(tip[0], tip[1], 0), 0.014f * w.size(), 0.045f * w.size(), 0, 0xFFE8DCC8, false);
        }
        Art.crystal(w.at(elbow[0], elbow[1] + 0.13, 0), 0.04f * w.size(), 0.15f * w.size(), 0, 0xFFE8DCC8, false);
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
        if (style == 1) { // halo: a floating torus with a soft light
            Vec3 center = base.add(0, height + Math.sin(Art.time() * 2) * 0.03, 0);
            List<Vec3> loop = new ArrayList<>();
            for (int i = 0; i <= n; i++) {
                double a = turn + Math.PI * 2 * i / n;
                loop.add(center.add(Math.cos(a) * radius * 0.7, 0, Math.sin(a) * radius * 0.7));
            }
            Art.tube(loop, 0.035f, 0.035f, m, 1, 1, Art.sides(), false);
            for (int i = 0; i < n; i += 4) {
                Art.glow(loop.get(i), 0.1f, Module.alpha(Art.color(m, (float) i / n), 0.45f));
            }
            return;
        }
        if (style == 2) {
            crown(m, base, radius, height, turn);
            return;
        }
        // Cone hat: a curved profile from a wide brim up to the tip, with a band.
        double[][] profile = {{1.18, -0.04}, {0.92, 0.1}, {0.6, 0.36}, {0.3, 0.66}, {0, 1}};
        for (int ring = 0; ring + 1 < profile.length; ring++) {
            double r0 = profile[ring][0] * radius, h0 = profile[ring][1] * height;
            double r1 = profile[ring + 1][0] * radius, h1 = profile[ring + 1][1] * height;
            for (int i = 0; i < n; i++) {
                double a = turn + Math.PI * 2 * i / n, b = turn + Math.PI * 2 * (i + 1) / n;
                Vec3 normal = new Vec3(Math.cos((a + b) / 2) * (h1 - h0), r0 - r1,
                        Math.sin((a + b) / 2) * (h1 - h0)).normalize();
                int color = Art.shade(Art.color(m, (float) i / n), normal);
                if (ring == 1) color = Art.mix(color, 0xFF100C18, 0.55f); // band
                Art.quad(base.add(Math.cos(a) * r0, h0, Math.sin(a) * r0),
                        base.add(Math.cos(b) * r0, h0, Math.sin(b) * r0),
                        base.add(Math.cos(b) * r1, h1, Math.sin(b) * r1),
                        base.add(Math.cos(a) * r1, h1, Math.sin(a) * r1), color, false);
            }
        }
        Art.ring(m, base.add(0, -0.04 * height, 0), radius * 1.18, false, 1);
        Art.glow(base.add(0, height + 0.05, 0), 0.12f, Module.alpha(Art.color(m, 0), 0.8f));
        Art.crystal(base.add(0, height + 0.05, 0), 0.04f, 0.07f, turn * 2,
                Art.mix(Art.color(m, 0), 0xFFFFFFFF, 0.5f), false);
    }

    /** A golden crown: a solid band, eight points and a gem on each of them. */
    private static void crown(Module m, Vec3 base, float radius, float height, float turn) {
        int parts = 48;
        double r = radius * 0.6;
        for (int i = 0; i < parts; i++) {
            double a = turn + Math.PI * 2 * i / parts, b = turn + Math.PI * 2 * (i + 1) / parts;
            // Six parts make one point.
            double ha = height * (0.3 + 0.5 * Math.abs(i % 6 - 3) / 3.0);
            double hb = height * (0.3 + 0.5 * Math.abs((i + 1) % 6 - 3) / 3.0);
            Vec3 normal = new Vec3(Math.cos((a + b) / 2), 0.25, Math.sin((a + b) / 2)).normalize();
            Vec3 p = base.add(Math.cos(a) * r, 0, Math.sin(a) * r), q = base.add(Math.cos(b) * r, 0, Math.sin(b) * r);
            Vec3 pt = p.add(0, ha, 0), qt = q.add(0, hb, 0);
            Art.quad(p, q, qt, pt, Art.shade(0xFFFFC53A, normal), false);
            Art.line(pt, qt, 0xFFFFF0B0, 1.5f, false);
            Art.line(p, q, 0xFFFFE080, 2.5f, false);
            if (i % 6 == 0) {
                Art.crystal(pt.add(0, 0.03, 0), 0.028f, 0.04f, turn, Art.color(m, i / (float) parts), false);
                Art.glow(pt.add(0, 0.03, 0), 0.07f, Module.alpha(Art.color(m, i / (float) parts), 0.6f));
            }
        }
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
