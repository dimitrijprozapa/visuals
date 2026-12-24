package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;

/** AutoTotem with a pending-swap lock and safe recovery of the previous offhand item. */
public final class AutoTotem {
    private static int waitTicks;
    private static int swapSlot = -1;
    private static boolean swappedByModule;
    private static boolean restorePending;

    static void tick(Minecraft client) {
        Player player = client.player;
        Module module = Modules.AUTO_TOTEM;
        if (!module.enabled || player == null || client.level == null || client.gameMode == null
                || client.isPaused() || client.gui.screen() != null) {
            waitTicks = 0;
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        float health = player.getHealth() + player.getAbsorptionAmount();
        float trigger = module.get("health");
        float recover = Math.min(20.0f, trigger + 2.0f); // hysteresis prevents rapid toggling

        // Restore the exact offhand item to the same inventory slot it was swapped from.
        if (swappedByModule && restorePending && health >= recover) {
            if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && swapSlot >= 9 && swapSlot <= 44
                    && !player.inventoryMenu.getSlot(swapSlot).getItem().is(Items.TOTEM_OF_UNDYING)) {
                client.gameMode.handleContainerInput(player.inventoryMenu.containerId, swapSlot, 40,
                        ContainerInput.SWAP, player);
                waitTicks = 30;
            }
            restorePending = false;
            swappedByModule = false;
            swapSlot = -1;
            return;
        }

        // Never move an already-equipped totem. Wait for server/container sync instead of
        // issuing repeated swaps that can make the client show phantom item changes.
        if (player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
            waitTicks = 12;
            return;
        }
        if (health > trigger) return;

        for (int slot = 9; slot <= 44; slot++) {
            if (!player.inventoryMenu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING)) continue;
            client.gameMode.handleContainerInput(player.inventoryMenu.containerId, slot, 40,
                    ContainerInput.SWAP, player);
            swapSlot = slot;
            swappedByModule = true;
            restorePending = true;
            waitTicks = 30; // give server authoritative inventory state time to arrive
            return;
        }
    }

    private AutoTotem() {}
}
