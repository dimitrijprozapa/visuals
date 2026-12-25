package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Tracks the offhand item across the emergency totem swap to prevent pearl/totem ping-pong. */
public final class AutoTotem {
    private enum State { IDLE, WAIT_EQUIP, PROTECTED, WAIT_RESTORE }
    private static State state = State.IDLE;
    private static int waitTicks;
    private static int safeTicks;
    private static int totemSlot = -1;
    private static ItemStack originalOffhand = ItemStack.EMPTY;

    static void tick(Minecraft client) {
        Player player = client.player;
        Module module = Modules.AUTO_TOTEM;
        if (!module.enabled || player == null || client.level == null || client.gameMode == null
                || client.isPaused() || client.gui.screen() != null) return;

        if (waitTicks > 0) { waitTicks--; return; }
        float hp = player.getHealth() + player.getAbsorptionAmount();
        float trigger = module.get("health");
        float recover = Math.min(20.0f, trigger + 8.0f);
        boolean offhandTotem = player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);

        switch (state) {
            case IDLE -> {
                if (offhandTotem || hp > trigger) return;
                originalOffhand = player.getOffhandItem().copy();
                totemSlot = findTotemSlot(player);
                if (totemSlot < 9 || totemSlot > 44) return;
                client.gameMode.handleContainerInput(player.inventoryMenu.containerId, totemSlot, 40,
                        ContainerInput.SWAP, player);
                state = State.WAIT_EQUIP;
                waitTicks = 8;
            }
            case WAIT_EQUIP -> {
                // Keep the emergency state latched; do not swap back just because the
                // inventory update arrived late or the health value briefly changed.
                if (offhandTotem) {
                    state = State.PROTECTED;
                    safeTicks = 0;
                } else if (hp <= trigger) {
                    // The server may update the offhand after movement/attack packet bursts.
                    // Keep waiting for authoritative inventory confirmation; never send a
                    // second SWAP from this state, which could reverse the first one.
                    waitTicks = 25;
                } else {
                    state = State.PROTECTED;
                    safeTicks = 0;
                }
            }
            case PROTECTED -> {
                // If the totem was consumed while HP is still dangerous, re-arm with a
                // newly found totem. Never restore the original item during low HP.
                if (hp < recover) {
                    safeTicks = 0;
                    // Re-equip only if the offhand is truly empty (totem was consumed).
                    // If the tracked original item is still there, the previous swap was
                    // not confirmed by the server: do not send another SWAP and ping-pong.
                    if (player.getOffhandItem().isEmpty()
                            || ItemStack.isSameItemSameComponents(player.getOffhandItem(), originalOffhand)) {
                        int slot = findTotemSlot(player);
                        if (slot >= 9 && slot <= 44) {
                            // Re-attempt only after the inventory confirms the totem is still
                            // available and the offhand is not already a totem.
                            client.gameMode.handleContainerInput(player.inventoryMenu.containerId, slot, 40,
                                    ContainerInput.SWAP, player);
                            totemSlot = slot;
                            state = State.WAIT_EQUIP;
                            waitTicks = 25;
                        }
                    }
                    return;
                }
                safeTicks++;
                if (safeTicks < 60) return;
                // Only restore when the offhand is empty or still has the emergency totem.
                // The original offhand stack was displaced into totemSlot by the first SWAP.
                if (totemSlot >= 9 && totemSlot <= 44
                        && (player.getOffhandItem().isEmpty() || offhandTotem)) {
                    ItemStack slotStack = player.inventoryMenu.getSlot(totemSlot).getItem();
                    if (!slotStack.is(Items.TOTEM_OF_UNDYING)
                            && (originalOffhand.isEmpty() || ItemStack.isSameItemSameComponents(slotStack, originalOffhand))) {
                        client.gameMode.handleContainerInput(player.inventoryMenu.containerId, totemSlot, 40,
                                ContainerInput.SWAP, player);
                        state = State.WAIT_RESTORE;
                        waitTicks = 12;
                    }
                }
            }
            case WAIT_RESTORE -> {
                // Reset only once the tracked original item is actually back in the offhand.
                if (ItemStack.isSameItemSameComponents(player.getOffhandItem(), originalOffhand)) {
                    state = State.IDLE;
                    totemSlot = -1;
                    originalOffhand = ItemStack.EMPTY;
                    safeTicks = 0;
                } else {
                    // Don't repeat a possibly delayed swap; retain the state and check later.
                    state = State.PROTECTED;
                    safeTicks = 0;
                    waitTicks = 25;
                }
            }
        }
    }

    private static int findTotemSlot(Player player) {
        for (int slot = 9; slot <= 44; slot++) {
            if (player.inventoryMenu.getSlot(slot).getItem().is(Items.TOTEM_OF_UNDYING)) return slot;
        }
        return -1;
    }

    private AutoTotem() {}
}
