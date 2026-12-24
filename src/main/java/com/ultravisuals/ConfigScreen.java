package com.ultravisuals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.List;

/** The player's own configs: type a name and save, then load or delete from the list. */
public final class ConfigScreen extends Screen {
    private static final int W = 280, H = 220, ROW = 22, SHOWN = 6;

    private final Screen parent;
    private EditBox name;
    private List<String> names = List.of();
    private String status = "", confirmDelete = "", confirmSave = "";
    private boolean statusOk = true;
    private int left, top, scroll;

    public ConfigScreen(Screen parent) {
        super(Component.literal(Lang.t("Мої конфіги")));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        String typed = name == null ? "" : name.getValue();
        name = new EditBox(font, left + 10, top + 28, W - 100, 18, Component.literal(Lang.t("Назва")));
        name.setMaxLength(Profiles.MAX_NAME);
        name.setValue(typed);
        name.setHint(Component.literal(Lang.t("Придумайте назву...")));
        name.setResponder(s -> confirmSave = "");
        addRenderableWidget(name);
        setFocused(name);
        names = Profiles.names();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private void say(boolean ok, String text) {
        statusOk = ok;
        status = text;
    }

    private void save() {
        String clean = Profiles.clean(name.getValue());
        if (clean.isEmpty()) {
            say(false, Lang.t("Спочатку напишіть назву"));
            return;
        }
        // An existing config is replaced only after a second click.
        if (Profiles.exists(clean) && !confirmSave.equals(clean)) {
            confirmSave = clean;
            say(false, Lang.t("Такий уже є. Натисніть ще раз, щоб замінити"));
            return;
        }
        boolean ok = Profiles.save(clean);
        confirmSave = "";
        say(ok, ok ? Lang.t("Збережено: ") + clean : Lang.t("Не вдалося зберегти"));
        names = Profiles.names();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0xA0000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int accent = Modules.THEME.argb(0) | 0xFF000000;
        for (int i = 4; i > 0; i--) {
            Hud.round(g, left - i, top - i, W + i * 2, H + i * 2, Module.alpha(accent, 0.05f));
        }
        Hud.round(g, left, top, W, H, 0xF20E0E16);
        g.text(font, Lang.t("Мої конфіги"), left + 10, top + 10, accent);
        button(g, mouseX, mouseY, left + W - 54, top + 6, 44, Lang.t("Назад"), 0xFF25253A);
        button(g, mouseX, mouseY, left + W - 82, top + 28, 72, Lang.t("Зберегти"), 0xFF2E5A40);
        if (names.isEmpty()) {
            g.centeredText(font, Lang.t("Поки що порожньо"), width / 2, top + 96, 0xFF77778A);
        }
        for (int i = 0; i < SHOWN && scroll + i < names.size(); i++) {
            String n = names.get(scroll + i);
            int y = top + 54 + i * ROW;
            Hud.round(g, left + 10, y, W - 20, ROW - 3, 0xFF161622);
            g.text(font, font.plainSubstrByWidth(n, 140), left + 16, y + 6, 0xFFE8E8F0);
            button(g, mouseX, mouseY, left + W - 116, y + 1, 76, Lang.t("Завантажити"), 0xFF2A2A44);
            boolean sure = confirmDelete.equals(n);
            button(g, mouseX, mouseY, left + W - 36, y + 1, 22, sure ? "?!" : "X", sure ? 0xFFD03048 : 0xFF5A2430);
        }
        if (names.size() > SHOWN) {
            g.text(font, Lang.t("Колесо: ще ") + (names.size() - SHOWN), left + 10, top + H - 26, 0xFF77778A);
        }
        g.centeredText(font, status, width / 2, top + H - 14, statusOk ? 0xFF6CFF9A : 0xFFFF8C96);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void button(GuiGraphicsExtractor g, int mouseX, int mouseY, int x, int y, int w, String text, int color) {
        Hud.round(g, x, y, w, 17, in(mouseX, mouseY, x, y, w, 17) ? Art.mix(color, 0xFFFFFFFF, 0.2f) : color);
        g.centeredText(font, text, x + w / 2, y + 5, 0xFFFFFFFF);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (in(mx, my, left + W - 54, top + 6, 44, 17)) {
            onClose();
            return true;
        }
        if (in(mx, my, left + W - 82, top + 28, 72, 17)) {
            save();
            return true;
        }
        for (int i = 0; i < SHOWN && scroll + i < names.size(); i++) {
            String n = names.get(scroll + i);
            int y = top + 54 + i * ROW;
            if (!in(mx, my, left + 10, y, W - 20, ROW - 3)) continue;
            if (in(mx, my, left + W - 36, y + 1, 22, 17)) {
                if (confirmDelete.equals(n)) {
                    boolean ok = Profiles.delete(n);
                    say(ok, ok ? Lang.t("Видалено: ") + n : Lang.t("Не вдалося видалити"));
                    confirmDelete = "";
                    names = Profiles.names();
                    scroll = Math.max(0, Math.min(scroll, names.size() - SHOWN));
                } else {
                    confirmDelete = n;
                    say(false, Lang.t("Натисніть ще раз, щоб видалити"));
                }
            } else if (in(mx, my, left + W - 116, y + 1, 76, 17)) {
                boolean ok = Profiles.load(n);
                say(ok, ok ? Lang.t("Завантажено: ") + n : Lang.t("Файл пошкоджений"));
                confirmDelete = "";
            } else {
                name.setValue(n); // a click on the name puts it into the field
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(names.size() - SHOWN, scroll - (int) Math.signum(vertical)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
