package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;

/** AutoTotem swap state machine: never restore while health is fluctuating in combat. */
public final class AutoTotem {
    private enum State { IDLE, WAIT_EQUIP_CONFIRM, USING_TOTEM, WAIT_RESTORE_CONFIRM }
    private static State state = State.IDLE;
    private static int waitTicks;
    private static int safeTicks;
    private static int swapSlot = -1;

    static void tick(Minecraft client) {
        Player player = client.player;
        Module module = Modules.AUTO_TOTEM;
        if (!module.enabled || player == null || client.level == null || client.gameMode == null
                || client.isPaused() || client.gui.screen() != null) {
            // Keep the state when temporarily paused/UI is open; do not forget an in-progress swap.
            return;
        }

        if (waitTicks > 0) {
            waitTicks--;
            return;
        }

        float health = player.getHealth() + player.getAbsorptionAmount();
        float trigger = module.get("health");
        // Require health comfortably above the trigger for a sustained period before restoring.
        float recover = Math.min(20.0f, trigger + 4.0f);
        boolean offhandTotem = player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);

        switch (state) {
            case IDLE -> {
                safeTicks = 0;
                if (offhandTotem || health > trigger) return;
                for (int slot = 9; slot <= 44; slot++) {
                    if (!player.inventoryMenu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING)) continue;
                    client.gameMode.handleContainerInput(player.inventoryMenu.containerId, slot, 40,
                            ContainerInput.SWAP, player);
                    swapSlot = slot;
                    state = State.WAIT_EQUIP_CONFIRM;
                    waitTicks = 20;
                    return;
                }
            }
            case WAIT_EQUIP_CONFIRM -> {
                // Only enter the totem-use phase after the client/server inventory reflects it.
                if (offhandTotem) {
                    state = State.USING_TOTEM;
                    safeTicks = 0;
                } else {
                    // One retry after a sync window; avoid rapid phantom swapping.
                    if (swapSlot >= 9 && swapSlot <= 44
                            && player.inventoryMenu.getSlot(swapSlot).getItem().is(Items.TOTEM_OF_UNDYING)) {
                        client.gameMode.handleContainerInput(player.inventoryMenu.containerId, swapSlot, 40,
                                ContainerInput.SWAP, player);
                        waitTicks = 30;
                    } else {
                        state = State.IDLE;
                        swapSlot = -1;
                    }
                }
            }
            case USING_TOTEM -> {
                // If server sync removed the totem unexpectedly, don't blindly swap items back.
                if (!offhandTotem) {
                    state = State.IDLE;
                    swapSlot = -1;
                    safeTicks = 0;
                    return;
                }
                if (health >= recover) safeTicks++;
                else safeTicks = 0;
                // About 2 seconds of stable recovered health prevents combat damage flicker.
                if (safeTicks < 40) return;
                if (swapSlot >= 9 && swapSlot <= 44
                        && !player.inventoryMenu.getSlot(swapSlot).getItem().is(Items.TOTEM_OF_UNDYING)) {
                    client.gameMode.handleContainerInput(player.inventoryMenu.containerId, swapSlot, 40,
                            ContainerInput.SWAP, player);
                    state = State.WAIT_RESTORE_CONFIRM;
                    waitTicks = 30;
                } else {
                    // Can't safely identify the original item slot; keep the totem equipped.
                    safeTicks = 0;
                }
            }
            case WAIT_RESTORE_CONFIRM -> {
                if (!offhandTotem) {
                    state = State.IDLE;
                    swapSlot = -1;
                    safeTicks = 0;
                } else {
                    // The server may reject the swap. Keep the totem and wait; never spam retries.
                    state = State.USING_TOTEM;
                    safeTicks = 0;
                    waitTicks = 40;
                }
            }
        }
    }

    private AutoTotem() {}
}
