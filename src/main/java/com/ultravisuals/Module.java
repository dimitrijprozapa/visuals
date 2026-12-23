package com.ultravisuals;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Module {
    public static final class Setting {
        public final String label;
        public final float min, max;
        public final boolean toggle;
        public float value, def;
        public String[] options; // non-null: a list of variants

        Setting(String label, float min, float max, float value, boolean toggle) {
            this.label = label;
            this.min = min;
            this.max = max;
            this.value = value;
            this.def = value;
            this.toggle = toggle;
        }

        public void set(float v) {
            if (Float.isFinite(v)) value = Math.max(min, Math.min(max, v));
        }
    }

    public final String id, name, category;
    public boolean enabled;
    public int key = -1;
    /** How far a HUD element was dragged from its default place. */
    public int hudX, hudY;
    public final Map<String, Setting> settings = new LinkedHashMap<>();

    Module(String id, String name, String category, boolean enabled) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.enabled = enabled;
    }

    Module slider(String k, String label, float min, float max, float def) {
        settings.put(k, new Setting(label, min, max, def, false));
        return this;
    }

    Module flag(String k, String label, boolean def) {
        settings.put(k, new Setting(label, 0, 1, def ? 1 : 0, true));
        return this;
    }

    Module choice(String k, String label, String... options) {
        Setting s = new Setting(label, 0, options.length - 1, 0, false);
        s.options = options;
        settings.put(k, s);
        return this;
    }

    /** Graphics settings shared by everything that draws shapes. */
    Module fx(int look, int r2, int g2, int b2) {
        choice("look", "Графіка", Art.LOOKS);
        settings.get("look").value = settings.get("look").def = look;
        return slider("thick", "Об'єм / товщина", 0.3f, 3, 1)
                .slider("glow", "Сяйво", 0, 1, 0.6f)
                .flag("beat", "Пульсація ліній", false)
                .slider("spin", "Швидкість анімації", 0, 3, 1)
                .flag("grad", "Градієнт 2 кольорів", true)
                .slider("r2", "Колір 2: червоний", 0, 255, r2)
                .slider("g2", "Колір 2: зелений", 0, 255, g2)
                .slider("b2", "Колір 2: синій", 0, 255, b2);
    }

    /** Changes the default of a setting that was already added. */
    Module preset(String k, float value) {
        settings.get(k).value = settings.get(k).def = value;
        return this;
    }

    public int pick(String k) {
        return Math.round(get(k));
    }

    Module color(int r, int g, int b) {
        return flag("rgb", "RGB-перелив", false)
                .slider("r", "Червоний", 0, 255, r)
                .slider("g", "Зелений", 0, 255, g)
                .slider("b", "Синій", 0, 255, b)
                .slider("alpha", "Непрозорість", 10, 255, 220);
    }

    public float get(String k) {
        return settings.get(k).value;
    }

    public boolean on(String k) {
        return get(k) > 0.5f;
    }

    /** ARGB color of this module, optionally hue-shifted for gradients. */
    public int argb(float shift) {
        int rgb;
        if (on("rgb")) {
            float speed = Modules.THEME.get("speed");
            float hue = (Art.time() * speed + shift) % 1f;
            rgb = java.awt.Color.HSBtoRGB(hue, 0.75f, 1f) & 0xFFFFFF;
        } else if (Styles.colors() != null) {
            rgb = Styles.colors()[0];
        } else {
            rgb = ((int) get("r") << 16) | ((int) get("g") << 8) | (int) get("b");
        }
        return ((int) get("alpha") << 24) | rgb;
    }

    public static int alpha(int color, float factor) {
        int a = (int) ((color >>> 24) * Math.max(0f, Math.min(1f, factor)));
        return (a << 24) | (color & 0xFFFFFF);
    }
}
