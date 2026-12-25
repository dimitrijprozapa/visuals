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
    private static int swapSlot = -1;\n    private static int failedSwapCooldown;

    static void tick(Minecraft client) {
        Player player = client.player;
        Module module = Modules.AUTO_TOTEM;
        if (!module.enabled || player == null || client.level == null || client.gameMode == null
                || client.isPaused() || client.gui.screen() != null) {
            // Keep the state when temporarily paused/UI is open; do not forget an in-progress swap.
            return;
        }

        if (failedSwapCooldown > 0) failedSwapCooldown--;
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
                if (offhandTotem || health > trigger || failedSwapCooldown > 0) return;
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
                    // Never resend the same SWAP: if the first click was delayed or rejected,
                    // a second SWAP can undo it and cause offhand/inventory ping-pong.
                    // Back off for a while, then allow a fresh single attempt.
                    state = State.IDLE;
                    swapSlot = -1;
                    safeTicks = 0;
                    failedSwapCooldown = 100;
                }
            }
            case USING_TOTEM -> {
                // Totem may be consumed by the server and the offhand becomes empty.
                // Stay in this state instead of returning to IDLE and swapping another
                // totem over the user's original offhand item during the same fight.
                if (health >= recover) safeTicks++;
                else safeTicks = 0;
                if (safeTicks < 40) return;

                // Restore the item that was displaced when the emergency totem was equipped.
                // If the totem is still in offhand, SWAP returns the original item to offhand
                // and places the totem back in its original inventory slot. If it was consumed,
                // the empty offhand receives the saved original item from that slot.
                if (swapSlot >= 9 && swapSlot <= 44) {
                    var savedSlotItem = player.inventoryMenu.getSlot(swapSlot).getItem();
                    if (!savedSlotItem.is(Items.TOTEM_OF_UNDYING)
                            && (player.getOffhandItem().isEmpty() || offhandTotem)) {
                        client.gameMode.handleContainerInput(player.inventoryMenu.containerId, swapSlot, 40,
                                ContainerInput.SWAP, player);
                        state = State.WAIT_RESTORE_CONFIRM;
                        waitTicks = 30;
                    } else {
                        // Keep the state latched while the slot/offhand is ambiguous.
                        safeTicks = 0;
                    }
                } else {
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
