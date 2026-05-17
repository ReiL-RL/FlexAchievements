package ru.flexachievements.config;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.model.Achievement;

public final class AchievementLoader {
    private final FlexAchievementsPlugin plugin;

    public AchievementLoader(FlexAchievementsPlugin flexAchievementsPlugin) {
        this.plugin = flexAchievementsPlugin;
    }

    public Map<String, Achievement> load() {
        File file = new File(this.plugin.getDataFolder(), "achievements.yml");
        YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)file);
        LinkedHashMap<String, Achievement> linkedHashMap = new LinkedHashMap<String, Achievement>();
        ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("achievements");
        if (configurationSection == null) {
            return linkedHashMap;
        }
        for (String string : configurationSection.getKeys(false)) {
            ConfigurationSection configurationSection2 = configurationSection.getConfigurationSection(string);
            if (configurationSection2 == null) continue;
            ConfigurationSection configurationSection3 = configurationSection2.getConfigurationSection("conditions");
            LinkedHashMap<String, String> linkedHashMap2 = new LinkedHashMap<String, String>();
            if (configurationSection3 != null) {
                for (String string2 : configurationSection3.getKeys(true)) {
                    if (configurationSection3.isConfigurationSection(string2)) continue;
                    linkedHashMap2.put(string2, String.valueOf(configurationSection3.get(string2)));
                }
            }
            List list = configurationSection2.getStringList("rewards.commands");
            String requires = configurationSection2.getString("requires", null);
            boolean daily = configurationSection2.getBoolean("daily", false);
            boolean weekly = configurationSection2.getBoolean("weekly", false);
            boolean repeatable = configurationSection2.getBoolean("repeatable", false);
            int groupTarget = configurationSection2.getInt("group-target", 0);
            linkedHashMap.put(string, new Achievement(string, configurationSection2.getString("name", string), configurationSection2.getString("category", "default"), configurationSection2.getString("icon", null), configurationSection2.getString("locked-icon", this.plugin.getConfig().getString("gui.default-locked-icon", "COAL")), configurationSection2.getString("unlocked-icon", this.plugin.getConfig().getString("gui.default-unlocked-icon", "DIAMOND")), configurationSection2.getBoolean("secret"), configurationSection2.getString("event", "CUSTOM"), configurationSection2.getString("custom_event", null), configurationSection2.getInt("target", 1), configurationSection2.getStringList("description"), linkedHashMap2, list, configurationSection2.getInt("rewards.level_xp", 0), requires, daily, weekly, repeatable, groupTarget));
        }
        return linkedHashMap;
    }
}

