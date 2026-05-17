package ru.flexachievements.vanilla;

import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.storage.Storage;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class VanillaAdvancementManager {
    private static final int AUTO_LAYOUT_COLUMNS = 5;
    private static final int AUTO_LAYOUT_START_X = 2;
    private static final int AUTO_LAYOUT_START_Y = 0;
    private static final int AUTO_LAYOUT_STEP_X = 2;
    private static final int AUTO_LAYOUT_STEP_Y = 2;

    private final FlexAchievementsPlugin plugin;
    private boolean enabled;
    private String namespace;
    private String worldFolder;
    private boolean generateDatapack;
    private boolean runReloadCommand;
    private boolean grantRootOnJoin;
    private boolean syncUnlockedOnJoin;
    private boolean syncOnlineAfterReload;
    private boolean mirrorStorageOnSync;
    private boolean showToast;
    private boolean announceChat;
    private int packFormat;
    private boolean listenerRegistered;

    public VanillaAdvancementManager(FlexAchievementsPlugin plugin) {
        this.plugin = plugin;
        reloadSettings();
        registerJoinListener();
    }

    public void reloadSettings() {
        try {
            Object cfg = plugin.getConfig();
            enabled = getBoolean(cfg, "display-modes.vanilla.enabled", getBoolean(cfg, "vanilla-advancements.enabled", true));
            namespace = safeKey(getString(cfg, "vanilla-advancements.namespace", "flexachievements"));
            worldFolder = getString(cfg, "vanilla-advancements.world-folder", "world");
            generateDatapack = getBoolean(cfg, "vanilla-advancements.generate-datapack", true);
            runReloadCommand = getBoolean(cfg, "vanilla-advancements.run-reload-command", true);
            grantRootOnJoin = getBoolean(cfg, "vanilla-advancements.grant-root-on-join", true);
            syncUnlockedOnJoin = getBoolean(cfg, "vanilla-advancements.sync-unlocked-on-join", true);
            syncOnlineAfterReload = getBoolean(cfg, "vanilla-advancements.sync-online-after-reload", true);
            mirrorStorageOnSync = getBoolean(cfg, "vanilla-advancements.mirror-storage-on-sync", true);
            showToast = getBoolean(cfg, "vanilla-advancements.show-toast", true);
            announceChat = getBoolean(cfg, "vanilla-advancements.announce-chat", false);
            packFormat = getInt(cfg, "vanilla-advancements.pack-format", 81);
        } catch (Throwable t) {
            enabled = false;
            plugin.getLogger().warning("[VanillaAdvancements] Cannot read settings: " + t.getClass().getSimpleName());
        }
    }

    public boolean isEnabled() { return enabled; }
    public boolean shouldGrantRootOnJoin() { return enabled && grantRootOnJoin; }

    public void rebuildDatapack(Map<String, Achievement> achievements) {
        reloadSettings();
        try {
            File serverRoot = plugin.getDataFolder().getParentFile().getParentFile();
            File world = new File(serverRoot, worldFolder);
            File datapacks = new File(world, "datapacks");
            File pack = new File(datapacks, namespace + "_generated");
            if (!enabled || !generateDatapack) {
                delete(pack);
                plugin.getLogger().info("[VanillaAdvancements] Disabled in config. Old generated datapack removed if it existed.");
                return;
            }

            delete(pack);
            File advDir = new File(new File(new File(pack, "data"), namespace), "advancement");
            String packDescription = plugin.lang() == null
                    ? ""
                    : plugin.lang().raw(plugin.lang().getDefaultLanguage(), "vanilla.pack-description", "");
            write(new File(pack, "pack.mcmeta"), "{\n  \"pack\": {\n    \"pack_format\": " + packFormat + ",\n    \"description\": \"" + esc(packDescription) + "\"\n  }\n}\n");

            Map<String, CategoryInfo> categories = loadCategories();
            LinkedHashSet<String> order = new LinkedHashSet<>();
            order.addAll(categories.keySet());
            if (achievements != null) {
                for (Achievement a : achievements.values()) if (a != null) order.add(safeKey(a.category()));
            }
            if (order.isEmpty()) order.add("general");

            for (String cat : order) writeRoot(advDir, cat, categories.get(cat));
            if (achievements != null) {
                Map<String, AchievementDisplayInfo> displaySettings = loadAchievementDisplaySettings();
                Map<String, Integer> categoryIndexes = new HashMap<>();
                for (Achievement a : achievements.values()) {
                    if (a == null) continue;
                    String cat = safeKey(a.category());
                    int index = categoryIndexes.getOrDefault(cat, 0);
                    AchievementDisplayInfo info = displaySettings.getOrDefault(a.id(), AchievementDisplayInfo.DEFAULT);
                    writeAchievement(advDir, a, info, index);
                    categoryIndexes.put(cat, index + 1);
                }
            }

            plugin.getLogger().info("[VanillaAdvancements] Datapack rebuilt: " + pack.getAbsolutePath());
            plugin.getLogger().info("[VanillaAdvancements] Categories: " + order.size() + ", achievements: " + (achievements == null ? 0 : achievements.size()));

            // Apply the regenerated datapack immediately unless the admin prefers manual /minecraft:reload.
            if (runReloadCommand) {
                runSyncCommand("minecraft:reload");
                if (syncOnlineAfterReload) {
                    scheduleSyncOnline(40L);
                    scheduleSyncOnline(100L);
                }
            } else {
                plugin.getLogger().info("[VanillaAdvancements] Datapack files updated. Run /minecraft:reload manually to apply changes.");
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[VanillaAdvancements] Cannot rebuild datapack: " + t.getClass().getSimpleName() + " -> " + t.getMessage());
            t.printStackTrace();
        }
    }

    public void grantCategoryRoot(Object player, String category) {
        if (!enabled || player == null) return;
        String key = namespace + ":categories/" + safeKey(category) + "/root";
        applyAdvancementState(player, key, true);
    }

    public void grantAchievement(Object player, Achievement achievement) {
        if (!enabled || player == null || achievement == null) return;
        String name = playerName(player);
        if (name == null) return;
        String cat = safeKey(achievement.category());
        String id = safeKey(achievement.id());
        applyAdvancementState(player, namespace + ":categories/" + cat + "/root", true);
        applyAdvancementState(player, namespace + ":categories/" + cat + "/" + id, true);
        playVanillaUnlockSounds(name);
        scheduleSyncPlayer(player, 20L);
    }

    public void syncUnlockedForPlayer(Object player) {
        if (!enabled || player == null || !syncUnlockedOnJoin) return;
        try {
            UUID uuid = (UUID) call(player, "getUniqueId");
            if (uuid == null) return;
            Storage storage = plugin.storage();
            Map<String, Achievement> achievements = plugin.achievements();
            Set<String> roots = new LinkedHashSet<>();

            // v1.3.7: mirror vanilla advancement state from plugin storage.
            // This fixes desync where vanilla menu shows completed but /ach GUI still shows locked,
            // or the opposite after datapack regeneration.
            for (Achievement a : achievements.values()) {
                if (a == null) continue;
                String cat = safeKey(a.category());
                String adv = namespace + ":categories/" + cat + "/" + safeKey(a.id());
                roots.add(cat);
                boolean unlocked = storage != null && storage.isUnlocked(uuid, a.id());
                if (unlocked) {
                    applyAdvancementState(player, adv, true);
                } else if (mirrorStorageOnSync) {
                    applyAdvancementState(player, adv, false);
                }
            }
            if (grantRootOnJoin) {
                for (String cat : roots) {
                    applyAdvancementState(player, namespace + ":categories/" + cat + "/root", true);
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[VanillaAdvancements] Cannot sync player: " + t.getClass().getSimpleName());
        }
    }

    public void syncOnlinePlayers() {
        if (!enabled || !syncOnlineAfterReload) return;
        try {
            Class<?> bukkit = Class.forName("org.bukkit.Bukkit");
            Object online = bukkit.getMethod("getOnlinePlayers").invoke(null);
            if (online instanceof Iterable) for (Object p : (Iterable<?>) online) syncUnlockedForPlayer(p);
        } catch (Throwable t) {
            plugin.getLogger().warning("[VanillaAdvancements] Cannot sync online players: " + t.getClass().getSimpleName());
        }
    }

    private void writeRoot(File advDir, String category, CategoryInfo info) throws Exception {
        if (info == null) info = new CategoryInfo(category, "BOOK", defaultCategoryDescription(), null, null, "task", false, announceChat, false, 0, 0);
        String bg = normalizeBackground(info.background, defaultBackground(category));
        File file = new File(advDir, "categories/" + safeKey(category) + "/root.json");
        String json = "{\n" +
                "  \"display\": {\n" +
                "    \"icon\": {\"id\": \"minecraft:" + material(info.icon) + "\"},\n" +
                "    \"title\": {\"text\": \"" + esc(stripColor(info.name)) + "\"},\n" +
                "    \"description\": {\"text\": \"" + esc(stripColor(info.description)) + "\"},\n" +
                "    \"background\": \"" + esc(bg) + "\",\n" +
                "    \"frame\": \"" + esc(info.frame) + "\",\n" +
                "    \"show_toast\": " + info.showToast + ",\n" +
                "    \"announce_to_chat\": " + info.announceChat + ",\n" +
                "    \"hidden\": " + info.hidden + ",\n" +
                "    \"x\": " + info.x + ",\n" +
                "    \"y\": " + info.y + "\n" +
                "  },\n" +
                "  \"criteria\": {\"auto\": {\"trigger\": \"minecraft:tick\"}}\n" +
                "}\n";
        write(file, json);
    }

    private void writeAchievement(File advDir, Achievement a, AchievementDisplayInfo displayInfo, int categoryIndex) throws Exception {
        String cat = safeKey(a.category());
        String id = safeKey(a.id());
        String icon = displayInfo.icon != null && !displayInfo.icon.isEmpty() ? displayInfo.icon : vanillaIcon(a);
        String title = stripColor(a.namePlain());
        String desc = defaultAchievementDescription();
        if (a.description() != null && !a.description().isEmpty()) desc = stripColor(String.join(" ", a.description()));
        String frame = normalizeFrame(displayInfo.frame, a.secret() ? "challenge" : "task");
        boolean hidden = displayInfo.hidden != null ? displayInfo.hidden : a.secret();
        boolean achievementShowToast = displayInfo.showToast != null ? displayInfo.showToast : showToast;
        boolean achievementAnnounceChat = displayInfo.announceChat != null ? displayInfo.announceChat : announceChat;
        Point point = autoLayout(categoryIndex, displayInfo.x, displayInfo.y);
        File file = new File(advDir, "categories/" + cat + "/" + id + ".json");
        String json = "{\n" +
                "  \"parent\": \"" + namespace + ":categories/" + cat + "/root\",\n" +
                "  \"display\": {\n" +
                "    \"icon\": {\"id\": \"minecraft:" + material(icon) + "\"},\n" +
                "    \"title\": {\"text\": \"" + esc(title) + "\"},\n" +
                "    \"description\": {\"text\": \"" + esc(desc) + "\"},\n" +
                "    \"frame\": \"" + frame + "\",\n" +
                "    \"show_toast\": " + achievementShowToast + ",\n" +
                "    \"announce_to_chat\": " + achievementAnnounceChat + ",\n" +
                "    \"hidden\": " + hidden + ",\n" +
                "    \"x\": " + point.x + ",\n" +
                "    \"y\": " + point.y + "\n" +
                "  },\n" +
                "  \"criteria\": {\"manual\": {\"trigger\": \"minecraft:impossible\"}}\n" +
                "}\n";
        write(file, json);
    }

    private Map<String, CategoryInfo> loadCategories() {
        LinkedHashMap<String, CategoryInfo> out = new LinkedHashMap<>();
        try {
            File f = new File(plugin.getDataFolder(), "categories.yml");
            Object yaml = loadYaml(f);
            Object root = call(yaml, "getConfigurationSection", "categories");
            if (root == null) return out;
            Object keysObj = call(root, "getKeys", false);
            if (!(keysObj instanceof Iterable)) return out;
            for (Object kObj : (Iterable<?>) keysObj) {
                String key = safeKey(String.valueOf(kObj));
                Object sec = call(root, "getConfigurationSection", String.valueOf(kObj));
                if (sec == null) continue;
                String name = getString(sec, "name", key);
                String icon = getString(sec, "icon", "BOOK");
                String desc = readDescription(sec, "description", defaultCategoryDescription());
                String rarity = getString(sec, "rarity", null);
                String bg = getString(sec, "background", null);
                if (bg == null || bg.trim().isEmpty()) bg = getString(sec, "vanilla.background", null);
                if ((bg == null || bg.trim().isEmpty()) && rarity != null) bg = backgroundByRarity(rarity);
                String frame = normalizeFrame(firstString(sec, "vanilla.frame", "frame"), "task");
                Boolean secShowToast = firstBoolean(sec, "vanilla.show-toast", "show-toast");
                Boolean secAnnounceChat = firstBoolean(sec, "vanilla.announce-chat", "announce-chat");
                Boolean secHidden = firstBoolean(sec, "vanilla.hidden", "hidden");
                Integer x = firstInt(sec, "vanilla.x", "x");
                Integer y = firstInt(sec, "vanilla.y", "y");
                out.put(key, new CategoryInfo(
                        name,
                        icon,
                        desc,
                        bg,
                        rarity,
                        frame,
                        secShowToast != null ? secShowToast : false,
                        secAnnounceChat != null ? secAnnounceChat : announceChat,
                        secHidden != null ? secHidden : false,
                        x != null ? x : 0,
                        y != null ? y : 0
                ));
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[VanillaAdvancements] Cannot read categories.yml: " + t.getClass().getSimpleName());
        }
        return out;
    }

    private Map<String, AchievementDisplayInfo> loadAchievementDisplaySettings() {
        LinkedHashMap<String, AchievementDisplayInfo> out = new LinkedHashMap<>();
        try {
            File f = new File(plugin.getDataFolder(), "achievements.yml");
            Object yaml = loadYaml(f);
            Object root = call(yaml, "getConfigurationSection", "achievements");
            if (root == null) return out;
            Object keysObj = call(root, "getKeys", false);
            if (!(keysObj instanceof Iterable)) return out;
            for (Object kObj : (Iterable<?>) keysObj) {
                String key = String.valueOf(kObj);
                Object sec = call(root, "getConfigurationSection", key);
                if (sec == null) continue;
                String icon = firstString(sec, "vanilla-icon", "vanilla.icon", "icon");
                String frame = normalizeFrame(firstString(sec, "vanilla-frame", "vanilla.frame"), null);
                Boolean secShowToast = firstBoolean(sec, "vanilla-show-toast", "vanilla.show-toast");
                Boolean secAnnounceChat = firstBoolean(sec, "vanilla-announce-chat", "vanilla.announce-chat");
                Boolean secHidden = firstBoolean(sec, "vanilla-hidden", "vanilla.hidden");
                Integer x = firstInt(sec, "vanilla-x", "vanilla.x");
                Integer y = firstInt(sec, "vanilla-y", "vanilla.y");
                out.put(key, new AchievementDisplayInfo(icon, frame, secShowToast, secAnnounceChat, secHidden, x, y));
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[VanillaAdvancements] Cannot read achievements.yml display settings: " + t.getClass().getSimpleName());
        }
        return out;
    }

    private String readDescription(Object sec, String key, String def) {
        try {
            Object list = call(sec, "getStringList", key);
            if (list instanceof List && !((List<?>) list).isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (Object o : (List<?>) list) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(String.valueOf(o));
                }
                return sb.toString();
            }
        } catch (Throwable ignored) {}
        return getString(sec, key, def);
    }

    private String defaultBackground(String category) {
        String configured = normalizeBackground(getString(plugin.getConfig(), "vanilla-advancements.default-background", null), null);
        if (configured != null && !configured.isEmpty()) return configured;
        return backgroundByCategory(category);
    }

    private String defaultCategoryDescription() {
        return plugin.lang() == null
                ? ""
                : plugin.lang().raw(plugin.lang().getDefaultLanguage(), "vanilla.default-category-description", "");
    }

    private String defaultAchievementDescription() {
        return plugin.lang() == null
                ? ""
                : plugin.lang().raw(plugin.lang().getDefaultLanguage(), "vanilla.default-achievement-description", "");
    }

    private String backgroundByCategory(String category) {
        String c = safeKey(category);
        if (c.contains("nether") || c.contains("death") || c.contains("explosion") || c.contains("combat")) return "minecraft:textures/gui/advancements/backgrounds/nether.png";
        if (c.contains("farm") || c.contains("husband") || c.contains("wheat")) return "minecraft:textures/gui/advancements/backgrounds/stone.png";
        if (c.contains("end") || c.contains("secret")) return "minecraft:textures/gui/advancements/backgrounds/end.png";
        if (c.contains("mine") || c.contains("ore")) return "minecraft:textures/gui/advancements/backgrounds/stone.png";
        return "minecraft:textures/gui/advancements/backgrounds/stone.png";
    }

    private String backgroundByRarity(String rarity) {
        String r = rarity == null ? "" : rarity.trim().toUpperCase(Locale.ROOT);
        if (r.equals("RARE")) return "minecraft:block/gold_block";
        if (r.equals("EPIC")) return "minecraft:block/diamond_block";
        if (r.equals("LEGENDARY")) return "minecraft:block/emerald_block";
        return "minecraft:textures/gui/advancements/backgrounds/stone.png";
    }

    private static String normalizeBackground(String value, String fallback) {
        String v = value == null ? "" : value.trim().replace("'", "").replace("\"", "");
        if (v.isEmpty()) v = fallback == null ? "minecraft:block/stone" : fallback;
        if (v == null || v.trim().isEmpty()) return "minecraft:textures/gui/advancements/backgrounds/stone.png";
        v = v.trim();
        int colon = v.indexOf(':');
        String ns = colon >= 0 ? v.substring(0, colon) : "minecraft";
        String path = colon >= 0 ? v.substring(colon + 1) : v;
        if (path.startsWith("textures/")) path = path.substring("textures/".length());
        if (path.endsWith(".png")) path = path.substring(0, path.length() - 4);
        if (path.equals("stone")) path = "block/stone";
        if (path.equals("nether")) path = "block/netherrack";
        if (path.equals("end")) path = "block/end_stone";
        return ns + ":" + path;
    }

    private static String normalizeFrame(String value, String fallback) {
        String frame = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (frame.isEmpty()) return fallback == null ? "task" : fallback;
        if (frame.equals("task") || frame.equals("goal") || frame.equals("challenge")) return frame;
        return fallback == null ? "task" : fallback;
    }

    private static Point autoLayout(int index, Integer xOverride, Integer yOverride) {
        int x = xOverride != null ? xOverride : AUTO_LAYOUT_START_X + (index % AUTO_LAYOUT_COLUMNS) * AUTO_LAYOUT_STEP_X;
        int y = yOverride != null ? yOverride : AUTO_LAYOUT_START_Y + (index / AUTO_LAYOUT_COLUMNS) * AUTO_LAYOUT_STEP_Y;
        return new Point(x, y);
    }

    private String vanillaIcon(Achievement a) {
        try {
            Object cfg = loadYaml(new File(plugin.getDataFolder(), "achievements.yml"));
            String id = a.id();
            String v = getString(cfg, "achievements." + id + ".vanilla-icon", null);
            if (v != null && !v.trim().isEmpty()) return v;
            v = getString(cfg, "achievements." + id + ".icon", null);
            if (v != null && !v.trim().isEmpty()) return v;
        } catch (Throwable ignored) {}
        try { Object v = call(a, "iconUnlocked"); if (v != null) return String.valueOf(v); } catch (Throwable ignored) {}
        try { Object v = call(a, "unlockedIcon"); if (v != null) return String.valueOf(v); } catch (Throwable ignored) {}
        return "DIAMOND";
    }

    private void registerJoinListener() {
        if (listenerRegistered) return;
        try {
            Class<?> bukkit = Class.forName("org.bukkit.Bukkit");
            Object pm = bukkit.getMethod("getPluginManager").invoke(null);
            Object listener = new JoinSyncListener(this);
            for (Method m : pm.getClass().getMethods()) {
                if (!m.getName().equals("registerEvents") || m.getParameterTypes().length != 2) continue;
                m.invoke(pm, listener, plugin);
                listenerRegistered = true;
                plugin.getLogger().info("[VanillaAdvancements] Join sync listener registered.");
                return;
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[VanillaAdvancements] Cannot register join listener: " + t.getClass().getSimpleName());
        }
    }

    public static final class JoinSyncListener implements org.bukkit.event.Listener {
        private final VanillaAdvancementManager manager;
        public JoinSyncListener(VanillaAdvancementManager manager) { this.manager = manager; }
        @org.bukkit.event.EventHandler
        public void onJoin(org.bukkit.event.player.PlayerJoinEvent event) {
            try {
                Object player = event.getClass().getMethod("getPlayer").invoke(event);
                manager.scheduleSyncPlayer(player, 40L);
            } catch (Throwable ignored) {}
        }
    }

    private void playVanillaUnlockSounds(String playerName) {
        if (playerName == null || playerName.trim().isEmpty()) return;
        boolean enabledSounds = getBoolean(plugin.getConfig(), "vanilla-advancements.unlock-sounds.enabled", true);
        if (!enabledSounds) return;
        float volume = (float) getDouble(plugin.getConfig(), "vanilla-advancements.unlock-sounds.volume", 1.0D);
        float pitch = (float) getDouble(plugin.getConfig(), "vanilla-advancements.unlock-sounds.pitch", 1.0D);
        java.util.List<String> sounds = getStringList(plugin.getConfig(), "vanilla-advancements.unlock-sounds.sounds");
        if (sounds.isEmpty()) {
            sounds.add("minecraft:ui.toast.challenge_complete");
            sounds.add("minecraft:entity.firework_rocket.launch");
            sounds.add("minecraft:entity.firework_rocket.blast");
            sounds.add("minecraft:entity.firework_rocket.twinkle");
        }
        try {
            Class<?> bukkit = Class.forName("org.bukkit.Bukkit");
            Object player = bukkit.getMethod("getPlayerExact", String.class).invoke(null, playerName);
            if (player == null) return;
            Class<?> soundClass = Class.forName("org.bukkit.Sound");
            Class<?> locationClass = Class.forName("org.bukkit.Location");
            Method getLocation = player.getClass().getMethod("getLocation");
            Method playSound = player.getClass().getMethod("playSound", locationClass, soundClass, Float.TYPE, Float.TYPE);
            Object location = getLocation.invoke(player);
            for (String sound : sounds) {
                if (sound == null || sound.trim().isEmpty()) continue;
                try {
                    String normalized = sound.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "").replace('.', '_');
                    Object soundEnum = soundClass.getMethod("valueOf", String.class).invoke(null, normalized);
                    playSound.invoke(player, location, soundEnum, Float.valueOf(volume), Float.valueOf(pitch));
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {
        }
    }

    private void scheduleSyncPlayer(final Object player, long delay) {
        try { Class.forName("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null).getClass().getMethod("runTaskLater", org.bukkit.plugin.Plugin.class, Runnable.class, long.class).invoke(Class.forName("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null), plugin, new Runnable(){ public void run(){ syncUnlockedForPlayer(player); }}, delay); }
        catch (Throwable t) { syncUnlockedForPlayer(player); }
    }

    private void scheduleSyncOnline(long delay) {
        try { Class.forName("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null).getClass().getMethod("runTaskLater", org.bukkit.plugin.Plugin.class, Runnable.class, long.class).invoke(Class.forName("org.bukkit.Bukkit").getMethod("getScheduler").invoke(null), plugin, new Runnable(){ public void run(){ syncOnlinePlayers(); }}, delay); }
        catch (Throwable t) { syncOnlinePlayers(); }
    }

    private void applyAdvancementState(Object player, String advancementKey, boolean shouldHave) {
        try {
            Class<?> bukkit = Class.forName("org.bukkit.Bukkit");
            Class<?> namespacedKeyClass = Class.forName("org.bukkit.NamespacedKey");
            Object namespacedKey = namespacedKeyClass.getMethod("fromString", String.class).invoke(null, advancementKey);
            if (namespacedKey == null) {
                return;
            }

            Method getAdvancement = bukkit.getMethod("getAdvancement", namespacedKeyClass);
            Object advancement = getAdvancement.invoke(null, namespacedKey);
            if (advancement == null) {
                return;
            }

            Method getAdvancementProgress = null;
            for (Method method : player.getClass().getMethods()) {
                if (!method.getName().equals("getAdvancementProgress") || method.getParameterTypes().length != 1) continue;
                getAdvancementProgress = method;
                break;
            }
            if (getAdvancementProgress == null) {
                return;
            }
            Object progress = getAdvancementProgress.invoke(player, advancement);
            if (progress == null) {
                return;
            }

            Method isDone = progress.getClass().getMethod("isDone");
            boolean done = Boolean.TRUE.equals(isDone.invoke(progress));
            if (shouldHave && done) {
                return;
            }
            if (!shouldHave && !done && ((Collection<?>) progress.getClass().getMethod("getAwardedCriteria").invoke(progress)).isEmpty()) {
                return;
            }

            if (shouldHave) {
                Collection<?> remaining = new ArrayList<Object>((Collection<?>) progress.getClass().getMethod("getRemainingCriteria").invoke(progress));
                Method awardCriteria = progress.getClass().getMethod("awardCriteria", String.class);
                for (Object criterion : remaining) {
                    awardCriteria.invoke(progress, String.valueOf(criterion));
                }
            } else {
                Collection<?> awarded = new ArrayList<Object>((Collection<?>) progress.getClass().getMethod("getAwardedCriteria").invoke(progress));
                Method revokeCriteria = progress.getClass().getMethod("revokeCriteria", String.class);
                for (Object criterion : awarded) {
                    revokeCriteria.invoke(progress, String.valueOf(criterion));
                }
            }
        } catch (Throwable ignored) {
            String name = playerName(player);
            if (name == null) return;
            runSyncCommand("advancement " + (shouldHave ? "grant " : "revoke ") + name + " only " + advancementKey);
        }
    }

    private void runSyncCommand(final String command) {
        try { plugin.runSync(new Runnable() { public void run() { dispatch(command); }}); } catch (Throwable t) { dispatch(command); }
    }

    private static void dispatch(String command) {
        try {
            Class<?> bukkit = Class.forName("org.bukkit.Bukkit");
            Object console = bukkit.getMethod("getConsoleSender").invoke(null);
            for (Method m : bukkit.getMethods()) {
                if (m.getName().equals("dispatchCommand") && m.getParameterTypes().length == 2) {
                    m.invoke(null, console, command);
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private static Object loadYaml(File file) throws Exception {
        Class<?> yc = Class.forName("org.bukkit.configuration.file.YamlConfiguration");
        return yc.getMethod("loadConfiguration", File.class).invoke(null, file);
    }

    private static Object call(Object target, String method, Object... args) throws Exception {
        if (target == null) return null;
        Method best = null;
        outer: for (Method m : target.getClass().getMethods()) {
            if (!m.getName().equals(method) || m.getParameterTypes().length != args.length) continue;
            Class<?>[] pt = m.getParameterTypes();
            for (int i = 0; i < pt.length; i++) {
                if (args[i] == null) continue;
                if (pt[i].isPrimitive()) continue;
                if (!box(pt[i]).isAssignableFrom(args[i].getClass())) continue outer;
            }
            best = m; break;
        }
        if (best == null) return null;
        best.setAccessible(true);
        return best.invoke(target, args);
    }

    private static Class<?> box(Class<?> c) {
        if (!c.isPrimitive()) return c;
        if (c == boolean.class) return Boolean.class;
        if (c == int.class) return Integer.class;
        if (c == long.class) return Long.class;
        if (c == double.class) return Double.class;
        if (c == float.class) return Float.class;
        if (c == short.class) return Short.class;
        if (c == byte.class) return Byte.class;
        if (c == char.class) return Character.class;
        return c;
    }

    private static String playerName(Object player) { try { Object v = call(player, "getName"); return v == null ? null : String.valueOf(v); } catch (Throwable t) { return null; } }
    private static boolean getBoolean(Object obj, String path, boolean def) { try { Object v = call(obj, "getBoolean", path, def); return v instanceof Boolean ? (Boolean)v : def; } catch (Throwable t) { return def; } }
    private static int getInt(Object obj, String path, int def) { try { Object v = call(obj, "getInt", path, def); return v instanceof Number ? ((Number)v).intValue() : def; } catch (Throwable t) { return def; } }
    private static double getDouble(Object obj, String path, double def) { try { Object v = call(obj, "getDouble", path, def); return v instanceof Number ? ((Number)v).doubleValue() : def; } catch (Throwable t) { return def; } }
    @SuppressWarnings("unchecked") private static java.util.List<String> getStringList(Object obj, String path) { try { Object v = call(obj, "getStringList", path); if (v instanceof java.util.List) { java.util.List<String> out = new java.util.ArrayList<>(); for (Object o : (java.util.List<?>) v) out.add(String.valueOf(o)); return out; } } catch (Throwable ignored) {} return new java.util.ArrayList<String>(); }
    private static String getString(Object obj, String path, String def) { try { Object v = call(obj, "getString", path, def); return v == null ? def : String.valueOf(v); } catch (Throwable t) { return def; } }
    private static Object getRaw(Object obj, String path) { try { return call(obj, "get", path); } catch (Throwable t) { return null; } }

    private static String firstString(Object obj, String... paths) {
        for (String path : paths) {
            Object value = getRaw(obj, path);
            if (value == null) continue;
            String text = String.valueOf(value).trim();
            if (!text.isEmpty()) return text;
        }
        return null;
    }

    private static Boolean firstBoolean(Object obj, String... paths) {
        for (String path : paths) {
            Object value = getRaw(obj, path);
            if (value instanceof Boolean) return (Boolean) value;
            if (value != null) return Boolean.parseBoolean(String.valueOf(value));
        }
        return null;
    }

    private static Integer firstInt(Object obj, String... paths) {
        for (String path : paths) {
            Object value = getRaw(obj, path);
            if (value instanceof Number) return ((Number) value).intValue();
            if (value == null) continue;
            try {
                return Integer.parseInt(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private static String safeKey(String s) {
        if (s == null || s.trim().isEmpty()) return "general";
        String out = s.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]", "_");
        while (out.contains("__")) out = out.replace("__", "_");
        return out.isEmpty() ? "general" : out;
    }
    private static String material(String s) {
        String m = s == null ? "book" : s.trim().toLowerCase(Locale.ROOT).replace("minecraft:", "").replace(' ', '_');
        if (m.isEmpty()) m = "book";
        return m;
    }
    private static String stripColor(String s) { return s == null ? "" : s.replaceAll("(?i)&[0-9a-fk-or]", "").replaceAll("§[0-9a-fk-orA-FK-OR]", ""); }
    private static String esc(String s) { return (s == null ? "" : s).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " "); }
    private static void write(File f, String s) throws Exception { if (f.getParentFile()!=null) f.getParentFile().mkdirs(); try(FileOutputStream out=new FileOutputStream(f)){ out.write(s.getBytes(StandardCharsets.UTF_8)); } }
    private static void delete(File f) { if (f == null || !f.exists()) return; if (f.isDirectory()) { File[] kids=f.listFiles(); if(kids!=null) for(File k:kids) delete(k); } f.delete(); }

    private static final class CategoryInfo {
        final String name, icon, description, background, rarity, frame;
        final boolean showToast, announceChat, hidden;
        final int x, y;

        CategoryInfo(String name, String icon, String description, String background, String rarity, String frame, boolean showToast, boolean announceChat, boolean hidden, int x, int y) {
            this.name = name;
            this.icon = icon;
            this.description = description;
            this.background = background;
            this.rarity = rarity;
            this.frame = frame;
            this.showToast = showToast;
            this.announceChat = announceChat;
            this.hidden = hidden;
            this.x = x;
            this.y = y;
        }
    }

    private static final class AchievementDisplayInfo {
        static final AchievementDisplayInfo DEFAULT = new AchievementDisplayInfo(null, null, null, null, null, null, null);

        final String icon, frame;
        final Boolean showToast, announceChat, hidden;
        final Integer x, y;

        AchievementDisplayInfo(String icon, String frame, Boolean showToast, Boolean announceChat, Boolean hidden, Integer x, Integer y) {
            this.icon = icon;
            this.frame = frame;
            this.showToast = showToast;
            this.announceChat = announceChat;
            this.hidden = hidden;
            this.x = x;
            this.y = y;
        }
    }

    private static final class Point {
        final int x, y;

        Point(int x, int y) {
            this.x = x;
            this.y = y;
        }
    }
}
