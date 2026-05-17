package ru.flexachievements.storage;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import ru.flexachievements.FlexAchievementsPlugin;

public final class SqlStorage
implements Storage {
    private final FlexAchievementsPlugin plugin;
    private final Map<String, Integer> progress = new HashMap();
    private final Set<String> unlocked = new HashSet();
    private final Map<String, Long> unlockTimes = new HashMap();
    private final Map<UUID, int[]> levels = new HashMap();
    private final Set<String> claimedLevels = new HashSet();
    private final Map<UUID, String> languages = new HashMap();
    private File file;

    public SqlStorage(FlexAchievementsPlugin flexAchievementsPlugin) {
        this.plugin = flexAchievementsPlugin;
    }

    public void init() {
        this.plugin.getDataFolder().mkdirs();
        this.file = new File(this.plugin.getDataFolder(), "data.properties");
        this.load();
    }

    private String key(UUID uUID, String string) {
        return String.valueOf(uUID) + ":" + string;
    }

    private String levelKey(UUID uUID, int n) {
        return String.valueOf(uUID) + ":" + n;
    }

    public int getProgress(UUID uUID, String string) {
        return this.progress.getOrDefault(this.key(uUID, string), 0);
    }

    public int addProgress(UUID uUID, String string, int n) {
        int n2 = this.getProgress(uUID, string) + n;
        this.progress.put(this.key(uUID, string), n2);
        this.save();
        return n2;
    }

    public boolean isUnlocked(UUID uUID, String string) {
        return this.unlocked.contains(this.key(uUID, string));
    }

    public void unlock(UUID uUID, String string) {
        this.unlocked.add(this.key(uUID, string));
        this.unlockTimes.put(this.key(uUID, string), System.currentTimeMillis());
        this.save();
    }

    public int getLevel(UUID uUID) {
        return this.levels.computeIfAbsent(uUID, ignored -> new int[]{0, 0})[0];
    }

    public int getLevelXp(UUID uUID) {
        return this.levels.computeIfAbsent(uUID, ignored -> new int[]{0, 0})[1];
    }

    public void setLevelData(UUID uUID, int n, int n2) {
        this.levels.put(uUID, new int[]{n, n2});
        this.save();
    }

    public boolean isLevelRewardClaimed(UUID uUID, int n) {
        return this.claimedLevels.contains(this.levelKey(uUID, n));
    }

    public void claimLevelReward(UUID uUID, int n) {
        this.claimedLevels.add(this.levelKey(uUID, n));
        this.save();
    }

    public String getLanguage(UUID uUID) {
        return (String)this.languages.get(uUID);
    }

    public void setLanguage(UUID uUID, String string) {
        this.languages.put(uUID, string);
        this.save();
    }

    @Override
    public void resetProgress(UUID uUID, String string) {
        this.progress.remove(this.key(uUID, string));
        this.unlocked.remove(this.key(uUID, string));
        this.unlockTimes.remove(this.key(uUID, string));
        this.save();
    }

    @Override
    public long getUnlockTime(UUID uUID, String string) {
        Long time = this.unlockTimes.get(this.key(uUID, string));
        return time == null ? 0L : time;
    }

    @Override
    public List<Map.Entry<UUID, Integer>> getTopPlayers(int limit) {
        Map<UUID, Integer> counts = new HashMap<>();
        for (String key : this.unlocked) {
            int colonIndex = key.indexOf(':');
            if (colonIndex <= 0) continue;
            try {
                UUID uuid = UUID.fromString(key.substring(0, colonIndex));
                counts.merge(uuid, 1, Integer::sum);
            } catch (Throwable ignored) {}
        }
        List<Map.Entry<UUID, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        return sorted.subList(0, Math.min(limit, sorted.size()));
    }

    public void close() {
        this.save();
    }

    private void load() {
        if (this.file == null || !this.file.exists()) {
            return;
        }
        Properties properties = new Properties();
        try (FileInputStream fileInputStream = new FileInputStream(this.file);){
            properties.load(fileInputStream);
        }
        catch (IOException iOException) {
            this.plugin.getLogger().warning(iOException.getMessage());
            return;
        }
        for (String string : properties.stringPropertyNames()) {
            String string2 = properties.getProperty(string, "");
            if (string.startsWith("progress.")) {
                this.progress.put(string.substring(9), Integer.parseInt(string2));
                continue;
            }
            if (string.startsWith("unlocked.")) {
                this.unlocked.add(string.substring(9));
                continue;
            }
            if (string.startsWith("unlock_time.")) {
                this.unlockTimes.put(string.substring(12), Long.parseLong(string2));
                continue;
            }
            if (string.startsWith("level.")) {
                UUID uUID = UUID.fromString(string.substring(6));
                String[] stringArray = string2.split(",", 2);
                this.levels.put(uUID, new int[]{Integer.parseInt(stringArray[0]), stringArray.length > 1 ? Integer.parseInt(stringArray[1]) : 0});
                continue;
            }
            if (string.startsWith("claimed.")) {
                this.claimedLevels.add(string.substring(8));
                continue;
            }
            if (!string.startsWith("language.")) continue;
            this.languages.put(UUID.fromString(string.substring(9)), string2);
        }
    }

    private void save() {
        if (this.file == null) {
            return;
        }
        Properties properties = new Properties();
        this.progress.forEach((string, n) -> properties.setProperty("progress." + string, String.valueOf(n)));
        this.unlocked.forEach(string -> properties.setProperty("unlocked." + string, "1"));
        this.unlockTimes.forEach((string, time) -> properties.setProperty("unlock_time." + string, String.valueOf(time)));
        this.levels.forEach((uUID, nArray) -> properties.setProperty("level." + String.valueOf(uUID), nArray[0] + "," + nArray[1]));
        this.claimedLevels.forEach(string -> properties.setProperty("claimed." + string, "1"));
        this.languages.forEach((uUID, string) -> properties.setProperty("language." + String.valueOf(uUID), (String)string));
        try (FileOutputStream fileOutputStream = new FileOutputStream(this.file);){
            properties.store(fileOutputStream, "FlexAchievements data");
        }
        catch (IOException iOException) {
            this.plugin.getLogger().warning(iOException.getMessage());
        }
    }
}
