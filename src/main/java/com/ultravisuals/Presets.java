package com.ultravisuals;

/** One-click sets of settings. They never touch the premium functions. */
public final class Presets {
    static final String CATEGORY = "Пресети";

    static void apply(Module preset) {
        switch (preset.id) {
            case "preset_pvp" -> {
                on(Modules.HIT, Modules.CRIT, Modules.HEALTH, Modules.NUMBERS, Modules.KEYS, Modules.ARMOR,
                        Modules.POTIONS, Modules.WARN, Modules.COUNTER, Modules.DIRECTION, Modules.INFO);
                off(Modules.AURORA, Modules.METEORS, Modules.FIREFLIES, Modules.MOOD, Modules.SNOW,
                        Modules.WINGS, Modules.CAPE, Modules.AURA, Modules.HAT, Modules.TINT);
                gfx(6, 32, 0.6f);
            }
            case "preset_beauty" -> {
                on(Modules.HIT, Modules.CRIT, Modules.TRAIL, Modules.JUMP, Modules.KILL, Modules.LANDING,
                        Modules.BLOCKFX, Modules.PROJECTILES, Modules.AURORA, Modules.METEORS,
                        Modules.FIREFLIES, Modules.CAPE, Modules.WINGS);
                gfx(8, 56, 1.4f);
            }
            case "preset_weak" -> {
                off(Modules.AURORA, Modules.METEORS, Modules.FIREFLIES, Modules.SNOW, Modules.WINGS,
                        Modules.CAPE, Modules.AURA, Modules.HAT, Modules.FLUID, Modules.BLOCKFX,
                        Modules.TRAIL, Modules.PROJECTILES);
                on(Modules.AUTO_FPS);
                gfx(3, 16, 0.3f);
            }
            default -> {
                return;
            }
        }
        Combat.note("Пресет: " + preset.name, 0xFF6CFF9A);
    }

    private static void on(Module... modules) {
        for (Module m : modules) m.enabled = true;
    }

    private static void off(Module... modules) {
        for (Module m : modules) m.enabled = false;
    }

    private static void gfx(int sides, int segments, float amount) {
        Modules.GFX.settings.get("sides").set(sides);
        Modules.GFX.settings.get("segments").set(segments);
        Modules.GFX.settings.get("amount").set(amount);
    }

    private Presets() {
    }
}
