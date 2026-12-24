package com.ultravisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag the hand with the mouse while watching it live. */
public final class HandScreen extends Screen {
    private Module hand;

    public HandScreen(Module hand) {
        super(Component.literal(Lang.t("Руки")));
        this.hand = hand;
        hand.enabled = true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // No dimming or blur: the hands must stay visible.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        String[] lines = {Lang.t(hand.name), Lang.t("ЛКМ тягнути: позиція"), Lang.t("ПКМ тягнути: поворот"),
                Lang.t("Розмір: кнопки − +"), Lang.t("Tab: інша рука   R: скинути"), Lang.t("Esc: зберегти й вийти")};
        Hud.round(g, width / 2 - 85, 8, 170, lines.length * 11 + 10, 0xD010101A);
        int y = 14;
        for (String line : lines) {
            g.centeredText(font, line, width / 2, y, y == 14 ? Modules.THEME.argb(0) | 0xFF000000 : 0xFFFFFFFF);
            y += 11;
        }
        int by = 8 + lines.length * 11 + 14;
        for (int i = 0; i < 2; i++) {
            int bx = width / 2 - 44 + i * 48;
            Hud.round(g, bx, by, 40, 18, 0xD02A2A44);
            g.centeredText(font, i == 0 ? "−" : "+", bx + 20, by + 5, 0xFFFFFFFF);
        }
    }

    private void add(String key, double amount) {
        Module.Setting s = hand.settings.get(key);
        s.set(s.value + (float) amount);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int by = 88; // below the 6-line help panel
        for (int i = 0; i < 2; i++) {
            int bx = width / 2 - 44 + i * 48;
            if (event.x() >= bx && event.x() < bx + 40 && event.y() >= by && event.y() < by + 18) {
                add("scale", i == 0 ? -0.05 : 0.05);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() == 0) {
            add("x", dx / width * 2);
            add("y", -dy / height * 1.5);
        } else {
            add("ry", dx * 0.8);
            add("rx", dy * 0.8);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        add("scale", vertical * 0.05);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_TAB) {
            hand = hand == Modules.HAND_R ? Modules.HAND_L : Modules.HAND_R;
            hand.enabled = true;
            return true;
        }
        if (event.key() == InputConstants.KEY_R) {
            hand.settings.forEach((k, s) -> s.value = k.equals("scale") ? 1 : 0);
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
