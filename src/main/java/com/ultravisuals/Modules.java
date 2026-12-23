package com.ultravisuals;

import java.util.ArrayList;
import java.util.List;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    public static final String[] CATEGORIES = {"Світ", "Сутності", "Ефекти", "HUD"};

    public static final Module BLOCK = add(new Module("block", "Підсвітка блока", "Світ", true)
            .color(90, 200, 255).slider("width", "Товщина", 1, 8, 2.5f).slider("fill", "Заливка", 0, 120, 35));
    public static final Module FLUID = add(new Module("fluid", "Блиск води та лави", "Світ", true)
            .slider("density", "Щільність", 1, 24, 8));

    public static final Module TARGETS = add(new Module("targets", "Фільтр цілей", "Сутності", true)
            .flag("players", "Гравці", true).flag("mobs", "Моби", true).slider("range", "Дальність", 8, 128, 48));
    public static final Module BOX = add(new Module("box", "Box ESP", "Сутності", false)
            .color(255, 80, 120).slider("width", "Товщина", 1, 8, 2).slider("fill", "Заливка", 0, 120, 25));
    public static final Module OUTLINE = add(new Module("outline", "Outline ESP (кутики)", "Сутності", false)
            .color(120, 255, 180).slider("width", "Товщина", 1, 8, 2.5f).flag("glow", "Світіння", true));
    public static final Module HEALTH = add(new Module("health", "Смуга здоров'я", "Сутності", true));
    public static final Module NAMES = add(new Module("names", "Імена", "Сутності", true)
            .flag("distance", "Відстань", true).slider("scale", "Розмір", 0.2f, 1.5f, 0.5f));
    public static final Module TRACERS = add(new Module("tracers", "Лінії до сутностей", "Сутності", false)
            .color(255, 210, 80).slider("width", "Товщина", 1, 6, 1.5f));

    public static final Module HIT = add(new Module("hit", "Ефект удару", "Ефекти", true)
            .color(255, 255, 255).slider("count", "Частинки", 4, 40, 14));
    public static final Module CRIT = add(new Module("crit", "Критичний удар", "Ефекти", true)
            .color(255, 190, 40).slider("count", "Частинки", 8, 60, 28));
    public static final Module DAMAGE = add(new Module("damage", "Отримання шкоди", "Ефекти", true)
            .color(255, 30, 50));
    public static final Module TRAIL = add(new Module("trail", "Слід руху", "Ефекти", true)
            .color(150, 100, 255).slider("length", "Довжина", 5, 60, 25).slider("width", "Товщина", 1, 10, 4));
    public static final Module JUMP = add(new Module("jump", "Кільце стрибка", "Ефекти", true)
            .color(80, 220, 255).slider("size", "Радіус", 0.5f, 3, 1.4f));

    public static final Module INFO = add(new Module("info", "Інфопанель", "HUD", true));
    public static final Module TARGET_HUD = add(new Module("target_hud", "Панель цілі", "HUD", true));
    public static final Module LIST = add(new Module("list", "Список функцій", "HUD", true));
    public static final Module THEME = add(new Module("theme", "Тема та RGB", "HUD", true)
            .color(125, 110, 255).slider("speed", "Швидкість RGB", 0.02f, 1.5f, 0.2f));

    private static Module add(Module m) {
        ALL.add(m);
        return m;
    }

    private Modules() {
    }
}
