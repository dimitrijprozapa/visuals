package com.ultravisuals.mixin;

import com.ultravisuals.Modules;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides the vanilla hit particles while the mod draws its own. */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void ultravisuals$noVanillaHits(ParticleOptions options, double x, double y, double z,
                                            double xSpeed, double ySpeed, double zSpeed,
                                            CallbackInfoReturnable<Particle> info) {
        if (!Modules.HIT.enabled && !Modules.CRIT.enabled) return;
        var type = options.getType();
        if (type == ParticleTypes.CRIT || type == ParticleTypes.ENCHANTED_HIT
                || type == ParticleTypes.DAMAGE_INDICATOR || type == ParticleTypes.SWEEP_ATTACK) {
            info.setReturnValue(null);
        }
    }
}
