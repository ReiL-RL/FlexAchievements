package ru.flexachievements.integration;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import ru.flexachievements.FlexAchievementsPlugin;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Bridge to SkyBound v2 events.
 * Listens to SkyBound Bukkit events via reflection (no compile-time dependency)
 * and fires FlexAchievements progress events.
 */
public final class SkyBoundBridge implements Listener {

    private static final String EVENT_PACKAGE = "me.reil.skybound.api.event.";

    private final FlexAchievementsPlugin plugin;
    private final boolean available;

    public SkyBoundBridge(FlexAchievementsPlugin plugin) {
        this.plugin = plugin;
        this.available = Bukkit.getPluginManager().isPluginEnabled("SkyBound");
    }

    public boolean isAvailable() {
        return available;
    }

    /**
     * Register all SkyBound event listeners via reflection.
     */
    public void register() {
        if (!available) return;

        plugin.getLogger().info("SkyBound detected - registering achievement bridge.");

        try {
            registerIslandCreateListener();
            registerIslandLevelUpListener();
            registerMissionCompleteListener();
            registerIslandUpgradeListener();
            registerIslandMemberJoinListener();
            plugin.getLogger().info("SkyBound bridge: 5 event listeners registered.");
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Failed to register SkyBound bridge listeners", e);
        }
    }

    // --- IslandCreateEvent ---

    private void registerIslandCreateListener() {
        try {
            Class<? extends Event> eventClass = Class.forName(EVENT_PACKAGE + "IslandCreateEvent").asSubclass(Event.class);
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR,
                    (listener, event) -> handleIslandCreate(event), plugin, true);
        } catch (ClassNotFoundException e) {
            plugin.getLogger().warning("SkyBound IslandCreateEvent not found, skipping.");
        }
    }

    private void handleIslandCreate(Event event) {
        try {
            Player player = (Player) event.getClass().getMethod("getPlayer").invoke(event);
            if (player == null) return;

            Map<String, Object> context = new HashMap<>();
            context.put("schematic", invokeStringMethod(event, "getSchematicName"));
            plugin.process(player, "SKYBOUND_ISLAND_CREATE", context);
        } catch (Exception e) {
            plugin.getLogger().log(Level.FINE, "Error handling IslandCreateEvent", e);
        }
    }

    // --- IslandLevelUpEvent ---

    private void registerIslandLevelUpListener() {
        try {
            Class<? extends Event> eventClass = Class.forName(EVENT_PACKAGE + "IslandLevelUpEvent").asSubclass(Event.class);
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR,
                    (listener, event) -> handleIslandLevelUp(event), plugin, true);
        } catch (ClassNotFoundException e) {
            plugin.getLogger().warning("SkyBound IslandLevelUpEvent not found, skipping.");
        }
    }

    private void handleIslandLevelUp(Event event) {
        try {
            // IslandLevelUpEvent has no getPlayer(), get owner from island
            Object island = event.getClass().getMethod("getIsland").invoke(event);
            int newLevel = (int) event.getClass().getMethod("getNewLevel").invoke(event);

            UUID ownerUuid = (UUID) island.getClass().getMethod("getOwner").invoke(island);
            Player player = Bukkit.getPlayer(ownerUuid);
            if (player == null) return;

            Map<String, Object> context = new HashMap<>();
            context.put("island.level", newLevel);
            plugin.processAmount(player, "SKYBOUND_ISLAND_LEVEL_UP", context, newLevel);
        } catch (Exception e) {
            plugin.getLogger().log(Level.FINE, "Error handling IslandLevelUpEvent", e);
        }
    }

    // --- MissionCompleteEvent ---

    private void registerMissionCompleteListener() {
        try {
            Class<? extends Event> eventClass = Class.forName(EVENT_PACKAGE + "MissionCompleteEvent").asSubclass(Event.class);
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR,
                    (listener, event) -> handleMissionComplete(event), plugin, true);
        } catch (ClassNotFoundException e) {
            plugin.getLogger().warning("SkyBound MissionCompleteEvent not found, skipping.");
        }
    }

    private void handleMissionComplete(Event event) {
        try {
            Player player = (Player) event.getClass().getMethod("getPlayer").invoke(event);
            if (player == null) return;

            Object mission = event.getClass().getMethod("getMission").invoke(event);
            String missionId = (String) mission.getClass().getMethod("getId").invoke(mission);

            Map<String, Object> context = new HashMap<>();
            context.put("mission.id", missionId);
            plugin.process(player, "SKYBOUND_MISSION_COMPLETE", context);
        } catch (Exception e) {
            plugin.getLogger().log(Level.FINE, "Error handling MissionCompleteEvent", e);
        }
    }

    // --- IslandUpgradeEvent ---

    private void registerIslandUpgradeListener() {
        try {
            Class<? extends Event> eventClass = Class.forName(EVENT_PACKAGE + "IslandUpgradeEvent").asSubclass(Event.class);
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR,
                    (listener, event) -> handleIslandUpgrade(event), plugin, true);
        } catch (ClassNotFoundException e) {
            plugin.getLogger().warning("SkyBound IslandUpgradeEvent not found, skipping.");
        }
    }

    private void handleIslandUpgrade(Event event) {
        try {
            // IslandUpgradeEvent uses getBuyer() not getPlayer()
            Player player = (Player) event.getClass().getMethod("getBuyer").invoke(event);
            if (player == null) return;

            // Check if cancelled
            boolean cancelled = (boolean) event.getClass().getMethod("isCancelled").invoke(event);
            if (cancelled) return;

            String upgradeId = (String) event.getClass().getMethod("getUpgradeId").invoke(event);
            int newLevel = (int) event.getClass().getMethod("getNewLevel").invoke(event);

            Map<String, Object> context = new HashMap<>();
            context.put("upgrade.id", upgradeId);
            context.put("upgrade.level", newLevel);
            plugin.process(player, "SKYBOUND_ISLAND_UPGRADE", context);
        } catch (Exception e) {
            plugin.getLogger().log(Level.FINE, "Error handling IslandUpgradeEvent", e);
        }
    }

    // --- IslandMemberJoinEvent ---

    private void registerIslandMemberJoinListener() {
        try {
            Class<? extends Event> eventClass = Class.forName(EVENT_PACKAGE + "IslandMemberJoinEvent").asSubclass(Event.class);
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.MONITOR,
                    (listener, event) -> handleMemberJoin(event), plugin, true);
        } catch (ClassNotFoundException e) {
            plugin.getLogger().warning("SkyBound IslandMemberJoinEvent not found, skipping.");
        }
    }

    private void handleMemberJoin(Event event) {
        try {
            // Check if cancelled
            boolean cancelled = (boolean) event.getClass().getMethod("isCancelled").invoke(event);
            if (cancelled) return;

            UUID playerId = (UUID) event.getClass().getMethod("getPlayerId").invoke(event);
            Player player = Bukkit.getPlayer(playerId);
            if (player == null) return;

            Object role = event.getClass().getMethod("getRole").invoke(event);

            Map<String, Object> context = new HashMap<>();
            context.put("role", role != null ? role.toString() : "MEMBER");
            plugin.process(player, "SKYBOUND_MEMBER_JOIN", context);
        } catch (Exception e) {
            plugin.getLogger().log(Level.FINE, "Error handling IslandMemberJoinEvent", e);
        }
    }

    // --- Utility ---

    private String invokeStringMethod(Object obj, String methodName) {
        try {
            Object result = obj.getClass().getMethod(methodName).invoke(obj);
            return result != null ? result.toString() : "";
        } catch (Exception e) {
            return "";
        }
    }
}
