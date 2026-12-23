package com.ultravisuals;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** While the key is held, the mouse turns only the camera; the player keeps looking and walking ahead. */
public final class Freelook {
    public static boolean active;
    public static float yaw, pitch;
    private static CameraType before;

    static void tick(Minecraft client, boolean held) {
        boolean wanted = held && Modules.FREELOOK.enabled && client.player != null && client.gui.screen() == null;
        if (wanted == active) return;
        if (wanted) {
            yaw = client.player.getYRot();
            pitch = client.player.getXRot();
            before = client.options.getCameraType();
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (before != null) {
            client.options.setCameraType(before);
        }
        active = wanted;
    }

    /** Takes the mouse movement, with the same scale the game uses for the player. */
    public static void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Math.max(-90, Math.min(90, pitch + (float) dy * 0.15f));
    }

    private Freelook() {
    }
}
