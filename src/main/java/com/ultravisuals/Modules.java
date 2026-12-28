package com.ultravisuals;

import java.util.ArrayList;
import java.util.List;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    public static final String PREMIUM = "Преміум";
    public static final String KILLAURA_CATEGORY = "Кілаура";
    /** Set once the promo code has been entered; saved in the config. */
    public static boolean premiumUnlocked;
    public static final String[] CATEGORIES = {"Світ", "Сутності", "Ефекти", "HUD", "Руки", "Графіка", "Стилі", "Конфіги", "Преміум", KILLAURA_CATEGORY, "Налаштування"};

    public static final Module BLOCK = add(new Module("block", "Підсвітка блока", "Світ", true)
            .color(90, 200, 255).slider("width", "Товщина", 1, 8, 2.5f).slider("fill", "Заливка", 0, 120, 35).fx(0, 190, 90, 255));
    public static final Module FLUID = add(new Module("fluid", "Блиск води та лави", "Світ", true)
            .slider("density", "Щільність", 1, 24, 8));

    public static final Module TARGETS = add(new Module("targets", "Фільтр цілей", "Сутності", true)
            .flag("players", "Гравці", true).flag("mobs", "Моби", true).slider("range", "Дальність", 8, 128, 48));
    /** Not a switch: a click on it opens the quick commands tab. */
    public static final Module COMMANDS = add(new Module("commands", "Швидкі команди", PREMIUM, false));
    public static final Module BOX = add(new Module("box", "Box ESP", PREMIUM, false)
            .color(255, 80, 120).slider("width", "Товщина", 1, 8, 2).slider("fill", "Заливка", 0, 120, 25).flag("pulse", "Пульсація", false).fx(0, 120, 80, 255));
    public static final Module OUTLINE = add(new Module("outline", "Outline ESP (кутики)", PREMIUM, false)
            .color(120, 255, 180).slider("width", "Товщина", 1, 8, 2.5f).flag("glow", "Світіння", true).fx(0, 60, 160, 255));
    public static final Module HEALTH = add(new Module("health", "Здоров'я (сердечка)", "Сутності", true)
            .flag("number", "Число HP", true)
            .choice("show", "Показувати", "При наведенні", "Наведення + поруч")
            .slider("near", "Радіус \"поруч\"", 2, 32, 6)
            .slider("aim", "Дальність наведення", 3, 64, 32)
            .choice("from", "Звідки HP", "Авто", "Гра", "Під ніком")
            .choice("style", "Вигляд", "Сердечка", "Смужка", "Ділянки", "Лише число")
            .choice("hpcolor", "Колір HP", "Червоний", "Рожевий", "Синій", "Зелений", "Фіолетовий", "За рівнем HP"));
    public static final Module NAMES = add(new Module("names", "Імена", "Сутності", true)
            .flag("distance", "Відстань", true).slider("scale", "Розмір", 0.2f, 1.5f, 0.5f)
            .flag("auto", "Однаковий здалеку", true).slider("boost", "Збільшення здалеку", 0, 1, 0.3f));
    public static final Module TRACERS = add(new Module("tracers", "Лінії до сутностей", PREMIUM, false)
            .color(255, 210, 80).slider("width", "Товщина", 1, 6, 1.5f).choice("from", "Початок", "Від прицілу", "Від ніг", "Зверху і знизу")
            .choice("targets", "Цілі", "Гравці + моби", "Лише гравці", "Лише моби").fx(1, 255, 60, 140));

    public static final Module HIT = add(new Module("hit", "Ефект удару", "Ефекти", true)
            .color(255, 255, 255).slider("count", "Частинки", 4, 40, 14).fx(1, 120, 180, 255)
            .choice("palette", "Палітра", Art.PALETTE_NAMES).flag("slash", "Дуга розрізу", true).flag("stars", "Зірочки", true));
    public static final Module ANIME_TOTEM = add(new Module("anime_totem", "Аніме-тотем", "Ефекти", true));
    public static final Module CRIT = add(new Module("crit", "Критичний удар", "Ефекти", true)
            .color(255, 190, 40).slider("count", "Частинки", 8, 60, 28).fx(1, 255, 60, 40)
            .choice("palette", "Палітра", Art.PALETTE_NAMES).flag("slash", "Дуга розрізу", true).flag("stars", "Зірочки", true)
            .preset("palette", 1));
    public static final Module DAMAGE = add(new Module("damage", "Отримання шкоди", "Ефекти", true)
            .color(255, 30, 50));
    public static final Module TRAIL = add(new Module("trail", "Слід руху", "Ефекти", true)
            .color(150, 100, 255).slider("length", "Довжина", 5, 60, 25).slider("width", "Товщина", 1, 10, 4).choice("style", "Варіант", "Лінія", "Подвійна", "Частинки", "Вогонь", "Ноти").fx(0, 0, 230, 255));
    public static final Module JUMP = add(new Module("jump", "Кільце стрибка", "Ефекти", true)
            .color(80, 220, 255).slider("size", "Радіус", 0.5f, 3, 1.4f).choice("style", "Варіант", "Кільце", "Подвійне", "Частинки").fx(2, 160, 90, 255));

    public static final Module INFO = add(new Module("info", "Інфопанель", "HUD", true)
            .flag("ping", "Пінг", true).flag("clock", "Годинник", true));
    public static final Module LIST = add(new Module("list", "Список функцій", "HUD", true));
    public static final Module THEME = add(new Module("theme", "Тема та RGB", "HUD", true)
            .color(125, 110, 255).slider("speed", "Швидкість RGB", 0.02f, 1.5f, 0.2f));

    public static final Module KEYS = add(new Module("keys", "Клавіші та CPS", "HUD", true));
    public static final Module ARMOR = add(new Module("armor", "Броня та предмет", "HUD", true));
    public static final Module CROSSHAIR = add(new Module("crosshair", "Свій приціл", "HUD", false)
            .color(0, 255, 200).slider("size", "Довжина", 2, 12, 5).slider("gap", "Відступ", 0, 8, 2)
            .flag("dot", "Крапка", true).choice("style", "Форма", "Хрест", "Квадрат", "Уголки", "Т-подібний"));
    public static final Module AURA = add(new Module("aura", "Аура (вигляд 3-ї особи)", "Ефекти", false)
            .color(170, 90, 255).slider("radius", "Радіус", 0.5f, 2, 0.9f).slider("count", "Кількість", 1, 8, 3).slider("speed", "Швидкість", 0.2f, 3, 1).choice("style", "Варіант", "Частинки", "Кристали", "Кільця-орбіти").fx(0, 60, 220, 255));
    public static final Module BRIGHT = add(new Module("bright", "Яскравість (одиночна гра)", PREMIUM, false));
    public static final Module ZOOM = add(new Module("zoom", "Зум (клавіша Z)", "Світ", true)
            .slider("level", "Наближення (разів)", 2, 30, 8)
            .slider("smooth", "Швидкість анімації", 4, 25, 10));
    public static final Module FREELOOK = add(new Module("freelook", "Freelook (клавіша V)", "Світ", true));
    public static final Module TINT = add(new Module("tint", "Кольоровий фільтр", "Світ", false)
            .color(80, 60, 200).slider("strength", "Сила", 5, 90, 30));

    public static final Module KILL = add(new Module("kill", "Ефект вбивства", "Ефекти", true)
            .color(255, 60, 120).slider("count", "Частинки", 10, 80, 40).choice("style", "Варіант", "Вибух", "Блискавка", "Спіраль", "Душа", "Серця", "Феєрверк",
                    "Ударна хвиля", "Випадковий")
            .slider("size", "Масштаб", 0.5f, 2.5f, 1)
            .slider("time", "Тривалість (тіки)", 10, 60, 24)
            .choice("sound", "Звук", "Вимкнено", "Досвід", "Рівень", "Дзвін", "Грім", "Ковадло")
            .flag("flash", "Спалах екрана", true).fx(0, 255, 180, 40));
    public static final Module NUMBERS = add(new Module("numbers", "Цифри шкоди", "Ефекти", true)
            .color(255, 220, 60).slider("scale", "Розмір", 0.3f, 1.5f, 0.7f)
            .choice("unit", "Рахувати в", "Сердечках", "HP"));
    public static final Module CIRCLE = add(new Module("circle", "Коло навколо цілі", "Ефекти", true)
            .color(80, 255, 200).choice("style", "Варіант", "Хвиля", "Два кільця", "Орбіта").slider("speed", "Швидкість", 0.2f, 3, 1).fx(0, 90, 120, 255));
    public static final Module HAT = add(new Module("hat", "Капелюх (вигляд 3-ї особи)", "Ефекти", false)
            .color(255, 80, 200).slider("size", "Радіус", 0.3f, 1.2f, 0.6f).slider("height", "Висота", 0.1f, 0.8f, 0.35f).choice("style", "Форма", "Конус", "Німб", "Корона").fx(1, 90, 140, 255));
    public static final Module KILLS = add(new Module("kills", "Лічильник вбивств", "HUD", true));
    public static final Module SPEED = add(new Module("speed", "Швидкість і напрямок", "HUD", true));
    public static final Module NOTIFY = add(new Module("notify", "Сповіщення", "HUD", true));

    public static final Module ORES = add(new Module("ores", "Пошук руд (одиночна)", PREMIUM, false)
            .flag("diamond", "Алмази та уламки", true).flag("emerald", "Смарагди", true)
            .flag("gold", "Золото", false).flag("iron", "Залізо", false)
            .slider("radius", "Радіус", 8, 32, 20));
    public static final Module CHESTS = add(new Module("chests", "Пошук скринь (одиночна)", PREMIUM, false)
            .slider("range", "Дальність (блоки)", 8, 1000, 256).slider("limit", "Макс. кількість", 10, 500, 150)
            .choice("style", "Вигляд", "Скляний куб", "Кутики", "Кристал", "Лише рамка")
            .color(255, 170, 40).slider("width", "Товщина", 1, 8, 3).slider("fill", "Заливка", 0, 160, 60)
            .flag("glow", "Сяйво", true).flag("label", "Назва і відстань", true)
            .slider("text", "Розмір тексту", 0.2f, 1.5f, 0.5f).flag("marker", "Маркер над далекими", true)
            .flag("beam", "Промінь угору", false).flag("tracer", "Лінія до скрині", false)
            .flag("chest", "Звичайні скрині", true).flag("trapped", "Скрині-пастки", true)
            .flag("ender", "Ендер-скрині", true).flag("barrel", "Бочки", true)
            .flag("shulker", "Шалкери", true).flag("types", "Різні кольори за типом", true)
            .flag("minecart", "Вагонетки зі скринею", true));
    public static final Module LIGHT = add(new Module("light", "Місця спавну (одиночна)", PREMIUM, false)
            .color(255, 50, 50));
    public static final Module PATH = add(new Module("path", "Траєкторія (одиночна)", PREMIUM, true)
            .color(100, 255, 255).fx(3, 90, 100, 255));
    public static final Module ITEMS = add(new Module("items", "Предмети на землі", "Сутності", true)
            .color(255, 240, 120));
    public static final Module WINGS = add(new Module("wings", "Крила (вигляд 3-ї особи)", "Ефекти", false)
            .color(120, 200, 255).choice("style", "Форма", "Ангел", "Демон", "Метелик", "Кристали", "Енергія")
            .slider("size", "Розмір", 0.6f, 1.8f, 1.1f).slider("speed", "Швидкість змаху", 0, 3, 1)
            .slider("flap", "Сила змаху", 0, 0.8f, 0.3f).slider("spread", "Кут назад", -10, 70, 22)
            .slider("height", "Вище / нижче", -0.4f, 0.4f, 0).slider("back", "Відступ від спини", 0.1f, 0.6f, 0.22f)
            .slider("feathers", "Кількість пер", 6, 16, 11).flag("edge", "Світлі краї", true)
            .flag("real", "Реалістичні кольори", true)
            .flag("grad", "Градієнт 2 кольорів", true).slider("spin", "Швидкість градієнта", 0, 3, 1)
            .slider("r2", "Колір 2: червоний", 0, 255, 190).slider("g2", "Колір 2: зелений", 0, 255, 90)
            .slider("b2", "Колір 2: синій", 0, 255, 255));
    public static final Module SNOW = add(new Module("snow", "Об'єкти з неба", "Ефекти", false)
            .slider("density", "Щільність", 1, 20, 6).choice("style", "Тип", Weather.TYPES)
            .slider("size", "Розмір", 0.4f, 3, 1).slider("radius", "Радіус навколо", 4, 24, 12)
            .slider("fall", "Швидкість падіння", 0.1f, 3, 1).slider("sway", "Погойдування", 0, 3, 1)
            .slider("spin", "Обертання", 0, 3, 1));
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
            .choice("style", "Варіант", "Плавна", "Як у 1.7", "Випад", "Оберт", "Без руху", "Подвійний оберт",
                    "Широкий розмах")
            .slider("power", "Сила", 0.2f, 2, 1).slider("duration", "Тривалість (мс)", 200, 900, 420)
            .flag("soft", "М'яке опускання меча", true));
    public static final Module EAT = add(new Module("eat", "Анімація поїдання", "Руки", false)
            .choice("style", "Варіант", "Погойдування", "Оберт", "Пульсація", "Коло")
            .slider("power", "Сила", 0.2f, 2, 1).slider("speed", "Швидкість", 0.2f, 3, 1));
    public static final Module IDLE = add(new Module("idle", "Рух рук у спокої", "Руки", false)
            .choice("style", "Варіант", "Дихання", "Обертання предмета")
            .slider("speed", "Швидкість", 0.2f, 3, 1));

    public static final Module ENEMY_ARMOR = add(new Module("enemy_armor", "Броня противника", PREMIUM, false));
    public static final Module ENEMY_TOTEMS = add(new Module("enemy_totems", "Тотеми противника", PREMIUM, false));

    public static final Module WEB = add(new Module("web", "Швидше в павутині (LAN)", PREMIUM, false)
            .slider("speed", "Швидкість, %", 25, 70, 45));

    public static final Module FREECAM = add(new Module("freecam", "Freecam, клавіша B (мультиплеєр)", PREMIUM, false)
            .slider("speed", "Швидкість", 1, 15, 5));

    public static final Module AUTO_CRIT = add(new Module("auto_crit", "Тригербот (крит + звичайний удар)", PREMIUM, false)
            .choice("targets", "Кого бити", "Тільки мобів", "Усіх під прицілом")
            .choice("attack_mode", "Тип удару", "Тільки крит", "Крит + звичайний"));

    /** Separate Premium KillAura page; attack timing still respects Minecraft's vanilla cooldown. */
    public static final Module KILLAURA = add(new Module("killaura", "KillAura", KILLAURA_CATEGORY, false)
            .slider("range", "Дальність атаки", 2.5f, 4.5f, 3.2f)
            .flag("players", "Гравці", true)
            .flag("mobs", "Моби", false)
            .choice("priority", "Пріоритет цілі", "Найближча", "Найменше HP", "Ближче до прицілу")
            .choice("rotation", "Режим повороту", "Вимкнено", "Різкий", "Плавний").preset("rotation", 2)
            .choice("attack_mode", "Режим атаки", "Крит + звичайний", "Тільки крит")
            .slider("switch_delay", "Затримка зміни цілі (тіки)", 0, 8, 0)
            .flag("visible_only", "Лише видимі цілі", true));

    public static final Module AIM_ASSIST = add(new Module("aim_assist", "Аім асист", PREMIUM, false)
            .slider("range", "Дальність", 2, 6, 4.5f)
            .slider("cone", "Кут наведення", 3, 35, 18)
            .slider("strength", "Сила допомоги (%)", 5, 35, 15)
            .flag("players", "Гравці", true).flag("mobs", "Моби", false));

    public static final Module TARGET_PEARL = add(new Module("target_pearl", "Target Pearl", PREMIUM, false)
            .flag("players", "Відстежувати перли гравців", true)
            .slider("memory", "Час збереження цілі (тіки)", 20, 200, 100));

    public static final Module AUTO_TOTEM = add(new Module("auto_totem", "Авто-тотем (мультиплеєр)", PREMIUM, false)
            .slider("delay", "Затримка (тіки)", 1, 40, 6)
            .slider("health", "Коли HP ≤", 1, 20, 6)
            .flag("replace", "Замінювати предмет у лівій руці", true));

    public static final Module GFX = add(new Module("gfx", "Якість 3D-графіки", "Графіка", true)
            .slider("sides", "Граней у трубках", 3, 10, 8).slider("segments", "Гладкість кіл", 16, 72, 56)
            .slider("shade", "Сила затінення", 0, 1, 0.7f)
            .flag("sparks", "Іскри з фізикою", true).flag("smoke", "Дим і пил", true)
            .flag("flashes", "Спалахи світла", true).flag("vanilla", "Дим як у Minecraft", true).slider("amount", "Кількість частинок", 0.2f, 2.5f, 1));

    public static final Module MARKER = add(new Module("marker", "Мітка удару", "HUD", true)
            .slider("size", "Розмір", 0.6f, 2, 1).flag("text", "Напис під прицілом", false));
    public static final Module POTIONS = add(new Module("potions", "Зілля та ефекти", "HUD", true));
    public static final Module WARN = add(new Module("warn", "Попередження", "HUD", true)
            .slider("health", "HP для тривоги", 2, 12, 6).slider("durability", "Міцність, %", 3, 30, 10)
            .flag("sound", "Звук", true));
    public static final Module COUNTER = add(new Module("counter", "Лічильник предметів", "HUD", true));
    public static final Module DIRECTION = add(new Module("direction", "Напрямок шкоди", "HUD", true)
            .color(255, 50, 60).slider("radius", "Радіус", 20, 80, 38));

    public static final Module PROJECTILES = add(new Module("projectiles", "Сліди стріл і перлин", "Ефекти", true)
            .color(90, 220, 255).slider("length", "Довжина", 5, 40, 18).slider("width", "Товщина", 1, 6, 2)
            .fx(1, 190, 90, 255));
    public static final Module LANDING = add(new Module("landing", "Пил при приземленні", "Ефекти", true)
            .color(235, 225, 205).slider("size", "Масштаб", 0.5f, 2, 1));
    public static final Module BLOCKFX = add(new Module("blockfx", "Ефекти блоків", "Ефекти", true)
            .color(120, 220, 255).slider("count", "Уламки", 10, 80, 36));
    public static final Module CAPE = add(new Module("cape", "Плащ (вигляд 3-ї особи)", "Ефекти", false)
            .color(120, 30, 200).slider("length", "Довжина", 0.6f, 1.3f, 0.95f)
            .slider("speed", "Швидкість хвиль", 0.2f, 3, 1).flag("emblem", "Емблема", true)
            .flag("grad", "Градієнт 2 кольорів", true).slider("spin", "Швидкість градієнта", 0, 3, 0.4f)
            .slider("r2", "Колір 2: червоний", 0, 255, 30).slider("g2", "Колір 2: зелений", 0, 255, 90)
            .slider("b2", "Колір 2: синій", 0, 255, 220));

    public static final Module AURORA = add(new Module("aurora", "Північне сяйво", "Світ", false)
            .color(60, 255, 160).slider("strength", "Яскравість", 0.2f, 1, 0.7f).slider("speed", "Швидкість", 0.2f, 3, 1)
            .flag("grad", "Градієнт 2 кольорів", true).slider("spin", "Швидкість градієнта", 0, 3, 0.3f)
            .slider("r2", "Колір 2: червоний", 0, 255, 150).slider("g2", "Колір 2: зелений", 0, 255, 80)
            .slider("b2", "Колір 2: синій", 0, 255, 255));
    public static final Module NIGHT = add(new Module("night", "Зоряне небо", "Світ", false)
            .color(150, 90, 255).slider("strength", "Яскравість", 0.2f, 1, 0.8f).slider("stars", "Кількість зірок", 100, 700, 400)
            .flag("milky", "Чумацький Шлях", true).flag("nebula", "Туманності", true).flag("moon", "Великий місяць", true)
            .flag("photo", "Аніме на небі", true)
            .choice("quality", "Якість фото", "Середня", "Низька", "Висока", "Максимальна"));
    public static final Module METEORS = add(new Module("meteors", "Падаючі зірки", "Світ", false)
            .color(180, 220, 255).slider("count", "Кількість", 1, 12, 5));
    public static final Module FIREFLIES = add(new Module("fireflies", "Світлячки", "Світ", false)
            .color(210, 255, 110).slider("density", "Щільність", 0.1f, 1, 0.5f));
    public static final Module MOOD = add(new Module("mood", "Атмосфера екрана", "Світ", false)
            .choice("style", "Настрій", "Захід сонця", "Ніч", "Світанок", "Крижана", "Зловісна")
            .slider("strength", "Сила", 0.1f, 1, 0.5f).flag("vignette", "Темні краї", true));

    public static final Module AUTO_FPS = add(new Module("auto_fps", "Авто-якість (FPS)", "Графіка", true)
            .slider("fps", "Бажаний FPS", 30, 144, 50));

    static {
        Styles.register();
    }

    public static boolean locked(Module m) {
        return !premiumUnlocked && (m.category.equals(PREMIUM) || m.category.equals(KILLAURA_CATEGORY));
    }

    private static Module add(Module m) {
        ALL.add(m);
        return m;
    }

    private Modules() {
    }
}
