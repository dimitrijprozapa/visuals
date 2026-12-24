package com.ultravisuals.mixin;

import com.ultravisuals.Extras;
import com.ultravisuals.Freecam;
import com.ultravisuals.Freelook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the player still while free look takes the mouse. */
@Mixin(Entity.class)
public class EntityTurnMixin {
    /** The closer the zoom, the slower the mouse, so aiming stays comfortable. */
    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private double ultravisuals$zoomYaw(double dx) {
        return (Object) this == Minecraft.getInstance().player ? dx / Extras.zoomLevel() : dx;
    }

    @ModifyVariable(method = "turn", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 1)
    private double ultravisuals$zoomPitch(double dy) {
        return (Object) this == Minecraft.getInstance().player ? dy / Extras.zoomLevel() : dy;
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void ultravisuals$freelook(double dx, double dy, CallbackInfo info) {
        if ((Freecam.active || Freelook.active) && (Object) this == Minecraft.getInstance().player) {
            if (Freecam.active) Freecam.turn(dx, dy);
            else Freelook.turn(dx, dy);
            info.cancel();
        }
    }
}
