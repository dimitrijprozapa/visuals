package com.ultravisuals;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec3;

/** The camera flies on its own while the player stays put. Only in a world this game hosts. */
public final class Freecam {
    public static boolean active;
    public static float yaw, pitch;
    private static Vec3 pos = Vec3.ZERO, previous = Vec3.ZERO;
    private static CameraType view;
    private static ClientInput input;
    private static Object level;

    static void tick(Minecraft client, boolean toggle) {
        boolean allowed = Modules.FREECAM.enabled && Modules.premiumUnlocked && client.player != null
                && client.level != null && client.player.isAlive();
        if (active && (!allowed || client.level != level || toggle)) {
            active = false;
            client.options.setCameraType(view);
            if (client.player != null && client.level == level) client.player.input = input;
            return;
        }
        if (!active) {
            if (!toggle || !allowed || client.gui.screen() != null) return;
            active = true;
            level = client.level;
            pos = previous = client.player.getEyePosition();
            yaw = client.player.getYRot();
            pitch = client.player.getXRot();
            view = client.options.getCameraType();
            client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            input = client.player.input;
            client.player.input = new ClientInput(); // no movement for the body
            return;
        }
        previous = pos;
        if (client.gui.screen() != null) return;
        var keys = client.options;
        double forward = (keys.keyUp.isDown() ? 1 : 0) - (keys.keyDown.isDown() ? 1 : 0);
        double side = (keys.keyLeft.isDown() ? 1 : 0) - (keys.keyRight.isDown() ? 1 : 0);
        double up = (keys.keyJump.isDown() ? 1 : 0) - (keys.keyShift.isDown() ? 1 : 0);
        double speed = Modules.FREECAM.get("speed") * (keys.keySprint.isDown() ? 2.5 : 1) / 10;
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), left = Vec3.directionFromRotation(0, yaw - 90);
        pos = pos.add(ahead.scale(forward * speed)).add(left.scale(side * speed)).add(0, up * speed, 0);
    }

    public static Vec3 position(float partial) {
        return previous.lerp(pos, partial);
    }

    public static void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = Math.max(-90, Math.min(90, pitch + (float) dy * 0.15f));
    }

    private Freecam() {
    }
}
