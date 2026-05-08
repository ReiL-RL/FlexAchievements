package ru.flexachievements.service;

import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.lang.LangManager;
import ru.flexachievements.level.LevelManager;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.reward.RewardManager;
import ru.flexachievements.storage.Storage;
import ru.flexachievements.vanilla.VanillaAdvancementManager;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class AchievementProgressService {
    private final FlexAchievementsPlugin plugin;
    private final Map<String, Achievement> achievements;
    private final Storage storage;
    private final RewardManager rewardManager;
    private final LevelManager levelManager;
    private final LangManager lang;
    private final VanillaAdvancementManager vanillaAdvancements;

    public AchievementProgressService(
            FlexAchievementsPlugin plugin,
            Map<String, Achievement> achievements,
            Storage storage,
            RewardManager rewardManager,
            LevelManager levelManager,
            LangManager lang,
            VanillaAdvancementManager vanillaAdvancements
    ) {
        this.plugin = plugin;
        this.achievements = achievements;
        this.storage = storage;
        this.rewardManager = rewardManager;
        this.levelManager = levelManager;
        this.lang = lang;
        this.vanillaAdvancements = vanillaAdvancements;
    }

    public void process(Player player, String event, Map<String, Object> context) {
        processAmount(player, event, context, 1);
    }

    public void processAmount(Player player, String event, Map<String, Object> context, int amount) {
        if (player == null || event == null || context == null) return;
        for (Achievement achievement : achievements.values()) {
            if (achievement == null) continue;
            if (!achievement.event().equalsIgnoreCase(event)) continue;
            if (achievement.customEvent() != null && !Objects.equals(achievement.customEvent(), context.get("custom_event"))) continue;
            if (storage.isUnlocked(player.getUniqueId(), achievement.id())) continue;
            if (!achievement.matches(context)) continue;
            int progress = storage.addProgress(player.getUniqueId(), achievement.id(), Math.max(1, amount));
            if (progress >= achievement.target()) unlock(player, achievement);
        }
    }

    public void addProgress(Player player, String achievementId, int amount) {
        Achievement achievement = achievements.get(achievementId);
        if (player == null || achievement == null) return;
        if (storage.isUnlocked(player.getUniqueId(), achievement.id())) return;
        int progress = storage.addProgress(player.getUniqueId(), achievement.id(), amount);
        if (progress >= achievement.target()) unlock(player, achievement);
    }

    private void unlock(Player player, Achievement achievement) {
        storage.unlock(player.getUniqueId(), achievement.id());
        if (vanillaAdvancements != null) vanillaAdvancements.grantAchievement(player, achievement);
        if (rewardManager != null) rewardManager.giveAchievementRewards(player, achievement);

        int xp = achievement.rewardLevelXp();
        if (xp > 0 && levelManager != null) levelManager.addLevelXp(player, xp);

        try {
            Map<String, String> vars = new HashMap<>();
            vars.put("achievement", achievement.namePlain());
            vars.put("points", String.valueOf(xp));
            if (plugin.isChatNotificationEnabled("messages.chat.achievement-unlocked", false)) {
                player.sendMessage(lang.msg(player, "achievement.unlocked", vars));
            }
        } catch (Throwable ignored) {}

        if (rewardManager != null) {
            plugin.runSync(new Runnable() {
                @Override
                public void run() {
                    rewardManager.playUnlockEffects(player, achievement);
                }
            });
        }
    }
}
