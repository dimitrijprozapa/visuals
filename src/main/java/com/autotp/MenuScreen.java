package com.autotp;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class MenuScreen extends Screen {
    public MenuScreen() {
        super(Component.literal("AutoTP"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 120, y = height / 2 - 60;
        button(x, y, () -> "Авто-прийняття: " + (AutoTpa.enabled ? "увімкнено" : "вимкнено"),
                () -> AutoTpa.enabled = !AutoTpa.enabled);
        button(x, y + 24, () -> "Команда: /" + AutoTpa.COMMANDS[AutoTpa.command] + " <нік>",
                () -> AutoTpa.command = (AutoTpa.command + 1) % AutoTpa.COMMANDS.length);
        EditBox nicks = new EditBox(font, x, y + 68, 240, 20, Component.literal("Ніки друзів"));
        nicks.setMaxLength(512);
        nicks.setValue(AutoTpa.friends);
        nicks.setHint(Component.literal("Steve, Alex"));
        nicks.setResponder(s -> AutoTpa.friends = s);
        addRenderableWidget(nicks);
        button(x, y + 100, () -> "Готово", this::onClose);
    }

    private void button(int x, int y, java.util.function.Supplier<String> text, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text.get()), b -> {
            action.run();
            b.setMessage(Component.literal(text.get()));
        }).bounds(x, y, 240, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.centeredText(font, "AutoTP", width / 2, height / 2 - 78, 0xFFFFFFFF);
        g.centeredText(font, "Ніки друзів (через кому)", width / 2, height / 2 - 6, 0xFFB0B0C0);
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
