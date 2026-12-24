package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;

/** One-shot emergency totem swap. Once equipped, keep the totem in offhand. */
public final class AutoTotem {
    private static int cooldownTicks;

    static void tick(Minecraft client) {
        Player player = client.player;
        Module module = Modules.AUTO_TOTEM;
        if (!module.enabled || player == null || client.level == null
                || client.gameMode == null || client.isPaused() || client.gui.screen() != null) {
            cooldownTicks = 0;
            return;
        }

        // If the totem is already equipped, do nothing: never swap it back automatically.
        if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            cooldownTicks = 0;
            return;
        }
        float health = player.getHealth() + player.getAbsorptionAmount();
        if (health > module.get("health")) {
            cooldownTicks = 0;
            return;
        }

        // Container swaps can take a tick to update locally. Lock out repeated attempts.
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return;
        }
        cooldownTicks = Math.max(8, (int) module.get("delay"));

        for (int slot = 9; slot <= 44; slot++) {
            if (!player.inventoryMenu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING)) continue;
            client.gameMode.handleContainerInput(
                    player.inventoryMenu.containerId, slot, 40, ContainerInput.SWAP, player);
            return;
        }
    }

    private AutoTotem() {}
}
