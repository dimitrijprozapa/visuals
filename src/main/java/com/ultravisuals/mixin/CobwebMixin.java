package com.ultravisuals.mixin;

import com.ultravisuals.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Faster walking in cobweb, only in a world this game hosts. */
@Mixin(Entity.class)
public class CobwebMixin {
    @ModifyVariable(method = "makeStuckInBlock", at = @At("HEAD"), argsOnly = true, require = 1)
    private Vec3 ultravisuals$cobweb(Vec3 slow, BlockState state) {
        if (!((Object) this instanceof LocalPlayer) || !state.is(Blocks.COBWEB)) return slow;
        if (!Modules.WEB.enabled || !Modules.premiumUnlocked
                || Minecraft.getInstance().getSingleplayerServer() == null) return slow;
        double side = Math.max(slow.x, Modules.WEB.get("speed") / 100);
        return new Vec3(side, slow.y, side);
    }
}
