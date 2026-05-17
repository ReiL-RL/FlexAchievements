package ru.flexachievements.listener;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.LingeringPotionSplashEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ru.flexachievements.FlexAchievementsPlugin;

public final class PlayerActionListener
implements Listener {
    private final FlexAchievementsPlugin plugin;
    private final Map<UUID, Long> moveCooldown = new HashMap();
    private final Map<String, Double> distanceRemainders = new HashMap();
    private final Map<UUID, ShortcutSession> shortcuts = new HashMap();
    private final Map<UUID, UUID> zombieCureStarters = new HashMap();
    private final Map<UUID, ExplosionHit> recentExplosionHits = new HashMap();

    public PlayerActionListener(FlexAchievementsPlugin flexAchievementsPlugin) {
        this.plugin = flexAchievementsPlugin;
    }

    @EventHandler
    public void onKill(EntityDeathEvent entityDeathEvent) {
        try {
            Object object = this.call((Object)entityDeathEvent, "getEntity");
            Object object2 = this.call(object, "getKiller");
            if (!(object2 instanceof Player)) {
                return;
            }
            Player player = (Player)object2;
            Map map = this.base(player);
            this.entity(map, "victim", object);
            Object object3 = this.itemInMainHand(player);
            this.item(map, "weapon", object3);
            this.plugin.process(player, "ENTITY_KILL", map);
            this.processExplosionKillIfPresent(object);
        }
        catch (Throwable throwable) {
            this.warn("ENTITY_KILL", throwable);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent playerDeathEvent) {
        try {
            Player player = (Player)this.call((Object)playerDeathEvent, "getEntity");
            Map map = this.base(player);
            Object object = this.call((Object)player, "getLastDamageCause");
            if (object != null) {
                map.put("death.cause", this.enumName(this.call(object, "getCause")));
            }
            this.plugin.process(player, "PLAYER_DEATH", map);
        }
        catch (Throwable throwable) {
            this.warn("PLAYER_DEATH", throwable);
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent blockBreakEvent) {
        try {
            Player player = (Player)this.call((Object)blockBreakEvent, "getPlayer");
            Map map = this.base(player);
            Object object = this.call((Object)blockBreakEvent, "getBlock");
            this.block(map, object, "block");
            this.item(map, "tool", this.itemInMainHand(player));
            this.plugin.process(player, "BLOCK_BREAK", map);
        }
        catch (Throwable throwable) {
            this.warn("BLOCK_BREAK", throwable);
        }
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent blockPlaceEvent) {
        try {
            Player player = (Player)this.call((Object)blockPlaceEvent, "getPlayer");
            Map map = this.base(player);
            this.block(map, this.call((Object)blockPlaceEvent, "getBlockPlaced"), "block");
            this.item(map, "item", this.call((Object)blockPlaceEvent, "getItemInHand"));
            this.plugin.process(player, "BLOCK_PLACE", map);
        }
        catch (Throwable throwable) {
            this.warn("BLOCK_PLACE", throwable);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent playerInteractEvent) {
        try {
            Object object = this.call((Object)playerInteractEvent, "getItem");
            if (object == null) {
                return;
            }
            Player player = (Player)this.call((Object)playerInteractEvent, "getPlayer");
            Map map = this.base(player);
            this.item(map, "item", object);
            map.put("action", this.enumName(this.call((Object)playerInteractEvent, "getAction")));
            this.plugin.process(player, "ITEM_USE", map);
        }
        catch (Throwable throwable) {
            this.warn("ITEM_USE", throwable);
        }
    }

    @EventHandler
    public void onConsume(PlayerItemConsumeEvent playerItemConsumeEvent) {
        try {
            Player player = (Player)this.call((Object)playerItemConsumeEvent, "getPlayer");
            Map map = this.base(player);
            this.item(map, "item", this.call((Object)playerItemConsumeEvent, "getItem"));
            this.plugin.process(player, "EAT", map);
        }
        catch (Throwable throwable) {
            this.warn("EAT", throwable);
        }
    }

    @EventHandler
    public void onCraft(CraftItemEvent craftItemEvent) {
        try {
            Object object = this.call((Object)craftItemEvent, "getWhoClicked");
            if (!(object instanceof Player)) {
                return;
            }
            Player player = (Player)object;
            Map map = this.base(player);
            Object object2 = this.call((Object)craftItemEvent, "getRecipe");
            Object object3 = object2 == null ? null : this.call(object2, "getResult");
            this.item(map, "item", object3);
            this.plugin.process(player, "ITEM_CRAFT", map);
        }
        catch (Throwable throwable) {
            this.warn("ITEM_CRAFT", throwable);
        }
    }

    @EventHandler
    public void onFish(PlayerFishEvent playerFishEvent) {
        try {
            Player player = (Player)this.call((Object)playerFishEvent, "getPlayer");
            Map map = this.base(player);
            map.put("fish.state", this.enumName(this.call((Object)playerFishEvent, "getState")));
            this.plugin.process(player, "FISH", map);
        }
        catch (Throwable throwable) {
            this.warn("FISH", throwable);
        }
    }

    @EventHandler
    public void onEnchant(EnchantItemEvent enchantItemEvent) {
        try {
            Player player = (Player)this.call((Object)enchantItemEvent, "getEnchanter");
            Map map = this.base(player);
            this.item(map, "item", this.call((Object)enchantItemEvent, "getItem"));
            Object object = this.call((Object)enchantItemEvent, "getExpLevelCost");
            if (object != null) {
                map.put("enchant.level_cost", object);
            }
            this.plugin.process(player, "ENCHANT", map);
        }
        catch (Throwable throwable) {
            this.warn("ENCHANT", throwable);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent entityDamageEvent) {
        try {
            Object object = this.call((Object)entityDamageEvent, "getEntity");
            if (!(object instanceof Player)) {
                return;
            }
            Player player = (Player)object;
            Map map = this.base(player);
            map.put("damage.cause", this.enumName(this.call((Object)entityDamageEvent, "getCause")));
            map.put("damage.amount", this.call((Object)entityDamageEvent, "getFinalDamage"));
            this.plugin.process(player, "DAMAGE", map);
        }
        catch (Throwable throwable) {
            this.warn("DAMAGE", throwable);
        }
    }

    @EventHandler
    public void onExplosiveDamage(EntityDamageByEntityEvent entityDamageByEntityEvent) {
        try {
            Map map;
            Player player;
            Object object = this.call((Object)entityDamageByEntityEvent, "getDamager");
            String string = this.explosionType(object);
            if (string == null) {
                return;
            }
            Object object2 = this.explosionSource(object);
            Object object3 = this.call((Object)entityDamageByEntityEvent, "getEntity");
            if (object2 instanceof Player) {
                Object object4;
                player = (Player)object2;
                map = this.base(player);
                this.entity(map, "victim", object3);
                this.entity(map, "explosion.damager", object);
                map.put("explosion.type", string);
                map.put("damage.amount", this.call((Object)entityDamageByEntityEvent, "getFinalDamage"));
                map.put("explosion.source", "PLAYER");
                this.plugin.process(player, "EXPLOSION_DAMAGE_DEALT", map);
                if ("TNT".equals(string)) {
                    this.plugin.process(player, "TNT_DAMAGE_DEALT", map);
                }
                if ("FIREBALL".equals(string)) {
                    this.plugin.process(player, "FIREBALL_DAMAGE_DEALT", map);
                }
                if ((object4 = this.call(object3, "getUniqueId")) instanceof UUID) {
                    this.recentExplosionHits.put((UUID)object4, new ExplosionHit(player.getUniqueId(), string, System.currentTimeMillis()));
                }
            }
            if (object3 instanceof Player) {
                player = (Player)object3;
                map = this.base(player);
                this.entity(map, "explosion.damager", object);
                if (object2 != null) {
                    this.entity(map, "source", object2);
                }
                map.put("explosion.type", string);
                map.put("damage.amount", this.call((Object)entityDamageByEntityEvent, "getFinalDamage"));
                this.plugin.process(player, "EXPLOSION_DAMAGE_RECEIVED", map);
                if ("TNT".equals(string)) {
                    this.plugin.process(player, "TNT_DAMAGE_RECEIVED", map);
                }
                if ("FIREBALL".equals(string)) {
                    this.plugin.process(player, "FIREBALL_DAMAGE_RECEIVED", map);
                }
            }
        }
        catch (Throwable throwable) {
            this.warn("EXPLOSION_DAMAGE", throwable);
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent playerCommandPreprocessEvent) {
        try {
            Player player = (Player)this.call((Object)playerCommandPreprocessEvent, "getPlayer");
            Map map = this.base(player);
            map.put("command", this.call((Object)playerCommandPreprocessEvent, "getMessage"));
            this.plugin.process(player, "COMMAND", map);
        }
        catch (Throwable throwable) {
            this.warn("COMMAND", throwable);
        }
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent asyncPlayerChatEvent) {
        try {
            Player player = (Player)this.call((Object)asyncPlayerChatEvent, "getPlayer");
            String string = String.valueOf(this.call((Object)asyncPlayerChatEvent, "getMessage"));
            Map map = this.base(player);
            map.put("chat.message", string);
            map.put("chat.length", string == null ? 0 : string.length());
            this.plugin.runSync(() -> this.plugin.process(player, "CHAT", map));
        }
        catch (Throwable throwable) {
            this.warn("CHAT", throwable);
        }
    }

    @EventHandler
    public void onPortal(PlayerPortalEvent playerPortalEvent) {
        try {
            Player player = (Player)this.call((Object)playerPortalEvent, "getPlayer");
            Object object = this.call((Object)playerPortalEvent, "getFrom");
            Object object2 = this.call((Object)playerPortalEvent, "getTo");
            if (player == null || object == null || object2 == null) {
                return;
            }
            String string = this.worldName(object);
            String string2 = this.worldName(object2);
            if (string == null || string2 == null) {
                return;
            }
            UUID uUID = player.getUniqueId();
            boolean bl = string.toLowerCase(Locale.ROOT).contains("nether");
            boolean bl2 = string2.toLowerCase(Locale.ROOT).contains("nether");
            if (!bl && bl2) {
                this.shortcuts.put(uUID, new ShortcutSession(string, string2, this.d(this.call(object, "getX")), this.d(this.call(object, "getZ"))));
                return;
            }
            if (bl && !bl2) {
                ShortcutSession shortcutSession = (ShortcutSession)this.shortcuts.remove(uUID);
                if (shortcutSession == null) {
                    return;
                }
                double d = this.d(this.call(object2, "getX"));
                double d2 = this.d(this.call(object2, "getZ"));
                double d3 = Math.sqrt(Math.pow(d - shortcutSession.startX, 2.0) + Math.pow(d2 - shortcutSession.startZ, 2.0));
                Map map = this.base(player);
                map.put("shortcut.from_world", shortcutSession.fromWorld);
                map.put("shortcut.via_world", shortcutSession.viaWorld);
                map.put("shortcut.to_world", string2);
                map.put("shortcut.overworld_distance", d3);
                map.put("shortcut.nether_distance", shortcutSession.netherDistance);
                map.put("shortcut.saved_distance", d3 - shortcutSession.netherDistance);
                map.put("shortcut.single_trip", true);
                this.plugin.process(player, "NETHER_SHORTCUT", map);
            }
        }
        catch (Throwable throwable) {
            this.warn("NETHER_SHORTCUT", throwable);
        }
    }

    @EventHandler
    public void onPotionEffect(EntityPotionEffectEvent entityPotionEffectEvent) {
        try {
            Object object = this.call((Object)entityPotionEffectEvent, "getEntity");
            if (!(object instanceof Player)) {
                return;
            }
            Player player = (Player)object;
            Map map = this.base(player);
            Object object2 = this.call((Object)entityPotionEffectEvent, "getNewEffect");
            if (object2 == null) {
                object2 = this.call((Object)entityPotionEffectEvent, "getOldEffect");
            }
            this.potionEffect(map, "effect", object2);
            map.put("effect.action", this.enumName(this.call((Object)entityPotionEffectEvent, "getAction")));
            map.put("effect.cause", this.enumName(this.call((Object)entityPotionEffectEvent, "getCause")));
            this.plugin.process(player, "POTION_EFFECT", map);
            String string = String.valueOf(map.getOrDefault("effect.action", ""));
            if (string.equalsIgnoreCase("ADDED") || string.equalsIgnoreCase("CHANGED")) {
                this.plugin.process(player, "POTION_EFFECT_GAIN", map);
            }
            if (string.equalsIgnoreCase("REMOVED") || string.equalsIgnoreCase("CLEARED")) {
                this.plugin.process(player, "POTION_EFFECT_LOSE", map);
            }
        }
        catch (Throwable throwable) {
            this.warn("POTION_EFFECT", throwable);
        }
    }

    @EventHandler
    public void onPotionSplash(PotionSplashEvent potionSplashEvent) {
        try {
            Object object;
            Player player;
            Object object2 = this.call((Object)potionSplashEvent, "getPotion");
            Object object3 = this.projectileShooter(object2);
            Player player2 = player = object3 instanceof Player ? (Player)object3 : null;
            if (player != null) {
                object = this.base(player);
                this.potion((Map)object, "potion", object2);
                this.plugin.process(player, "POTION_THROW", (Map)object);
                this.plugin.process(player, "POTION_SPLASH_THROW", (Map)object);
            }
            if ((object = this.call((Object)potionSplashEvent, "getAffectedEntities")) instanceof Iterable) {
                for (Object t : (Iterable)object) {
                    Object object4;
                    Map<String, Object> map = t instanceof Player ? this.base((Player)t) : new HashMap<String, Object>();
                    this.entity(map, "target", t);
                    this.potion(map, "potion", object2);
                    if (player != null) {
                        map.put("source.name", (String)this.call((Object)player, "getName"));
                        map.put("source.uuid", player.getUniqueId().toString());
                        Map<String, Object> sourceContext = this.base(player);
                        sourceContext.putAll(map);
                        this.plugin.process(player, "POTION_GIVE_EFFECT", sourceContext);
                    }
                    if (!(t instanceof Player)) continue;
                    object4 = (Player)t;
                    this.plugin.process((Player)object4, "POTION_RECEIVE_EFFECT", map);
                }
            }
        }
        catch (Throwable throwable) {
            this.warn("POTION_SPLASH", throwable);
        }
    }

    @EventHandler
    public void onLingeringPotionSplash(LingeringPotionSplashEvent lingeringPotionSplashEvent) {
        try {
            Object object = this.call((Object)lingeringPotionSplashEvent, "getEntity");
            Object object2 = this.projectileShooter(object);
            if (object2 instanceof Player) {
                Player player = (Player)object2;
                Map map = this.base(player);
                this.potion(map, "potion", object);
                this.plugin.process(player, "POTION_LINGERING_THROW", map);
                this.plugin.process(player, "POTION_THROW", map);
            }
        }
        catch (Throwable throwable) {
            this.warn("POTION_LINGERING", throwable);
        }
    }

    @EventHandler
    public void onPotionDamage(EntityDamageByEntityEvent entityDamageByEntityEvent) {
        try {
            Object object = this.call((Object)entityDamageByEntityEvent, "getDamager");
            Object object2 = this.projectileShooter(object);
            if (!(object2 instanceof Player)) {
                return;
            }
            Player player = (Player)object2;
            Object object3 = this.call((Object)entityDamageByEntityEvent, "getEntity");
            Map map = this.base(player);
            this.entity(map, "victim", object3);
            this.entity(map, "projectile", object);
            map.put("damage.amount", this.call((Object)entityDamageByEntityEvent, "getFinalDamage"));
            this.plugin.process(player, "POTION_DAMAGE_DEALT", map);
            if (object3 instanceof Player) {
                Player player2 = (Player)object3;
                Map map2 = this.base(player2);
                map2.put("source.name", this.call((Object)player, "getName"));
                map2.put("source.uuid", player.getUniqueId().toString());
                this.entity(map2, "projectile", object);
                map2.put("damage.amount", this.call((Object)entityDamageByEntityEvent, "getFinalDamage"));
                this.plugin.process(player2, "POTION_DAMAGE_RECEIVED", map2);
            }
        }
        catch (Throwable throwable) {
            this.warn("POTION_DAMAGE", throwable);
        }
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent playerInteractEntityEvent) {
        try {
            Object object;
            Player player = (Player)this.call((Object)playerInteractEntityEvent, "getPlayer");
            Object object2 = this.call((Object)playerInteractEntityEvent, "getRightClicked");
            if (player == null || object2 == null) {
                return;
            }
            String string = this.enumName(this.call(object2, "getType"));
            Object object3 = this.itemInMainHand(player);
            String string2 = this.enumName(this.call(object3, "getType"));
            if ("ZOMBIE_VILLAGER".equalsIgnoreCase(string) && "GOLDEN_APPLE".equalsIgnoreCase(string2) && (object = this.call(object2, "getUniqueId")) instanceof UUID) {
                this.zombieCureStarters.put((UUID)object, player.getUniqueId());
            }
        }
        catch (Throwable throwable) {
            this.warn("ZOMBIE_CURE_TRACK", throwable);
        }
    }

    @EventHandler
    public void onEntityTransform(EntityTransformEvent entityTransformEvent) {
        try {
            Object object = this.call((Object)entityTransformEvent, "getEntity");
            String string = this.enumName(this.call((Object)entityTransformEvent, "getTransformReason"));
            if (!"CURED".equalsIgnoreCase(string)) {
                return;
            }
            Object object2 = this.call(object, "getUniqueId");
            if (!(object2 instanceof UUID)) {
                return;
            }
            UUID uUID = (UUID)this.zombieCureStarters.remove((UUID)object2);
            if (uUID == null) {
                return;
            }
            Player player = this.findOnlinePlayer(uUID);
            if (player == null) {
                return;
            }
            Map map = this.base(player);
            map.put("cure.reason", string);
            this.entity(map, "cured.entity", object);
            Object object3 = this.call((Object)entityTransformEvent, "getTransformedEntity");
            this.entity(map, "cured.result", object3);
            this.plugin.process(player, "ZOMBIE_VILLAGER_CURE", map);
        }
        catch (Throwable throwable) {
            this.warn("ZOMBIE_VILLAGER_CURE", throwable);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent playerJoinEvent) {
        try {
            Player player = (Player)this.call((Object)playerJoinEvent, "getPlayer");
            this.plugin.process(player, "JOIN", this.base(player));
        }
        catch (Throwable throwable) {
            this.warn("JOIN", throwable);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent playerQuitEvent) {
        try {
            Player player = (Player)this.call((Object)playerQuitEvent, "getPlayer");
            this.plugin.process(player, "QUIT", this.base(player));
        }
        catch (Throwable throwable) {
            this.warn("QUIT", throwable);
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent playerMoveEvent) {
        try {
            Player player = (Player)this.call((Object)playerMoveEvent, "getPlayer");
            Object object = this.call((Object)playerMoveEvent, "getFrom");
            Object object2 = this.call((Object)playerMoveEvent, "getTo");
            if (object2 == null) {
                return;
            }
            long l = System.currentTimeMillis();
            if (l - this.moveCooldown.getOrDefault(player.getUniqueId(), 0L) < 200L) {
                return;
            }
            this.moveCooldown.put(player.getUniqueId(), l);
            double d = this.d(this.call(object, "getX"));
            double d2 = this.d(this.call(object, "getY"));
            double d3 = this.d(this.call(object, "getZ"));
            double d4 = this.d(this.call(object2, "getX"));
            double d5 = this.d(this.call(object2, "getY"));
            double d6 = this.d(this.call(object2, "getZ"));
            double d7 = Math.sqrt(Math.pow(d4 - d, 2.0) + Math.pow(d6 - d3, 2.0));
            if (d7 < this.plugin.getConfig().getDouble("movement.min-distance", 0.05)) {
                return;
            }
            Map map = this.base(player);
            map.put("movement.from_y", d2);
            map.put("movement.to_y", d5);
            map.put("movement.distance", d7);
            map.put("movement.mode", this.mode(player));
            map.put("movement.sprinting", this.bool(this.call((Object)player, "isSprinting")));
            map.put("movement.swimming", this.bool(this.call((Object)player, "isSwimming")));
            map.put("movement.gliding", this.bool(this.call((Object)player, "isGliding")));
            map.put("movement.vehicle", this.bool(this.call((Object)player, "isInsideVehicle")));
            ShortcutSession shortcutSession = (ShortcutSession)this.shortcuts.get(player.getUniqueId());
            if (shortcutSession != null && String.valueOf(map.get("player.world")).equalsIgnoreCase(shortcutSession.viaWorld)) {
                shortcutSession.netherDistance += d7;
            }
            this.plugin.process(player, "MOVE", map);
            this.addDistance(player, "MOVE_DISTANCE", d7, map);
            String string = String.valueOf(map.get("movement.mode"));
            if ("WALK".equals(string)) {
                this.addDistance(player, "MOVE_DISTANCE_WALK", d7, map);
            }
            if ("SPRINT".equals(string)) {
                this.addDistance(player, "MOVE_DISTANCE_SPRINT", d7, map);
            }
            if ("SWIM".equals(string)) {
                this.addDistance(player, "MOVE_DISTANCE_SWIM", d7, map);
            }
            if ("ELYTRA".equals(string)) {
                this.addDistance(player, "MOVE_DISTANCE_ELYTRA", d7, map);
            }
            if ("HORSE".equals(string) || "VEHICLE".equals(string)) {
                this.addDistance(player, "MOVE_DISTANCE_HORSE", d7, map);
            }
        }
        catch (Throwable throwable) {
            this.warn("MOVE", throwable);
        }
    }

    private void addDistance(Player player, String string, double d, Map<String, Object> map) {
        String string2 = String.valueOf(player.getUniqueId()) + ":" + string;
        double d2 = this.distanceRemainders.getOrDefault(string2, 0.0) + d;
        int n = (int)Math.floor(d2);
        this.distanceRemainders.put(string2, d2 - (double)n);
        if (n > 0) {
            this.plugin.processAmount(player, string, map, n);
        }
    }

    private String mode(Player player) {
        if (this.bool(this.call((Object)player, "isGliding"))) {
            return "ELYTRA";
        }
        if (this.bool(this.call((Object)player, "isSwimming"))) {
            return "SWIM";
        }
        if (this.bool(this.call((Object)player, "isInsideVehicle"))) {
            Object object = this.call((Object)player, "getVehicle");
            String string = this.enumName(this.call(object, "getType"));
            if (string.contains("HORSE") || string.equals("DONKEY") || string.equals("MULE") || string.equals("LLAMA")) {
                return "HORSE";
            }
            return "VEHICLE";
        }
        if (this.bool(this.call((Object)player, "isSprinting"))) {
            return "SPRINT";
        }
        return "WALK";
    }

    private Map<String, Object> base(Player player) {
        Object object;
        HashMap<String, Object> hashMap = new HashMap<String, Object>();
        try {
            hashMap.put("player.name", this.call((Object)player, "getName"));
            hashMap.put("player.uuid", player.getUniqueId().toString());
            object = this.call((Object)player, "getWorld");
            hashMap.put("player.world", this.call(object, "getName"));
            hashMap.put("player.gamemode", this.enumName(this.call((Object)player, "getGameMode")));
            hashMap.put("player.health", this.call((Object)player, "getHealth"));
            hashMap.put("player.food", this.call((Object)player, "getFoodLevel"));
            hashMap.put("player.exp_level", this.call((Object)player, "getLevel"));
            Object object2 = this.call((Object)player, "getLocation");
            hashMap.put("location.x", this.call(object2, "getX"));
            hashMap.put("location.y", this.call(object2, "getY"));
            hashMap.put("location.z", this.call(object2, "getZ"));
            Object object3 = this.call(object2, "getBlock");
            hashMap.put("location.biome", this.enumName(this.call(object3, "getBiome")));
        }
        catch (Throwable throwable) {
            // empty catch block
        }
        // Vault balance
        try {
            double balance = getVaultBalance(player);
            if (balance >= 0) {
                hashMap.put("player.balance", balance);
            }
        } catch (Throwable ignored) {}
        object = LocalDateTime.now();
        hashMap.put("time.hour", ((LocalDateTime)object).getHour());
        hashMap.put("time.minute", ((LocalDateTime)object).getMinute());
        hashMap.put("time.hhmm", String.format("%02d:%02d", ((LocalDateTime)object).getHour(), ((LocalDateTime)object).getMinute()));
        hashMap.put("time.day_of_week", ((LocalDateTime)object).getDayOfWeek().name());
        hashMap.put("time.day", ((LocalDateTime)object).getDayOfMonth());
        hashMap.put("time.month", ((LocalDateTime)object).getMonthValue());
        return hashMap;
    }

    /**
     * Gets player balance from Vault economy via reflection.
     * Returns -1 if Vault is not available.
     */
    private double getVaultBalance(Player player) {
        try {
            Object vaultPlugin = org.bukkit.Bukkit.getPluginManager().getPlugin("Vault");
            if (vaultPlugin == null) return -1;
            Class<?> rsProviderClass = Class.forName("org.bukkit.plugin.RegisteredServiceProvider");
            Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            Object servicesManager = org.bukkit.Bukkit.getServicesManager();
            Method getRegistration = servicesManager.getClass().getMethod("getRegistration", Class.class);
            Object registration = getRegistration.invoke(servicesManager, economyClass);
            if (registration == null) return -1;
            Method getProvider = rsProviderClass.getMethod("getProvider");
            Object economy = getProvider.invoke(registration);
            if (economy == null) return -1;
            Method getBalance = economyClass.getMethod("getBalance", org.bukkit.OfflinePlayer.class);
            Object result = getBalance.invoke(economy, player);
            return result instanceof Number ? ((Number) result).doubleValue() : -1;
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private void entity(Map<String, Object> map, String string, Object object) {
        Object object2;
        if (object == null) {
            return;
        }
        map.put(string + ".type", this.enumName(this.call(object, "getType")));
        Object object3 = this.call(object, "getName");
        if (object3 != null) {
            map.put(string + ".name", object3);
        }
        if ((object2 = this.call(object, "getHealth")) != null) {
            map.put(string + ".health", object2);
        }
    }

    private void block(Map<String, Object> map, Object object, String string) {
        if (object == null) {
            return;
        }
        map.put(string + ".type", this.enumName(this.call(object, "getType")));
    }

    private void item(Map<String, Object> map, String string, Object object) {
        if (object == null) {
            return;
        }
        map.put(string + ".type", this.enumName(this.call(object, "getType")));
        Object object2 = this.call(object, "getAmount");
        if (object2 != null) {
            map.put(string + ".amount", object2);
        }
        try {
            Object object3 = this.call(object, "getItemMeta");
            if (object3 != null) {
                Object object4;
                Object object5 = this.call(object3, "getDisplayName");
                if (object5 != null) {
                    map.put(string + ".name", object5);
                }
                if ((object4 = this.call(object3, "getLore")) instanceof List) {
                    map.put(string + ".lore", String.join((CharSequence)"\n", (List)object4));
                }
            }
        }
        catch (Throwable throwable) {
            // empty catch block
        }
    }

    private Object itemInMainHand(Player player) {
        Object object = this.call((Object)player, "getInventory");
        return object == null ? null : this.call(object, "getItemInMainHand");
    }

    private void potionEffect(Map<String, Object> map, String string, Object object) {
        if (object == null) {
            return;
        }
        Object object2 = this.call(object, "getType");
        map.put(string + ".type", this.enumName(object2));
        map.put(string + ".amplifier", this.call(object, "getAmplifier"));
        map.put(string + ".duration", this.call(object, "getDuration"));
    }

    private void potion(Map<String, Object> map, String string, Object object) {
        if (object == null) {
            return;
        }
        map.put(string + ".type", this.enumName(this.call(object, "getType")));
        Object object2 = this.call(object, "getItem");
        this.item(map, string + ".item", object2);
        Object object3 = this.call(object, "getEffects");
        if (object3 instanceof Iterable) {
            int n = 0;
            for (Object t : (Iterable)object3) {
                this.potionEffect(map, string + ".effects." + n, t);
                if (n == 0) {
                    this.potionEffect(map, "effect", t);
                }
                ++n;
            }
            map.put(string + ".effects.count", n);
        }
    }

    private Object projectileShooter(Object object) {
        if (object == null) {
            return null;
        }
        Object object2 = this.call(object, "getShooter");
        if (object2 != null) {
            return object2;
        }
        Object object3 = this.call(object, "getSource");
        return object3;
    }

    private String worldName(Object object) {
        Object object2 = this.call(object, "getWorld");
        Object object3 = this.call(object2, "getName");
        return object3 == null ? null : String.valueOf(object3);
    }

    private Player findOnlinePlayer(UUID uUID) {
        try {
            Class<?> clazz = Class.forName("org.bukkit.Bukkit");
            Object object = clazz.getMethod("getPlayer", UUID.class).invoke(null, uUID);
            return object instanceof Player ? (Player)object : null;
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private void processExplosionKillIfPresent(Object object) {
        try {
            Object object2 = this.call(object, "getUniqueId");
            if (!(object2 instanceof UUID)) {
                return;
            }
            ExplosionHit explosionHit = (ExplosionHit)this.recentExplosionHits.remove((UUID)object2);
            if (explosionHit == null || System.currentTimeMillis() - explosionHit.time > 10000L) {
                return;
            }
            Player player = this.findOnlinePlayer(explosionHit.attacker);
            if (player == null) {
                return;
            }
            Map map = this.base(player);
            this.entity(map, "victim", object);
            map.put("explosion.type", explosionHit.type);
            this.plugin.process(player, "EXPLOSION_KILL", map);
            if ("TNT".equals(explosionHit.type)) {
                this.plugin.process(player, "TNT_KILL", map);
            }
            if ("FIREBALL".equals(explosionHit.type)) {
                this.plugin.process(player, "FIREBALL_KILL", map);
            }
        }
        catch (Throwable throwable) {
            this.warn("EXPLOSION_KILL", throwable);
        }
    }

    private String explosionType(Object object) {
        String string = this.enumName(this.call(object, "getType")).toUpperCase(Locale.ROOT);
        if (string.contains("TNT")) {
            return "TNT";
        }
        if (string.contains("FIREBALL") || string.contains("WITHER_SKULL")) {
            return "FIREBALL";
        }
        if (string.contains("CREEPER")) {
            return "CREEPER";
        }
        if (string.contains("END_CRYSTAL")) {
            return "END_CRYSTAL";
        }
        if (string.contains("BED") || string.contains("RESPAWN_ANCHOR")) {
            return string;
        }
        return null;
    }

    private Object explosionSource(Object object) {
        Object object2 = this.call(object, "getSource");
        if (object2 != null) {
            return object2;
        }
        Object object3 = this.projectileShooter(object);
        if (object3 != null) {
            return object3;
        }
        Object object4 = this.call(object, "getOwner");
        return object4;
    }

    private Object call(Object object, String string) {
        try {
            if (object == null) {
                return null;
            }
            Method method = object.getClass().getMethod(string, new Class[0]);
            method.setAccessible(true);
            return method.invoke(object, new Object[0]);
        }
        catch (Throwable throwable) {
            return null;
        }
    }

    private boolean bool(Object object) {
        return object instanceof Boolean && (Boolean)object != false;
    }

    private double d(Object object) {
        return object instanceof Number ? ((Number)object).doubleValue() : 0.0;
    }

    private String enumName(Object object) {
        return object == null ? "" : (object instanceof Enum ? ((Enum)object).name() : String.valueOf(object));
    }

    private void warn(String string, Throwable throwable) {
        this.plugin.getLogger().warning("Cannot process " + string + ": " + throwable.getClass().getSimpleName() + (String)(throwable.getMessage() == null ? "" : " -> " + throwable.getMessage()));
    }

    private static final class ShortcutSession {
        private final String fromWorld;
        private final String viaWorld;
        private final double startX;
        private final double startZ;
        private double netherDistance;

        private ShortcutSession(String string, String string2, double d, double d2) {
            this.fromWorld = string;
            this.viaWorld = string2;
            this.startX = d;
            this.startZ = d2;
        }
    }

    private static final class ExplosionHit {
        private final UUID attacker;
        private final String type;
        private final long time;

        private ExplosionHit(UUID uUID, String string, long l) {
            this.attacker = uUID;
            this.type = string;
            this.time = l;
        }
    }
}
