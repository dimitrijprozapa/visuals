package com.ultravisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Entry {
        boolean enabled;
        int key = -1;
        int hudX, hudY;
        Map<String, Float> values = new LinkedHashMap<>();
    }

    private static final class Data {
        boolean premium;
        int language, tpaCommand;
        boolean autoTpa;
        String friends = "";
        List<QuickCommands.Command> commands;
        Map<String, Entry> modules = new LinkedHashMap<>();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ultravisuals.json");
    }

    public static void load() {
        read(file(), true);
    }

    static boolean loadProfile(Path path) {
        if (!read(path, false)) return false;
        save(); // the loaded settings become the current ones
        return true;
    }

    private static boolean read(Path path, boolean startup) {
        try {
            if (!Files.exists(path)) return false;
            Data data = GSON.fromJson(Files.readString(path), Data.class);
            if (data == null || data.modules == null) return false;
            // Only the automatic config remembers whether premium was unlocked.
            if (startup) {
                Modules.premiumUnlocked = data.premium;
                Lang.current = Math.floorMod(data.language, Lang.NAMES.length);
                AutoTpa.command = Math.floorMod(data.tpaCommand, AutoTpa.COMMANDS.length);
                AutoTpa.enabled = data.autoTpa;
                AutoTpa.friends = data.friends == null ? "" : data.friends;
                QuickCommands.restore(data.commands);
            }
            for (Module m : Modules.ALL) {
                Entry e = data.modules.get(m.id);
                // Migrate the old KillAura options that used to live inside AutoCrit.
                if (e == null && m == Modules.KILLAURA) {
                    Entry legacy = data.modules.get("auto_crit");
                    if (legacy != null && legacy.values != null) {
                        e = new Entry();
                        e.enabled = legacy.values.getOrDefault("killaura", 0f) > 0.5f;
                        e.values.put("range", legacy.values.getOrDefault("aura_range", 3.0f));
                        e.values.put("players", legacy.values.getOrDefault("aura_players", 1.0f));
                        e.values.put("mobs", legacy.values.getOrDefault("aura_mobs", 0.0f));
                    }
                }
                if (e == null) continue;
                m.enabled = e.enabled;
                m.key = e.key;
                m.hudX = e.hudX;
                m.hudY = e.hudY;
                if (e.values == null) continue;
                e.values.forEach((k, v) -> {
                    Module.Setting s = m.settings.get(k);
                    if (s != null && v != null) s.set(v);
                });
            }
            return true;
        } catch (IOException | RuntimeException ex) {
            UltraVisuals.LOG.warn("Cannot read config " + path, ex);
            return false;
        } finally {
            // Locked features never run, whatever the defaults or an old config say.
            for (Module m : Modules.ALL) {
                if (Modules.locked(m)) m.enabled = false;
            }
        }
    }

    public static void save() {
        write(file());
    }

    static boolean write(Path path) {
        Data data = new Data();
        data.premium = Modules.premiumUnlocked;
        data.language = Lang.current;
        data.tpaCommand = AutoTpa.command;
        data.autoTpa = AutoTpa.enabled;
        data.friends = AutoTpa.friends;
        data.commands = QuickCommands.LIST;
        for (Module m : Modules.ALL) {
            Entry e = new Entry();
            e.enabled = m.enabled;
            e.key = m.key;
            e.hudX = m.hudX;
            e.hudY = m.hudY;
            m.settings.forEach((k, s) -> e.values.put(k, s.value));
            data.modules.put(m.id, e);
        }
        try {
            Files.writeString(path, GSON.toJson(data));
            return true;
        } catch (IOException ex) {
            UltraVisuals.LOG.warn("Cannot save config " + path, ex);
            return false;
        }
    }
}
