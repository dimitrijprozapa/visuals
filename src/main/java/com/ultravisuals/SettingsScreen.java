package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Language and automatic teleport accepting. */
public final class SettingsScreen extends Screen {
    private static final int W = 280, H = 160;
    private final Screen parent;
    private EditBox nicks;
    private int left, top;

    public SettingsScreen(Screen parent) {
        super(Component.literal(Lang.t("Налаштування")));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        nicks = new EditBox(font, left + 10, top + 108, W - 20, 18, Component.literal(Lang.t("Ніки друзів")));
        nicks.setMaxLength(512);
        nicks.setValue(AutoTpa.friends);
        nicks.setHint(Component.literal("Nick1, Nick2"));
        nicks.setResponder(s -> AutoTpa.friends = s);
        addRenderableWidget(nicks);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0xA0000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int accent = Modules.THEME.argb(0) | 0xFF000000;
        Hud.round(g, left, top, W, H, 0xF20E0E16);
        g.text(font, Lang.t("Налаштування"), left + 10, top + 10, accent);
        row(g, top + 26, Lang.t("Мова") + ": < " + Lang.NAMES[Lang.current] + " >");
        row(g, top + 46, Lang.t("Авто-прийняття тп") + ": " + Lang.t(AutoTpa.enabled ? "увімкнено" : "вимкнено"));
        row(g, top + 66, Lang.t("Команда") + ": /" + AutoTpa.COMMANDS[AutoTpa.command] + " <nick>");
        g.text(font, Lang.t("Ніки друзів (через кому)"), left + 10, top + 94, 0xFFB0B0C0);
        row(g, top + 136, Lang.t("Назад"));
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void row(GuiGraphicsExtractor g, int y, String text) {
        Hud.round(g, left + 10, y, W - 20, 16, 0xFF25253A);
        g.centeredText(font, text, width / 2, y + 4, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x(), y = event.y() - top;
        if (x >= left + 10 && x < left + W - 10) {
            if (y >= 26 && y < 42) {
                Lang.current = (Lang.current + 1) % Lang.NAMES.length;
                Config.save();
                rebuildWidgets();
                return true;
            }
            if (y >= 46 && y < 62) {
                AutoTpa.enabled = !AutoTpa.enabled;
                Config.save();
                return true;
            }
            if (y >= 66 && y < 82) {
                AutoTpa.command = (AutoTpa.command + 1) % AutoTpa.COMMANDS.length;
                Config.save();
                return true;
            }
            if (y >= 136 && y < 152) {
                onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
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
