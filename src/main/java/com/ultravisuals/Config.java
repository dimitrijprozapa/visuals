package com.ultravisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Entry {
        boolean enabled;
        int key = -1;
        Map<String, Float> values = new LinkedHashMap<>();
    }

    private static final class Data {
        Map<String, Entry> modules = new LinkedHashMap<>();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ultravisuals.json");
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try {
            Data data = GSON.fromJson(Files.readString(file()), Data.class);
            if (data == null || data.modules == null) return;
            for (Module m : Modules.ALL) {
                Entry e = data.modules.get(m.id);
                if (e == null) continue;
                m.enabled = e.enabled;
                m.key = e.key;
                if (e.values == null) continue;
                e.values.forEach((k, v) -> {
                    Module.Setting s = m.settings.get(k);
                    if (s != null && v != null) s.set(v);
                });
            }
        } catch (IOException | RuntimeException ex) {
            UltraVisuals.LOG.warn("Cannot read config, using defaults", ex);
        }
    }

    public static void save() {
        Data data = new Data();
        for (Module m : Modules.ALL) {
            Entry e = new Entry();
            e.enabled = m.enabled;
            e.key = m.key;
            m.settings.forEach((k, s) -> e.values.put(k, s.value));
            data.modules.put(m.id, e);
        }
        try {
            Files.writeString(file(), GSON.toJson(data));
        } catch (IOException ex) {
            UltraVisuals.LOG.warn("Cannot save config", ex);
        }
    }
}
