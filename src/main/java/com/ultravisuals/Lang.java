package com.ultravisuals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Interface language. The Ukrainian text in the code is the lookup key. */
public final class Lang {
    public static final String[] NAMES = {"Українська", "English", "Русский"};
    public static int current;
    private static final Map<String, String[]> TABLE = new HashMap<>();

    static {
        try (InputStream in = Lang.class.getResourceAsStream("/assets/ultravisuals/translations.tsv")) {
            if (in != null) {
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                    String[] p = line.split("\t");
                    if (p.length == 3) TABLE.put(p[0].strip(), new String[]{p[1].strip(), p[2].strip()});
                }
            }
        } catch (IOException ex) {
            UltraVisuals.LOG.warn("Cannot read translations", ex);
        }
    }

    public static String t(String text) {
        String[] found = current == 0 ? null : TABLE.get(text.strip());
        if (found == null) return text;
        // Keeps the spaces around fragments such as ": on".
        return text.replace(text.strip(), found[current - 1]);
    }

    private Lang() {
    }
}
