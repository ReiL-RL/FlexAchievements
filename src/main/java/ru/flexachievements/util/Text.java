package ru.flexachievements.util;

import net.enelson.sopli.lib.SopLib;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Утилиты для работы с текстом: цвета, плейсхолдеры, рендеринг.
 */
public final class Text {

    private Text() {}

    /**
     * Подставляет PlaceholderAPI плейсхолдеры, если плагин доступен.
     */
    public static String placeholders(Player player, String text) {
        String value = text == null ? "" : text;
        if (player == null) return value;
        try {
            Object plugin = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
            if (plugin == null) return value;
            Class<?> papiClass = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            Method method = papiClass.getMethod("setPlaceholders", Player.class, String.class);
            Object result = method.invoke(null, player, value);
            return result == null ? value : String.valueOf(result);
        } catch (Throwable ignored) {
            return value;
        }
    }

    /**
     * Переводит цветовые коды (&amp;a, &amp;b и т.д.) в Minecraft-формат.
     * Использует SopLib если доступен, иначе стандартный ChatColor.
     */
    public static String color(String text) {
        String value = text == null ? "" : text;
        SopLib sopLib = SopLib.getInstance();
        if (sopLib != null) {
            try {
                return sopLib.getTextUtils().color(value);
            } catch (Throwable ignored) {
            }
        }
        return ChatColor.translateAlternateColorCodes('&', value);
    }

    /**
     * Полный рендеринг строки: плейсхолдеры + цвета.
     */
    public static String render(Player player, String text) {
        return color(placeholders(player, text));
    }

    /**
     * Рендерит список строк (плейсхолдеры + цвета для каждой).
     */
    public static List<String> renderList(Player player, List<String> lines) {
        List<String> result = new ArrayList<>();
        if (lines == null) return result;
        for (String line : lines) {
            result.add(render(player, line));
        }
        return result;
    }

    /**
     * Убирает все цветовые коды из строки.
     */
    public static String strip(String text) {
        return ChatColor.stripColor(color(text == null ? "" : text));
    }
}
