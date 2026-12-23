package com.ultravisuals.mixin;

import com.ultravisuals.Freelook;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Uses the free look angles for the ordinary camera rotation (the second call in alignWithEntity). */
@Mixin(Camera.class)
public class CameraMixin {
    @ModifyArg(method = "alignWithEntity", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
    private float ultravisuals$yaw(float yaw) {
        return Freelook.active ? Freelook.yaw : yaw;
    }

    @ModifyArg(method = "alignWithEntity", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
    private float ultravisuals$pitch(float pitch) {
        return Freelook.active ? Freelook.pitch : pitch;
    }
}
