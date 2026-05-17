package ru.flexachievements.service;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.lang.LangManager;
import ru.flexachievements.level.LevelManager;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.reward.RewardManager;
import ru.flexachievements.storage.Storage;
import ru.flexachievements.vanilla.VanillaAdvancementManager;

import java.io.File;
import java.util.*;

public final class AchievementProgressService {
    private final FlexAchievementsPlugin plugin;
    private final Map<String, Achievement> achievements;
    private final Storage storage;
    private final RewardManager rewardManager;
    private final LevelManager levelManager;
    private final LangManager lang;
    private final VanillaAdvancementManager vanillaAdvancements;

    /** Group achievements: achievementId -> set of UUIDs that reached target */
    private final Map<String, Set<UUID>> groupCompleters = new HashMap<>();

    /** Event type index for O(1) lookup instead of iterating all achievements */
    private volatile Map<String, List<Achievement>> eventIndex = new HashMap<>();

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
        rebuildEventIndex();
    }

    /**
     * Rebuilds the event type index from the current achievements map.
     * Call this after achievements are reloaded.
     */
    public void rebuildEventIndex() {
        Map<String, List<Achievement>> newIndex = new HashMap<>();
        for (Achievement achievement : achievements.values()) {
            if (achievement == null || achievement.event() == null) continue;
            String key = achievement.event().toUpperCase();
            newIndex.computeIfAbsent(key, k -> new ArrayList<>()).add(achievement);
        }
        this.eventIndex = newIndex;
    }

    public void process(Player player, String event, Map<String, Object> context) {
        processAmount(player, event, context, 1);
    }

    public void processAmount(Player player, String event, Map<String, Object> context, int amount) {
        if (player == null || event == null || context == null) return;
        List<Achievement> matching = eventIndex.get(event.toUpperCase());
        if (matching == null || matching.isEmpty()) return;
        for (Achievement achievement : matching) {
            if (achievement == null) continue;
            if (achievement.customEvent() != null && !Objects.equals(achievement.customEvent(), context.get("custom_event"))) continue;

            // Daily achievement reset logic
            if (achievement.daily() && storage.isUnlocked(player.getUniqueId(), achievement.id())) {
                long unlockTime = storage.getUnlockTime(player.getUniqueId(), achievement.id());
                if (!isToday(unlockTime)) {
                    storage.resetProgress(player.getUniqueId(), achievement.id());
                    // Continue processing — it's a new day
                } else {
                    continue; // Already done today
                }
            }

            // Weekly achievement reset logic
            if (achievement.weekly() && storage.isUnlocked(player.getUniqueId(), achievement.id())) {
                long unlockTime = storage.getUnlockTime(player.getUniqueId(), achievement.id());
                if (!isThisWeek(unlockTime)) {
                    storage.resetProgress(player.getUniqueId(), achievement.id());
                    // Continue processing — it's a new week
                } else {
                    continue; // Already done this week
                }
            }

            // Repeatable achievement logic
            if (achievement.repeatable() && storage.isUnlocked(player.getUniqueId(), achievement.id())) {
                // Reset progress so it can be earned again
                storage.resetProgress(player.getUniqueId(), achievement.id());
                // Continue processing — allow re-earning
            }

            if (!achievement.repeatable() && storage.isUnlocked(player.getUniqueId(), achievement.id())) continue;

            // Chain check: if achievement requires another, check it's unlocked
            if (achievement.requires() != null && !achievement.requires().isEmpty()) {
                if (!storage.isUnlocked(player.getUniqueId(), achievement.requires())) continue;
            }
            if (!achievement.matches(context)) continue;

            // Group achievement logic
            if (achievement.groupTarget() > 0) {
                int progress = storage.addProgress(player.getUniqueId(), achievement.id(), Math.max(1, amount));
                if (progress >= achievement.target()) {
                    // This player reached the individual target — add to group completers
                    Set<UUID> completers = groupCompleters.computeIfAbsent(achievement.id(), k -> new HashSet<>());
                    completers.add(player.getUniqueId());
                    if (completers.size() >= achievement.groupTarget()) {
                        // Group target reached — unlock for all participants
                        for (UUID uuid : completers) {
                            Player participant = Bukkit.getPlayer(uuid);
                            if (participant != null && participant.isOnline()) {
                                if (!storage.isUnlocked(uuid, achievement.id())) {
                                    unlock(participant, achievement);
                                }
                            } else {
                                // Offline player — just unlock in storage
                                if (!storage.isUnlocked(uuid, achievement.id())) {
                                    storage.unlock(uuid, achievement.id());
                                }
                            }
                        }
                        completers.clear();
                    }
                }
                continue;
            }

            int progress = storage.addProgress(player.getUniqueId(), achievement.id(), Math.max(1, amount));
            if (progress >= achievement.target()) {
                unlock(player, achievement);
            } else {
                // Near-completion notification (80%+)
                notifyNearCompletion(player, achievement, progress);
            }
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

        // Category completion reward check
        checkCategoryCompletion(player, achievement);
    }

    /**
     * Checks if all achievements in the category are now unlocked.
     * If yes, gives the category completion reward.
     */
    private void checkCategoryCompletion(Player player, Achievement justUnlocked) {
        try {
            String category = justUnlocked.category();
            if (category == null || category.isEmpty()) return;

            // Check if ALL achievements in this category are unlocked
            for (Achievement ach : achievements.values()) {
                if (!category.equalsIgnoreCase(ach.category())) continue;
                if (!storage.isUnlocked(player.getUniqueId(), ach.id())) return; // Not all done
            }

            // All done — load category completion reward from categories.yml
            File categoriesFile = new File(plugin.getDataFolder(), "categories.yml");
            YamlConfiguration config = YamlConfiguration.loadConfiguration(categoriesFile);
            String rewardPath = "categories." + category + ".completion-reward";
            ConfigurationSection rewardSection = config.getConfigurationSection(rewardPath);
            if (rewardSection == null) return;

            List<String> commands = rewardSection.getStringList("commands");
            int levelXp = rewardSection.getInt("level_xp", 0);

            if (commands != null && !commands.isEmpty() && rewardManager != null) {
                for (String cmd : commands) {
                    rewardManager.runSingle(player, cmd.replace("%player%", player.getName()));
                }
            }

            if (levelXp > 0 && levelManager != null) {
                levelManager.addLevelXp(player, levelXp);
            }

            // Notify player
            try {
                if (plugin.isChatNotificationEnabled("messages.chat.category-completed", true)) {
                    Map<String, String> vars = new HashMap<>();
                    vars.put("category", category);
                    player.sendMessage(lang.msg(player, "category.completed", vars));
                }
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
    }

    private void notifyNearCompletion(Player player, Achievement achievement, int progress) {
        if (achievement.target() <= 1) return; // No point for target=1
        double percent = (double) progress / achievement.target();
        // Notify at 80% (only once — check if we just crossed the threshold)
        if (percent >= 0.8 && (progress - 1) < (int)(achievement.target() * 0.8)) {
            try {
                if (plugin.isChatNotificationEnabled("messages.chat.achievement-near", true)) {
                    Map<String, String> vars = new HashMap<>();
                    vars.put("achievement", achievement.namePlain());
                    vars.put("progress", String.valueOf(progress));
                    vars.put("target", String.valueOf(achievement.target()));
                    vars.put("percent", String.valueOf((int)(percent * 100)));
                    player.sendMessage(lang.msg(player, "achievement.near-completion", vars));
                }
            } catch (Throwable ignored) {}
        }
    }

    private boolean isToday(long timestamp) {
        if (timestamp <= 0) return false;
        Calendar now = Calendar.getInstance();
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(timestamp);
        return now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR);
    }

    private boolean isThisWeek(long timestamp) {
        if (timestamp <= 0) return false;
        Calendar now = Calendar.getInstance();
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(timestamp);
        return now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                && now.get(Calendar.WEEK_OF_YEAR) == then.get(Calendar.WEEK_OF_YEAR);
    }
}
