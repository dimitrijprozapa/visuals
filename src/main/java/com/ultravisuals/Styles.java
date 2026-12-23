package com.ultravisuals;

import java.util.LinkedHashMap;
import java.util.Map;

/** Color styles of the visuals, shown in their own menu tab. Only one can be on at a time. */
public final class Styles {
    public static final String CATEGORY = "Стилі";
    private static final Map<Module, int[]> COLORS = new LinkedHashMap<>();

    public static void register() {
        // The original look: every function keeps its own colors.
        add("style_purple", "Фіолетово-синій", true, null);
        // A new style is one line: id, name, false, then the main and the second color.
        // add("style_red", "Червоний", false, new int[]{0xFF3040, 0xFF9020});
    }

    private static void add(String id, String name, boolean enabled, int[] colors) {
        Module m = new Module(id, name, CATEGORY, enabled);
        Modules.ALL.add(m);
        COLORS.put(m, colors);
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
