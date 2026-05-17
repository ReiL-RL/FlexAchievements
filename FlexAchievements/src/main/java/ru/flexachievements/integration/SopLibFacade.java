package ru.flexachievements.integration;

import net.enelson.sopli.lib.SopLib;
import net.enelson.sopli.lib.util.Util;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;

public final class SopLibFacade {
    private SopLibFacade() {
    }

    public static boolean isAvailable() {
        return SopLib.getInstance() != null;
    }

    public static void sendVersionedMessage(Player player, String message) {
        Util util = util();
        if (util != null) {
            util.sendVersionedMessage(player, message);
            return;
        }
        if (player != null && message != null) {
            player.sendMessage(message);
        }
    }

    public static String serializeLocation(Location location) {
        Util util = util();
        if (util == null || location == null) {
            return null;
        }
        return util.getSerializedLocation(location);
    }

    public static Location deserializeLocation(String value) {
        Util util = util();
        if (util == null || value == null || value.isBlank()) {
            return null;
        }
        return util.getDeserializedLocation(value);
    }

    public static String cardinalDirection(Entity entity) {
        Util util = util();
        if (util == null || entity == null) {
            return null;
        }
        return util.getCardinalDirection(entity);
    }

    public static List<String> colorize(List<String> lines) {
        Util util = util();
        if (util == null || lines == null) {
            return lines;
        }
        return util.translateColorList(lines);
    }

    private static Util util() {
        SopLib sopLib = SopLib.getInstance();
        return sopLib == null ? null : sopLib.getUtil();
    }
}
