package com.ultravisuals;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MenuScreen extends Screen {
    private static final int W = 420, H = 250, ROW = 19;
    private static String category = Modules.CATEGORIES[0];

    private final Map<Module, Float> knobs = new HashMap<>();
    private final long opened = System.nanoTime();
    private static final String PROMO = "?!mine!?";
    private EditBox search, promo;
    private boolean asking, wrongCode;
    private String unlockDestination = Modules.PREMIUM;
    private String query = "";
    private Module selected, binding;
    private Module.Setting dragging;
    private int left, top, listScroll, settingScroll;

    private Screen parent; // the screen to return to, null in game

    public MenuScreen(Screen parent) {
        this();
        this.parent = parent;
    }

    @Override
    public void onClose() {
        net.minecraft.client.Minecraft.getInstance().gui.setScreen(parent);
    }

    public MenuScreen() {
        super(Component.literal("UltraVisuals"));
        // Every visit to the premium tab goes through its window again.
        if (isKillAuraCategory(category)) category = Modules.PREMIUM;
        if (category.equals(Modules.PREMIUM)) category = Modules.CATEGORIES[0];
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        search = new EditBox(font, left + 96, top + 8, 150, 16, Component.literal(Lang.t("Пошук")));
        search.setValue(query);
        search.setHint(Component.literal(Lang.t("Пошук...")));
        search.setResponder(s -> {
            query = s;
            listScroll = 0;
        });
        addRenderableWidget(search);

        String typed = promo == null ? "" : promo.getValue();
        promo = new EditBox(font, width / 2 - 80, height / 2 - 8, 160, 18, Component.literal(Lang.t("Промокод")));
        promo.setMaxLength(32);
        promo.setValue(typed);
        promo.setHint(Component.literal(Lang.t("Введіть промокод...")));
        promo.setResponder(s -> wrongCode = false);
        addRenderableWidget(promo);
        ask(asking);
    }

    /** Shows or hides the promo code window. */
    private void ask(boolean show) {
        asking = show;
        wrongCode = false;
        dragging = null;
        binding = null;
        // The window always looks the same; once unlocked, the field may simply stay empty.
        promo.visible = show;
        search.visible = !show;
        search.setFocused(false);
        promo.setFocused(show);
        setFocused(show ? promo : null);
        if (!show) promo.setValue("");
    }

    private void redeem() {
        if (!Modules.premiumUnlocked && !promo.getValue().trim().equals(PROMO)) {
            wrongCode = true;
            return;
        }
        Modules.premiumUnlocked = true;
        Config.save();
        ask(false);
        category = unlockDestination;
        search.setValue("");
        selected = null;
        listScroll = 0;
    }

    private void promoWindow(GuiGraphicsExtractor g, int mouseX, int mouseY, int accent) {
        int x = width / 2 - 100, y = height / 2 - 48;
        g.fill(0, 0, width, height, 0xB0000000);
        for (int i = 5; i > 0; i--) {
            Hud.round(g, x - i, y - i, 200 + i * 2, 96 + i * 2, Module.alpha(accent, 0.09f));
        }
        Hud.round(g, x, y, 200, 96, 0xFF14141F);
        g.centeredText(font, Lang.t("★ Преміум ★"), width / 2, y + 9, accent);
        g.centeredText(font, wrongCode ? Lang.t("Невірний промокод") : Lang.t("Введіть промокод"), width / 2, y + 24,
                wrongCode ? 0xFFFF6C7A : 0xFFB0B0C0);
        for (int i = 0; i < 2; i++) {
            int bx = x + 20 + i * 84;
            Hud.round(g, bx, y + 68, 76, 18, in(mouseX, mouseY, bx, y + 68, 76, 18) ? 0xFF3A3A5A : 0xFF25253A);
            g.centeredText(font, i == 0 ? Lang.t("Активувати") : Lang.t("Скасувати"), bx + 38, y + 73, 0xFFFFFFFF);
        }
    }

    private static boolean isKillAuraCategory(String value) {
        String normalized = value == null ? "" : value.toLowerCase(java.util.Locale.ROOT);
        return normalized.contains("killaura") || normalized.contains("кілаура")
                || normalized.contains("киллаура");
    }

    private List<String> sidebarCategories() {
        return java.util.Arrays.stream(Modules.CATEGORIES)
                .filter(c -> !isKillAuraCategory(c))
                .toList();
    }

    private List<Module> shown() {
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        return Modules.ALL.stream()
                .filter(m -> !Modules.locked(m))
                // KillAura is always displayed in Premium, even when migrating an older config/category.
                .filter(m -> q.isEmpty()
                        ? (m.category.equals(category)
                            || (m == Modules.KILLAURA && category.equals(Modules.PREMIUM)))
                            && (m != Modules.KILLAURA || category.equals(Modules.PREMIUM))
                        : Lang.t(m.name).toLowerCase(java.util.Locale.ROOT).contains(q))
                .toList();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // On the title screen there is no world behind the menu, so paint a solid backdrop.
        if (Styles.background(g, width, height)) {
            g.fill(0, 0, width, height, 0x40000000);
            return;
        }
        g.fill(0, 0, width, height, parent != null ? 0xFF0B0B12 : Module.alpha(0x90000000, progress()));
    }

    private float progress() {
        float t = Math.min(1f, (System.nanoTime() - opened) / 2.2e8f);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int accent = Modules.THEME.argb(0) | 0xFF000000;
        // Opening animation: the panel unfolds from its center line.
        int half = (int) (H / 2f * progress());
        // Soft glow, rounded body and a gradient header line.
        for (int i = 4; i > 0; i--) {
            Hud.round(g, left - i, top + H / 2 - half - i, W + i * 2, half * 2 + i * 2, Module.alpha(accent, 0.05f));
        }
        Hud.round(g, left, top + H / 2 - half, W, half * 2, Styles.colors() != null ? 0xC80E0E16 : 0xF20E0E16);
        g.fillGradient(left + 2, top + H / 2 - half + 1, left + W - 2, top + H / 2 - half + 28,
                Module.alpha(accent, 0.3f), accent & 0xFFFFFF);
        if (progress() < 1) return;

        if (asking) {
            promoWindow(g, mouseX, mouseY, accent);
            super.extractRenderState(g, mouseX, mouseY, delta);
            return;
        }

        g.text(font, "UltraVisuals", left + 10, top + 12, accent);
        int cy = top + 32;
        for (String c : sidebarCategories()) {
            boolean active = c.equals(category) && query.isEmpty();
            boolean hover = in(mouseX, mouseY, left + 6, cy, 80, ROW);
            if (active || hover) Hud.round(g, left + 6, cy, 80, ROW - 2, active ? 0xFF2A2A44 : 0xFF1C1C2C);
            if (active) g.fill(left + 6, cy + 3, left + 8, cy + ROW - 5, accent);
            boolean premium = c.equals(Modules.PREMIUM);
            g.text(font, premium ? (Modules.premiumUnlocked ? "★ " : "☆ ") + Lang.t(c) : Lang.t(c), left + 12, cy + 5,
                    active ? accent : premium ? 0xFFFFD050 : 0xFFB0B0C0);
            cy += ROW;
        }

        g.enableScissor(left + 92, top + 30, left + 250, top + H - 24);
        int y = top + 32 - listScroll;
        for (Module m : shown()) {
            Hud.round(g, left + 94, y, 154, ROW - 2, m == selected ? 0xFF2C2C48
                    : in(mouseX, mouseY, left + 94, y, 154, ROW) ? 0xFF20202F : 0xFF161622);
            g.text(font, font.plainSubstrByWidth(Lang.t(m.name), 122), left + 98, y + 5, 0xFFE8E8F0);
            float k = knobs.getOrDefault(m, m.enabled ? 1f : 0f);
            k += ((m.enabled ? 1f : 0f) - k) * Math.min(1f, delta * 0.45f);
            knobs.put(m, k);
            if (m == Modules.COMMANDS) { // opens its own tab, so an arrow instead of a switch
                g.text(font, ">", left + 234, y + 5, accent);
                y += ROW;
                continue;
            }
            Hud.round(g, left + 224, y + 4, 20, 9, m.enabled ? accent : 0xFF3A3A4A);
            int kx = left + 225 + (int) (11 * k);
            g.fill(kx, y + 5, kx + 7, y + 12, 0xFFFFFFFF);
            y += ROW;
        }
        g.disableScissor();

        // Scroll buttons for mice without a working wheel.
        arrows(g, mouseX, mouseY, left + 94, 154);
        if (selected != null) arrows(g, mouseX, mouseY, left + 258, W - 266);
        if (selected != null) settings(g, accent);
        else g.text(font, Lang.t("Оберіть функцію"), left + 268, top + 36, 0xFF77778A);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void settings(GuiGraphicsExtractor g, int accent) {
        int x = left + 258;
        String bind = binding == selected ? Lang.t("Натисніть клавішу...") : Lang.t("Клавіша: ") + (selected.key < 0 ? Lang.t("немає")
                : InputConstants.Type.KEYSYM.getOrCreate(selected.key).getDisplayName().getString());
        Hud.round(g, x, top + 8, 134, 16, 0xFF25253A);
        g.text(font, font.plainSubstrByWidth(bind, 126), x + 4, top + 12, accent);
        // Separate button that removes the binding.
        Hud.round(g, x + 137, top + 8, 17, 16, selected.key < 0 ? 0xFF25253A : 0xFFB0364A);
        g.centeredText(font, "X", x + 146, top + 12, 0xFFFFFFFF);

        g.enableScissor(x, top + 30, left + W - 8, top + H - 24);
        int y = top + 32 - settingScroll;
        for (Module.Setting s : selected.settings.values()) {
            if (s.options != null) {
                Hud.round(g, x, y, W - 268, 16, 0xFF25253A);
                g.text(font, font.plainSubstrByWidth(Lang.t(s.label) + ": < " + Lang.t(s.options[Math.round(s.value)]) + " >",
                        W - 274), x + 4, y + 4, accent);
            } else if (s.toggle) {
                g.text(font, Lang.t(s.label), x, y + 4, 0xFFE8E8F0);
                g.fill(left + W - 28, y + 3, left + W - 10, y + 13, s.value > 0.5f ? accent : 0xFF3A3A4A);
            } else {
                String value = s.max > 5 ? Integer.toString(Math.round(s.value)) : String.format("%.2f", s.value);
                g.text(font, Lang.t(s.label) + ": " + value, x, y, 0xFFE8E8F0);
                float f = (s.value - s.min) / (s.max - s.min);
                g.fill(x, y + 12, left + W - 10, y + 15, 0xFF3A3A4A);
                g.fill(x, y + 12, x + (int) ((W - 268) * f), y + 15, accent);
            }
            y += ROW + 2;
        }
        if (selected.settings.containsKey("rgb")) g.fill(x, y, left + W - 10, y + 10, selected.argb(0) | 0xFF000000);
        g.disableScissor();
    }

    private void arrows(GuiGraphicsExtractor g, int mouseX, int mouseY, int x, int w) {
        int y = top + H - 21, half = w / 2 - 2;
        for (int i = 0; i < 2; i++) {
            int bx = x + i * (half + 4);
            Hud.round(g, bx, y, half, 16, in(mouseX, mouseY, bx, y, half, 16) ? 0xFF3A3A5A : 0xFF1C1C2C);
            g.centeredText(font, i == 0 ? Lang.t("▲ Вгору") : Lang.t("▼ Вниз"), bx + half / 2, y + 4, 0xFFFFFFFF);
        }
    }

    private void scroll(boolean settingsColumn, int step) {
        if (settingsColumn) {
            if (selected == null) return;
            int max = Math.max(0, selected.settings.size() * (ROW + 2) + 14 - (H - 56));
            settingScroll = Math.max(0, Math.min(max, settingScroll + step));
        } else {
            int max = Math.max(0, shown().size() * ROW - (H - 56));
            listScroll = Math.max(0, Math.min(max, listScroll + step));
        }
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (asking) {
            int x = width / 2 - 100, y = height / 2 - 48;
            if (in(mx, my, x + 20, y + 68, 76, 18)) redeem();
            else if (in(mx, my, x + 104, y + 68, 76, 18)) ask(false);
            else super.mouseClicked(event, doubleClick);
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        if (my >= top + H - 21 && my < top + H - 5) {
            boolean settingsColumn = mx >= left + 258 && mx < left + W - 8;
            int x = settingsColumn ? left + 258 : left + 94;
            int w = settingsColumn ? W - 266 : 154;
            if (mx >= x && mx < x + w) {
                scroll(settingsColumn, (mx < x + w / 2.0 ? -1 : 1) * ROW * 3);
                return true;
            }
        }
        int cy = top + 32;
        for (String c : sidebarCategories()) {
            if (in(mx, my, left + 6, cy, 80, ROW)) {
                if (c.equals(Modules.PREMIUM) && !Modules.premiumUnlocked) {
                    unlockDestination = Modules.PREMIUM;
                    ask(true);
                    return true;
                }
                if (c.equals("Конфіги")) { // its own window, not a list of functions
                    net.minecraft.client.Minecraft.getInstance().gui.setScreen(new ConfigScreen(this));
                    return true;
                }
                if (c.equals("Налаштування")) {
                    net.minecraft.client.Minecraft.getInstance().gui.setScreen(new SettingsScreen(this));
                    return true;
                }
                category = c;
                search.setValue("");
                listScroll = 0;
                return true;
            }
            cy += ROW;
        }
        if (in(mx, my, left + 94, top + 30, 154, H - 54)) {
            int y = top + 32 - listScroll;
            for (Module m : shown()) {
                if (in(mx, my, left + 94, y, 154, ROW)) {
                    if (m == Modules.COMMANDS) {
                        net.minecraft.client.Minecraft.getInstance().gui.setScreen(new CommandScreen(this));
                        return true;
                    }
                    selected = m;
                    binding = null;
                    settingScroll = 0;
                    if (event.button() == 0 && (mx >= left + 218 || m == Modules.ANIME_TOTEM)) {
                        Styles.toggle(m);
                        Config.save();
                    }
                    return true;
                }
                y += ROW;
            }
        }
        if (selected == null) return false;
        if (in(mx, my, left + 395, top + 8, 17, 16)
                || (event.button() == 1 && in(mx, my, left + 258, top + 8, 134, 16))) {
            selected.key = -1;
            binding = null;
            Config.save();
            return true;
        }
        if (in(mx, my, left + 258, top + 8, 134, 16)) {
            binding = selected;
            return true;
        }
        if (!in(mx, my, left + 258, top + 30, W - 266, H - 54)) return false;
        int y = top + 32 - settingScroll;
        for (Module.Setting s : selected.settings.values()) {
            if (in(mx, my, left + 258, y, W - 266, ROW)) {
                if (s.options != null) {
                    // Left click: next variant, right click: previous.
                    int step = event.button() == 1 ? s.options.length - 1 : 1;
                    s.value = (Math.round(s.value) + step) % s.options.length;
                    Config.save();
                } else if (s.toggle) {
                    s.value = s.value > 0.5f ? 0 : 1;
                    Config.save();
                } else if (event.button() == 1) {
                    s.value = s.def;
                    Config.save();
                } else {
                    dragging = s;
                    drag(mx);
                }
                return true;
            }
            y += ROW + 2;
        }
        return false;
    }

    private void drag(double mx) {
        float f = (float) ((mx - (left + 258)) / (W - 268));
        dragging.set(dragging.min + (dragging.max - dragging.min) * f);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (asking) return true;
        scroll(mx >= left + 252, (int) (-vertical * ROW));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (asking) {
            if (event.isEscape()) {
                ask(false);
                return true;
            }
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
                redeem();
                return true;
            }
            return super.keyPressed(event);
        }
        if (binding != null) {
            // Esc or Delete clears the binding.
            binding.key = event.isEscape() || event.key() == InputConstants.KEY_DELETE
                    || event.key() == InputConstants.KEY_BACKSPACE ? -1 : event.key();
            binding = null;
            Config.save();
            return true;
        }
        // Arrow keys scroll the module list, PageUp/PageDown scroll the settings.
        if (event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN) {
            scroll(false, event.key() == InputConstants.KEY_UP ? -ROW : ROW);
            return true;
        }
        if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
            scroll(true, (event.key() == InputConstants.KEY_PAGEUP ? -3 : 3) * ROW);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
