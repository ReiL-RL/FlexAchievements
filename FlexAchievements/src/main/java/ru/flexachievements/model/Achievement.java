package ru.flexachievements.model;

import ru.flexachievements.condition.ConditionEngine;
import ru.flexachievements.util.Text;

import java.util.List;
import java.util.Map;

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

    public Achievement(String id, String name, String category, String icon, String lockedIcon, String unlockedIcon, boolean secret, String event, String customEvent, int target, List<String> description, Map<String, String> conditions, List<String> rewardCommands, int rewardLevelXp) {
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
    }

    public String id() { return id; }
    public String name() { return name; }
    public String category() { return category; }
    public String icon() { return icon; }
    public String lockedIcon() { return lockedIcon; }
    public String unlockedIcon() { return unlockedIcon; }
    public boolean secret() { return secret; }
    public String event() { return event; }
    public String customEvent() { return customEvent; }
    public int target() { return target; }
    public List<String> description() { return description; }
    public Map<String, String> conditions() { return conditions; }
    public List<String> rewardCommands() { return rewardCommands; }
    public int rewardLevelXp() { return rewardLevelXp; }

    public boolean matches(Map<String, Object> map) {
        return ConditionEngine.matches(this.conditions, map);
    }

    public String namePlain() {
        return Text.strip(this.name);
    }
}
