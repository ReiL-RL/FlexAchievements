package ru.flexachievements.service;

import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.config.AchievementLoader;
import ru.flexachievements.lang.LangManager;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.vanilla.VanillaAdvancementManager;

import java.util.Map;

public final class ReloadService {
    private final FlexAchievementsPlugin plugin;
    private final Map<String, Achievement> achievements;

    public ReloadService(FlexAchievementsPlugin plugin, Map<String, Achievement> achievements) {
        this.plugin = plugin;
        this.achievements = achievements;
    }

    public void reloadAll() {
        plugin.reloadConfig();
        LangManager lang = plugin.lang();
        if (lang != null) lang.reload();
        achievements.clear();
        achievements.putAll(new AchievementLoader(plugin).load());
        VanillaAdvancementManager vanillaAdvancements = plugin.vanillaAdvancements();
        if (vanillaAdvancements != null) vanillaAdvancements.reloadSettings();
    }

    public void rebuildVanilla(boolean force) {
        VanillaAdvancementManager vanillaAdvancements = plugin.vanillaAdvancements();
        if (vanillaAdvancements == null) return;
        if (!plugin.isVanillaEnabled()) {
            plugin.getLogger().info("[VanillaAdvancements] Disabled in config.yml");
            return;
        }
        if (!force) {
            try { if (!plugin.getConfig().getBoolean("vanilla-advancements.regenerate-on-plugin-reload", true)) return; } catch (Throwable ignored) {}
        }
        vanillaAdvancements.rebuildDatapack(achievements);
    }
}
