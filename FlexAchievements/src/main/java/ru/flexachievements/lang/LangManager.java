/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  ru.flexachievements.FlexAchievementsPlugin
 *  ru.flexachievements.lang.LangManager
 *  ru.flexachievements.util.Text
 */
package ru.flexachievements.lang;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.integration.SopLocalesBridge;
import ru.flexachievements.util.Text;

public final class LangManager {
    private final FlexAchievementsPlugin plugin;
    private final Map<String, YamlConfiguration> languages = new HashMap();
    private SopLocalesBridge sopLocalesBridge;
    private String defaultLanguage;

    public LangManager(FlexAchievementsPlugin flexAchievementsPlugin) {
        this.plugin = flexAchievementsPlugin;
    }

    public void init() {
        this.defaultLanguage = this.plugin.getConfig().getString("language.default", "ru").toLowerCase(Locale.ROOT);
        this.plugin.getDataFolder().mkdirs();
        File file = new File(this.plugin.getDataFolder(), "lang");
        file.mkdirs();
        this.saveLang("ru.yml");
        this.saveLang("en.yml");
        this.reload();
    }

    private void saveLang(String string) {
        try {
            this.plugin.saveResource("lang/" + string, false);
        }
        catch (IllegalArgumentException illegalArgumentException) {
            // empty catch block
        }
    }

    public void reload() {
        this.languages.clear();
        this.sopLocalesBridge = this.isSopLocalesEnabled() ? SopLocalesBridge.find() : null;
        File file2 = new File(this.plugin.getDataFolder(), "lang");
        File[] fileArray = file2.listFiles((file, string) -> string.endsWith(".yml"));
        if (fileArray == null) {
            return;
        }
        for (File file3 : fileArray) {
            String string2 = file3.getName().substring(0, file3.getName().length() - 4).toLowerCase(Locale.ROOT);
            this.languages.put(string2, YamlConfiguration.loadConfiguration((File)file3));
        }
    }

    public Set<String> getLanguages() {
        return Collections.unmodifiableSet(this.languages.keySet());
    }

    public String getDefaultLanguage() {
        return this.defaultLanguage;
    }

    public void setDefaultLanguage(String string) {
        this.defaultLanguage = string.toLowerCase(Locale.ROOT);
    }

    public String getPlayerLanguage(Player player) {
        if (player == null) {
            return this.normalizeLanguageCode(this.defaultLanguage);
        }
        String string = this.plugin.storage() == null ? null : this.plugin.storage().getLanguage(player.getUniqueId());
        if (string != null && !string.isBlank()) {
            return this.normalizeLanguageCode(string);
        }
        if (player != null && this.sopLocalesBridge != null && this.sopLocalesBridge.isAvailable()) {
            String external = this.sopLocalesBridge.getLanguage(player);
            if (external != null && !external.isBlank()) {
                return this.normalizeLanguageCode(external);
            }
        }
        return this.normalizeLanguageCode(this.defaultLanguage);
    }

    public void setPlayerLanguage(Player player, String string) {
        if (this.plugin.storage() != null) {
            this.plugin.storage().setLanguage(player.getUniqueId(), this.normalizeLanguageCode(string));
        }
        if (player != null && this.sopLocalesBridge != null && this.sopLocalesBridge.isAvailable()) {
            this.sopLocalesBridge.updateLanguage(player, string);
        }
    }

    public String raw(String string, String string2, String string3) {
        String normalized = this.normalizeLanguageCode(string);
        YamlConfiguration yamlConfiguration = this.languages.getOrDefault(normalized, (YamlConfiguration)this.languages.get(this.defaultLanguage));
        if (yamlConfiguration == null) {
            return string3;
        }
        return yamlConfiguration.getString(string2, string3);
    }

    public String raw(Player player, String path, String fallback) {
        return Text.placeholders(player, this.raw(player == null ? this.defaultLanguage : this.getPlayerLanguage(player), path, fallback));
    }

    public List<String> rawList(String language, String path, List<String> fallback) {
        String normalized = this.normalizeLanguageCode(language);
        YamlConfiguration yamlConfiguration = this.languages.getOrDefault(normalized, (YamlConfiguration)this.languages.get(this.defaultLanguage));
        if (yamlConfiguration == null) {
            return fallback;
        }
        List<String> lines = yamlConfiguration.getStringList(path);
        return lines == null || lines.isEmpty() ? fallback : new ArrayList<String>(lines);
    }

    public List<String> rawList(Player player, String path, List<String> fallback) {
        return Text.renderList(player, this.rawList(player == null ? this.defaultLanguage : this.getPlayerLanguage(player), path, fallback));
    }

    public String msg(Player player, String string, Map<String, String> map) {
        String string2 = player == null ? this.defaultLanguage : this.getPlayerLanguage(player);
        String string3 = this.raw(string2, "prefix", "");
        String string4 = this.raw(string2, string, string);
        if (!string.equals("prefix")) {
            string4 = string4.replace("%prefix%", string3);
        }
        if (map != null) {
            for (Map.Entry<String, String> entry : map.entrySet()) {
                string4 = string4.replace("%" + entry.getKey() + "%", entry.getValue());
            }
        }
        return Text.render(player, string4);
    }

    public String msg(Player player, String string) {
        return this.msg(player, string, Collections.emptyMap());
    }

    private boolean isSopLocalesEnabled() {
        return this.plugin.getConfig().getBoolean("language.use-soplocales-if-available", true);
    }

    private String normalizeLanguageCode(String language) {
        if (language == null || language.isBlank()) {
            return this.defaultLanguage;
        }
        String normalized = language.toLowerCase(Locale.ROOT).replace('-', '_').trim();
        if (this.languages.containsKey(normalized)) {
            return normalized;
        }
        int separator = normalized.indexOf('_');
        if (separator > 0) {
            String prefix = normalized.substring(0, separator);
            if (this.languages.containsKey(prefix)) {
                return prefix;
            }
        }
        return normalized;
    }
}
