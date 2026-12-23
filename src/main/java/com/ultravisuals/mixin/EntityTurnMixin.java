package com.ultravisuals.mixin;

import com.ultravisuals.Freelook;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the player still while free look takes the mouse. */
@Mixin(Entity.class)
public class EntityTurnMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void ultravisuals$freelook(double dx, double dy, CallbackInfo info) {
        if (Freelook.active && (Object) this == Minecraft.getInstance().player) {
            Freelook.turn(dx, dy);
            info.cancel();
        }
    }
}
