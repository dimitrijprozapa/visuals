package com.ultravisuals;

import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Volumetric drawing built from shaded gizmo quads: tubes, neon, light walls, helixes, crystals. */
public final class Art {
    public static final String[] LOOKS = {"3D трубка", "Неон", "Стіна світла", "Спіраль", "Кристали", "Проста лінія"};

    /** Names for the "palette" setting; the last one means the module's own two colours. */
    static final String[] PALETTE_NAMES = {"Неонова", "Вогняна", "Крижана", "Веселка", "Мої кольори"};
    private static final int[][] PALETTES = {
            {0xFF3CF0, 0x7A5CFF, 0x30E0FF},
            {0xFFF070, 0xFF9A20, 0xFF2E50},
            {0xFFFFFF, 0x7FE0FF, 0x3A70FF},
            {0xFF4040, 0xFFD030, 0x40F060, 0x30C0FF, 0xB050FF}};

    /** Approximate camera position, updated every frame. */
    static Vec3 camera = new Vec3(0, 0, 0);

    private static final Vec3 LIGHT = new Vec3(0.45, 0.8, 0.35).normalize();

    static float time() {
        return (float) (System.nanoTime() % 3_600_000_000_000L / 1.0e9);
    }

    static int ringSegments() {
        return Math.max(16, (int) (Modules.GFX.get("segments") * Perf.scale));
    }

    static int sides() {
        return Math.max(3, Math.round(Modules.GFX.get("sides") * Perf.scale));
    }

    // ---------------------------------------------------------------- colours

    static int mix(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int x = (a >>> shift) & 255, y = (b >>> shift) & 255;
            out |= Math.round(x + (y - x) * f) << shift;
        }
        return out;
    }

    /** Colour at position t (0..1) of a shape: module colour, flowing into the second colour. */
    static int color(Module m, float t) {
        int a = m.argb(t * 0.35f);
        // A ready palette of several colours, unless RGB or a whole visual style is chosen.
        if (m.settings.containsKey("palette") && !m.on("rgb") && Styles.colors() == null) {
            int pick = m.pick("palette");
            if (pick < PALETTES.length) {
                float at = (t + time() * 0.15f) % 1f * PALETTES[pick].length;
                int i = (int) at % PALETTES[pick].length;
                int rgb = mix(PALETTES[pick][i], PALETTES[pick][(i + 1) % PALETTES[pick].length], at - (int) at);
                return (a & 0xFF000000) | (rgb & 0xFFFFFF);
            }
        }
        if (!m.settings.containsKey("grad") || !m.on("grad") || m.on("rgb")) return a;
        int[] style = Styles.colors();
        int b = (a & 0xFF000000) | (style != null ? style[1]
                : ((int) m.get("r2") << 16) | ((int) m.get("g2") << 8) | (int) m.get("b2"));
        float phase = t + time() * 0.25f * m.get("spin");
        return mix(a, b, 0.5f - 0.5f * (float) Math.cos(phase * Math.PI * 2));
    }

    /** Fake directional light: this is what makes flat quads read as volume. */
    static int shade(int color, Vec3 normal) {
        double d = normal.dot(LIGHT);
        float strength = Modules.GFX.get("shade");
        float dark = (float) (Math.max(0, 0.5 - d * 0.5)) * strength;
        float shine = (float) Math.pow(Math.max(0, d), 6) * strength * 0.8f;
        int c = mix(color, color & 0xFF000000, dark);
        return mix(c, color | 0x00FFFFFF, shine);
    }

    // ---------------------------------------------------------------- primitives

    static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, boolean onTop) {
        if ((color >>> 24) < 4) return;
        var gizmo = Gizmos.rect(a, b, c, d, GizmoStyle.fill(color));
        if (onTop) gizmo.setAlwaysOnTop();
    }

    static void line(Vec3 a, Vec3 b, int color, float width, boolean onTop) {
        if ((color >>> 24) < 4) return;
        var gizmo = Gizmos.line(a, b, color, Math.max(1f, width));
        if (onTop) gizmo.setAlwaysOnTop();
    }

    static Vec3 perpendicular(Vec3 t) {
        Vec3 u = t.cross(Math.abs(t.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0));
        return u.normalize();
    }

    /** Frame vectors carried along the path, so tubes and helixes do not twist. */
    private static Vec3[][] frames(List<Vec3> path) {
        int n = path.size();
        Vec3[] u = new Vec3[n], v = new Vec3[n];
        Vec3 carried = null;
        for (int i = 0; i < n; i++) {
            Vec3 tangent = path.get(Math.min(n - 1, i + 1)).subtract(path.get(Math.max(0, i - 1)));
            if (tangent.lengthSqr() < 1e-9) tangent = path.get(Math.min(n - 1, i + 1)).subtract(path.get(i));
            tangent = tangent.lengthSqr() < 1e-9 ? new Vec3(0, 0, 1) : tangent.normalize();
            Vec3 next = carried == null ? perpendicular(tangent)
                    : carried.subtract(tangent.scale(carried.dot(tangent)));
            carried = next.lengthSqr() < 1e-9 ? perpendicular(tangent) : next.normalize();
            u[i] = carried;
            v[i] = tangent.cross(carried).normalize();
        }
        return new Vec3[][]{u, v};
    }

    /** A shaded tube. Radius goes from r0 to r1, alpha from a0 to a1. */
    static void tube(List<Vec3> path, float r0, float r1, Module m, float a0, float a1,
                     int sides, boolean onTop) {
        int n = path.size();
        if (n < 2) return;
        Vec3[][] f = frames(path);
        Vec3[] previous = new Vec3[sides];
        for (int i = 0; i < n; i++) {
            float t = (float) i / (n - 1);
            float radius = r0 + (r1 - r0) * t;
            Vec3[] ring = new Vec3[sides];
            for (int k = 0; k < sides; k++) {
                double a = Math.PI * 2 * k / sides;
                ring[k] = path.get(i).add(f[0][i].scale(Math.cos(a) * radius))
                        .add(f[1][i].scale(Math.sin(a) * radius));
            }
            if (i > 0) {
                int base = Module.alpha(color(m, t), a0 + (a1 - a0) * t);
                for (int k = 0; k < sides; k++) {
                    double a = Math.PI * 2 * (k + 0.5) / sides;
                    Vec3 normal = f[0][i].scale(Math.cos(a)).add(f[1][i].scale(Math.sin(a)));
                    // On-top geometry has no depth test, so hide the faces turned away.
                    if (onTop && normal.dot(camera.subtract(path.get(i))) <= 0) continue;
                    int next = (k + 1) % sides;
                    quad(previous[k], previous[next], ring[next], ring[k], shade(base, normal), onTop);
                }
            }
            previous = ring;
        }
    }

    /** Octahedron gem with shaded faces. */
    static void crystal(Vec3 c, float radius, float height, double turn, int color, boolean onTop) {
        Vec3 top = c.add(0, height, 0), bottom = c.add(0, -height, 0);
        Vec3[] mid = new Vec3[4];
        for (int i = 0; i < 4; i++) {
            double a = turn + i * Math.PI / 2;
            mid[i] = c.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
        }
        for (int i = 0; i < 4; i++) {
            Vec3 a = mid[i], b = mid[(i + 1) % 4];
            for (Vec3 tip : new Vec3[]{top, bottom}) {
                Vec3 normal = a.add(b).add(tip).scale(1 / 3.0).subtract(c).normalize();
                if (onTop && normal.dot(camera.subtract(c)) <= 0) continue;
                quad(a, b, tip, tip, shade(color, normal), onTop);
                line(a, tip, mix(color, 0xFFFFFFFF, 0.55f), 1, onTop);
            }
            line(a, b, mix(color, 0xFFFFFFFF, 0.55f), 1, onTop);
        }
    }

    /** A flat round spot turned towards the camera. */
    static void disc(Vec3 center, float radius, int color, int sides) {
        if ((color >>> 24) < 4) return;
        Vec3 view = camera.subtract(center);
        if (view.lengthSqr() < 0.04) return; // too close: it would cover the screen
        view = view.normalize();
        Vec3 u = perpendicular(view), v = view.cross(u).normalize();
        Vec3[] p = new Vec3[sides];
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            p[i] = center.add(u.scale(Math.cos(a) * radius)).add(v.scale(Math.sin(a) * radius));
        }
        for (int i = 0; i < sides; i += 2) {
            quad(center, p[i], p[(i + 1) % sides], p[(i + 2) % sides], color, false);
        }
    }

    /** Soft light: stacked discs, so the middle is bright and the edge fades away. */
    static void glow(Vec3 center, float radius, int color) {
        // More, thinner layers hide the rings; the middle keeps about the same brightness.
        int layers = Math.max(5, Math.round(9 * Perf.scale));
        float each = 1 - (float) Math.pow(0.32, 1.0 / layers);
        for (int i = 0; i < layers; i++) {
            disc(center, radius * (1 - (float) i / layers), Module.alpha(color, each), 16);
        }
    }

    /** Rounds off a jagged path (Catmull-Rom spline). */
    static List<Vec3> smooth(List<Vec3> path, int parts) {
        if (path.size() < 3) return path;
        List<Vec3> out = new ArrayList<>();
        out.add(path.get(0));
        for (int i = 0; i + 1 < path.size(); i++) {
            Vec3 a = path.get(Math.max(0, i - 1)), b = path.get(i), c = path.get(i + 1),
                    d = path.get(Math.min(path.size() - 1, i + 2));
            for (int k = 1; k <= parts; k++) {
                double t = (double) k / parts;
                out.add(b.scale(2)
                        .add(c.subtract(a).scale(t))
                        .add(a.scale(2).subtract(b.scale(5)).add(c.scale(4)).subtract(d).scale(t * t))
                        .add(b.scale(3).subtract(a).subtract(c.scale(3)).add(d).scale(t * t * t))
                        .scale(0.5));
            }
        }
        return out;
    }

    /** Branching lightning made by repeatedly breaking a straight line in the middle. */
    static void lightning(Vec3 from, Vec3 to, int color, float alpha, java.util.Random r, int branches) {
        List<Vec3> points = new ArrayList<>(List.of(from, to));
        double jitter = from.distanceTo(to) * 0.14;
        for (int level = 0; level < 4; level++, jitter *= 0.55) {
            for (int i = points.size() - 1; i > 0; i--) {
                Vec3 mid = points.get(i - 1).add(points.get(i)).scale(0.5);
                points.add(i, mid.add(r.nextGaussian() * jitter, r.nextGaussian() * jitter * 0.4,
                        r.nextGaussian() * jitter));
            }
        }
        float scale = branches > 0 ? 1 : 0.5f;
        for (int i = 1; i < points.size(); i++) {
            Vec3 a = points.get(i - 1), b = points.get(i);
            line(a, b, Module.alpha(color, alpha * 0.18f), 22 * scale, false);
            line(a, b, Module.alpha(color, alpha * 0.55f), 9 * scale, false);
            line(a, b, Module.alpha(0xFFFFFFFF, alpha), 3 * scale, false);
        }
        for (int i = 0; i < branches; i++) {
            Vec3 start = points.get(2 + r.nextInt(points.size() - 4));
            Vec3 end = start.add(r.nextGaussian() * 1.2, -0.4 - r.nextDouble() * 1.2, r.nextGaussian() * 1.2);
            lightning(start, end, color, alpha * 0.7f, r, 0);
        }
    }

    // ---------------------------------------------------------------- styled strokes

    /** Draws a path in the module's chosen look. radius is the thickness in blocks. */
    static void stroke(Module m, List<Vec3> path, float radius, boolean onTop, float a0, float a1) {
        if (path.size() < 2) return;
        float thick = m.get("thick"), glow = m.get("glow"), spin = m.get("spin"), now = time();
        float beat = m.on("beat") ? 1 + 0.3f * (float) Math.sin(now * 6) : 1;
        radius *= thick * beat;
        int look = m.pick("look"), n = path.size();

        if (glow > 0.01f && look != 5) {
            for (int i = 1; i < n; i++) {
                float t = (float) i / (n - 1);
                int c = color(m, t);
                float a = (a0 + (a1 - a0) * t) * glow;
                if (look == 1) line(path.get(i - 1), path.get(i), Module.alpha(c, a * 0.18f), 18 * thick * beat, onTop);
                line(path.get(i - 1), path.get(i), Module.alpha(c, a * 0.3f), 9 * thick * beat, onTop);
            }
        }
        switch (look) {
            case 0 -> tube(path, radius, radius, m, a0, a1, sides(), onTop);
            case 1 -> {
                for (int i = 1; i < n; i++) {
                    float t = (float) i / (n - 1);
                    float a = a0 + (a1 - a0) * t;
                    int c = color(m, t);
                    line(path.get(i - 1), path.get(i), Module.alpha(c, a), 4.5f * thick * beat, onTop);
                    line(path.get(i - 1), path.get(i),
                            Module.alpha(mix(c, 0xFFFFFFFF, 0.8f), a), 1.6f * thick, onTop);
                }
            }
            case 2 -> wall(m, path, radius * 9, onTop, a0, a1);
            case 3 -> helix(m, path, radius, onTop, a0, a1);
            case 4 -> {
                double step = Math.max(0.18, radius * 6), travelled = step * ((now * spin) % 1);
                int count = 0;
                for (int i = 1; i < n && count < 48; i++) {
                    Vec3 a = path.get(i - 1), d = path.get(i).subtract(a);
                    double length = d.length();
                    float t = (float) i / (n - 1), alpha = a0 + (a1 - a0) * t;
                    line(a, path.get(i), Module.alpha(color(m, t), alpha * 0.45f), 1.5f, onTop);
                    for (; travelled <= length && count < 48; travelled += step, count++) {
                        crystal(a.add(d.scale(travelled / length)), radius * 1.6f, radius * 2.8f,
                                now * 2 * spin + count, Module.alpha(color(m, t + count * 0.05f), alpha), onTop);
                    }
                    travelled -= length;
                }
            }
            default -> {
                for (int i = 1; i < n; i++) {
                    float t = (float) i / (n - 1);
                    line(path.get(i - 1), path.get(i), Module.alpha(color(m, t), a0 + (a1 - a0) * t), 3 * thick, onTop);
                }
            }
        }
    }

    /** A curtain of light rising from the path, fading towards the top. */
    private static void wall(Module m, List<Vec3> path, float height, boolean onTop, float a0, float a1) {
        int n = path.size(), layers = 4;
        float now = time() * 4 * m.get("spin");
        for (int i = 1; i < n; i++) {
            float t = (float) i / (n - 1), alpha = a0 + (a1 - a0) * t;
            Vec3 a = path.get(i - 1), b = path.get(i);
            double ha = height * (1 + 0.35 * Math.sin(now + (i - 1) * 0.7));
            double hb = height * (1 + 0.35 * Math.sin(now + i * 0.7));
            int c = color(m, t);
            for (int k = 0; k < layers; k++) {
                double low = (double) k / layers, high = (double) (k + 1) / layers;
                quad(a.add(0, ha * low, 0), b.add(0, hb * low, 0), b.add(0, hb * high, 0), a.add(0, ha * high, 0),
                        Module.alpha(c, alpha * 0.65f * (1 - (float) k / layers)), onTop);
            }
            line(a, b, Module.alpha(mix(c, 0xFFFFFFFF, 0.6f), alpha), 2.5f, onTop);
        }
    }

    /** Two thin tubes winding around the path, joined by rungs. */
    private static void helix(Module m, List<Vec3> path, float radius, boolean onTop, float a0, float a1) {
        List<Vec3> fine = resample(path, Math.max(0.12, radius * 3), 80);
        Vec3[][] f = frames(fine);
        List<Vec3> one = new ArrayList<>(), two = new ArrayList<>();
        double travelled = 0, wide = radius * 2.6;
        for (int i = 0; i < fine.size(); i++) {
            if (i > 0) travelled += fine.get(i).distanceTo(fine.get(i - 1));
            double a = travelled * 7 - time() * 4 * m.get("spin");
            Vec3 offset = f[0][i].scale(Math.cos(a) * wide).add(f[1][i].scale(Math.sin(a) * wide));
            one.add(fine.get(i).add(offset));
            two.add(fine.get(i).subtract(offset));
        }
        tube(one, radius * 0.55f, radius * 0.55f, m, a0, a1, 4, onTop);
        tube(two, radius * 0.55f, radius * 0.55f, m, a0, a1, 4, onTop);
        for (int i = 0; i < one.size(); i += 3) {
            float t = (float) i / one.size();
            line(one.get(i), two.get(i), Module.alpha(mix(color(m, t), 0xFFFFFFFF, 0.5f), a0 + (a1 - a0) * t), 1.5f, onTop);
        }
    }

    /** Splits long segments so that curves have enough points. */
    static List<Vec3> resample(List<Vec3> path, double step, int limit) {
        double total = 0;
        for (int i = 1; i < path.size(); i++) total += path.get(i).distanceTo(path.get(i - 1));
        step = Math.max(step, total / limit);
        List<Vec3> out = new ArrayList<>();
        out.add(path.get(0));
        for (int i = 1; i < path.size(); i++) {
            Vec3 a = path.get(i - 1), d = path.get(i).subtract(a);
            int parts = Math.max(1, (int) Math.ceil(d.length() / step - 1e-6));
            for (int k = 1; k <= parts; k++) out.add(a.add(d.scale((double) k / parts)));
        }
        return out;
    }

    static void segment(Module m, Vec3 a, Vec3 b, float radius, boolean onTop, float alpha) {
        stroke(m, List.of(a, b), radius, onTop, alpha, alpha);
    }

    static List<Vec3> circlePoints(Vec3 center, double radius) {
        int segments = ringSegments();
        List<Vec3> points = new ArrayList<>(segments + 1);
        for (int i = 0; i <= segments; i++) {
            double a = Math.PI * 2 * i / segments;
            points.add(center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius));
        }
        return points;
    }

    static void ring(Module m, Vec3 center, double radius, boolean onTop, float alpha) {
        stroke(m, circlePoints(center, radius), 0.035f, onTop, alpha, alpha);
    }

    /** All 12 edges of a box, or only the corner pieces. */
    static void edges(Module m, AABB b, float radius, boolean onTop, boolean cornersOnly) {
        Vec3[] p = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            p[i] = new Vec3((i & 1) == 0 ? b.minX : b.maxX, (i & 2) == 0 ? b.minY : b.maxY,
                    (i & 4) == 0 ? b.minZ : b.maxZ);
        }
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit <= 4; bit <<= 1) {
                if ((i & bit) != 0) continue;
                Vec3 from = p[i], to = p[i | bit], d = to.subtract(from);
                if (cornersOnly) {
                    segment(m, from, from.add(d.scale(0.25)), radius, onTop, 1);
                    segment(m, to, to.subtract(d.scale(0.25)), radius, onTop, 1);
                } else {
                    segment(m, from, to, radius, onTop, 1);
                }
            }
        }
    }

    private Art() {
    }
}
