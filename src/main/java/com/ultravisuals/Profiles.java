package com.ultravisuals;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Configs saved under names chosen by the player, one file for each. */
public final class Profiles {
    static final int MAX_NAME = 32;

    private static Path folder() {
        return FabricLoader.getInstance().getConfigDir().resolve("ultravisuals-configs");
    }

    /** Only letters, digits, spaces, "-" and "_", so a name can never leave the folder. */
    static String clean(String name) {
        String safe = name.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        return safe.length() > MAX_NAME ? safe.substring(0, MAX_NAME).trim() : safe;
    }

    private static Path file(String name) {
        return folder().resolve(clean(name) + ".json");
    }

    static boolean exists(String name) {
        return !clean(name).isEmpty() && Files.exists(file(name));
    }

    static List<String> names() {
        List<String> out = new ArrayList<>();
        if (!Files.isDirectory(folder())) return out;
        try (Stream<Path> files = Files.list(folder())) {
            files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5))
                    .filter(n -> n.equals(clean(n)))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(out::add);
        } catch (IOException ex) {
            UltraVisuals.LOG.warn("Cannot list configs", ex);
        }
        return out;
    }

    static boolean save(String name) {
        if (clean(name).isEmpty()) return report(false, Lang.t("Напишіть назву конфігу"));
        boolean ok = false;
        try {
            Files.createDirectories(folder());
            ok = Config.write(file(name));
        } catch (IOException ex) {
            UltraVisuals.LOG.warn("Cannot save config " + name, ex);
        }
        return report(ok, ok ? Lang.t("Збережено: ") + clean(name) : Lang.t("Не вдалося зберегти"));
    }

    static boolean load(String name) {
        boolean ok = exists(name) && Config.loadProfile(file(name));
        return report(ok, ok ? Lang.t("Завантажено: ") + clean(name) : Lang.t("Немає такого конфігу або файл пошкоджений"));
    }

    static boolean delete(String name) {
        boolean ok = false;
        try {
            ok = !clean(name).isEmpty() && Files.deleteIfExists(file(name));
        } catch (IOException ex) {
            UltraVisuals.LOG.warn("Cannot delete config " + name, ex);
        }
        return report(ok, ok ? Lang.t("Видалено: ") + clean(name) : Lang.t("Не вдалося видалити"));
    }

    private static boolean report(boolean ok, String text) {
        Combat.announce(text, ok ? 0xFF6CFF9A : 0xFFFF6C7A);
        return ok;
    }

    /** Chat commands ".cfg ...". True if the message was one, so it must not be sent. */
    static boolean chat(String message) {
        String[] parts = message.trim().split("\\s+", 3);
        if (!parts[0].equalsIgnoreCase(".cfg")) return false;
        String action = parts.length > 1 ? parts[1].toLowerCase(java.util.Locale.ROOT) : "";
        String name = parts.length > 2 ? parts[2] : "";
        switch (action) {
            case "save" -> save(name);
            case "load" -> load(name);
            case "delete" -> delete(name);
            case "list" -> {
                List<String> all = names();
                report(true, all.isEmpty() ? Lang.t("Конфігів ще немає") : Lang.t("Конфіги: ") + String.join(", ", all));
            }
            default -> report(false, Lang.t(".cfg save | load | delete <назва>, .cfg list"));
        }
        return true;
    }

    private Profiles() {
    }
}
