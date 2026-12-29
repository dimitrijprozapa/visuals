package com.ultravisuals.mixin;

import com.ultravisuals.NewFx;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Confirms local block-placement effects only from server block updates. */
@Mixin(ClientPacketListener.class)
public abstract class BlockPlacementMixin {
    @Inject(method = "handleBlockUpdate", at = @At("TAIL"), require = 1)
    private void ultravisuals$confirmPlacedBlock(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        NewFx.confirmPlacement(packet.getPos(), packet.getBlockState());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("TAIL"), require = 1)
    private void ultravisuals$confirmPlacedBlocks(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        packet.runUpdates(NewFx::confirmPlacement);
    }
}
