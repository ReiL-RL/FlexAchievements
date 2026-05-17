/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.entity.Player
 *  ru.flexachievements.FlexAchievementsPlugin
 *  ru.flexachievements.model.Achievement
 *  ru.flexachievements.reward.RewardManager
 *  ru.flexachievements.util.Text
 */
package ru.flexachievements.reward;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.model.Achievement;
import ru.flexachievements.util.Text;

public final class RewardManager {
    private final FlexAchievementsPlugin plugin;

    public RewardManager(FlexAchievementsPlugin flexAchievementsPlugin) {
        this.plugin = flexAchievementsPlugin;
    }

    public void giveAchievementRewards(Player player, Achievement achievement) {
        this.run(player, achievement.rewardCommands());
    }

    public void run(Player player, List<String> list) {
        for (String string : list) {
            String string2 = Text.render(player, string.replace("%player%", this.safeName(player)));
            if (this.tryHandleBuiltinReward(player, string2)) {
                continue;
            }
            try {
                Class<?> clazz = Class.forName("org.bukkit.Bukkit");
                Object object = clazz.getMethod("getConsoleSender", new Class[0]).invoke(null, new Object[0]);
                object = this.silentSender(object);
                Method method = clazz.getMethod("dispatchCommand", Class.forName("org.bukkit.command.CommandSender"), String.class);
                method.invoke(null, object, string2);
            }
            catch (Throwable throwable) {
                this.plugin.getLogger().warning("Cannot dispatch reward command: " + this.root(throwable).getClass().getSimpleName() + " -> " + string2);
            }
        }
    }

    public void runSingle(Player player, String command) {
        this.run(player, java.util.Collections.singletonList(command));
    }

    public void playUnlockEffects(Player player, Achievement achievement) {
        if (!this.plugin.getConfig().getBoolean("effects.unlock.enabled", true)) {
            return;
        }
        if (this.plugin.getConfig().getBoolean("effects.unlock.sound-enabled", true)) {
            this.playSound(player);
        }
        this.sendTitle(player, this.plugin.getConfig().getString("effects.unlock.title", "&a\u0414\u043e\u0441\u0442\u0438\u0436\u0435\u043d\u0438\u0435 \u0432\u044b\u043f\u043e\u043b\u043d\u0435\u043d\u043e!"), this.plugin.getConfig().getString("effects.unlock.subtitle", "&e%achievement%").replace("%achievement%", achievement.namePlain()));
        if (this.plugin.getConfig().getBoolean("effects.unlock.spawn-firework", true)) {
            this.spawnFirework(player);
        }
    }

    private void playSound(Player player) {
        String string = this.plugin.getConfig().getString("effects.unlock.sound", "minecraft:entity.firework_rocket.blast");
        try {
            String normalized = string == null ? "" : string.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "").replace('.', '_');
            Sound sound = Sound.valueOf(normalized);
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        }
        catch (Throwable throwable) {
            // no fallback command to keep chat/console clean
        }
    }

    private void sendTitle(Player player, String string, String string2) {
        try {
            Method method = player.getClass().getMethod("sendTitle", String.class, String.class, Integer.TYPE, Integer.TYPE, Integer.TYPE);
            method.setAccessible(true);
            method.invoke((Object)player, Text.render(player, string), Text.render(player, string2), 10, 45, 15);
        }
        catch (Throwable throwable) {
            this.run(player, java.util.Arrays.asList("title %player% title {\"text\":\"" + Text.strip((String)string).replace("%achievement%", "") + "\",\"color\":\"green\"}", "title %player% subtitle {\"text\":\"" + Text.strip((String)string2).replace("\"", "'") + "\",\"color\":\"yellow\"}"));
        }
    }

    private void spawnFirework(Player player) {
        try {
            player.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, player.getLocation().clone().add(0.0D, 1.2D, 0.0D), 40, 0.45D, 0.6D, 0.45D, 0.02D);
            player.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, player.getLocation().clone().add(0.0D, 1.0D, 0.0D), 12, 0.35D, 0.4D, 0.35D, 0.01D);
        }
        catch (Throwable throwable) {
            // no fallback command to keep chat/console clean
        }
    }

    private Object silentSender(final Object delegate) {
        try {
            final Class<?> commandSenderClass = Class.forName("org.bukkit.command.CommandSender");
            final Class<?> consoleSenderClass = Class.forName("org.bukkit.command.ConsoleCommandSender");
            final Class<?> conversableClass = Class.forName("org.bukkit.conversations.Conversable");
            InvocationHandler handler = new InvocationHandler() {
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
            return Proxy.newProxyInstance(delegate.getClass().getClassLoader(), new Class[]{commandSenderClass, consoleSenderClass, conversableClass}, handler);
        }
        catch (Throwable ignored) {
            return delegate;
        }
    }

    private boolean tryHandleBuiltinReward(Player player, String command) {
        if (player == null || command == null) return false;
        String trimmed = command.trim();
        String lowered = trimmed.toLowerCase(Locale.ROOT);

        if (lowered.startsWith("minecraft:give ") || lowered.startsWith("give ")) {
            return this.tryHandleGive(player, trimmed);
        }
        if (lowered.startsWith("minecraft:xp add ") || lowered.startsWith("xp add ")) {
            return this.tryHandleXpAdd(player, trimmed);
        }
        return false;
    }

    private boolean tryHandleGive(Player player, String command) {
        try {
            String normalized = command.startsWith("minecraft:") ? command.substring("minecraft:".length()) : command;
            String[] parts = normalized.split("\\s+");
            if (parts.length < 3) return false;
            if (!parts[0].equalsIgnoreCase("give")) return false;
            if (!parts[1].equalsIgnoreCase(player.getName())) return false;

            String materialName = parts[2].toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
            Material material = Material.matchMaterial(materialName);
            if (material == null) return false;

            int amount = 1;
            if (parts.length >= 4) {
                try {
                    amount = Math.max(1, Integer.parseInt(parts[3]));
                } catch (NumberFormatException ignored) {}
            }

            HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack(material, amount));
            if (!leftover.isEmpty()) {
                for (ItemStack item : leftover.values()) {
                    if (item != null) {
                        player.getWorld().dropItemNaturally(player.getLocation(), item);
                    }
                }
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean tryHandleXpAdd(Player player, String command) {
        try {
            String normalized = command.startsWith("minecraft:") ? command.substring("minecraft:".length()) : command;
            String[] parts = normalized.split("\\s+");
            if (parts.length < 4) return false;
            if (!parts[0].equalsIgnoreCase("xp") || !parts[1].equalsIgnoreCase("add")) return false;
            if (!parts[2].equalsIgnoreCase(player.getName())) return false;

            int amount = Integer.parseInt(parts[3]);
            String unit = parts.length >= 5 ? parts[4].toLowerCase(Locale.ROOT) : "points";
            if (unit.startsWith("level")) {
                player.giveExpLevels(amount);
            } else {
                player.giveExp(amount);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private String safeName(Player player) {
        try {
            return String.valueOf(player.getClass().getMethod("getName", new Class[0]).invoke((Object)player, new Object[0]));
        }
        catch (Throwable throwable) {
            return "";
        }
    }

    private Throwable root(Throwable throwable) {
        while (throwable.getCause() != null) {
            throwable = throwable.getCause();
        }
        return throwable;
    }
}
