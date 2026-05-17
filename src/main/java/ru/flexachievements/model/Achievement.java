package ru.flexachievements.model;

import ru.flexachievements.condition.ConditionEngine;
import ru.flexachievements.util.Text;

import java.util.List;
import java.util.Map;

/**
 * Модель достижения.
 * <p>
 * Содержит все данные одного достижения: идентификатор, название, категорию,
 * условия выполнения, награды и настройки отображения.
 */
public final class Achievement {

    private final String id;
    private final String name;
    private final String category;
    private final String icon;
    private final String lockedIcon;
    private final String unlockedIcon;
    private final boolean secret;
    private final String event;
    private final String customEvent;
    private final int target;
    private final List<String> description;
    private final Map<String, String> conditions;
    private final List<String> rewardCommands;
    private final int rewardLevelXp;
    private final String requires;
    private final boolean daily;
    private final boolean weekly;
    private final boolean repeatable;
    private final int groupTarget;

    public Achievement(String id, String name, String category, String icon,
                       String lockedIcon, String unlockedIcon, boolean secret,
                       String event, String customEvent, int target,
                       List<String> description, Map<String, String> conditions,
                       List<String> rewardCommands, int rewardLevelXp) {
        this(id, name, category, icon, lockedIcon, unlockedIcon, secret,
                event, customEvent, target, description, conditions,
                rewardCommands, rewardLevelXp, null, false, false, false, 0);
    }

    public Achievement(String id, String name, String category, String icon,
                       String lockedIcon, String unlockedIcon, boolean secret,
                       String event, String customEvent, int target,
                       List<String> description, Map<String, String> conditions,
                       List<String> rewardCommands, int rewardLevelXp, String requires) {
        this(id, name, category, icon, lockedIcon, unlockedIcon, secret,
                event, customEvent, target, description, conditions,
                rewardCommands, rewardLevelXp, requires, false, false, false, 0);
    }

    public Achievement(String id, String name, String category, String icon,
                       String lockedIcon, String unlockedIcon, boolean secret,
                       String event, String customEvent, int target,
                       List<String> description, Map<String, String> conditions,
                       List<String> rewardCommands, int rewardLevelXp,
                       String requires, boolean daily) {
        this(id, name, category, icon, lockedIcon, unlockedIcon, secret,
                event, customEvent, target, description, conditions,
                rewardCommands, rewardLevelXp, requires, daily, false, false, 0);
    }

    public Achievement(String id, String name, String category, String icon,
                       String lockedIcon, String unlockedIcon, boolean secret,
                       String event, String customEvent, int target,
                       List<String> description, Map<String, String> conditions,
                       List<String> rewardCommands, int rewardLevelXp,
                       String requires, boolean daily, boolean weekly,
                       boolean repeatable, int groupTarget) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.icon = icon;
        this.lockedIcon = lockedIcon;
        this.unlockedIcon = unlockedIcon;
        this.secret = secret;
        this.event = event;
        this.customEvent = customEvent;
        this.target = target;
        this.description = description;
        this.conditions = conditions;
        this.rewardCommands = rewardCommands;
        this.rewardLevelXp = rewardLevelXp;
        this.requires = requires;
        this.daily = daily;
        this.weekly = weekly;
        this.repeatable = repeatable;
        this.groupTarget = groupTarget;
    }

    /** Уникальный идентификатор достижения. */
    public String id() { return id; }

    /** Отображаемое название (может содержать цветовые коды). */
    public String name() { return name; }

    /** Категория, к которой относится достижение. */
    public String category() { return category; }

    /** Иконка по умолчанию (Material name). */
    public String icon() { return icon; }

    /** Иконка для невыполненного достижения. */
    public String lockedIcon() { return lockedIcon; }

    /** Иконка для выполненного достижения. */
    public String unlockedIcon() { return unlockedIcon; }

    /** Секретное ли достижение (скрыто до выполнения). */
    public boolean secret() { return secret; }

    /** Тип события, которое засчитывает прогресс (ENTITY_KILL, BLOCK_BREAK и т.д.). */
    public String event() { return event; }

    /** Кастомное событие (для фильтрации внутри одного типа). */
    public String customEvent() { return customEvent; }

    /** Целевое значение прогресса для выполнения. */
    public int target() { return target; }

    /** Описание достижения (строки lore). */
    public List<String> description() { return description; }

    /** Условия для засчитывания прогресса. */
    public Map<String, String> conditions() { return conditions; }

    /** Команды-награды при выполнении. */
    public List<String> rewardCommands() { return rewardCommands; }

    /** Количество XP уровня за выполнение. */
    public int rewardLevelXp() { return rewardLevelXp; }

    /** ID достижения-предпосылки (цепочка). */
    public String requires() { return requires; }

    /** Ежедневное ли достижение (сбрасывается каждый день). */
    public boolean daily() { return daily; }

    /** Еженедельное ли достижение (сбрасывается каждую неделю). */
    public boolean weekly() { return weekly; }

    /** Повторяемое ли достижение (можно выполнять многократно). */
    public boolean repeatable() { return repeatable; }

    /** Групповая цель — сколько уникальных игроков должны выполнить. 0 = обычное. */
    public int groupTarget() { return groupTarget; }

    /**
     * Проверяет, соответствует ли контекст события условиям этого достижения.
     */
    public boolean matches(Map<String, Object> context) {
        return ConditionEngine.matches(this.conditions, context);
    }

    /**
     * Возвращает название без цветовых кодов.
     */
    public String namePlain() {
        return Text.strip(this.name);
    }
}
