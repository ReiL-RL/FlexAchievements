package ru.flexachievements.gui;

import java.io.File;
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
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.level.LevelManager;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.storage.Storage;
import ru.flexachievements.util.Text;

/**
 * GUI-менеджер для меню достижений.
 * <p>
 * Отвечает за отображение главного меню категорий, меню достижений внутри категории,
 * а также меню наград за уровни. Все тексты берутся из config.yml и lang-файлов.
 */
public final class AchievementGui implements Listener {

    private final FlexAchievementsPlugin plugin;
    private final Storage storage;
    private final LevelManager levels;

    /** Текущее состояние открытого меню для каждого игрока */
    private final Map<UUID, MenuState> openMenus = new HashMap<>();

    public AchievementGui(FlexAchievementsPlugin plugin, Storage storage, LevelManager levelManager) {
        this.plugin = plugin;
        this.storage = storage;
        this.levels = levelManager;
    }

    // =========================================================================
    // Открытие меню
    // =========================================================================

    /**
     * Открывает главное меню достижений с категориями.
     */
    public void openMain(Player player) {
        int size = getConfigInt("gui.main-size", getConfigInt("gui.size", 45));
        String title = Text.render(player, getConfigStr("gui.main-title"));
        MenuHolder holder = new MenuHolder("main", null);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inventory);
        openMenus.put(player.getUniqueId(), new MenuState("main", null, size));

        // Загружаем категории из categories.yml
        loadCategoryItems(player, inventory, size);

        // Предмет уровня в главном меню
        int levelSlot = getConfigInt("leveling.main-slot", getConfigInt("gui.levels-menu-slot", getConfigInt("gui.level-slot", 40)));
        if (levelSlot >= 0 && levelSlot < size) {
            List<String> levelLore = new ArrayList<>();
            levelLore.add(plugin.lang().raw(player, "gui.level-current", "")
                    .replace("%level%", String.valueOf(levels.level(player))));
            levelLore.add(plugin.lang().raw(player, "gui.level-progress", "")
                    .replace("%progress%", levels.progressBar(player)));
            levelLore.add(plugin.lang().raw(player, "gui.level-open-rewards", ""));

            Material levelIcon = parseMaterial(getConfigStr("leveling.icon"), Material.EXPERIENCE_BOTTLE);
            String levelName = plugin.lang().raw(player, "gui.level-menu-name", "");
            inventory.setItem(levelSlot, buildItem(player, levelIcon, levelName, levelLore));
        }

        player.openInventory(inventory);
    }

    /**
     * Открывает меню достижений конкретной категории.
     */
    public void openCategory(Player player, String categoryId) {
        int size = 54;
        String title = Text.render(player, getConfigStr("gui.category-title")
                .replace("%category%", categoryId));
        MenuHolder holder = new MenuHolder("category", categoryId);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inventory);
        openMenus.put(player.getUniqueId(), new MenuState("category", categoryId, size));

        // Заполняем достижения этой категории
        int slot = 0;
        for (Achievement achievement : plugin.achievements().values()) {
            if (!categoryId.equalsIgnoreCase(achievement.category())) continue;
            if (slot >= size - 9) break;

            boolean unlocked = storage.isUnlocked(player.getUniqueId(), achievement.id());
            String displayName;
            List<String> lore = new ArrayList<>();
            Material icon;

            if (achievement.secret() && !unlocked) {
                // Секретное достижение — скрываем информацию
                displayName = getConfigStr("gui.secret-name");
                lore.addAll(getConfigList("gui.secret-lore"));
                icon = parseMaterial(getConfigStr("gui.achievement-icons.secret-locked"), Material.BLACK_STAINED_GLASS_PANE);
            } else {
                // Обычное достижение — показываем описание и прогресс
                displayName = achievement.name();
                lore.addAll(achievement.description());

                int progress = storage.getProgress(player.getUniqueId(), achievement.id());
                lore.add(buildProgressBar(progress, achievement.target()));
                lore.add(plugin.lang().raw(player, "gui.achievement-progress", "")
                        .replace("%current%", String.valueOf(Math.min(progress, achievement.target())))
                        .replace("%target%", String.valueOf(achievement.target())));

                String statusKey = unlocked ? "gui.achievement-completed" : "gui.achievement-incomplete";
                lore.add(plugin.lang().raw(player, statusKey, ""));

                icon = parseMaterial(
                        unlocked
                                ? firstNonEmpty(achievement.unlockedIcon(), getConfigStr("gui.default-unlocked-icon"))
                                : firstNonEmpty(achievement.lockedIcon(), getConfigStr("gui.default-locked-icon")),
                        unlocked ? Material.DIAMOND : Material.COAL
                );
            }

            inventory.setItem(slot++, buildItem(player, icon, displayName, lore));
        }

        // Кнопка «Назад»
        addBackButton(player, inventory, size);
        player.openInventory(inventory);
    }

    /**
     * Открывает меню наград за уровни.
     */
    public void openLevels(Player player) {
        int size = 54;
        String title = Text.render(player, getConfigStr("leveling.menu-title"));
        MenuHolder holder = new MenuHolder("levels", null);
        Inventory inventory = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inventory);
        openMenus.put(player.getUniqueId(), new MenuState("levels", null, size));

        // Загружаем награды уровней из config
        try {
            ConfigurationSection rewardsSection = plugin.getConfig().getConfigurationSection("leveling.rewards");
            if (rewardsSection != null) {
                for (String levelKey : rewardsSection.getKeys(false)) {
                    String path = "leveling.rewards." + levelKey + ".";
                    int levelNum = parseIntSafe(levelKey, 0);
                    int slot = plugin.getConfig().getInt(path + "slot", Math.min(53, 9 + levelNum));
                    Material icon = parseMaterial(
                            plugin.getConfig().getString(path + "item",
                                    plugin.getConfig().getString(path + "icon", "CHEST")),
                            Material.CHEST);
                    String name = plugin.getConfig().getString(path + "name", levelKey);
                    List<String> lore = new ArrayList<>(plugin.getConfig().getStringList(path + "lore"));

                    boolean playerUnlocked = levels.level(player) >= levelNum;
                    boolean claimed = storage.isLevelRewardClaimed(player.getUniqueId(), levelNum);

                    if (claimed) {
                        lore.add(plugin.lang().raw(player, "gui.reward-claimed", ""));
                    } else if (playerUnlocked) {
                        lore.add(plugin.lang().raw(player, "gui.claim-reward", ""));
                    }

                    if (slot >= 0 && slot < size - 9) {
                        inventory.setItem(slot, buildItem(player, icon, name, lore));
                    }
                }
            }
        } catch (Throwable ignored) {
            // Ошибка загрузки наград — меню откроется пустым
        }

        // Кнопка «Назад»
        addBackButton(player, inventory, size);
        player.openInventory(inventory);
    }

    /**
     * Открывает кастомное меню (заглушка — перенаправляет в главное).
     */
    public void openCustomMenu(Player player, String menuId) {
        openMain(player);
    }

    // =========================================================================
    // Обработка событий инвентаря
    // =========================================================================

    @EventHandler
    public void close(InventoryCloseEvent event) {
        // Очистка состояния при закрытии (опционально)
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        HumanEntity whoClicked = event.getWhoClicked();
        if (!(whoClicked instanceof Player)) return;
        Player player = (Player) whoClicked;

        MenuState state = resolveMenuState(event, player);
        if (state == null) return;

        InventoryView view = event.getView();
        int topSize = view.getTopInventory().getSize();
        int clickedSlot = event.getRawSlot();

        if (clickedSlot < 0 || clickedSlot >= topSize) return;

        event.setCancelled(true);

        // Кнопка «Назад» — всегда в слоте (size - 9)
        if (clickedSlot == topSize - 9) {
            openMain(player);
            return;
        }

        switch (state.type) {
            case "main":
                handleMainMenuClick(player, clickedSlot);
                break;
            case "category":
                // Клик по достижению — пока без действия
                break;
            case "levels":
                Integer levelNum = findLevelBySlot(clickedSlot);
                if (levelNum != null) {
                    claimLevelReward(player, levelNum);
                }
                break;
        }
    }

    // =========================================================================
    // Логика кликов
    // =========================================================================

    /**
     * Обрабатывает клик в главном меню — открытие категории или меню уровней.
     */
    private void handleMainMenuClick(Player player, int clickedSlot) {
        int levelSlot = getConfigInt("leveling.main-slot", getConfigInt("gui.levels-menu-slot", getConfigInt("gui.level-slot", 40)));
        if (clickedSlot == levelSlot) {
            openLevels(player);
            return;
        }

        String category = findCategoryBySlot(clickedSlot);
        if (category != null) {
            openCategory(player, category);
        }
    }

    /**
     * Ищет категорию по слоту в categories.yml.
     */
    private String findCategoryBySlot(int slot) {
        try {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(
                    new File(plugin.getDataFolder(), "categories.yml"));
            ConfigurationSection section = config.getConfigurationSection("categories");
            if (section == null) return null;

            for (String key : section.getKeys(false)) {
                if (config.getInt("categories." + key + ".slot", -1) == slot) {
                    return key;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Ищет номер уровня по слоту в меню наград.
     */
    private Integer findLevelBySlot(int slot) {
        try {
            ConfigurationSection section = plugin.getConfig().getConfigurationSection("leveling.rewards");
            if (section == null) return null;

            for (String key : section.getKeys(false)) {
                int levelNum = parseIntSafe(key, 0);
                int levelSlot = plugin.getConfig().getInt("leveling.rewards." + key + ".slot", Math.min(53, 9 + levelNum));
                if (levelSlot == slot) return levelNum;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Выдаёт награду за уровень, если игрок достиг нужного уровня и ещё не забирал.
     */
    private void claimLevelReward(Player player, int levelNum) {
        try {
            if (levels.level(player) < levelNum) {
                if (plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                    player.sendMessage(plugin.lang().msg(player, "level.reward-locked"));
                }
                return;
            }
            if (storage.isLevelRewardClaimed(player.getUniqueId(), levelNum)) {
                if (plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                    player.sendMessage(plugin.lang().msg(player, "level.reward-already"));
                }
                return;
            }

            List<String> commands = plugin.getConfig().getStringList("leveling.rewards." + levelNum + ".commands");
            storage.claimLevelReward(player.getUniqueId(), levelNum);

            ru.flexachievements.reward.RewardManager rewardManager = new ru.flexachievements.reward.RewardManager(plugin);
            for (String command : commands) {
                rewardManager.runSingle(player, command.replace("%player%", player.getName()));
            }

            if (plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                player.sendMessage(plugin.lang().msg(player, "level.reward-claimed"));
            }
            openLevels(player);
        } catch (Throwable ex) {
            if (plugin.isChatNotificationEnabled("messages.chat.level-reward-feedback", false)) {
                player.sendMessage(plugin.lang().msg(player, "level.reward-error"));
            }
        }
    }

    // =========================================================================
    // Вспомогательные методы — построение GUI
    // =========================================================================

    /**
     * Загружает предметы категорий из categories.yml в инвентарь.
     */
    private void loadCategoryItems(Player player, Inventory inventory, int inventorySize) {
        try {
            File categoriesFile = new File(plugin.getDataFolder(), "categories.yml");
            YamlConfiguration config = YamlConfiguration.loadConfiguration(categoriesFile);
            ConfigurationSection section = config.getConfigurationSection("categories");
            if (section == null) return;

            for (String categoryKey : section.getKeys(false)) {
                String path = "categories." + categoryKey + ".";
                int slot = config.getInt(path + "slot", 10);
                if (slot < 0 || slot >= inventorySize) continue;

                Material icon = parseMaterial(config.getString(path + "icon", "BOOK"), Material.BOOK);
                String name = config.getString(path + "name", categoryKey);
                List<String> description = new ArrayList<>(config.getStringList(path + "description"));

                // Category progress tracking
                int total = 0;
                int unlocked = 0;
                for (Achievement ach : plugin.achievements().values()) {
                    if (categoryKey.equalsIgnoreCase(ach.category())) {
                        total++;
                        if (storage.isUnlocked(player.getUniqueId(), ach.id())) {
                            unlocked++;
                        }
                    }
                }
                if (total > 0) {
                    description.add("&7Выполнено: &f" + unlocked + "/" + total);
                }

                description.add(plugin.lang().raw(player, "gui.click-open", ""));

                inventory.setItem(slot, buildItem(player, icon, name, description));
            }
        } catch (Throwable ex) {
            plugin.getLogger().warning("[GUI] Cannot load categories: " + ex.getClass().getSimpleName());
        }
    }

    /**
     * Добавляет кнопку «Назад» в слот (size - 9).
     */
    private void addBackButton(Player player, Inventory inventory, int size) {
        Material backIcon = parseMaterial(getConfigStr("gui.back-item"), Material.ARROW);
        String backName = plugin.lang().raw(player, "gui.back-name", "");
        List<String> backLore = plugin.lang().rawList(player, "gui.back-lore", new ArrayList<>());
        inventory.setItem(size - 9, buildItem(player, backIcon, backName, backLore));
    }

    /**
     * Определяет текущее состояние меню из события клика.
     * Сначала пытается получить из MenuHolder, затем по заголовку.
     */
    private MenuState resolveMenuState(InventoryClickEvent event, Player player) {
        // Попытка 1: через MenuHolder
        try {
            InventoryView view = event.getView();
            Inventory topInventory = view.getTopInventory();
            InventoryHolder holder = topInventory.getHolder();

            if (holder instanceof MenuHolder) {
                MenuHolder menuHolder = (MenuHolder) holder;
                return new MenuState(menuHolder.type, menuHolder.data, topInventory.getSize());
            }
        } catch (Throwable ignored) {
        }

        // Попытка 2: через сохранённое состояние
        MenuState saved = openMenus.get(player.getUniqueId());
        if (saved != null) return saved;

        // Попытка 3: по заголовку окна (fallback для совместимости)
        try {
            String viewTitle = event.getView().getTitle();
            String mainTitle = Text.color(getConfigStr("gui.main-title"));
            String levelsTitle = Text.color(getConfigStr("leveling.menu-title"));

            if (viewTitle.equals(mainTitle)) {
                return new MenuState("main", null, event.getView().getTopInventory().getSize());
            }
            if (viewTitle.equals(levelsTitle)) {
                return new MenuState("levels", null, event.getView().getTopInventory().getSize());
            }

            // Проверка на меню категории
            String categoryPrefix = Text.color(getConfigStr("gui.category-title").replace("%category%", ""));
            if (viewTitle.startsWith(categoryPrefix)) {
                return new MenuState("category", null, event.getView().getTopInventory().getSize());
            }
        } catch (Throwable ignored) {
        }

        return null;
    }

    // =========================================================================
    // Утилиты
    // =========================================================================

    /**
     * Создаёт ItemStack с заданным именем и описанием.
     */
    private ItemStack buildItem(Player player, Material material, String displayName, List<String> lore) {
        ItemStack item = new ItemStack(material);
        try {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(Text.render(player, displayName));
                meta.setLore(Text.renderList(player, lore));
                item.setItemMeta(meta);
            }
        } catch (Throwable ignored) {
        }
        return item;
    }

    /**
     * Строит визуальную полоску прогресса: [||||||||||||||||||||] 75%
     */
    private String buildProgressBar(int progress, int target) {
        int percent = target > 0 ? Math.min(100, (progress * 100) / target) : 0;
        int filled = percent / 5; // 20 символов всего
        StringBuilder bar = new StringBuilder("&7[");
        for (int i = 0; i < 20; i++) {
            bar.append(i < filled ? "&a|" : "&8|");
        }
        bar.append("&7] &f").append(percent).append("%");
        return bar.toString();
    }

    /**
     * Парсит Material из строки. Возвращает fallback при ошибке.
     */
    private Material parseMaterial(String name, Material fallback) {
        try {
            return Material.valueOf(String.valueOf(name).toUpperCase(Locale.ROOT));
        } catch (Throwable ex) {
            return fallback;
        }
    }

    /**
     * Получает строку из config.yml с пустым fallback.
     */
    private String getConfigStr(String path) {
        try {
            String value = plugin.getConfig().getString(path);
            return value != null ? value : "";
        } catch (Throwable ex) {
            return "";
        }
    }

    /**
     * Получает int из config.yml.
     */
    private int getConfigInt(String path, int defaultValue) {
        try {
            return plugin.getConfig().getInt(path, defaultValue);
        } catch (Throwable ex) {
            return defaultValue;
        }
    }

    /**
     * Получает список строк из config.yml.
     */
    private List<String> getConfigList(String path) {
        try {
            List<String> list = plugin.getConfig().getStringList(path);
            return list != null ? list : new ArrayList<>();
        } catch (Throwable ex) {
            return new ArrayList<>();
        }
    }

    /**
     * Возвращает первую непустую строку из двух.
     */
    private static String firstNonEmpty(String primary, String fallback) {
        return primary != null && !primary.isEmpty() ? primary : fallback;
    }

    /**
     * Безопасный parseInt.
     */
    private static int parseIntSafe(String value, int defaultValue) {
        try {
            return Integer.parseInt(value);
        } catch (Throwable ex) {
            return defaultValue;
        }
    }

    // =========================================================================
    // Внутренние классы
    // =========================================================================

    /**
     * Состояние открытого меню для игрока.
     */
    private static final class MenuState {
        final String type;
        final String data;
        final int size;

        MenuState(String type, String data, int size) {
            this.type = type;
            this.data = data;
            this.size = size;
        }
    }

    /**
     * InventoryHolder для идентификации наших меню.
     */
    private static final class MenuHolder implements InventoryHolder {
        final String type;
        final String data;
        private Inventory inventory;

        MenuHolder(String type, String data) {
            this.type = type;
            this.data = data;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }

        void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }
    }
}
