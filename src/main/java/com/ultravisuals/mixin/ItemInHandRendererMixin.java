package com.ultravisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ultravisuals.Hands;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @WrapMethod(method = "submitArmWithItem")
    private void ultravisuals$hand(AbstractClientPlayer player, float partialTick, float xRot,
                                   InteractionHand hand, float swing, ItemStack stack, float equip,
                                   PoseStack pose, SubmitNodeCollector collector, int light,
                                   Operation<Void> original) {
        pose.pushPose();
        try {
            float shown = Hands.apply(player, hand, swing, stack, pose);
            original.call(player, partialTick, xRot, hand, shown, stack, Hands.equip(hand, equip), pose,
                    collector, light);
        } finally {
            pose.popPose();
        }
    }
}
