package com.ultravisuals;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Turns the anime totem resource pack on and off from the mod menu. */
final class TotemSkin {
    private static final String NAME = "Anime Totem.zip";
    /** The last value of the switch that was applied; null until the first time. */
    private static Boolean applied;

    static void tick(Minecraft client) {
        boolean wanted = Modules.AUTO_TOTEM.on("anime");
        // Wait until the menu is closed, because switching reloads the resources.
        if (client.player == null || client.gui.screen() != null || Boolean.valueOf(wanted).equals(applied)) return;
        applied = wanted;
        try {
            Path pack = FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve(NAME);
            try (InputStream in = TotemSkin.class.getResourceAsStream("/assets/ultravisuals/anime_totem.zip")) {
                if (in == null) return;
                Files.createDirectories(pack.getParent());
                if (!Files.exists(pack)) Files.copy(in, pack, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            return;
        }
        var packs = client.getResourcePackRepository();
        packs.reload();
        String id = "file/" + NAME;
        boolean changed = wanted ? packs.addPack(id) : packs.removePack(id);
        if (changed) client.options.updateResourcePacks(packs); // saves the choice and reloads
    }

    private TotemSkin() {
    }
}
