/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.entity.Player
 *  ru.flexachievements.FlexAchievementsPlugin
 *  ru.flexachievements.level.LevelManager
 *  ru.flexachievements.reward.RewardManager
 *  ru.flexachievements.storage.Storage
 */
package ru.flexachievements.level;

import java.util.Map;
import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.reward.RewardManager;
import ru.flexachievements.storage.Storage;

public final class LevelManager {
    private final FlexAchievementsPlugin plugin;
    private final Storage storage;
    private final RewardManager rewards;

    public LevelManager(FlexAchievementsPlugin flexAchievementsPlugin, Storage storage, RewardManager rewardManager) {
        this.plugin = flexAchievementsPlugin;
        this.storage = storage;
        this.rewards = rewardManager;
    }

    public void addLevelXp(Player player, int n) {
        int n2;
        int n3 = this.storage.getLevel(player.getUniqueId());
        for (n2 = this.storage.getLevelXp(player.getUniqueId()) + n; n2 >= this.needed(n3); n2 -= this.needed(n3)) {
            ++n3;
            if (this.plugin.isChatNotificationEnabled("messages.chat.level-up", false)) {
                java.util.Map<String, String> vars = new java.util.HashMap<String, String>();
                vars.put("level", String.valueOf(n3));
                player.sendMessage(this.plugin.lang().msg(player, "level.up", vars));
            }
        }
        this.storage.setLevelData(player.getUniqueId(), n3, n2);
    }

    public int needed(int n) {
        return 100 + n * 50;
    }

    public int level(Player player) {
        return this.storage.getLevel(player.getUniqueId());
    }

    public int xp(Player player) {
        return this.storage.getLevelXp(player.getUniqueId());
    }

    public String progress(Player player) {
        return this.xp(player) + "/" + this.needed(this.level(player));
    }

    public String progressBar(Player player) {
        int n;
        int n2 = this.plugin.getConfig().getInt("leveling.progress-bars", 20);
        int n3 = this.xp(player);
        int n4 = Math.max(1, this.needed(this.level(player)));
        int n5 = Math.max(0, Math.min(n2, (int)Math.floor((double)n3 / (double)n4 * (double)n2)));
        String string = this.plugin.getConfig().getString("leveling.progress-filled", "&a|");
        String string2 = this.plugin.getConfig().getString("leveling.progress-empty", "&7|");
        StringBuilder stringBuilder = new StringBuilder();
        for (n = 0; n < n2; ++n) {
            stringBuilder.append(n < n5 ? string : string2);
        }
        n = (int)Math.floor((double)n3 / (double)n4 * 100.0);
        return stringBuilder.toString() + " &e" + Math.max(0, Math.min(100, n)) + "%";
    }
}
