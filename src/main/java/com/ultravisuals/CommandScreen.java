package com.ultravisuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The quick commands tab: write a command, then give it a key. */
public final class CommandScreen extends Screen {
    private static final int W = 300, H = 232, ROW = 18, FIRST = 26;

    private final Screen parent;
    private QuickCommands.Command binding;
    private int left, top;

    public CommandScreen(Screen parent) {
        super(Component.literal(Lang.t("Швидкі команди")));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        int y = top + FIRST;
        for (QuickCommands.Command c : QuickCommands.LIST) {
            EditBox box = new EditBox(font, left + 10, y, 160, 16, Component.literal("/"));
            box.setMaxLength(200);
            box.setValue(c.text);
            box.setHint(Component.literal("/home"));
            box.setResponder(s -> c.text = s);
            addRenderableWidget(box);
            y += ROW;
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0xA0000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int accent = Modules.THEME.argb(0) | 0xFF000000;
        Hud.round(g, left, top, W, H, 0xF20E0E16);
        g.text(font, Lang.t("Швидкі команди"), left + 10, top + 10, accent);
        button(g, left + W - 54, top + 5, 44, Lang.t("Назад"), 0xFF25253A);
        int y = top + FIRST;
        for (QuickCommands.Command c : QuickCommands.LIST) {
            String key = binding == c ? Lang.t("Клавіша?") : c.key < 0 ? Lang.t("Клавіша")
                    : InputConstants.Type.KEYSYM.getOrCreate(c.key).getDisplayName().getString();
            button(g, left + 174, y, 90, font.plainSubstrByWidth(key, 84), binding == c ? 0xFF3A3A5A : 0xFF25253A);
            button(g, left + 268, y, 22, "X", 0xFF5A2430);
            y += ROW;
        }
        if (QuickCommands.LIST.size() < QuickCommands.MAX) {
            button(g, left + 10, top + H - 22, W - 20, Lang.t("+ Додати команду"), 0xFF2E5A40);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String text, int color) {
        Hud.round(g, x, y, w, 16, color);
        g.centeredText(font, text, x + w / 2, y + 4, 0xFFFFFFFF);
    }

    private static boolean in(double mx, double my, int x, int y, int w) {
        return mx >= x && mx < x + w && my >= y && my < y + 16;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (in(mx, my, left + W - 54, top + 5, 44)) {
            onClose();
            return true;
        }
        int y = top + FIRST;
        for (QuickCommands.Command c : QuickCommands.LIST) {
            if (in(mx, my, left + 174, y, 90)) {
                if (event.button() == 1) { // right click removes the key
                    c.key = -1;
                    binding = null;
                    Config.save();
                } else {
                    binding = c;
                    setFocused(null); // so the pressed key is not typed into a field
                }
                return true;
            }
            if (in(mx, my, left + 268, y, 22)) {
                QuickCommands.LIST.remove(c);
                binding = null;
                Config.save();
                rebuildWidgets();
                return true;
            }
            y += ROW;
        }
        if (QuickCommands.LIST.size() < QuickCommands.MAX && in(mx, my, left + 10, top + H - 22, W - 20)) {
            QuickCommands.LIST.add(new QuickCommands.Command("/"));
            binding = null;
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding == null) return super.keyPressed(event);
        // Esc, Delete or Backspace clears the binding.
        binding.key = event.isEscape() || event.key() == InputConstants.KEY_DELETE
                || event.key() == InputConstants.KEY_BACKSPACE ? -1 : event.key();
        binding = null;
        Config.save();
        return true;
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
