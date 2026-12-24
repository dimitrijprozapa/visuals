package com.autotp;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class AutoTpMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("autotp", "main"));
        KeyMapping menu = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.autotp.menu", InputConstants.KEY_O, category));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) AutoTpa.message(message.getString());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) {
                if (client.gui.screen() == null) client.gui.setScreen(new MenuScreen());
            }
        });
    }
}
