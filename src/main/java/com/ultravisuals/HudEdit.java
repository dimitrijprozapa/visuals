package com.ultravisuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.LinkedHashMap;
import java.util.Map;

/** Moving HUD elements with the mouse while the chat is open. */
public final class HudEdit {
    /** Where each element was drawn in this frame: x, y, width, height. */
    private static final Map<Module, int[]> AREAS = new LinkedHashMap<>();
    private static Module dragging;
    private static int grabX, grabY;

    static void newFrame() {
        AREAS.clear();
    }

    /** Call before drawing an element at its default place; follow with end(). */
    static void begin(GuiGraphicsExtractor g, Module m, int x, int y, int w, int h) {
        AREAS.put(m, new int[]{x + m.hudX, y + m.hudY, w, h});
        g.pose().pushMatrix();
        g.pose().translate((float) m.hudX, (float) m.hudY);
    }

    static void end(GuiGraphicsExtractor g) {
        g.pose().popMatrix();
    }

    /** Left button grabs an element, right button puts it back. True if the click was used. */
    static boolean click(double mx, double my, int button) {
        for (Map.Entry<Module, int[]> e : AREAS.entrySet()) {
            int[] a = e.getValue();
            if (mx < a[0] || mx >= a[0] + a[2] || my < a[1] || my >= a[1] + a[3]) continue;
            Module m = e.getKey();
            if (button == 0) {
                dragging = m;
                grabX = (int) mx - m.hudX;
                grabY = (int) my - m.hudY;
            } else if (button == 1) {
                m.hudX = m.hudY = 0;
                Config.save();
            } else {
                return false;
            }
            return true;
        }
        return false;
    }

    static void release() {
        if (dragging == null) return;
        dragging = null;
        Config.save();
    }

    /** Called every frame of the chat screen: moves the grabbed element and draws the frames. */
    static void frame(GuiGraphicsExtractor g, int mouseX, int mouseY, int width, int height) {
        int[] a = dragging == null ? null : AREAS.get(dragging);
        if (a != null) {
            int baseX = a[0] - dragging.hudX, baseY = a[1] - dragging.hudY;
            dragging.hudX = Math.max(-baseX, Math.min(width - a[2] - baseX, mouseX - grabX));
            dragging.hudY = Math.max(-baseY, Math.min(height - a[3] - baseY, mouseY - grabY));
        }
        int color = Modules.THEME.argb(0) | 0xFF000000;
        for (int[] r : AREAS.values()) {
            g.fill(r[0] - 1, r[1] - 1, r[0] + r[2] + 1, r[1], color);
            g.fill(r[0] - 1, r[1] + r[3], r[0] + r[2] + 1, r[1] + r[3] + 1, color);
            g.fill(r[0] - 1, r[1], r[0], r[1] + r[3], color);
            g.fill(r[0] + r[2], r[1], r[0] + r[2] + 1, r[1] + r[3], color);
        }
    }

    private HudEdit() {
    }
}
