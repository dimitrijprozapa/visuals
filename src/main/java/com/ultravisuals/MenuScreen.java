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
    private static final int W = 420, H = 230, ROW = 19;
    private static String category = Modules.CATEGORIES[0];

    private final Map<Module, Float> knobs = new HashMap<>();
    private final long opened = System.nanoTime();
    private EditBox search;
    private String query = "";
    private Module selected, binding;
    private Module.Setting dragging;
    private int left, top, listScroll, settingScroll;

    public MenuScreen() {
        super(Component.literal("UltraVisuals"));
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        search = new EditBox(font, left + 96, top + 8, 150, 16, Component.literal("Пошук"));
        search.setValue(query);
        search.setHint(Component.literal("Пошук..."));
        search.setResponder(s -> {
            query = s;
            listScroll = 0;
        });
        addRenderableWidget(search);
    }

    private List<Module> shown() {
        String q = query.trim().toLowerCase(java.util.Locale.ROOT);
        return Modules.ALL.stream()
                .filter(m -> q.isEmpty() ? m.category.equals(category)
                        : m.name.toLowerCase(java.util.Locale.ROOT).contains(q))
                .toList();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, Module.alpha(0x90000000, progress()));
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
        Hud.round(g, left, top + H / 2 - half, W, half * 2, 0xF20E0E16);
        g.fillGradient(left + 2, top + H / 2 - half + 1, left + W - 2, top + H / 2 - half + 28,
                Module.alpha(accent, 0.3f), accent & 0xFFFFFF);
        if (progress() < 1) return;

        g.text(font, "UltraVisuals", left + 10, top + 12, accent);
        int cy = top + 32;
        for (String c : Modules.CATEGORIES) {
            boolean active = c.equals(category) && query.isEmpty();
            boolean hover = in(mouseX, mouseY, left + 6, cy, 80, ROW);
            if (active || hover) Hud.round(g, left + 6, cy, 80, ROW - 2, active ? 0xFF2A2A44 : 0xFF1C1C2C);
            if (active) g.fill(left + 6, cy + 3, left + 8, cy + ROW - 5, accent);
            g.text(font, c, left + 12, cy + 5, active ? accent : 0xFFB0B0C0);
            cy += ROW;
        }

        g.enableScissor(left + 92, top + 30, left + 250, top + H - 6);
        int y = top + 32 - listScroll;
        for (Module m : shown()) {
            Hud.round(g, left + 94, y, 154, ROW - 2, m == selected ? 0xFF2C2C48
                    : in(mouseX, mouseY, left + 94, y, 154, ROW) ? 0xFF20202F : 0xFF161622);
            g.text(font, font.plainSubstrByWidth(m.name, 122), left + 98, y + 5, 0xFFE8E8F0);
            float k = knobs.getOrDefault(m, m.enabled ? 1f : 0f);
            k += ((m.enabled ? 1f : 0f) - k) * Math.min(1f, delta * 0.45f);
            knobs.put(m, k);
            Hud.round(g, left + 224, y + 4, 20, 9, m.enabled ? accent : 0xFF3A3A4A);
            int kx = left + 225 + (int) (11 * k);
            g.fill(kx, y + 5, kx + 7, y + 12, 0xFFFFFFFF);
            y += ROW;
        }
        g.disableScissor();

        if (selected != null) settings(g, accent);
        else g.text(font, "Оберіть функцію", left + 268, top + 36, 0xFF77778A);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    private void settings(GuiGraphicsExtractor g, int accent) {
        int x = left + 258;
        String bind = binding == selected ? "Натисніть клавішу..." : "Клавіша: " + (selected.key < 0 ? "немає"
                : InputConstants.Type.KEYSYM.getOrCreate(selected.key).getDisplayName().getString());
        Hud.round(g, x, top + 8, 134, 16, 0xFF25253A);
        g.text(font, font.plainSubstrByWidth(bind, 126), x + 4, top + 12, accent);
        // Separate button that removes the binding.
        Hud.round(g, x + 137, top + 8, 17, 16, selected.key < 0 ? 0xFF25253A : 0xFFB0364A);
        g.centeredText(font, "X", x + 146, top + 12, 0xFFFFFFFF);

        g.enableScissor(x, top + 30, left + W - 8, top + H - 6);
        int y = top + 32 - settingScroll;
        for (Module.Setting s : selected.settings.values()) {
            if (s.toggle) {
                g.text(font, s.label, x, y + 4, 0xFFE8E8F0);
                g.fill(left + W - 28, y + 3, left + W - 10, y + 13, s.value > 0.5f ? accent : 0xFF3A3A4A);
            } else {
                String value = s.max > 5 ? Integer.toString(Math.round(s.value)) : String.format("%.2f", s.value);
                g.text(font, s.label + ": " + value, x, y, 0xFFE8E8F0);
                float f = (s.value - s.min) / (s.max - s.min);
                g.fill(x, y + 12, left + W - 10, y + 15, 0xFF3A3A4A);
                g.fill(x, y + 12, x + (int) ((W - 268) * f), y + 15, accent);
            }
            y += ROW + 2;
        }
        if (selected.settings.containsKey("rgb")) g.fill(x, y, left + W - 10, y + 10, selected.argb(0) | 0xFF000000);
        g.disableScissor();
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x(), my = event.y();
        int cy = top + 32;
        for (String c : Modules.CATEGORIES) {
            if (in(mx, my, left + 6, cy, 80, ROW)) {
                category = c;
                search.setValue("");
                listScroll = 0;
                return true;
            }
            cy += ROW;
        }
        if (in(mx, my, left + 94, top + 30, 154, H - 36)) {
            int y = top + 32 - listScroll;
            for (Module m : shown()) {
                if (in(mx, my, left + 94, y, 154, ROW)) {
                    selected = m;
                    binding = null;
                    settingScroll = 0;
                    if (event.button() == 0 && mx >= left + 218) {
                        m.enabled = !m.enabled;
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
        if (!in(mx, my, left + 258, top + 30, W - 266, H - 36)) return false;
        int y = top + 32 - settingScroll;
        for (Module.Setting s : selected.settings.values()) {
            if (in(mx, my, left + 258, y, W - 266, ROW)) {
                if (s.toggle) {
                    s.value = s.value > 0.5f ? 0 : 1;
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
        int step = (int) (vertical * ROW);
        if (mx >= left + 252 && selected != null) {
            int max = Math.max(0, selected.settings.size() * (ROW + 2) + 14 - (H - 38));
            settingScroll = Math.max(0, Math.min(max, settingScroll - step));
        } else {
            int max = Math.max(0, shown().size() * ROW - (H - 38));
            listScroll = Math.max(0, Math.min(max, listScroll - step));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding != null) {
            // Esc or Delete clears the binding.
            binding.key = event.isEscape() || event.key() == InputConstants.KEY_DELETE
                    || event.key() == InputConstants.KEY_BACKSPACE ? -1 : event.key();
            binding = null;
            Config.save();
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
