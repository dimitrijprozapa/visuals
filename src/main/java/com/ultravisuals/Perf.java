package com.ultravisuals;

import net.minecraft.client.Minecraft;

/** Lowers the amount of detail while the frame rate is low and brings it back afterwards. */
public final class Perf {
    /** 0.3 (very low detail) .. 1 (everything as set in the menu). */
    static float scale = 1;
    private static int timer;

    static void tick(Minecraft client) {
        if (!Modules.AUTO_FPS.enabled || client.level == null) {
            scale = 1;
            return;
        }
        if (++timer < 20) return; // once a second, so the picture does not flicker
        timer = 0;
        int fps = client.getFps(), want = (int) Modules.AUTO_FPS.get("fps");
        if (fps < want) scale = Math.max(0.3f, scale - 0.1f);
        else if (fps > want + 15) scale = Math.min(1f, scale + 0.05f);
    }

    private Perf() {
    }
}
