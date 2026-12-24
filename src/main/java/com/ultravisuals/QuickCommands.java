package com.ultravisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Server commands such as /spawn and /home sent by one key press. */
public final class QuickCommands {
    public static final class Command {
        String text = "";
        int key = -1;

        Command() { // used by Gson, keeps key = -1 when it is missing
        }

        Command(String text) {
            this.text = text;
        }
    }

    static final int MAX = 10;
    static final List<Command> LIST = new ArrayList<>(List.of(
            new Command("/spawn"), new Command("/home"), new Command("/back"), new Command("/rtp")));
    private static final Set<Command> HELD = new HashSet<>();
    private static long lastSent;

    static void restore(List<Command> saved) {
        if (saved == null) return; // an older config: keep the examples
        LIST.clear();
        for (Command c : saved) {
            if (c != null && c.text != null && LIST.size() < MAX) LIST.add(c);
        }
    }

    static void tick(Minecraft client) {
        for (Command c : LIST) {
            boolean down = c.key >= 0 && InputConstants.isKeyDown(client.getWindow(), c.key);
            if (!down) {
                HELD.remove(c);
            } else if (HELD.add(c)) {
                send(client, c.text);
            }
        }
    }

    private static void send(Minecraft client, String text) {
        if (!Modules.premiumUnlocked || client.player == null || client.gui.screen() != null) return;
        String command = text.strip();
        while (command.startsWith("/")) command = command.substring(1);
        long now = System.currentTimeMillis();
        // A short pause protects from a kick for spam.
        if (command.isEmpty() || now - lastSent < 500) return;
        lastSent = now;
        client.player.connection.sendCommand(command);
    }

    private QuickCommands() {
    }
}
