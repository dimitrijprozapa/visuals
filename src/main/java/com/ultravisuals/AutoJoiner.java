package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ReallyWorld convenience joiner.
 * Connects to the public lobby, waits for the player to finish any manual login/check,
 * opens the lobby compass, and selects the requested Grief entry from the server menus.
 * It never enters passwords, handles captcha pages, or bypasses server checks.
 */
public final class AutoJoiner {
    private static final String HOST = "mc.reallyworld.me";
    private static final Pattern NUMBER_AFTER_GRIEF = Pattern.compile("(?:гриф[а-яё]*|grief[a-z]*)\\s*(?:№|#)?\\s*0*(\\d+)");
    private static final Pattern NUMBER_BEFORE_GRIEF = Pattern.compile("0*(\\d+)\\s*(?:гриф[а-яё]*|grief[a-z]*)");

    private enum Stage {
        IDLE,
        CONNECTING,
        WAIT_COMPASS,
        WAIT_FIRST_MENU,
        WAIT_GRIEF_LIST,
        DONE,
        FAILED
    }

    private static Stage stage = Stage.IDLE;
    private static int stageTicks;
    private static int lastMenuId = -1;
    private static String lastMenuFingerprint = "";
    private static boolean announcedWrongServer;

    public static void tick(Minecraft client) {
        Module module = Modules.AUTO_JOINER;
        if (!module.enabled || !Modules.premiumUnlocked || Modules.locked(module)) {
            reset();
            return;
        }

        if (stage == Stage.IDLE) {
            stageTicks = 0;
            if (client.player != null) {
                if (isReallyWorld(client)) {
                    stage = Stage.WAIT_COMPASS;
                    tell(client, Lang.t("AutoJoiner: очікую компас ReallyWorld…"));
                } else {
                    announceWrongServer(client);
                    return;
                }
            } else if (client.gui.screen() instanceof TitleScreen) {
                connect(client);
                return;
            } else {
                return; // Wait until the main menu is visible; never interrupt another screen.
            }
        }

        if (stage == Stage.DONE || stage == Stage.FAILED) return;
        stageTicks++;

        if (client.player == null) {
            if (stage == Stage.CONNECTING && stageTicks > 900) {
                fail(client, Lang.t("Не вдалося підключитися до ReallyWorld. Перевір версію Minecraft та адресу сервера."));
            }
            return;
        }

        if (!isReallyWorld(client)) {
            announceWrongServer(client);
            return;
        }
        if (stage == Stage.CONNECTING) {
            stage = Stage.WAIT_COMPASS;
            stageTicks = 0;
            tell(client, Lang.t("AutoJoiner: підключено до лобі. Якщо сервер просить /login або перевірку — заверши їх вручну."));
        }

        if (stage == Stage.WAIT_COMPASS) {
            // Do not inspect or click unrelated screens (for example, a login menu).
            // WAIT_FIRST_MENU is entered only after this module has used the lobby compass.
            if (client.gui.screen() != null) return;
            if (stageTicks > 1200) {
                fail(client, Lang.t("Не знайшов компас у лобі. Заверши вхід на сервері, потім вимкни й увімкни AutoJoiner."));
                return;
            }
            if (stageTicks % 20 == 0) openCompass(client);
            return;
        }

        if (stage == Stage.WAIT_FIRST_MENU) {
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?>)) {
                if (stageTicks > 240) fail(client, Lang.t("Меню вибору режиму ReallyWorld не відкрилося. Спробуй ще раз із лобі."));
                return;
            }
            processFirstMenu(client);
            return;
        }

        if (stage == Stage.WAIT_GRIEF_LIST) {
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?>)) {
                if (stageTicks > 300) fail(client, Lang.t("Список грифів не відкрився. Автовибір зупинено без додаткових дій."));
                return;
            }
            processGriefList(client);
        }
    }

    private static void connect(Minecraft client) {
        ServerData data = new ServerData("ReallyWorld", HOST, ServerData.Type.OTHER);
        ServerAddress address = ServerAddress.parseString(HOST);
        stage = Stage.CONNECTING;
        stageTicks = 0;
        lastMenuId = -1;
        lastMenuFingerprint = "";
        ConnectScreen.startConnecting(client.gui.screen(), client, address, data, false, null);
    }

    private static boolean isReallyWorld(Minecraft client) {
        ServerData server = client.getCurrentServer();
        if (server == null || server.ip == null) return false;
        String ip = server.ip.trim().toLowerCase(Locale.ROOT);
        return ip.equals(HOST) || ip.equals(HOST + ":25565");
    }

    private static void openCompass(Minecraft client) {
        if (client.player == null || client.gameMode == null) return;
        var inventory = client.player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (!inventory.getItem(i).is(Items.COMPASS)) continue;
            inventory.setSelectedSlot(i);
            client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
            stage = Stage.WAIT_FIRST_MENU;
            stageTicks = 0;
            return;
        }
    }

    private static void processFirstMenu(Minecraft client) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) client.gui.screen();
        AbstractContainerMenu menu = client.player.containerMenu;
        if (menu.containerId == 0) return;
        String title = normalize(screen.getTitle().getString());
        String fingerprint = fingerprint(menu, title);
        int visibleSlots = serverMenuSlotCount(menu);
        if (menu.containerId == lastMenuId && fingerprint.equals(lastMenuFingerprint)) return;

        int wanted = Math.round(Modules.AUTO_JOINER.get("grief"));
        for (int slotIndex = 0; slotIndex < visibleSlots; slotIndex++) {
            Slot slot = menu.slots.get(slotIndex);
            if (slot == null || slot.getItem().isEmpty()) continue;
            String label = normalize(slot.getItem().getHoverName().getString());
            if (!containsGrief(label)) continue;

            Integer number = griefNumber(label);
            if (number != null) {
                if (number != wanted) continue;
                click(client, menu, slot);
                finish(client, wanted);
                return;
            }

            // A generic "Griefer Survival" menu entry leads to the numbered Grief list.
            click(client, menu, slot);
            lastMenuId = menu.containerId;
            lastMenuFingerprint = fingerprint;
            stage = Stage.WAIT_GRIEF_LIST;
            stageTicks = 0;
            return;
        }

        // Some selector menus have the Grief word in their title and show only numbered icons.
        if (containsGrief(title)) {
            for (int slotIndex = 0; slotIndex < visibleSlots; slotIndex++) {
                Slot slot = menu.slots.get(slotIndex);
                if (slot == null || slot.getItem().isEmpty()) continue;
                String label = normalize(slot.getItem().getHoverName().getString());
                if (isBareNumber(label, wanted)) {
                    click(client, menu, slot);
                    finish(client, wanted);
                    return;
                }
            }
        }

        if (stageTicks > 240) fail(client, Lang.t("Не знайшов пункт «Гриф» у меню ReallyWorld. Перевір меню вручну; номер грифа можна змінити в налаштуваннях."));
    }

    private static void processGriefList(Minecraft client) {
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) client.gui.screen();
        AbstractContainerMenu menu = client.player.containerMenu;
        if (menu.containerId == 0) return;
        String title = normalize(screen.getTitle().getString());
        String fingerprint = fingerprint(menu, title);
        if (menu.containerId == lastMenuId && fingerprint.equals(lastMenuFingerprint)) return;
        int visibleSlots = serverMenuSlotCount(menu);

        int wanted = Math.round(Modules.AUTO_JOINER.get("grief"));
        for (int slotIndex = 0; slotIndex < visibleSlots; slotIndex++) {
            Slot slot = menu.slots.get(slotIndex);
            if (slot == null || slot.getItem().isEmpty()) continue;
            String label = normalize(slot.getItem().getHoverName().getString());
            Integer number = griefNumber(label);
            if (number != null && number == wanted) {
                click(client, menu, slot);
                finish(client, wanted);
                return;
            }
            if (containsGrief(title) && isBareNumber(label, wanted)) {
                click(client, menu, slot);
                finish(client, wanted);
                return;
            }
        }

        if (stageTicks > 300) fail(client, Lang.t("Не знайшов гриф №") + wanted + Lang.t(" у списку. Нічого іншого не вибирав."));
    }

    private static void click(Minecraft client, AbstractContainerMenu menu, Slot slot) {
        if (client.gameMode != null && client.player != null) {
            client.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.PICKUP, client.player);
        }
    }

    private static boolean containsGrief(String text) {
        return text.contains("гриф") || text.contains("grief");
    }

    private static Integer griefNumber(String text) {
        Matcher after = NUMBER_AFTER_GRIEF.matcher(text);
        if (after.find()) return safeNumber(after.group(1));
        Matcher before = NUMBER_BEFORE_GRIEF.matcher(text);
        if (before.find()) return safeNumber(before.group(1));
        return null;
    }

    private static Integer safeNumber(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean isBareNumber(String text, int wanted) {
        return text.matches("(?:№|#)?\\s*0*" + wanted + "(?:\\s*(?:сервер|server))?");
    }

    private static String normalize(String text) {
        return text.replaceAll("(?i)§[0-9A-FK-OR]", "")
                .replace('\u00a0', ' ')
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();
    }

    /** Most server selector menus append the player's 36 inventory slots after their own items. */
    private static int serverMenuSlotCount(AbstractContainerMenu menu) {
        int containerSlots = menu.slots.size() - 36;
        return containerSlots > 0 ? containerSlots : menu.slots.size();
    }

    private static String fingerprint(AbstractContainerMenu menu, String title) {
        StringBuilder result = new StringBuilder(title).append('|').append(menu.slots.size());
        for (Slot slot : menu.slots) {
            if (slot == null || slot.getItem().isEmpty()) result.append("||");
            else result.append('|').append(normalize(slot.getItem().getHoverName().getString()));
        }
        return result.toString();
    }

    private static void finish(Minecraft client, int grief) {
        stage = Stage.DONE;
        stageTicks = 0;
        tell(client, Lang.t("AutoJoiner: надіслав вибір грифа №") + grief + Lang.t(". Очікую перехід сервера."));
    }

    private static void fail(Minecraft client, String message) {
        stage = Stage.FAILED;
        tell(client, Lang.t("AutoJoiner:") + " " + message);
    }

    private static void tell(Minecraft client, String message) {
        if (client.player != null) client.player.displayClientMessage(Component.literal(message), false);
        else UltraVisuals.LOG.info(message);
    }

    private static void announceWrongServer(Minecraft client) {
        if (announcedWrongServer) return;
        announcedWrongServer = true;
        tell(client, Lang.t("AutoJoiner працює з головного меню або в лобі ReallyWorld (mc.reallyworld.me)."));
    }

    private static void reset() {
        stage = Stage.IDLE;
        stageTicks = 0;
        lastMenuId = -1;
        lastMenuFingerprint = "";
        announcedWrongServer = false;
    }

    private AutoJoiner() {
    }
}
