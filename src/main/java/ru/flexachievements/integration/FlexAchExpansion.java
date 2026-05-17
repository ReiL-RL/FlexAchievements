package ru.flexachievements.integration;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.storage.Storage;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * PlaceholderAPI expansion for FlexAchievements (reflection-based, no compile-time dep).
 * Placeholders:
 * - %flexach_total% — total achievements count
 * - %flexach_unlocked% — player's unlocked count
 * - %flexach_percent% — unlock percentage
 * - %flexach_level% — player level
 * - %flexach_level_xp% — current level XP
 * - %flexach_progress_<id>% — progress on specific achievement
 */
public final class FlexAchExpansion {

    private final FlexAchievementsPlugin plugin;

    public FlexAchExpansion(FlexAchievementsPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Registers the expansion using PlaceholderAPI's PlaceholderHook.
     */
    public void register() {
        try {
            // Use PlaceholderAPI.registerPlaceholderHook(String, PlaceholderHook)
            // or the newer approach: register via PlaceholderExpansion subclass loaded dynamically
            // Simplest: use the internal API to register a hook
            Class<?> papiClass = Class.forName("me.clip.placeholderapi.PlaceholderAPI");

            // Try the newer expansion manager approach
            Class<?> expansionManagerClass = null;
            try {
                expansionManagerClass = Class.forName("me.clip.placeholderapi.expansion.manager.LocalExpansionManager");
            } catch (ClassNotFoundException ignored) {}

            // Fallback: register via PlaceholderAPI.registerPlaceholderHook (older API)
            // Actually, the simplest working approach is to create a class that extends PlaceholderExpansion
            // Since we can't do that without the dep, we'll use a different approach:
            // Register placeholders via the PlaceholderAPI event system

            // Best approach: use PlaceholderAPI's external hook registration
            // PlaceholderAPI.registerExpansion(PlaceholderExpansion) requires extending the class
            // Instead, we'll use the deprecated but functional registerPlaceholderHook

            // Actually the cleanest way is to just handle it in Text.placeholders() which already
            // calls PlaceholderAPI.setPlaceholders(). We need to register our own expansion.
            // Let's use byte-buddy-less approach: create a concrete class at compile time
            // that only gets loaded if PAPI is present.

            // Since we can't extend PlaceholderExpansion without the jar, let's use
            // a simpler approach: register via the deprecated but working method
            Class<?> hookClass = Class.forName("me.clip.placeholderapi.PlaceholderHook");
            Method registerMethod = papiClass.getMethod("registerPlaceholderHook", String.class, hookClass);

            // Create a proxy for PlaceholderHook
            Object hookProxy = Proxy.newProxyInstance(
                    hookClass.getClassLoader(),
                    new Class[]{hookClass},
                    new PlaceholderHandler()
            );
            registerMethod.invoke(null, "flexach", hookProxy);
        } catch (Throwable ex) {
            // Try alternative registration approach
            try {
                registerAlternative();
            } catch (Throwable ex2) {
                plugin.getLogger().warning("Failed to register PlaceholderAPI expansion: " + ex.getMessage());
            }
        }
    }

    private void registerAlternative() throws Exception {
        // Alternative: use PlaceholderAPI.registerExpansion with a dynamically created expansion
        // This uses the PlaceholderExpansion abstract class
        Class<?> papiPlugin = Class.forName("me.clip.placeholderapi.PlaceholderAPIPlugin");
        Object papiInstance = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (papiInstance == null) return;

        // Register via PlaceholderAPI static method
        Class<?> papiClass = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
        // Try registerPlaceholderHook(Plugin, PlaceholderHook) 
        try {
            Class<?> hookClass = Class.forName("me.clip.placeholderapi.PlaceholderHook");
            for (Method m : papiClass.getMethods()) {
                if (m.getName().equals("registerPlaceholderHook") && m.getParameterCount() == 2) {
                    Object hookProxy = Proxy.newProxyInstance(
                            hookClass.getClassLoader(),
                            new Class[]{hookClass},
                            new PlaceholderHandler()
                    );
                    m.invoke(null, "flexach", hookProxy);
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private class PlaceholderHandler implements InvocationHandler {
        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String methodName = method.getName();

            if (methodName.equals("onRequest") || methodName.equals("onPlaceholderRequest")) {
                // args: (OfflinePlayer, String) or (Player, String)
                if (args == null || args.length < 2) return null;
                Object playerObj = args[0];
                String params = args[1] != null ? String.valueOf(args[1]) : "";

                Player player = null;
                if (playerObj instanceof Player) {
                    player = (Player) playerObj;
                } else if (playerObj instanceof OfflinePlayer) {
                    player = ((OfflinePlayer) playerObj).getPlayer();
                }

                return handlePlaceholder(player, params);
            }

            if (methodName.equals("getIdentifier")) return "flexach";
            if (methodName.equals("getAuthor")) return "REiL";
            if (methodName.equals("getVersion")) return "1.3.8";
            if (methodName.equals("persist")) return true;
            if (methodName.equals("canRegister")) return true;
            if (methodName.equals("getName")) return "FlexAchievements";
            if (methodName.equals("getPlugin")) return plugin;
            if (methodName.equals("getRequiredPlugin")) return null;
            if (methodName.equals("getPlaceholders")) return null;
            if (methodName.equals("isRegistered")) return true;
            if (methodName.equals("hashCode")) return System.identityHashCode(proxy);
            if (methodName.equals("equals")) return proxy == args[0];
            if (methodName.equals("toString")) return "FlexAchExpansion";

            return null;
        }
    }

    private String handlePlaceholder(Player player, String params) {
        if (player == null) return "";

        Storage storage = plugin.storage();
        if (storage == null) return "";

        if (params.equalsIgnoreCase("total")) {
            return String.valueOf(plugin.achievements().size());
        }

        if (params.equalsIgnoreCase("unlocked")) {
            int count = 0;
            for (Achievement ach : plugin.achievements().values()) {
                if (storage.isUnlocked(player.getUniqueId(), ach.id())) count++;
            }
            return String.valueOf(count);
        }

        if (params.equalsIgnoreCase("percent")) {
            int total = plugin.achievements().size();
            if (total == 0) return "0";
            int count = 0;
            for (Achievement ach : plugin.achievements().values()) {
                if (storage.isUnlocked(player.getUniqueId(), ach.id())) count++;
            }
            return String.valueOf((count * 100) / total);
        }

        if (params.equalsIgnoreCase("level")) {
            return String.valueOf(plugin.levelManager().level(player));
        }

        if (params.equalsIgnoreCase("level_xp")) {
            return String.valueOf(plugin.levelManager().xp(player));
        }

        if (params.toLowerCase().startsWith("progress_")) {
            String achievementId = params.substring("progress_".length());
            return String.valueOf(storage.getProgress(player.getUniqueId(), achievementId));
        }

        return null;
    }
}
