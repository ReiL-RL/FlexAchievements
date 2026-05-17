package ru.flexachievements.api;

import java.util.HashMap;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;

public final class AchievementAPI {
    private final FlexAchievementsPlugin plugin;

    public AchievementAPI(FlexAchievementsPlugin flexAchievementsPlugin) {
        this.plugin = flexAchievementsPlugin;
    }

    // === Progress ===

    public void addProgress(Player player, String achievementId, int amount) {
        this.plugin.addProgress(player, achievementId, amount);
    }

    /**
     * Get current progress for a player on an achievement.
     */
    public int getProgress(Player player, String achievementId) {
        return this.plugin.storage().getProgress(player.getUniqueId(), achievementId);
    }

    /**
     * Check if an achievement is unlocked for a player.
     */
    public boolean isUnlocked(Player player, String achievementId) {
        return this.plugin.storage().isUnlocked(player.getUniqueId(), achievementId);
    }

    /**
     * Get total number of unlocked achievements for a player.
     */
    public int getUnlockedCount(Player player) {
        int count = 0;
        for (String id : this.plugin.achievements().keySet()) {
            if (this.plugin.storage().isUnlocked(player.getUniqueId(), id)) count++;
        }
        return count;
    }

    /**
     * Get total number of achievements.
     */
    public int getTotalCount() {
        return this.plugin.achievements().size();
    }

    /**
     * Reset progress for a player on an achievement.
     */
    public void resetProgress(Player player, String achievementId) {
        this.plugin.storage().resetProgress(player.getUniqueId(), achievementId);
    }

    // === Events ===

    public void fireCustomEvent(Player player, String eventName, Map<String, Object> context) {
        HashMap<String, Object> hashMap = new HashMap<String, Object>(context == null ? Collections.<String, Object>emptyMap() : context);
        hashMap.put("custom_event", eventName);
        this.plugin.process(player, "CUSTOM", hashMap);
    }

    /**
     * Fire a VoidRift event (convenience method for VoidRift integration).
     * Event types: VOIDRIFT_EVENT_JOIN, VOIDRIFT_EVENT_COMPLETE, VOIDRIFT_BOSS_KILL, VOIDRIFT_WAVE_CLEAR
     */
    public void fireVoidRiftEvent(Player player, String voidriftEventType, Map<String, Object> context) {
        HashMap<String, Object> hashMap = new HashMap<String, Object>(context == null ? Collections.<String, Object>emptyMap() : context);
        this.plugin.process(player, voidriftEventType, hashMap);
    }

    // === Language ===

    public void setPlayerLanguage(Player player, String language) {
        this.plugin.lang().setPlayerLanguage(player, language);
    }

    public String getPlayerLanguage(Player player) {
        return this.plugin.lang().getPlayerLanguage(player);
    }

    public void setDefaultLanguage(String language) {
        this.plugin.lang().setDefaultLanguage(language);
    }

    public String getDefaultLanguage() {
        return this.plugin.lang().getDefaultLanguage();
    }

    public Set<String> getAvailableLanguages() {
        return this.plugin.lang().getLanguages();
    }

    public String translate(Player player, String key, Map<String, String> vars) {
        return this.plugin.lang().msg(player, key, vars);
    }
}
