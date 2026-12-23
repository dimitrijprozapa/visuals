package com.ultravisuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

/** Health drawn as hearts: red for health, gold for absorption, half hearts included. */
public final class Hearts {
    private static final int RED = 0xFFFF2B3A, GOLD = 0xFFFFC928;
    private static final String[] PIXELS = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};

    /** Outline of a heart, going from the top notch down the right side and back up the left. */
    private static final double[][] SHAPE = {
            {0, 0.45}, {0.22, 0.78}, {0.55, 0.85}, {0.88, 0.62}, {0.95, 0.25}, {0.7, -0.2}, {0.35, -0.55},
            {0, -0.9},
            {-0.35, -0.55}, {-0.7, -0.2}, {-0.95, 0.25}, {-0.88, 0.62}, {-0.55, 0.85}, {-0.22, 0.78}};

    /** Number of half hearts for a health value; anything above zero shows at least a half. */
    private static int halves(float health) {
        return (int) Math.ceil(health - 0.01f);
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

    /** A health bar for the panel, solid or cut into ten pieces; absorption is a gold strip. */
    static void hudBar(GuiGraphicsExtractor g, int x, int y, float health, float lost, float max, float gold, boolean cut) {
        int parts = cut ? 10 : 1, width = 118 / parts, gap = cut ? 2 : 0;
        float filled = Math.max(0, Math.min(1, health / Math.max(1, max))) * parts;
        float trail = Math.max(0, Math.min(1, lost / Math.max(1, max))) * parts;
        for (int i = 0; i < parts; i++) {
            int left = x + i * width;
            g.fill(left, y, left + width - gap, y + 6, 0xFF46202A);
            float ghost = Math.min(1, trail - i);
            if (ghost > 0) g.fill(left, y, left + Math.round((width - gap) * ghost), y + 6, 0xFFFFD8D8);
            float part = Math.min(1, filled - i);
            if (part > 0) g.fill(left, y, left + Math.round((width - gap) * part), y + 6, main(health, max));
        }
        if (gold > 0) g.fill(x, y, x + Math.round(118 * Math.min(1, gold / Math.max(1, max))), y + 2, GOLD);
    }

    /** Pixel hearts for the target panel. Returns the height used. */
    static int hud(GuiGraphicsExtractor g, int x, int y, float health, float lost, float max, float gold) {
        int red = halves(health), before = halves(lost), yellow = halves(gold);
        int normal = Math.min(20, (halves(max) + 1) / 2), total = normal + Math.min(20, (yellow + 1) / 2);
        for (int i = 0; i < total; i++) {
            boolean golden = i >= normal;
            int filled = golden ? yellow - (i - normal) * 2 : red - i * 2;
            int hx = x + (i % 10) * 8, hy = y + (i / 10) * 8;
            for (int row = 0; row < PIXELS.length; row++) {
                for (int col = 0; col < 7; col++) {
                    if (PIXELS[row].charAt(col) != '#') continue;
                    boolean lit = filled >= 2 || (filled == 1 && col <= 3);
                    int left = golden ? 0 : before - i * 2;
                    boolean ghost = left >= 2 || (left == 1 && col <= 3);
                    g.fill(hx + col, hy + row, hx + col + 1, hy + row + 1,
                            lit ? golden ? GOLD : main(health, max) : ghost ? 0xFFFFD8D8 : 0xFF46202A);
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
