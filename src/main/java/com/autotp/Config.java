package com.autotp;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Config {
    private static final class Data {
        boolean enabled;
        int command;
        String friends = "";
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("autotp.json");
    }

    static void load() {
        try {
            if (!Files.exists(file())) return;
            Data d = new Gson().fromJson(Files.readString(file()), Data.class);
            if (d == null) return;
            AutoTpa.enabled = d.enabled;
            AutoTpa.command = Math.floorMod(d.command, AutoTpa.COMMANDS.length);
            AutoTpa.friends = d.friends == null ? "" : d.friends;
        } catch (IOException | RuntimeException ex) {
            System.err.println("AutoTP: cannot read config: " + ex);
        }
    }

    static void save() {
        Data d = new Data();
        d.enabled = AutoTpa.enabled;
        d.command = AutoTpa.command;
        d.friends = AutoTpa.friends;
        try {
            Files.writeString(file(), new Gson().toJson(d));
        } catch (IOException ex) {
            System.err.println("AutoTP: cannot save config: " + ex);
        }
    }
}
