package com.ultravisuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/** Color styles of the visuals, shown in their own menu tab. Only one can be on at a time. */
public final class Styles {
    public static final String CATEGORY = "Стилі";
    private static final Map<Module, int[]> COLORS = new LinkedHashMap<>();

    public static void register() {
        // The original look: every function keeps its own colors.
        add("style_purple", "Фіолетово-синій", true, null);
        Module anime = add("style_anime", "Аніме", false, new int[]{0xB45CFF, 0xFF6FD8});
        anime.choice("picture", "Фон меню", "Фото 1", "Фото 2");
        add("style_blood", "Кривавий", false, new int[]{0xFF2038, 0xFF8A20});
        add("style_ice", "Крижаний", false, new int[]{0x50C8FF, 0xE8FAFF});
        add("style_toxic", "Токсичний", false, new int[]{0x60FF30, 0xE0FF20});
        add("style_gold", "Золотий", false, new int[]{0xFFC030, 0xFFF2B0});
        add("style_sakura", "Сакура", false, new int[]{0xFF8CBE, 0xFFE4F0});
        add("style_ocean", "Океан", false, new int[]{0x1060FF, 0x20F0C8});
        // A new style is one line: id, name, false, then the main and the second color.
        // add("style_red", "Червоний", false, new int[]{0xFF3040, 0xFF9020});
    }

    private static Module add(String id, String name, boolean enabled, int[] colors) {
        Module m = new Module(id, name, CATEGORY, enabled);
        Modules.ALL.add(m);
        COLORS.put(m, colors);
        return m;
    }

    private static final Identifier[] PICTURES = {
            Identifier.fromNamespaceAndPath(UltraVisuals.ID, "textures/gui/anime1.png"),
            Identifier.fromNamespaceAndPath(UltraVisuals.ID, "textures/gui/anime2.png")};
    private static final int[][] SIZES = {{1024, 819}, {1024, 640}};

    /** Draws the picture of the anime style over the whole screen; false if that style is off. */
    static boolean background(GuiGraphicsExtractor g, int width, int height) {
        for (Module m : COLORS.keySet()) {
            if (!m.enabled || !m.id.equals("style_anime")) continue;
            int i = m.pick("picture");
            float scale = Math.max((float) width / SIZES[i][0], (float) height / SIZES[i][1]);
            int w = (int) Math.ceil(SIZES[i][0] * scale), h = (int) Math.ceil(SIZES[i][1] * scale);
            g.blit(RenderPipelines.GUI_TEXTURED, PICTURES[i], (width - w) / 2, (height - h) / 2, 0, 0, w, h, w, h);
            return true;
        }
        return false;
    }

    /** Main and second color of the chosen style, or null for the original colors. */
    static int[] colors() {
        for (Map.Entry<Module, int[]> e : COLORS.entrySet()) {
            if (e.getKey().enabled) return e.getValue();
        }
        return null;
    }

    /** Turns a function on or off; turning a style on turns the other styles off. */
    static void toggle(Module m) {
        if (m.category.equals(Presets.CATEGORY)) { // a button, not a switch
            Presets.apply(m);
            return;
        }
        m.enabled = !m.enabled;
        if (m.enabled && m.category.equals(CATEGORY)) {
            for (Module other : COLORS.keySet()) {
                if (other != m) other.enabled = false;
            }
        }
    }

    private Styles() {
    }
}
