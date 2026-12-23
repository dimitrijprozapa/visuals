package com.ultravisuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

/** Health drawn as hearts: red for health, gold for absorption, half hearts included. */
public final class Hearts {
    private static final int RED = 0xFFFF2B3A, GOLD = 0xFFFFC928, EMPTY = 0xE02A1014, OUTLINE = 0xFF140608;
    private static final String[] PIXELS = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};

    /** Outline of a heart, going from the top notch down the right side and back up the left. */
    private static final double[][] SHAPE = {
            {0, 0.45}, {0.22, 0.78}, {0.55, 0.85}, {0.88, 0.62}, {0.95, 0.25}, {0.7, -0.2}, {0.35, -0.55},
            {0, -0.9},
            {-0.35, -0.55}, {-0.7, -0.2}, {-0.95, 0.25}, {-0.88, 0.62}, {-0.55, 0.85}, {-0.22, 0.78}};
    private static final int BOTTOM = 7;

    /** Number of half hearts for a health value; anything above zero shows at least a half. */
    private static int halves(float health) {
        return (int) Math.ceil(health - 0.01f);
    }

    private static void heart(Vec3 c, Vec3 right, Vec3 up, double size, int color, boolean half, boolean onTop) {
        Vec3 middle = c.add(up.scale(size * 0.05));
        int n = SHAPE.length;
        for (int i = half ? BOTTOM : 0; i < n; i++) {
            double[] a = SHAPE[i], b = SHAPE[(i + 1) % n];
            Vec3 p = c.add(right.scale(a[0] * size)).add(up.scale(a[1] * size));
            Vec3 q = c.add(right.scale(b[0] * size)).add(up.scale(b[1] * size));
            Art.quad(middle, p, q, middle, color, onTop);
        }
    }

    /** A shaded heart with volume, for the falling hearts. */
    static void solid(Vec3 c, Vec3 right, Vec3 up, double size, int color) {
        Vec3 depth = right.cross(up).normalize();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 middle = c.add(depth.scale(side * size * 0.45));
            for (int i = 0; i < SHAPE.length; i++) {
                double[] a = SHAPE[i], b = SHAPE[(i + 1) % SHAPE.length];
                Vec3 p = c.add(right.scale(a[0] * size)).add(up.scale(a[1] * size));
                Vec3 q = c.add(right.scale(b[0] * size)).add(up.scale(b[1] * size));
                Vec3 normal = p.add(q).scale(0.5).subtract(c).normalize().add(depth.scale(side)).normalize();
                Art.quad(middle, p, q, middle, Art.shade(color, normal), false);
            }
        }
    }

    private static void outline(Vec3 c, Vec3 right, Vec3 up, double size, boolean onTop) {
        for (int i = 0; i < SHAPE.length; i++) {
            double[] a = SHAPE[i], b = SHAPE[(i + 1) % SHAPE.length];
            Art.line(c.add(right.scale(a[0] * size)).add(up.scale(a[1] * size)),
                    c.add(right.scale(b[0] * size)).add(up.scale(b[1] * size)), OUTLINE, 1.5f, onTop);
        }
    }

    private static final int[] COLORS = {RED, 0xFFFF5FB0, 0xFF3A8CFF, 0xFF35E06A, 0xFFB45CFF};

    /** Main color picked in the health settings; the last variant goes from green to red. */
    private static int main(float health, float max) {
        int pick = Modules.HEALTH.pick("hpcolor");
        if (pick < COLORS.length) return COLORS[pick];
        float part = Math.max(0, Math.min(1, health / Math.max(1, max)));
        return 0xFF000000 | java.awt.Color.HSBtoRGB(part / 3f, 0.85f, 1f);
    }

    static int style() {
        return Modules.HEALTH.pick("style");
    }

    private static void rect(Vec3 c, Vec3 right, Vec3 up, double x0, double x1, double h, int color, boolean onTop) {
        Art.quad(c.add(right.scale(x0)).add(up.scale(h)), c.add(right.scale(x1)).add(up.scale(h)),
                c.add(right.scale(x1)).add(up.scale(-h)), c.add(right.scale(x0)).add(up.scale(-h)), color, onTop);
    }

    /** A health bar, solid or cut into ten pieces; absorption is a thin gold strip on top. */
    private static void bar(Vec3 c, Vec3 view, Vec3 right, Vec3 up, float health, float max, float gold,
                            float scale, boolean cut, boolean onTop) {
        double half = 0.5 * scale, h = 0.055 * scale;
        int color = main(health, max);
        int parts = cut ? 10 : 1;
        double width = half * 2 / parts, gap = cut ? 0.015 * scale : 0;
        double filled = Math.max(0, Math.min(1, health / Math.max(1, max))) * parts;
        for (int i = 0; i < parts; i++) {
            double x = -half + i * width;
            rect(c, right, up, x, x + width - gap, h, EMPTY, onTop);
            double part = Math.min(1, filled - i);
            if (part > 0) rect(c.add(view.scale(0.004)), right, up, x, x + (width - gap) * part, h, color, onTop);
        }
        if (gold > 0) {
            double part = Math.min(1, gold / Math.max(1, max));
            rect(c.add(up.scale(h * 1.7)).add(view.scale(0.004)), right, up,
                    -half, -half + half * 2 * part, h * 0.4, GOLD, onTop);
        }
    }

    /** Rows of up to ten hearts above an entity, always facing the camera. */
    static void world(Vec3 at, float health, float max, float gold, float scale, boolean onTop) {
        Vec3 view = Art.camera.subtract(at);
        if (view.lengthSqr() < 0.04) return;
        view = view.normalize();
        Vec3 right = new Vec3(0, 1, 0).cross(view);
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = view.cross(right).normalize();

        int style = style();
        if (style == 3) return; // number only
        if (style > 0) {
            bar(at, view, right, up, health, max, gold, scale, style == 2, onTop);
            return;
        }
        int color = main(health, max);
        int red = halves(health), yellow = halves(gold);
        int normal = Math.min(20, (halves(max) + 1) / 2); // very big health pools are capped
        int extra = Math.min(20, (yellow + 1) / 2);
        double size = 0.055 * scale, step = size * 2.1;
        int total = normal + extra;
        for (int i = 0; i < total; i++) {
            boolean golden = i >= normal;
            int filled = golden ? yellow - (i - normal) * 2 : red - i * 2;
            int row = i / 10, inRow = Math.min(10, total - row * 10);
            Vec3 c = at.add(up.scale(row * step)).add(right.scale((i % 10 - (inRow - 1) / 2.0) * step));
            Vec3 front = c.add(view.scale(0.004));
            heart(c, right, up, size, EMPTY, false, onTop);
            if (filled > 0) heart(front, right, up, size, golden ? GOLD : color, filled == 1, onTop);
            outline(front, right, up, size, onTop);
        }
    }

    /** Pixel hearts for the target panel. Returns the height used. */
    static int hud(GuiGraphicsExtractor g, int x, int y, float health, float max, float gold) {
        int red = halves(health), yellow = halves(gold);
        int normal = Math.min(20, (halves(max) + 1) / 2), total = normal + Math.min(20, (yellow + 1) / 2);
        for (int i = 0; i < total; i++) {
            boolean golden = i >= normal;
            int filled = golden ? yellow - (i - normal) * 2 : red - i * 2;
            int hx = x + (i % 10) * 8, hy = y + (i / 10) * 8;
            for (int row = 0; row < PIXELS.length; row++) {
                for (int col = 0; col < 7; col++) {
                    if (PIXELS[row].charAt(col) != '#') continue;
                    boolean lit = filled >= 2 || (filled == 1 && col <= 3);
                    g.fill(hx + col, hy + row, hx + col + 1, hy + row + 1,
                            lit ? golden ? GOLD : main(health, max) : 0xFF46202A);
                }
            }
        }
        return ((total + 9) / 10) * 8;
    }

    /** Panel height needed for these hearts. */
    static int hudHeight(float max, float gold) {
        int total = Math.min(20, (halves(max) + 1) / 2) + Math.min(20, (halves(gold) + 1) / 2);
        return ((total + 9) / 10) * 8;
    }

    private Hearts() {
    }
}
