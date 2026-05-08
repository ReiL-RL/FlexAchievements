/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.entity.Player
 *  ru.flexachievements.FlexAchievementsPlugin
 *  ru.flexachievements.api.AchievementAPI
 */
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

    public void addProgress(Player player, String string, int n) {
        this.plugin.addProgress(player, string, n);
    }

    public void fireCustomEvent(Player player, String string, Map<String, Object> map) {
        HashMap<String, Object> hashMap = new HashMap<String, Object>(map == null ? Collections.<String, Object>emptyMap() : map);
        hashMap.put("custom_event", string);
        this.plugin.process(player, "CUSTOM", hashMap);
    }

    public void setPlayerLanguage(Player player, String string) {
        this.plugin.lang().setPlayerLanguage(player, string);
    }

    public String getPlayerLanguage(Player player) {
        return this.plugin.lang().getPlayerLanguage(player);
    }

    public void setDefaultLanguage(String string) {
        this.plugin.lang().setDefaultLanguage(string);
    }

    public String getDefaultLanguage() {
        return this.plugin.lang().getDefaultLanguage();
    }

    public Set<String> getAvailableLanguages() {
        return this.plugin.lang().getLanguages();
    }

    public String translate(Player player, String string, Map<String, String> map) {
        return this.plugin.lang().msg(player, string, map);
    }
}
