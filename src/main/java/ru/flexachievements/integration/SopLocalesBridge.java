package ru.flexachievements.integration;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Locale;

public final class SopLocalesBridge {
    private final Plugin plugin;
    private final Object localeService;
    private final Method getLanguageMethod;
    private final Method updateLanguageMethod;
    private final Method checkLanguageMethod;

    private SopLocalesBridge(Plugin plugin, Object localeService, Method getLanguageMethod, Method updateLanguageMethod, Method checkLanguageMethod) {
        this.plugin = plugin;
        this.localeService = localeService;
        this.getLanguageMethod = getLanguageMethod;
        this.updateLanguageMethod = updateLanguageMethod;
        this.checkLanguageMethod = checkLanguageMethod;
    }

    public static SopLocalesBridge find() {
        try {
            Plugin plugin = Bukkit.getPluginManager().getPlugin("SopLocales");
            if (plugin == null || !plugin.isEnabled()) return null;
            Method getLocaleService = plugin.getClass().getMethod("getLocaleService");
            Object localeService = getLocaleService.invoke(plugin);
            if (localeService == null) return null;

            Method getLanguage = localeService.getClass().getMethod("getLanguage", Player.class);
            Method updateLanguage = localeService.getClass().getMethod("updateLanguage", Player.class, String.class);
            Method checkLanguage = localeService.getClass().getMethod("checkLanguage", String.class);
            return new SopLocalesBridge(plugin, localeService, getLanguage, updateLanguage, checkLanguage);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public boolean isAvailable() {
        return plugin != null && plugin.isEnabled();
    }

    public String getLanguage(Player player) {
        try {
            Object value = getLanguageMethod.invoke(localeService, player);
            return value == null ? null : String.valueOf(value);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public boolean updateLanguage(Player player, String language) {
        String target = resolveSupportedLanguage(language);
        if (target == null) return false;
        try {
            updateLanguageMethod.invoke(localeService, player, target);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private String resolveSupportedLanguage(String language) {
        if (language == null || language.trim().isEmpty()) return null;
        String normalized = language.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        String prefix = normalized.contains("_") ? normalized.substring(0, normalized.indexOf('_')) : normalized;
        String[] candidates = new String[] { normalized, prefix, prefix + "_" + prefix };
        for (String candidate : candidates) {
            if (candidate != null && checkLanguage(candidate)) return candidate;
        }
        return null;
    }

    private boolean checkLanguage(String language) {
        try {
            Object value = checkLanguageMethod.invoke(localeService, language);
            return value instanceof Boolean && (Boolean) value;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
