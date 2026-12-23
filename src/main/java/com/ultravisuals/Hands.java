package com.ultravisuals;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** First-person hand placement and animations. Purely visual. */
public final class Hands {
    /** Returns the swing value vanilla should use. The caller pushes and pops the pose. */
    public static float apply(AbstractClientPlayer player, InteractionHand hand, float swing,
                              ItemStack stack, PoseStack pose) {
        boolean main = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        Module m = main ? Modules.HAND_R : Modules.HAND_L;
        if (m.enabled) pose.translate(m.get("x"), m.get("y"), -m.get("z"));

        // Rotate and scale around the hand, not around the camera.
        pose.translate(side * 0.56f, -0.52f, -0.72f);
        if (m.enabled) {
            rotate(pose, m.get("rx"), m.get("ry"), m.get("rz"));
            pose.scale(m.get("scale"), m.get("scale"), m.get("scale"));
        }
        float time = System.nanoTime() / 1.0e9f;
        float result = swing;
        if (Modules.SWING.enabled) {
            float power = Modules.SWING.get("power");
            float s = (float) Math.sin(Math.sqrt(swing) * Math.PI) * power;
            switch (Modules.SWING.pick("style")) {
                case 0 -> rotate(pose, -45 * s, -15 * side * s, 0);
                case 1 -> {
                    pose.translate(0, -0.12f * s, 0);
                    rotate(pose, -80 * s, 25 * side * s, 20 * side * s);
                }
                case 2 -> pose.translate(-side * 0.15f * s, 0.05f * s, -0.45f * s);
                case 3 -> rotate(pose, swing > 0 ? -360 * swing : 0, 0, 0);
                default -> {
                }
            }
            result = 0;
        }
        if (Modules.EAT.enabled && player.isUsingItem() && player.getUsedItemHand() == hand
                && stack.has(DataComponents.FOOD)) {
            float power = Modules.EAT.get("power");
            float t = time * 8 * Modules.EAT.get("speed");
            float wave = (float) Math.sin(t);
            switch (Modules.EAT.pick("style")) {
                case 0 -> rotate(pose, 0, 0, 20 * wave * power);
                case 1 -> rotate(pose, 0, (t * 40) % 360, 0);
                case 2 -> {
                    float k = 1 + 0.15f * wave * power;
                    pose.scale(k, k, k);
                }
                default -> pose.translate((float) Math.cos(t) * 0.08f * power, wave * 0.08f * power, 0);
            }
        }
        if (Modules.IDLE.enabled && !player.isUsingItem()) {
            float t = time * Modules.IDLE.get("speed");
            if (Modules.IDLE.pick("style") == 0) pose.translate(0, (float) Math.sin(t * 2) * 0.02f, 0);
            else rotate(pose, 0, (t * 90) % 360, 0);
        }
        pose.translate(-side * 0.56f, 0.52f, 0.72f);
        return result;
    }

    private static void rotate(PoseStack pose, float x, float y, float z) {
        pose.mulPose(Axis.XP.rotationDegrees(x));
        pose.mulPose(Axis.YP.rotationDegrees(y));
        pose.mulPose(Axis.ZP.rotationDegrees(z));
    }

    private Hands() {
    }
}
