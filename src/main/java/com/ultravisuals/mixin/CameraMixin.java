package com.ultravisuals.mixin;

import com.ultravisuals.Extras;
import com.ultravisuals.Freecam;
import com.ultravisuals.Freelook;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Uses the free look angles for the ordinary camera rotation (the second call in alignWithEntity). */
@Mixin(Camera.class)
public class CameraMixin {
    @Shadow
    protected void setPosition(Vec3 position) {
    }

    @Inject(method = "alignWithEntity", at = @At("TAIL"), require = 1)
    private void ultravisuals$freecam(float partial, CallbackInfo info) {
        if (Freecam.active) setPosition(Freecam.position(partial));
    }

    /** Zoom changes only the world camera: the hands and the FOV option stay as they are. */
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true, require = 1)
    private void ultravisuals$zoom(float partial, CallbackInfoReturnable<Float> info) {
        float zoom = Extras.zoomLevel();
        if (zoom <= 1) return;
        double half = Math.tan(Math.toRadians(info.getReturnValueF()) / 2);
        info.setReturnValue((float) Math.toDegrees(2 * Math.atan(half / zoom)));
    }

    @ModifyArg(method = "alignWithEntity", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
    private float ultravisuals$yaw(float yaw) {
        return Freecam.active ? Freecam.yaw : Freelook.active ? Freelook.yaw : yaw;
    }

    @ModifyArg(method = "alignWithEntity", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
    private float ultravisuals$pitch(float pitch) {
        return Freecam.active ? Freecam.pitch : Freelook.active ? Freelook.pitch : pitch;
    }
}
