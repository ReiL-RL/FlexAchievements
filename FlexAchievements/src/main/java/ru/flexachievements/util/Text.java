/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.ChatColor
 *  ru.flexachievements.util.Text
 */
package ru.flexachievements.util;

import net.enelson.sopli.lib.SopLib;
import org.bukkit.ChatColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/*
 * Exception performing whole class analysis ignored.
 */
public final class Text {
    public static String placeholders(Player player, String string) {
        String value = string == null ? "" : string;
        if (player == null) {
            return value;
        }
        try {
            Object plugin = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
            if (plugin == null) {
                return value;
            }
            Class<?> placeholderApiClass = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            Method method = placeholderApiClass.getMethod("setPlaceholders", Player.class, String.class);
            Object result = method.invoke(null, player, value);
            return result == null ? value : String.valueOf(result);
        }
        catch (Throwable ignored) {
            return value;
        }
    }

    public static String color(String string) {
        String value = string == null ? "" : string;
        SopLib sopLib = SopLib.getInstance();
        if (sopLib != null) {
            try {
                return sopLib.getTextUtils().color(value);
            }
            catch (Throwable ignored) {
            }
        }
        return ChatColor.translateAlternateColorCodes((char)'&', (String)value);
    }

    public static String render(Player player, String string) {
        return color(placeholders(player, string));
    }

    public static List<String> renderList(Player player, List<String> lines) {
        ArrayList<String> result = new ArrayList<String>();
        if (lines == null) {
            return result;
        }
        for (String line : lines) {
            result.add(render(player, line));
        }
        return result;
    }

    public static String strip(String string) {
        return ChatColor.stripColor((String)Text.color((String)(string == null ? "" : string)));
    }
}
