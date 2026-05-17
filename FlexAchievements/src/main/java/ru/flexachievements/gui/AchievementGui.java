/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.Material
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryCloseEvent
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.InventoryHolder
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  ru.flexachievements.FlexAchievementsPlugin
 *  ru.flexachievements.gui.AchievementGui
 *  ru.flexachievements.gui.AchievementGui$MenuHolder
 *  ru.flexachievements.gui.AchievementGui$MenuState
 *  ru.flexachievements.level.LevelManager
 *  ru.flexachievements.model.Achievement
 *  ru.flexachievements.storage.Storage
 *  ru.flexachievements.util.Text
 */
package ru.flexachievements.gui;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.gui.AchievementGui;
import ru.flexachievements.level.LevelManager;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.storage.Storage;
import ru.flexachievements.util.Text;

/*
 * Exception performing whole class analysis ignored.
 */
public final class AchievementGui
implements Listener {
    private final FlexAchievementsPlugin plugin;
    private final Storage storage;
    private final LevelManager levels;
    private final Map<UUID, MenuState> open = new HashMap();

    public AchievementGui(FlexAchievementsPlugin flexAchievementsPlugin, Storage storage, LevelManager levelManager) {
        this.plugin = flexAchievementsPlugin;
        this.storage = storage;
        this.levels = levelManager;
    }

    public void openMain(Player player) {
        int n = this.getInt("gui.main-size", this.getInt("gui.size", 45));
        String string = Text.render(player, this.getStr("gui.main-title", "&8\u0414\u043e\u0441\u0442\u0438\u0436\u0435\u043d\u0438\u044f"));
        MenuHolder menuHolder = new MenuHolder("main", null);
        Inventory inventory = Bukkit.createInventory((InventoryHolder)menuHolder, (int)n, (String)string);
        menuHolder.setInventory(inventory);
        this.open.put(player.getUniqueId(), new MenuState("main", null, n));
        try {
            File file = new File(this.plugin.getDataFolder(), "categories.yml");
            YamlConfiguration config = YamlConfiguration.loadConfiguration((File)file);
            ConfigurationSection configurationSection = config.getConfigurationSection("categories");
            if (configurationSection != null) {
                for (String string2 : configurationSection.getKeys(false)) {
                    String string3 = "categories." + string2 + ".";
                    int n2 = config.getInt(string3 + "slot", 10);
                    if (n2 < 0 || n2 >= n) continue;
                    Material material = this.material(config.getString(string3 + "icon", "BOOK"), Material.BOOK);
                    String string4 = config.getString(string3 + "name", string2);
                    List<String> list = config.getStringList(string3 + "description");
                    list.add(this.plugin.lang().raw(player, "gui.click-open", "&eClick to open"));
                    inventory.setItem(n2, this.item(player, material, string4, list));
                }
            }
        }
        catch (Throwable throwable) {
            this.plugin.getLogger().warning("[GUI] Cannot load categories: " + throwable.getClass().getSimpleName());
        }
        int n3 = this.getInt("leveling.main-slot", this.getInt("gui.levels-menu-slot", this.getInt("gui.level-slot", 40)));
        if (n3 >= 0 && n3 < n) {
            List<String> lore = new ArrayList<String>();
            lore.add(this.plugin.lang().raw(player, "gui.level-current", "&7Level: &f%level%").replace("%level%", String.valueOf(this.levels.level(player))));
            lore.add(this.plugin.lang().raw(player, "gui.level-progress", "&7Progress: %progress%").replace("%progress%", this.levels.progressBar(player)));
            lore.add(this.plugin.lang().raw(player, "gui.level-open-rewards", "&eClick to open level rewards."));
            inventory.setItem(n3, this.item(player, this.material(this.getStr("leveling.icon", "EXPERIENCE_BOTTLE"), Material.EXPERIENCE_BOTTLE), this.plugin.lang().raw(player, "gui.level-menu-name", "&dLevel"), lore));
        }
        this.openInv(player, inventory);
    }

    public void openCategory(Player player, String string) {
        int n = 54;
        String string2 = Text.render(player, this.getStr("gui.category-title", "&8\u041a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u044f: %category%").replace("%category%", string));
        MenuHolder menuHolder = new MenuHolder("category", string);
        Inventory inventory = Bukkit.createInventory((InventoryHolder)menuHolder, (int)n, (String)string2);
        menuHolder.setInventory(inventory);
        this.open.put(player.getUniqueId(), new MenuState("category", string, n));
        int n2 = 0;
        for (Achievement achievement : this.plugin.achievements().values()) {
            Material material;
            if (!string.equalsIgnoreCase(achievement.category())) continue;
            if (n2 >= n - 9) break;
            boolean bl = this.storage.isUnlocked(player.getUniqueId(), achievement.id());
            String string3 = achievement.name();
            ArrayList<String> arrayList = new ArrayList<String>();
            if (achievement.secret() && !bl) {
                string3 = this.getStr("gui.secret-name", this.getStr("gui.secret.hidden-name", "&7????"));
                arrayList.addAll(this.getList("gui.secret-lore", Arrays.asList("&8\u0421\u0435\u043a\u0440\u0435\u0442\u043d\u043e\u0435 \u0434\u043e\u0441\u0442\u0438\u0436\u0435\u043d\u0438\u0435", "&7\u041e\u043f\u0438\u0441\u0430\u043d\u0438\u0435 \u043e\u0442\u043a\u0440\u043e\u0435\u0442\u0441\u044f \u043f\u043e\u0441\u043b\u0435 \u0432\u044b\u043f\u043e\u043b\u043d\u0435\u043d\u0438\u044f")));
                material = this.material(this.getStr("gui.achievement-icons.secret-locked", "BLACK_STAINED_GLASS_PANE"), Material.COAL);
            } else {
                arrayList.addAll(achievement.description());
                int n3 = this.storage.getProgress(player.getUniqueId(), achievement.id());
                arrayList.add(this.plugin.lang().raw(player, "gui.achievement-progress", "&7Progress: &f%current%&7/&f%target%").replace("%current%", String.valueOf(Math.min(n3, achievement.target()))).replace("%target%", String.valueOf(achievement.target())));
                arrayList.add(this.plugin.lang().raw(player, bl ? "gui.achievement-completed" : "gui.achievement-incomplete", bl ? "&aCompleted" : "&cNot completed"));
                material = this.material(bl ? AchievementGui.first((String)achievement.unlockedIcon(), (String)this.getStr("gui.default-unlocked-icon", "DIAMOND")) : AchievementGui.first((String)achievement.lockedIcon(), (String)this.getStr("gui.default-locked-icon", "COAL")), bl ? Material.DIAMOND : Material.COAL);
            }
            inventory.setItem(n2++, this.item(player, material, string3, arrayList));
        }
        inventory.setItem(n - 9, this.item(player, this.material(this.getStr("gui.back-item", "ARROW"), Material.ARROW), this.getStr("gui.back-name", this.plugin.lang().raw(player, "gui.back-name", "&cBack")), this.plugin.lang().rawList(player, "gui.back-lore", Arrays.asList("&7Return to the main menu."))));
        this.openInv(player, inventory);
    }

    public void openLevels(Player player) {
        int n = 54;
        String string = Text.render(player, this.getStr("leveling.menu-title", this.getStr("gui.levels-title", "&8\u041d\u0430\u0433\u0440\u0430\u0434\u044b \u0443\u0440\u043e\u0432\u043d\u0435\u0439")));
        MenuHolder menuHolder = new MenuHolder("levels", null);
        Inventory inventory = Bukkit.createInventory((InventoryHolder)menuHolder, (int)n, (String)string);
        menuHolder.setInventory(inventory);
        this.open.put(player.getUniqueId(), new MenuState("levels", null, n));
        try {
            ConfigurationSection configurationSection = this.plugin.getConfig().getConfigurationSection("leveling.rewards");
            if (configurationSection != null) {
                for (String string2 : configurationSection.getKeys(false)) {
                    String string3 = "leveling.rewards." + string2 + ".";
                    int n2 = AchievementGui.parseInt((String)string2, (int)0);
                    int n3 = this.plugin.getConfig().getInt(string3 + "slot", Math.min(53, 9 + n2));
                    Material material = this.material(this.plugin.getConfig().getString(string3 + "item", this.plugin.getConfig().getString(string3 + "icon", "CHEST")), Material.CHEST);
                    String string4 = this.plugin.getConfig().getString(string3 + "name", "&a\u0423\u0440\u043e\u0432\u0435\u043d\u044c " + string2);
                    List<String> list = new ArrayList<String>(this.plugin.getConfig().getStringList(string3 + "lore"));
                    boolean unlocked = this.levels.level(player) >= n2;
                    boolean claimed = this.storage.isLevelRewardClaimed(player.getUniqueId(), n2);
                    if (claimed) {
                        list.add(this.plugin.lang().raw(player, "gui.reward-claimed", "&aПолучено"));
                    } else if (unlocked) {
                        list.add(this.plugin.lang().raw(player, "gui.claim-reward", "&eНажми, чтобы забрать."));
                    }
                    if (n3 < 0 || n3 >= n - 9) continue;
                    inventory.setItem(n3, this.item(player, material, string4, list));
                }
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        inventory.setItem(n - 9, this.item(player, this.material(this.getStr("gui.back-item", "ARROW"), Material.ARROW), this.getStr("gui.back-name", this.plugin.lang().raw(player, "gui.back-name", "&cBack")), this.plugin.lang().rawList(player, "gui.back-lore", Arrays.asList("&7Return to the main menu."))));
        this.openInv(player, inventory);
    }

    public void openCustomMenu(Player player, String string) {
        this.openMain(player);
    }

    @EventHandler
    public void close(InventoryCloseEvent inventoryCloseEvent) {
    }

    @EventHandler
    public void click(InventoryClickEvent inventoryClickEvent) {
        Integer n;
        Player player = this.clickedPlayer(inventoryClickEvent);
        if (player == null) {
            return;
        }
        MenuState menuState = this.stateFromEvent(inventoryClickEvent);
        if (menuState == null) {
            menuState = (MenuState)this.open.get(player.getUniqueId());
        }
        if (menuState == null) {
            return;
        }
        int n2 = this.topSize(inventoryClickEvent, menuState.size);
        int n3 = this.rawSlot(inventoryClickEvent);
        if (n3 < 0) {
            return;
        }
        if (n3 >= n2) {
            return;
        }
        this.cancel(inventoryClickEvent);
        if (n3 == n2 - 9) {
            this.openMain(player);
            return;
        }
        if ("main".equals(menuState.type)) {
            int n4 = this.getInt("leveling.main-slot", this.getInt("gui.levels-menu-slot", this.getInt("gui.level-slot", 40)));
            if (n3 == n4) {
                this.openLevels(player);
                return;
            }
            String string = this.categoryBySlot(n3);
            if (string != null) {
                this.openCategory(player, string);
            }
            return;
        }
        if ("category".equals(menuState.type)) {
            return;
        }
        if ("levels".equals(menuState.type) && (n = this.levelBySlot(n3)) != null) {
            this.claimLevel(player, n.intValue());
        }
    }

    private String categoryBySlot(int n) {
        try {
            YamlConfiguration yamlConfiguration = YamlConfiguration.loadConfiguration((File)new File(this.plugin.getDataFolder(), "categories.yml"));
            ConfigurationSection configurationSection = yamlConfiguration.getConfigurationSection("categories");
            if (configurationSection == null) {
                return null;
            }
            for (String string : configurationSection.getKeys(false)) {
                if (yamlConfiguration.getInt("categories." + string + ".slot", -1) != n) continue;
                return string;
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        return null;
    }

    private Integer levelBySlot(int n) {
        try {
            ConfigurationSection configurationSection = this.plugin.getConfig().getConfigurationSection("leveling.rewards");
            if (configurationSection == null) {
                return null;
            }
            for (String string : configurationSection.getKeys(false)) {
                int n2 = AchievementGui.parseInt((String)string, (int)0);
                int n3 = this.plugin.getConfig().getInt("leveling.rewards." + string + ".slot", Math.min(53, 9 + n2));
                if (n3 != n) continue;
                return n2;
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        return null;
    }

    private void claimLevel(Player player, int n) {
        try {
            if (this.levels.level(player) < n) {
                if (this.plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                    player.sendMessage(this.plugin.lang().msg(player, "level.reward-locked"));
                }
                return;
            }
            if (this.storage.isLevelRewardClaimed(player.getUniqueId(), n)) {
                if (this.plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                    player.sendMessage(this.plugin.lang().msg(player, "level.reward-already"));
                }
                return;
            }
            List<String> list = this.plugin.getConfig().getStringList("leveling.rewards." + n + ".commands");
            this.storage.claimLevelReward(player.getUniqueId(), n);
            ru.flexachievements.reward.RewardManager rewardManager = new ru.flexachievements.reward.RewardManager(this.plugin);
            for (String string : list) {
                rewardManager.runSingle(player, string.replace("%player%", player.getName()));
            }
            if (this.plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                player.sendMessage(this.plugin.lang().msg(player, "level.reward-claimed"));
            }
            this.openLevels(player);
        }
        catch (Throwable throwable) {
            if (this.plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                player.sendMessage(this.plugin.lang().msg(player, "level.reward-error"));
            }
        }
    }

    private void dispatch(String string) {
        try {
            Class<?> clazz = Class.forName("org.bukkit.Bukkit");
            Object object = clazz.getMethod("getConsoleSender", new Class[0]).invoke(null, new Object[0]);
            object = this.silentSender(object);
            for (Method method : clazz.getMethods()) {
                if (!method.getName().equals("dispatchCommand") || method.getParameterTypes().length != 2) continue;
                try {
                    method.invoke(null, object, string);
                    return;
                }
                catch (Throwable throwable) {
                    // empty catch block
                }
            }
        }
        catch (Throwable throwable) {
            this.plugin.getLogger().warning("[GUI] Cannot dispatch: " + string);
        }
    }

    private Object silentSender(final Object delegate) {
        try {
            final Class<?> commandSenderClass = Class.forName("org.bukkit.command.CommandSender");
            final Class<?> consoleSenderClass = Class.forName("org.bukkit.command.ConsoleCommandSender");
            final Class<?> conversableClass = Class.forName("org.bukkit.conversations.Conversable");
            java.lang.reflect.InvocationHandler handler = new java.lang.reflect.InvocationHandler() {
                @Override
                public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
                    String name = method.getName();
                    if (name.equals("sendMessage") || name.equals("sendRawMessage")) return null;
                    if (name.equals("isOp")) return Boolean.TRUE;
                    if (name.equals("hasPermission")) return Boolean.TRUE;
                    if (name.equals("isPermissionSet")) return Boolean.TRUE;
                    return method.invoke(delegate, args);
                }
            };
            return java.lang.reflect.Proxy.newProxyInstance(delegate.getClass().getClassLoader(), new Class[]{commandSenderClass, consoleSenderClass, conversableClass}, handler);
        }
        catch (Throwable ignored) {
            return delegate;
        }
    }

    private void openInv(Player player, Inventory inventory) {
        try {
            player.getClass().getMethod("openInventory", Inventory.class).invoke((Object)player, inventory);
        }
        catch (Throwable throwable) {
            this.plugin.getLogger().warning("[GUI] Cannot open inventory: " + throwable.getClass().getSimpleName());
        }
    }

    private Player clickedPlayer(InventoryClickEvent inventoryClickEvent) {
        try {
            Object object = AchievementGui.callAny((Object)inventoryClickEvent, (String)"getWhoClicked", (Object[])new Object[0]);
            return object instanceof Player ? (Player)object : null;
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private MenuState stateFromEvent(InventoryClickEvent inventoryClickEvent) {
        try {
            String string;
            Object object;
            Object object2 = AchievementGui.callAny((Object)inventoryClickEvent, (String)"getView", (Object[])new Object[0]);
            Object object3 = object2 == null ? null : AchievementGui.callAny((Object)object2, (String)"getTopInventory", (Object[])new Object[0]);
            Object object4 = object = object3 == null ? null : AchievementGui.callAny((Object)object3, (String)"getHolder", (Object[])new Object[0]);
            if (object instanceof MenuHolder) {
                MenuHolder menuHolder = (MenuHolder)object;
                int n = this.topSize(inventoryClickEvent, menuHolder.type == null ? 54 : 54);
                return new MenuState(menuHolder.type, menuHolder.data, n);
            }
            String string2 = string = object2 == null ? null : String.valueOf(AchievementGui.callAny((Object)object2, (String)"getTitle", (Object[])new Object[0]));
            if (string != null) {
                String string3 = Text.color((String)this.getStr("gui.main-title", "&8\u0414\u043e\u0441\u0442\u0438\u0436\u0435\u043d\u0438\u044f"));
                String string4 = Text.color((String)this.getStr("leveling.menu-title", this.getStr("gui.levels-title", "&8\u041d\u0430\u0433\u0440\u0430\u0434\u044b \u0443\u0440\u043e\u0432\u043d\u0435\u0439")));
                if (string.equals(string3)) {
                    return new MenuState("main", null, this.topSize(inventoryClickEvent, this.getInt("gui.main-size", this.getInt("gui.size", 45))));
                }
                if (string.equals(string4)) {
                    return new MenuState("levels", null, this.topSize(inventoryClickEvent, 54));
                }
                String string5 = Text.color((String)this.getStr("gui.category-title", "&8\u041a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u044f: %category%").replace("%category%", ""));
                if (string.startsWith(string5) || string.contains("\u041a\u0430\u0442\u0435\u0433\u043e\u0440\u0438\u044f")) {
                    return new MenuState("category", null, this.topSize(inventoryClickEvent, 54));
                }
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        return null;
    }

    private int topSize(InventoryClickEvent inventoryClickEvent, int n) {
        try {
            Object object;
            Object object2 = AchievementGui.callAny((Object)inventoryClickEvent, (String)"getView", (Object[])new Object[0]);
            Object object3 = object2 == null ? null : AchievementGui.callAny((Object)object2, (String)"getTopInventory", (Object[])new Object[0]);
            Object object4 = object = object3 == null ? null : AchievementGui.callAny((Object)object3, (String)"getSize", (Object[])new Object[0]);
            if (object instanceof Number) {
                return ((Number)object).intValue();
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        return n;
    }

    private int rawSlot(InventoryClickEvent inventoryClickEvent) {
        try {
            Object object = AchievementGui.callAny((Object)inventoryClickEvent, (String)"getRawSlot", (Object[])new Object[0]);
            return object instanceof Number ? ((Number)object).intValue() : -1;
        }
        catch (Throwable throwable) {
            return -1;
        }
    }

    private void cancel(InventoryClickEvent inventoryClickEvent) {
        try {
            AchievementGui.callAny((Object)inventoryClickEvent, (String)"setCancelled", (Object[])new Object[]{Boolean.TRUE});
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private static Object callAny(Object object, String string, Object ... objectArray) throws Exception {
        if (object == null) {
            return null;
        }
        for (Class<?> clazz = object.getClass(); clazz != null; clazz = clazz.getSuperclass()) {
            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.getName().equals(string) || method.getParameterTypes().length != objectArray.length) continue;
                try {
                    method.setAccessible(true);
                }
                catch (Throwable throwable) {
                    // empty catch block
                }
                return method.invoke(object, objectArray);
            }
        }
        for (Method method : object.getClass().getMethods()) {
            if (!method.getName().equals(string) || method.getParameterTypes().length != objectArray.length) continue;
            try {
                method.setAccessible(true);
            }
            catch (Throwable throwable) {
                // empty catch block
            }
            return method.invoke(object, objectArray);
        }
        return null;
    }

    private Material material(String string, Material material) {
        try {
            return Material.valueOf((String)String.valueOf(string).toUpperCase(Locale.ROOT));
        }
        catch (Throwable throwable) {
            return material;
        }
    }

    private ItemStack item(Player player, Material material, String string, List<String> list) {
        ItemStack itemStack = new ItemStack(material);
        try {
            ItemMeta itemMeta = itemStack.getItemMeta();
            itemMeta.setDisplayName(Text.render(player, string));
            itemMeta.setLore(Text.renderList(player, list));
            itemStack.setItemMeta(itemMeta);
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        return itemStack;
    }

    private String getStr(String string, String string2) {
        try {
            return this.plugin.getConfig().getString(string, string2);
        }
        catch (Throwable throwable) {
            return string2;
        }
    }

    private int getInt(String string, int n) {
        try {
            return this.plugin.getConfig().getInt(string, n);
        }
        catch (Throwable throwable) {
            return n;
        }
    }

    private List<String> getList(String string, List<String> list) {
        try {
            List<String> list2 = this.plugin.getConfig().getStringList(string);
            return list2 == null || list2.isEmpty() ? list : list2;
        }
        catch (Throwable throwable) {
            return list;
        }
    }

    private static String first(String string, String string2) {
        return string != null && !string.isEmpty() ? string : string2;
    }

    private static int parseInt(String string, int n) {
        try {
            return Integer.parseInt(string);
        }
        catch (Throwable throwable) {
            return n;
        }
    }

    private static final class MenuState {
        private final String type;
        private final String data;
        private final int size;

        private MenuState(String string, String string2, int n) {
            this.type = string;
            this.data = string2;
            this.size = n;
        }
    }

    private static final class MenuHolder implements InventoryHolder {
        private final String type;
        private final String data;
        private Inventory inventory;

        private MenuHolder(String string, String string2) {
            this.type = string;
            this.data = string2;
        }

        @Override
        public Inventory getInventory() {
            return this.inventory;
        }

        private void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }
    }
}
