package com.ultravisuals.mixin;

import com.ultravisuals.EnemyInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class TotemPopMixin {
    @Inject(method = "handleEntityEvent", at = @At("TAIL"), require = 1)
    private void ultravisuals$totemPop(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity entity = packet.getEntity(level);
        if (entity != null) EnemyInfo.event(entity, packet.getEventId());
    }
}
