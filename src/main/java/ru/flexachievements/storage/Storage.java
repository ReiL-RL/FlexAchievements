package ru.flexachievements.storage;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface Storage {
    public void init();

    public int getProgress(UUID var1, String var2);

    public int addProgress(UUID var1, String var2, int var3);

    public boolean isUnlocked(UUID var1, String var2);

    public void unlock(UUID var1, String var2);

    public int getLevel(UUID var1);

    public int getLevelXp(UUID var1);

    public void setLevelData(UUID var1, int var2, int var3);

    public boolean isLevelRewardClaimed(UUID var1, int var2);

    public void claimLevelReward(UUID var1, int var2);

    public String getLanguage(UUID var1);

    public void setLanguage(UUID var1, String var2);

    /**
     * Reset progress for a player on an achievement (set to 0, remove unlock).
     */
    public default void resetProgress(UUID playerId, String achievementId) {
        // Default no-op — implementations should override
    }

    /**
     * Get the timestamp (epoch millis) when an achievement was unlocked.
     * Returns 0 if not unlocked or not tracked.
     */
    public default long getUnlockTime(UUID playerId, String achievementId) {
        return 0L;
    }

    /**
     * Get top players by unlocked achievement count.
     * Returns list of (UUID, count) pairs sorted descending.
     */
    public default List<Map.Entry<UUID, Integer>> getTopPlayers(int limit) {
        return new ArrayList<>();
    }

    public void close();
}

