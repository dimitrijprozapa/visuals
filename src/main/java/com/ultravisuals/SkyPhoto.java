package com.ultravisuals;

import net.minecraft.world.phys.Vec3;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** A picture in the night sky, drawn as coloured rectangles (same pixels of one colour are merged). */
final class SkyPhoto {
    private static final String FILE = "/assets/ultravisuals/textures/gui/sky_photo%d.png";
    /** Height of the picture and its distance, in blocks. Stars are at 90, so it is in front of them. */
    private static final double HEIGHT = 60, DISTANCE = 88;

    private record Box(int x, int y, int w, int h, int color) {
    }

    private static List<Box> boxes;
    private static int loaded = -1;
    private static int width, height;

    private static void load(int level) {
        loaded = level;
        boxes = new ArrayList<>();
        try (InputStream in = SkyPhoto.class.getResourceAsStream(FILE.formatted(level))) {
            if (in == null) return;
            BufferedImage image = ImageIO.read(in);
            width = image.getWidth();
            height = image.getHeight();
            int[] p = image.getRGB(0, 0, width, height, null, 0, width);
            boolean[] used = new boolean[p.length];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int color = p[y * width + x];
                    if (used[y * width + x] || (color >>> 24) == 0) continue;
                    int w = 1;
                    while (x + w < width && !used[y * width + x + w] && p[y * width + x + w] == color) w++;
                    int h = 1;
                    grow:
                    while (y + h < height) {
                        for (int i = x; i < x + w; i++) {
                            if (used[(y + h) * width + i] || p[(y + h) * width + i] != color) break grow;
                        }
                        h++;
                    }
                    for (int j = y; j < y + h; j++) {
                        for (int i = x; i < x + w; i++) used[j * width + i] = true;
                    }
                    boxes.add(new Box(x, y, w, h, color));
                }
            }
        } catch (IOException e) {
            boxes.clear();
        }
    }

    /** South of the player, about 30 degrees above the horizon. */
    static void draw(Vec3 eye, float alpha, int level) {
        if (level != loaded) load(level);
        if (boxes.isEmpty()) return;
        Vec3 ahead = new Vec3(0, 0.58, 1).normalize();
        Vec3 right = new Vec3(-1, 0, 0);
        Vec3 up = right.cross(ahead).normalize();
        Vec3 center = eye.add(ahead.scale(DISTANCE));
        double pixel = HEIGHT / height;
        for (Box b : boxes) {
            double left = (b.x - width / 2.0) * pixel, top = (height / 2.0 - b.y) * pixel;
            double far = left + b.w * pixel, low = top - b.h * pixel;
            Art.quad(center.add(right.scale(left)).add(up.scale(low)),
                    center.add(right.scale(far)).add(up.scale(low)),
                    center.add(right.scale(far)).add(up.scale(top)),
                    center.add(right.scale(left)).add(up.scale(top)),
                    Module.alpha(b.color, alpha), false);
        }
    }

    private SkyPhoto() {
    }
}
