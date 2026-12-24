package com.ultravisuals;

import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Accepts teleport requests, but only from the nicknames the player wrote down. */
public final class AutoTpa {
    public static final String[] COMMANDS = {"tpaccept", "tpyes"};
    public static boolean enabled;
    public static int command;
    public static String friends = "";

    private static final Pattern REQUEST = Pattern.compile(
            "teleport|телепорт|/tpaccept|/tpyes|/tpac\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Map<String, Long> LAST = new HashMap<>();

    static boolean isFriend(String name) {
        for (String nick : friends.split("[,;\\s]+")) {
            if (nick.equalsIgnoreCase(name)) return true;
        }
        return false;
    }

    /** A message from the server (not signed player chat). */
    static void message(String raw) {
        if (!enabled || friends.isBlank()) return;
        String text = raw.replaceAll("§.", "");
        if (!REQUEST.matcher(text).find()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        for (String nick : friends.split("[,;\\s]+")) {
            if (!nick.matches("\\.?[A-Za-z0-9_]{2,16}")) continue;
            String n = "(?<![A-Za-z0-9_])" + Pattern.quote(nick) + "(?![A-Za-z0-9_])";
            if (!Pattern.compile(n, Pattern.CASE_INSENSITIVE).matcher(text).find()) continue;
            // "Nick: tp me" and "<Nick> ..." are chat, not a request.
            if (Pattern.compile(n + "\\s*[:>»]", Pattern.CASE_INSENSITIVE).matcher(text).find()) continue;
            long now = System.currentTimeMillis();
            String key = nick.toLowerCase(Locale.ROOT);
            if (now - LAST.getOrDefault(key, 0L) < 3000) return;
            LAST.put(key, now);
            // The nick in the command means a stranger's pending request is never accepted.
            client.player.connection.sendCommand(COMMANDS[command] + " " + nick);
            return;
        }
    }

    private AutoTpa() {
    }
}
