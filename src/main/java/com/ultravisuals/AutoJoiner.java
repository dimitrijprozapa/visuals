package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
 * ReallyWorld lobby join helper.
 * Starts from the lobby, opens the compass selector, and repeatedly clicks only the
 * configured Grief entry using normal container input. It does not send raw packets,
 * enter passwords, solve captchas, or bypass rank/access checks.
 */
public final class AutoJoiner {
    // Official ReallyWorld primary address and published TCPShield alternative.
    private static final String[] REALLYWORLD_HOSTS = {
            "mc.reallyworld.me",
            "tcpshield.reallyworld.me"
    };
    private static final Pattern NUMBER_AFTER_GRIEF = Pattern.compile("(?:гриф[а-яё]*|grief[a-z]*)\\s*(?:№|#)?\\s*0*(\\d+)");
    private static final Pattern NUMBER_BEFORE_GRIEF = Pattern.compile("0*(\\d+)\\s*(?:гриф[а-яё]*|grief[a-z]*)");

    private enum Stage {
        IDLE,
        WAIT_COMPASS,
        WAIT_FIRST_MENU,
        WAIT_GRIEF_LIST,
        WAIT_JOIN_RESULT,
        RETRY_WAIT,
        DONE,
        FAILED
    }

    private enum JoinResult { NONE, SERVER_FULL, RANK_REQUIRED }

    // Repeats ordinary menu clicks at up to 10 clicks per second.
    // It never sends handcrafted packets or clicks any other server-menu item.
    private static final int JOIN_CLICK_INTERVAL_TICKS = 2;
    private static final int MENU_REOPEN_DELAY_TICKS = 40; // 2 seconds if a failed click closes the menu
    private static final int RETRY_DELAY_TICKS = 10; // short pause after an explicit "server full" response

    private static Stage stage = Stage.IDLE;
    private static int stageTicks;
    private static int lastMenuId = -1;
    private static net.minecraft.client.multiplayer.ClientLevel joinStartLevel;
    private static String joinStartDimension = "";
    private static String lastMenuFingerprint = "";
    private static boolean announcedWrongServer;
    private static volatile JoinResult pendingJoinResult = JoinResult.NONE;
    private static int joinAttempts;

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
            } else {
                announceWrongServer(client);
                return; // AutoJoiner is intentionally started from the ReallyWorld lobby only.
            }
        }

        if (stage == Stage.DONE || stage == Stage.FAILED) return;
        stageTicks++;

        // Server feedback is handled on the client tick, not in the packet callback.
        JoinResult result = pendingJoinResult;
        if (stage == Stage.WAIT_JOIN_RESULT && result != JoinResult.NONE) {
            pendingJoinResult = JoinResult.NONE;
            if (result == JoinResult.RANK_REQUIRED) {
                fail(client, Lang.t("Сервер прямо повідомив, що цей гриф доступний лише з окремим рангом. AutoJoiner зупинено."));
                return;
            }
            // If the selector is still open, keep clicking the same selected Grief.
            // If the server closed it, reopen the compass and navigate to that same number.
            if (!(client.gui.screen() instanceof AbstractContainerScreen<?>)) {
                scheduleRetry(client);
                return;
            }
        }

        // A backend transfer normally replaces the ClientLevel. That is our success signal;
        // merely closing the selector is not treated as success because full servers can do that too.
        if (stage == Stage.WAIT_JOIN_RESULT && client.level != null && joinStartLevel != null
                && (client.level != joinStartLevel
                || !String.valueOf(client.level.dimension()).equals(joinStartDimension))) {
            stage = Stage.DONE;
            tell(client, Lang.t("AutoJoiner: схоже, перехід на вибраний гриф виконано."));
            return;
        }

        if (client.player == null) {
            if (stage == Stage.RETRY_WAIT && stageTicks > RETRY_DELAY_TICKS + 300) {
                fail(client, Lang.t("Після відмови сервера гравець від'єднався. Повторну спробу зупинено."));
            }
            return;
        }

        if (!isReallyWorld(client)) {
            announceWrongServer(client);
            return;
        }
        if (stage == Stage.RETRY_WAIT) {
            if (stageTicks < RETRY_DELAY_TICKS) return;
            if (client.gui.screen() instanceof AbstractContainerScreen<?>) {
                client.gui.setScreen(null);
            } else if (client.gui.screen() != null) {
                return; // Never take over chat, settings, or another player's open screen.
            }
            stage = Stage.WAIT_COMPASS;
            stageTicks = 0;
            tell(client, Lang.t("AutoJoiner: повторно відкриваю меню тільки для грифа №")
                    + Math.round(Modules.AUTO_JOINER.get("grief")) + Lang.t("…"));
            return;
        }

        if (stage == Stage.WAIT_JOIN_RESULT) {
            if (client.gui.screen() instanceof AbstractContainerScreen<?>) {
                // Spam only the exact configured Grief entry through the normal container-click API.
                // Never click a guessed slot or send handcrafted server packets.
                if (stageTicks % JOIN_CLICK_INTERVAL_TICKS == 0) {
                    clickConfiguredGriefInOpenMenu(client);
                }
            } else if (client.gui.screen() == null && stageTicks >= MENU_REOPEN_DELAY_TICKS) {
                // Some menu plugins close the selector after every failed attempt. Return to the
                // lobby compass, reopen the selector, and choose the same configured Grief again.
                stage = Stage.WAIT_COMPASS;
                stageTicks = 0;
                lastMenuId = -1;
                lastMenuFingerprint = "";
                tell(client, Lang.t("AutoJoiner: меню закрилося без переходу. Повторюю вибір грифа №")
                        + Math.round(Modules.AUTO_JOINER.get("grief")) + Lang.t("…"));
            }
            return;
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

    private static boolean isReallyWorld(Minecraft client) {
        ServerData server = client.getCurrentServer();
        if (server == null || server.ip == null) return false;

        String address = server.ip.trim().toLowerCase(Locale.ROOT);
        // ServerData.ip may include an explicit port. Compare the host only,
        // while keeping the accepted domains restricted to ReallyWorld's
        // published addresses.
        int firstColon = address.indexOf(':');
        int lastColon = address.lastIndexOf(':');
        if (firstColon >= 0 && firstColon == lastColon) {
            address = address.substring(0, lastColon);
        }
        while (address.endsWith(".")) {
            address = address.substring(0, address.length() - 1);
        }

        for (String host : REALLYWORLD_HOSTS) {
            if (address.equals(host)) return true;
        }
        return false;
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
                waitForJoinResult(client, wanted);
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
                    waitForJoinResult(client, wanted);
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
                waitForJoinResult(client, wanted);
                return;
            }
            if (containsGrief(title) && isBareNumber(label, wanted)) {
                click(client, menu, slot);
                waitForJoinResult(client, wanted);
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

    private static void waitForJoinResult(Minecraft client, int grief) {
        stage = Stage.WAIT_JOIN_RESULT;
        stageTicks = 0;
        pendingJoinResult = JoinResult.NONE;
        joinAttempts++;
        joinStartLevel = client.level;
        joinStartDimension = client.level == null ? "" : String.valueOf(client.level.dimension());
        tell(client, Lang.t("AutoJoiner: перша спроба входу на гриф №") + grief
                + Lang.t(". Якщо меню залишиться відкритим, повторюватиму натискання на цей самий пункт."));
    }

    /** Called for normal server/game messages. It only reacts to explicit full-server or rank-denial feedback. */
    public static void message(String message) {
        if (stage != Stage.WAIT_JOIN_RESULT || message == null || message.isBlank()) return;
        String text = normalize(message);
        if (isRankRestriction(text)) {
            pendingJoinResult = JoinResult.RANK_REQUIRED;
        } else if (isServerFull(text)) {
            pendingJoinResult = JoinResult.SERVER_FULL;
        }
    }

    private static boolean isServerFull(String text) {
        return text.contains("переполн")
                || text.contains("сервер заполнен")
                || text.contains("заполнен")
                || text.contains("заповнен")
                || text.contains("максимальное количество игроков")
                || text.contains("max players")
                || text.contains("нет свободных мест")
                || text.contains("нет свободных слотов")
                || text.contains("все места заняты")
                || text.contains("мест нет")
                || text.contains("нет мест")
                || text.contains("слотов нет")
                || text.contains("лимит игроков")
                || text.contains("слишком много игроков")
                || text.contains("сервер занят")
                || text.contains("server is full")
                || text.contains("server full")
                || text.contains("no free slots")
                || text.contains("no available slots")
                || text.contains("too many players")
                || text.contains("try again later")
                || text.contains("сервер переповнен")
                || text.contains("немає вільних місць")
                || text.contains("немає місць")
                || text.contains("усі місця зайняті")
                || text.contains("ліміт гравців")
                || text.contains("забагато гравців")
                || text.contains("сервер зайнятий");
    }

    private static boolean isRankRestriction(String text) {
        // Do not stop merely because the message mentions Emperor/Imperator priority.
        // Lower-ranked users may still enter when the server accepts a normal lobby click.
        return text.contains("requires emperor rank")
                || text.contains("rank required")
                || text.contains("требуется ранг для входа")
                || text.contains("требуется привилегия для входа")
                || text.contains("нужна привилегия для входа")
                || text.contains("доступ только для обладателей")
                || text.contains("доступ только для игроков с рангом")
                || text.contains("недостаточно прав")
                || text.contains("доступ запрещен")
                || text.contains("недостатньо прав")
                || text.contains("доступ заборонено");
    }

    /** Re-clicks only the visible menu entry that exactly matches the configured Grief number. */
    private static void clickConfiguredGriefInOpenMenu(Minecraft client) {
        if (client.player == null || client.gameMode == null
                || !(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
        AbstractContainerMenu menu = client.player.containerMenu;
        if (menu.containerId == 0) return;

        int wanted = Math.round(Modules.AUTO_JOINER.get("grief"));
        String title = normalize(screen.getTitle().getString());
        int visibleSlots = serverMenuSlotCount(menu);
        for (int slotIndex = 0; slotIndex < visibleSlots; slotIndex++) {
            Slot slot = menu.slots.get(slotIndex);
            if (slot == null || slot.getItem().isEmpty()) continue;
            String label = normalize(slot.getItem().getHoverName().getString());
            Integer number = griefNumber(label);
            boolean exactNamedGrief = number != null && number == wanted;
            boolean exactNumberInGriefMenu = containsGrief(title) && isBareNumber(label, wanted);
            if (exactNamedGrief || exactNumberInGriefMenu) {
                click(client, menu, slot);
                return;
            }
        }
    }

    private static void scheduleRetry(Minecraft client) {
        stage = Stage.RETRY_WAIT;
        stageTicks = 0;
        lastMenuId = -1;
        lastMenuFingerprint = "";
        if (client.gui.screen() instanceof AbstractContainerScreen<?>) {
            client.gui.setScreen(null);
        }
        tell(client, Lang.t("AutoJoiner: сервер не прийняв спробу; повторюю вибір того самого грифа."));
    }

    private static void fail(Minecraft client, String message) {
        stage = Stage.FAILED;
        tell(client, Lang.t("AutoJoiner:") + " " + message);
    }

    private static void tell(Minecraft client, String message) {
        if (client.player != null) client.player.sendSystemMessage(Component.literal(message));
        else UltraVisuals.LOG.info(message);
    }

    private static void announceWrongServer(Minecraft client) {
        if (announcedWrongServer) return;
        announcedWrongServer = true;
        tell(client, Lang.t("AutoJoiner потрібно вмикати вже в лобі ReallyWorld (mc.reallyworld.me / tcpshield.reallyworld.me)."));
    }

    private static void reset() {
        stage = Stage.IDLE;
        stageTicks = 0;
        lastMenuId = -1;
        lastMenuFingerprint = "";
        announcedWrongServer = false;
        pendingJoinResult = JoinResult.NONE;
        joinAttempts = 0;
        joinStartLevel = null;
        joinStartDimension = "";
    }

    private AutoJoiner() {
    }
}
