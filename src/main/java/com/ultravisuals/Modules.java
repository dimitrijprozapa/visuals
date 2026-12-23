package com.ultravisuals;

import java.util.ArrayList;
import java.util.List;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    public static final String[] CATEGORIES = {"Світ", "Сутності", "Ефекти", "HUD", "Руки"};

    public static final Module BLOCK = add(new Module("block", "Підсвітка блока", "Світ", true)
            .color(90, 200, 255).slider("width", "Товщина", 1, 8, 2.5f).slider("fill", "Заливка", 0, 120, 35));
    public static final Module FLUID = add(new Module("fluid", "Блиск води та лави", "Світ", true)
            .slider("density", "Щільність", 1, 24, 8));

    public static final Module TARGETS = add(new Module("targets", "Фільтр цілей", "Сутності", true)
            .flag("players", "Гравці", true).flag("mobs", "Моби", true).slider("range", "Дальність", 8, 128, 48));
    public static final Module BOX = add(new Module("box", "Box ESP", "Сутності", false)
            .color(255, 80, 120).slider("width", "Товщина", 1, 8, 2).slider("fill", "Заливка", 0, 120, 25).flag("pulse", "Пульсація", false));
    public static final Module OUTLINE = add(new Module("outline", "Outline ESP (кутики)", "Сутності", false)
            .color(120, 255, 180).slider("width", "Товщина", 1, 8, 2.5f).flag("glow", "Світіння", true));
    public static final Module HEALTH = add(new Module("health", "Смуга здоров'я", "Сутності", true));
    public static final Module NAMES = add(new Module("names", "Імена", "Сутності", true)
            .flag("distance", "Відстань", true).slider("scale", "Розмір", 0.2f, 1.5f, 0.5f)
            .flag("auto", "Однаковий здалеку", true).slider("boost", "Збільшення здалеку", 0, 1, 0.3f));
    public static final Module TRACERS = add(new Module("tracers", "Лінії до сутностей", "Сутності", false)
            .color(255, 210, 80).slider("width", "Товщина", 1, 6, 1.5f).choice("from", "Початок", "Від прицілу", "Від ніг"));

    public static final Module HIT = add(new Module("hit", "Ефект удару", "Ефекти", true)
            .color(255, 255, 255).slider("count", "Частинки", 4, 40, 14));
    public static final Module CRIT = add(new Module("crit", "Критичний удар", "Ефекти", true)
            .color(255, 190, 40).slider("count", "Частинки", 8, 60, 28));
    public static final Module DAMAGE = add(new Module("damage", "Отримання шкоди", "Ефекти", true)
            .color(255, 30, 50));
    public static final Module TRAIL = add(new Module("trail", "Слід руху", "Ефекти", true)
            .color(150, 100, 255).slider("length", "Довжина", 5, 60, 25).slider("width", "Товщина", 1, 10, 4).choice("style", "Варіант", "Лінія", "Подвійна", "Частинки", "Вогонь", "Ноти"));
    public static final Module JUMP = add(new Module("jump", "Кільце стрибка", "Ефекти", true)
            .color(80, 220, 255).slider("size", "Радіус", 0.5f, 3, 1.4f).choice("style", "Варіант", "Кільце", "Подвійне", "Частинки"));

    public static final Module INFO = add(new Module("info", "Інфопанель", "HUD", true));
    public static final Module TARGET_HUD = add(new Module("target_hud", "Панель цілі", "HUD", true));
    public static final Module LIST = add(new Module("list", "Список функцій", "HUD", true));
    public static final Module THEME = add(new Module("theme", "Тема та RGB", "HUD", true)
            .color(125, 110, 255).slider("speed", "Швидкість RGB", 0.02f, 1.5f, 0.2f));

    public static final Module KEYS = add(new Module("keys", "Клавіші та CPS", "HUD", true));
    public static final Module ARMOR = add(new Module("armor", "Броня та предмет", "HUD", true));
    public static final Module CROSSHAIR = add(new Module("crosshair", "Свій приціл", "HUD", false)
            .color(0, 255, 200).slider("size", "Довжина", 2, 12, 5).slider("gap", "Відступ", 0, 8, 2)
            .flag("dot", "Крапка", true).choice("style", "Форма", "Хрест", "Квадрат", "Уголки", "Т-подібний"));
    public static final Module AURA = add(new Module("aura", "Аура (вигляд 3-ї особи)", "Ефекти", false)
            .color(170, 90, 255).slider("radius", "Радіус", 0.5f, 2, 0.9f).slider("count", "Кількість", 1, 8, 3).slider("speed", "Швидкість", 0.2f, 3, 1));
    public static final Module BRIGHT = add(new Module("bright", "Яскравість (одиночна гра)", "Світ", false));
    public static final Module ZOOM = add(new Module("zoom", "Зум (клавіша Z)", "Світ", true)
            .slider("fov", "Кут огляду при зумі", 30, 60, 30)
            .slider("smooth", "Різкість анімації", 3, 20, 8));
    public static final Module TINT = add(new Module("tint", "Кольоровий фільтр", "Світ", false)
            .color(80, 60, 200).slider("strength", "Сила", 5, 90, 30));

    public static final Module KILL = add(new Module("kill", "Ефект вбивства", "Ефекти", true)
            .color(255, 60, 120).slider("count", "Частинки", 10, 80, 40).choice("style", "Варіант", "Вибух", "Блискавка", "Спіраль", "Душа", "Серця", "Феєрверк",
                    "Ударна хвиля", "Випадковий")
            .slider("size", "Масштаб", 0.5f, 2.5f, 1)
            .slider("time", "Тривалість (тіки)", 10, 60, 24)
            .choice("sound", "Звук", "Вимкнено", "Досвід", "Рівень", "Дзвін", "Грім", "Ковадло")
            .flag("flash", "Спалах екрана", true));
    public static final Module NUMBERS = add(new Module("numbers", "Цифри шкоди", "Ефекти", true)
            .color(255, 220, 60).slider("scale", "Розмір", 0.3f, 1.5f, 0.7f));
    public static final Module CIRCLE = add(new Module("circle", "Коло навколо цілі", "Ефекти", true)
            .color(80, 255, 200).choice("style", "Варіант", "Хвиля", "Два кільця", "Орбіта").slider("speed", "Швидкість", 0.2f, 3, 1));
    public static final Module HAT = add(new Module("hat", "Капелюх (вигляд 3-ї особи)", "Ефекти", false)
            .color(255, 80, 200).slider("size", "Радіус", 0.3f, 1.2f, 0.6f).slider("height", "Висота", 0.1f, 0.8f, 0.35f));
    public static final Module KILLS = add(new Module("kills", "Лічильник вбивств", "HUD", true));
    public static final Module SPEED = add(new Module("speed", "Швидкість і напрямок", "HUD", true));
    public static final Module NOTIFY = add(new Module("notify", "Сповіщення", "HUD", true));

    public static final Module ORES = add(new Module("ores", "Пошук руд (одиночна)", "Світ", false)
            .flag("diamond", "Алмази та уламки", true).flag("emerald", "Смарагди", true)
            .flag("gold", "Золото", false).flag("iron", "Залізо", false)
            .slider("radius", "Радіус", 8, 32, 20));
    public static final Module CHESTS = add(new Module("chests", "Пошук скринь (одиночна)", "Світ", false)
            .color(255, 170, 40));
    public static final Module LIGHT = add(new Module("light", "Місця спавну (одиночна)", "Світ", false)
            .color(255, 50, 50));
    public static final Module PATH = add(new Module("path", "Траєкторія (одиночна)", "Світ", true)
            .color(100, 255, 255));
    public static final Module ITEMS = add(new Module("items", "Предмети на землі", "Сутності", true)
            .color(255, 240, 120));
    public static final Module WINGS = add(new Module("wings", "Крила (вигляд 3-ї особи)", "Ефекти", false)
            .color(120, 200, 255).slider("size", "Розмір", 0.6f, 1.8f, 1.1f).choice("style", "Форма", "Ангел", "Демон", "Метелик").slider("speed", "Швидкість змаху", 0, 3, 1));
    public static final Module SNOW = add(new Module("snow", "Сніг навколо", "Ефекти", false)
            .slider("density", "Щільність", 1, 20, 6).choice("style", "Тип", "Сніг", "Зірки", "Душі", "Серця", "Іскри"));
    public static final Module DEATH = add(new Module("death", "Мітка смерті", "HUD", true)
            .color(255, 70, 70));

    public static final Module HAND_R = add(new Module("hand_r", "Головна рука", "Руки", true)
            .slider("x", "Вліво / вправо", -1, 1, 0).slider("y", "Вниз / вгору", -1, 1, 0)
            .slider("z", "Ближче / далі", -1, 1, 0).slider("rx", "Нахил X", -180, 180, 0)
            .slider("ry", "Поворот Y", -180, 180, 0).slider("rz", "Крен Z", -180, 180, 0)
            .slider("scale", "Розмір", 0.2f, 2, 1));
    public static final Module HAND_L = add(new Module("hand_l", "Друга рука (тотем)", "Руки", true)
            .slider("x", "Вліво / вправо", -1, 1, 0).slider("y", "Вниз / вгору", -1, 1, 0)
            .slider("z", "Ближче / далі", -1, 1, 0).slider("rx", "Нахил X", -180, 180, 0)
            .slider("ry", "Поворот Y", -180, 180, 0).slider("rz", "Крен Z", -180, 180, 0)
            .slider("scale", "Розмір", 0.2f, 2, 1));
    public static final Module SWING = add(new Module("swing", "Анімація удару", "Руки", false)
            .choice("style", "Варіант", "Плавна", "Як у 1.7", "Випад", "Оберт", "Без руху")
            .slider("power", "Сила", 0.2f, 2, 1));
    public static final Module EAT = add(new Module("eat", "Анімація поїдання", "Руки", false)
            .choice("style", "Варіант", "Погойдування", "Оберт", "Пульсація", "Коло")
            .slider("power", "Сила", 0.2f, 2, 1).slider("speed", "Швидкість", 0.2f, 3, 1));
    public static final Module IDLE = add(new Module("idle", "Рух рук у спокої", "Руки", false)
            .choice("style", "Варіант", "Дихання", "Обертання предмета")
            .slider("speed", "Швидкість", 0.2f, 3, 1));

    private static Module add(Module m) {
        ALL.add(m);
        return m;
    }

    private Modules() {
    }
}
