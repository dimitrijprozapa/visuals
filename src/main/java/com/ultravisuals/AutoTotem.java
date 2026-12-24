package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Client-side AutoTotem. Temporarily equips a totem in the offhand when health
 * is low, then restores the exact offhand stack that was there beforehand.
 */
public final class AutoTotem {
    private static int waited;
    private static boolean holdingEmergencyTotem;
    private static ItemStack savedOffhand = ItemStack.EMPTY;

    static void tick(Minecraft client) {
        Player player = client.player;
        Module module = Modules.AUTO_TOTEM;
        if (!module.enabled || player == null || client.level == null
                || client.gameMode == null || client.isPaused()
                || client.gui.screen() != null) {
            waited = 0;
            return;
        }

        float health = player.getHealth() + player.getAbsorptionAmount();
        float triggerHealth = module.get("health");
        // A separate recovery point avoids rapidly swapping around the trigger.
        float recoveryHealth = Math.min(20.0f, Math.max(triggerHealth + 2.0f, module.get("restore_health")));

        if (holdingEmergencyTotem) {
            if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                    && health >= recoveryHealth) {
                restoreOffhand(client, player);
            } else if (!player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
                // The player manually changed offhand while the emergency state
                // was active; don't overwrite their new choice.
                holdingEmergencyTotem = false;
                savedOffhand = ItemStack.EMPTY;
            }
            return;
        }

        if (health > triggerHealth || player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            waited = 0;
            return;
        }

        if (++waited < (int) module.get("delay")) return;
        waited = 0;

        // Keep the original offhand stack (including its components/count).
        savedOffhand = player.getOffhandItem().copy();
        for (int slot = 9; slot <= 44; slot++) {
            ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
            if (!stack.is(Items.TOTEM_OF_UNDYING)) continue;
            client.gameMode.handleContainerInput(
                    player.inventoryMenu.containerId, slot, 40, ContainerInput.SWAP, player);
            holdingEmergencyTotem = true;
            return;
        }
        savedOffhand = ItemStack.EMPTY;
    }

    private static void restoreOffhand(Minecraft client, Player player) {
        // If offhand was empty, swap the totem with any empty inventory slot.
        // Otherwise find the original stack now displaced into the inventory.
        if (savedOffhand.isEmpty()) {
            for (int slot = 9; slot <= 44; slot++) {
                if (!player.inventoryMenu.getSlot(slot).getItem().isEmpty()) continue;
                client.gameMode.handleContainerInput(
                        player.inventoryMenu.containerId, slot, 40, ContainerInput.SWAP, player);
                clearState();
                return;
            }
        } else {
            for (int slot = 9; slot <= 44; slot++) {
                ItemStack stack = player.inventoryMenu.getSlot(slot).getItem();
                if (!ItemStack.matches(stack, savedOffhand)) continue;
                client.gameMode.handleContainerInput(
                        player.inventoryMenu.containerId, slot, 40, ContainerInput.SWAP, player);
                clearState();
                return;
            }
        }
        // No matching inventory stack found: keep the totem equipped rather
        // than risk replacing it with an unrelated item.
    }

    private static void clearState() {
        holdingEmergencyTotem = false;
        savedOffhand = ItemStack.EMPTY;
        waited = 0;
    }

    private AutoTotem() {}
}
