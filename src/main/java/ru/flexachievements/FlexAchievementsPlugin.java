package ru.flexachievements;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import ru.flexachievements.api.AchievementAPI;
import ru.flexachievements.gui.AchievementGui;
import ru.flexachievements.lang.LangManager;
import ru.flexachievements.level.LevelManager;
import ru.flexachievements.listener.PlayerActionListener;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.reload.AutoReloadWatcher;
import ru.flexachievements.reward.RewardManager;
import ru.flexachievements.service.AchievementProgressService;
import ru.flexachievements.service.DisplayModeService;
import ru.flexachievements.service.ReloadService;
import ru.flexachievements.storage.Storage;
import ru.flexachievements.storage.StorageFactory;
import ru.flexachievements.vanilla.VanillaAdvancementManager;

import java.util.*;

public final class FlexAchievementsPlugin extends JavaPlugin {
    private static FlexAchievementsPlugin instance;
    private static AchievementAPI api;

    private final Map<String, Achievement> achievements = new LinkedHashMap<>();
    private Storage storage;
    private RewardManager rewardManager;
    private LevelManager levelManager;
    private AchievementGui gui;
    private LangManager lang;
    private VanillaAdvancementManager vanillaAdvancements;
    private AutoReloadWatcher autoReloadWatcher;
    private ReloadService reloadService;
    private DisplayModeService displayModeService;
    private AchievementProgressService achievementProgressService;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        try { saveResource("achievements.yml", false); } catch (Throwable ignored) {}
        try { saveResource("categories.yml", false); } catch (Throwable ignored) {}

        storage = StorageFactory.create(this);
        storage.init();
        lang = new LangManager(this);
        lang.init();
        reloadService = new ReloadService(this, achievements);
        reloadAll();
        rewardManager = new RewardManager(this);
        levelManager = new LevelManager(this, storage, rewardManager);
        gui = new AchievementGui(this, storage, levelManager);
        api = new AchievementAPI(this);
        vanillaAdvancements = new VanillaAdvancementManager(this);
        displayModeService = new DisplayModeService(this, gui, vanillaAdvancements, lang);
        achievementProgressService = new AchievementProgressService(this, achievements, storage, rewardManager, levelManager, lang, vanillaAdvancements);
        rebuildVanilla(false);

        Bukkit.getPluginManager().registerEvents(new PlayerActionListener(this), this);
        Bukkit.getPluginManager().registerEvents(gui, this);
        autoReloadWatcher = AutoReloadWatcher.start(this);

        // Register SkyBound bridge if available
        try {
            ru.flexachievements.integration.SkyBoundBridge skyBoundBridge = new ru.flexachievements.integration.SkyBoundBridge(this);
            skyBoundBridge.register();
        } catch (Throwable ignored) {}

        // Register PlaceholderAPI expansion if available
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                new ru.flexachievements.integration.FlexAchExpansion(this).register();
                getLogger().info("PlaceholderAPI expansion registered.");
            } catch (Throwable ignored) {}
        }

        getLogger().info("FlexAchievements v1.3.8 enabled. Loaded " + achievements.size() + " achievements. Languages: " + String.valueOf(lang.getLanguages()));
    }

    @Override
    public void onDisable() {
        if (autoReloadWatcher != null) autoReloadWatcher.stop();
        if (storage != null) storage.close();
    }

    public void reloadAll() {
        reloadService.reloadAll();
        if (achievementProgressService != null) {
            achievementProgressService.rebuildEventIndex();
        }
    }

    public void process(Player player, String event, Map<String, Object> context) {
        achievementProgressService.process(player, event, context);
    }

    public void processAmount(Player player, String event, Map<String, Object> context, int amount) {
        achievementProgressService.processAmount(player, event, context, amount);
    }

    public void addProgress(Player player, String achievementId, int amount) {
        achievementProgressService.addProgress(player, achievementId, amount);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String used = label == null ? "" : label.toLowerCase(Locale.ROOT);
        if (used.equals("fa") || used.equals("fach") || used.equals("flexachievements")) {
            if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
                if (!sender.hasPermission("flexachievements.admin")) {
                    sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.no-permission"));
                    return true;
                }
                if (args.length > 1 && args[1].equalsIgnoreCase("datapack")) {
                    if (!isReloadAllEnabled()) {
                        sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.reload-datapack-disabled"));
                        return true;
                    }
                    reloadAll();
                    rebuildVanilla(true);
                    sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.reload-datapack-success"));
                    return true;
                }
                if (!isReloadCommandEnabled()) {
                    sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.reload-disabled"));
                    return true;
                }
                reloadAll();
                sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.reload-success"));
                return true;
            }
            if ((args.length > 0 && (args[0].equalsIgnoreCase("reloadall") || args[0].equalsIgnoreCase("reload-all"))) || (args.length > 0 && args[0].equalsIgnoreCase("vanilla"))) {
                if (!sender.hasPermission("flexachievements.admin")) {
                    sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.no-permission"));
                    return true;
                }
                if (!isReloadAllEnabled()) {
                    sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.reload-datapack-disabled"));
                    return true;
                }
                reloadAll();
                rebuildVanilla(true);
                sender.sendMessage(lang.msg(sender instanceof Player ? (Player) sender : null, "command.reload-datapack-success"));
                return true;
            }
            if (args.length > 1 && args[0].equalsIgnoreCase("lang") && sender instanceof Player) {
                Player player = (Player)sender;
                lang.setPlayerLanguage(player, args[1]);
                if (isChatNotificationEnabled("messages.chat.language-changed", false)) {
                    Map<String, String> vars = new HashMap<String, String>();
                    vars.put("language", args[1]);
                    player.sendMessage(lang.msg(player, "language.changed", vars));
                }
                return true;
            }
            sender.sendMessage(lang.raw(sender instanceof Player ? (Player) sender : null, "command.help-header", ""));
            sender.sendMessage(lang.raw(sender instanceof Player ? (Player) sender : null, "command.help-reload", ""));
            sender.sendMessage(lang.raw(sender instanceof Player ? (Player) sender : null, "command.help-reload-datapack", ""));
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(lang.raw((Player) null, "command.player-only", ""));
            return true;
        }
        Player player = (Player)sender;
        if (args.length > 1 && args[0].equalsIgnoreCase("lang")) {
            lang.setPlayerLanguage(player, args[1]);
            if (isChatNotificationEnabled("messages.chat.language-changed", false)) {
                Map<String, String> vars = new HashMap<String, String>();
                vars.put("language", args[1]);
                player.sendMessage(lang.msg(player, "language.changed", vars));
            }
            return true;
        }
        if (used.equals("ach") || used.equals("achievements") || used.equals("dost") || used.equals("dostizheniya")) {
            // /ach stats
            if (args.length > 0 && args[0].equalsIgnoreCase("stats")) {
                int total = achievements.size();
                int unlocked = 0;
                for (Achievement ach : achievements.values()) {
                    if (storage.isUnlocked(player.getUniqueId(), ach.id())) unlocked++;
                }
                int percent = total > 0 ? (unlocked * 100) / total : 0;
                int level = levelManager.level(player);
                int xp = levelManager.xp(player);
                int needed = levelManager.needed(level);

                Map<String, String> vars = new HashMap<>();
                vars.put("total", String.valueOf(total));
                vars.put("unlocked", String.valueOf(unlocked));
                vars.put("percent", String.valueOf(percent));
                vars.put("level", String.valueOf(level));
                vars.put("xp", String.valueOf(xp));
                vars.put("needed", String.valueOf(needed));
                player.sendMessage(lang.msg(player, "command.stats-header", vars));
                player.sendMessage(lang.msg(player, "command.stats-total", vars));
                player.sendMessage(lang.msg(player, "command.stats-unlocked", vars));
                player.sendMessage(lang.msg(player, "command.stats-level", vars));
                player.sendMessage(lang.msg(player, "command.stats-xp", vars));
                return true;
            }
            // /ach top
            if (args.length > 0 && args[0].equalsIgnoreCase("top")) {
                java.util.List<java.util.Map.Entry<UUID, Integer>> top = storage.getTopPlayers(10);
                player.sendMessage(lang.msg(player, "command.top-header"));
                if (top.isEmpty()) {
                    player.sendMessage(lang.msg(player, "command.top-empty"));
                } else {
                    int rank = 1;
                    for (java.util.Map.Entry<UUID, Integer> entry : top) {
                        String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
                        if (name == null) name = entry.getKey().toString().substring(0, 8);
                        Map<String, String> vars = new HashMap<>();
                        vars.put("rank", String.valueOf(rank));
                        vars.put("player", name);
                        vars.put("count", String.valueOf(entry.getValue()));
                        player.sendMessage(lang.msg(player, "command.top-entry", vars));
                        rank++;
                    }
                }
                return true;
            }
            String view = null;
            if (args.length > 0 && (args[0].equalsIgnoreCase("gui") || args[0].equalsIgnoreCase("vanilla") || args[0].equalsIgnoreCase("both"))) {
                view = args[0].toLowerCase(Locale.ROOT);
            }
            openAchievementView(player, view);
            return true;
        }
        gui.openMain(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String used = alias == null ? "" : alias.toLowerCase(Locale.ROOT);
        if (used.equals("fa") || used.equals("fach") || used.equals("flexachievements")) {
            if (!sender.hasPermission("flexachievements.admin")) return Collections.emptyList();
            if (args.length == 1) {
                List<String> options = new ArrayList<>();
                if (isReloadCommandEnabled()) options.add("reload");
                if (isReloadAllEnabled()) {
                    options.add("reloadall");
                    options.add("vanilla");
                }
                return filter(options, args[0]);
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("reload") && isReloadAllEnabled()) return filter(Arrays.asList("datapack"), args[1]);
            return Collections.emptyList();
        }
        if (used.equals("ach") || used.equals("achievements") || used.equals("dost") || used.equals("dostizheniya")) {
            if (args.length == 1) {
                List<String> options = new ArrayList<>();
                options.add("stats");
                options.add("top");
                if (allowPlayerChoiceForOpenCommand()) {
                    if (isCustomGuiEnabled()) options.add("gui");
                    if (isVanillaEnabled()) options.add("vanilla");
                    if (isCustomGuiEnabled() || isVanillaEnabled()) options.add("both");
                }
                return filter(options, args[0]);
            }
        }
        return Collections.emptyList();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) if (option.toLowerCase(Locale.ROOT).startsWith(p)) out.add(option);
        return out;
    }


    public boolean isCustomGuiEnabled() {
        return displayModeService.isCustomGuiEnabled();
    }

    public String defaultOpenView() {
        return displayModeService.defaultOpenView();
    }

    public boolean allowPlayerChoiceForOpenCommand() {
        return displayModeService.allowPlayerChoiceForOpenCommand();
    }

    public boolean isReloadCommandEnabled() {
        try { return getConfig().getBoolean("commands.reload-enabled", true); } catch (Throwable t) { return true; }
    }

    public boolean isReloadAllEnabled() {
        try { return getConfig().getBoolean("commands.reload-all-enabled", true); } catch (Throwable t) { return true; }
    }

    private void openAchievementView(Player player, String requestedView) {
        displayModeService.openAchievementView(player, requestedView);
    }

    public boolean isVanillaEnabled() {
        return displayModeService.isVanillaEnabled();
    }

    public void rebuildVanilla(boolean force) {
        reloadService.rebuildVanilla(force);
    }

    public void runSync(Runnable runnable) {
        try { Bukkit.getScheduler().runTask(this, runnable); } catch (Throwable t) { runnable.run(); }
    }

    public boolean isChatNotificationEnabled(String path, boolean defaultValue) {
        try { return getConfig().getBoolean(path, defaultValue); } catch (Throwable ignored) { return defaultValue; }
    }

    public Map<String, Achievement> achievements() { return achievements; }
    public Storage storage() { return storage; }
    public AchievementGui gui() { return gui; }
    public LevelManager levelManager() { return levelManager; }
    public LangManager lang() { return lang; }
    public VanillaAdvancementManager vanillaAdvancements() { return vanillaAdvancements; }
    public static FlexAchievementsPlugin getInstance() { return instance; }
    public static AchievementAPI getApi() { return api; }
}
