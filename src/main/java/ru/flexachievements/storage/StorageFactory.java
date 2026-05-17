package ru.flexachievements.storage;

import net.enelson.sopli.lib.SopLib;
import ru.flexachievements.FlexAchievementsPlugin;

public final class StorageFactory {
    public static Storage create(FlexAchievementsPlugin flexAchievementsPlugin) {
        String type = "file";
        try {
            type = flexAchievementsPlugin.getConfig().getString("storage.type", "file");
        } catch (Throwable ignored) {
        }
        if (type != null) {
            String normalized = type.trim().toLowerCase();
            if ((normalized.equals("mysql") || normalized.equals("sqlite") || normalized.equals("soplib-mysql") || normalized.equals("soplib-sqlite")) && SopLib.getInstance() != null) {
                return new SopLibStorage(flexAchievementsPlugin, normalized);
            }
        }
        return new SqlStorage(flexAchievementsPlugin);
    }
}
