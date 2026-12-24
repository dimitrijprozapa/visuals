package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Client-side AutoTotem: swaps a totem from player inventory into the offhand. */
public final class AutoTotem {
    private static int waited;

    static void tick(Minecraft client) {
        Player player = client.player;
        Module module = Modules.AUTO_TOTEM;
        if (!module.enabled || player == null || client.level == null
                || client.gameMode == null || client.isPaused()
                || client.gui.screen() != null || !wanted(player)) {
            waited = 0;
            return;
        }

        if (++waited < (int) module.get("delay")) return;
        waited = 0;

        // Player inventory menu slot mapping: 9-35 main inventory, 36-44 hotbar.
        // SWAP with button 40 exchanges the selected slot with the offhand.
        for (int slot = 9; slot <= 44; slot++) {
            ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
            if (!stack.is(Items.TOTEM_OF_UNDYING)) continue;
            client.gameMode.handleContainerInput(
                    player.inventoryMenu.containerId, slot, 40, ContainerInput.SWAP, player);
            return;
        }
    }

    private static boolean wanted(Player player) {
        Module module = Modules.AUTO_TOTEM;
        ItemStack offhand = player.getOffhandItem();
        if (offhand.is(Items.TOTEM_OF_UNDYING)) return false;
        if (!offhand.isEmpty() && !module.on("replace")) return false;
        float threshold = module.get("health");
        return threshold >= 19.5f
                || player.getHealth() + player.getAbsorptionAmount() <= threshold;
    }

    private AutoTotem() {}
}
