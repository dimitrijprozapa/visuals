package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.UUID;

/** Puts a totem into the off hand. Works only in a private singleplayer world. */
public final class AutoTotem {
    private static int waited;

    static void tick(Minecraft client) {
        if (!Modules.AUTO_TOTEM.enabled || client.player == null || client.isPaused()
                || !Targets.throughWalls(client) || !wanted(client.player)) {
            waited = 0;
            return;
        }
        if (++waited < (int) Modules.AUTO_TOTEM.get("delay")) return;
        waited = 0;
        IntegratedServer server = client.getSingleplayerServer();
        UUID id = client.player.getUUID();
        // The inventory is changed on the world's own thread.
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || !player.isAlive() || !wanted(player)) return;
            Inventory inventory = player.getInventory();
            // Slots 0-8 are the hotbar.
            int first = Modules.AUTO_TOTEM.on("hotbar") ? 0 : 9;
            for (int slot = first; slot < 36; slot++) {
                if (!inventory.getItem(slot).is(Items.TOTEM_OF_UNDYING)) continue;
                ItemStack totem = inventory.removeItemNoUpdate(slot);
                ItemStack old = player.getOffhandItem();
                player.setItemInHand(InteractionHand.OFF_HAND, totem);
                if (!old.isEmpty()) inventory.setItem(slot, old); // swap the previous item back
                return;
            }
        });
    }

    /** Whether the off hand should get a totem now, according to the settings. */
    private static boolean wanted(Player player) {
        Module m = Modules.AUTO_TOTEM;
        ItemStack held = player.getOffhandItem();
        if (held.is(Items.TOTEM_OF_UNDYING) || (!held.isEmpty() && !m.on("replace"))) return false;
        float limit = m.get("health");
        return limit >= 19.5f || player.getHealth() + player.getAbsorptionAmount() <= limit;
    }

    private AutoTotem() {
    }
}
