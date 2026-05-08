/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Player
 *  ru.flexachievements.FlexAchievementsPlugin
 *  ru.flexachievements.command.AchievementsCommand
 *  ru.flexachievements.util.Text
 */
package ru.flexachievements.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;
public final class AchievementsCommand
implements CommandExecutor {
    private final FlexAchievementsPlugin plugin;

    public AchievementsCommand(FlexAchievementsPlugin flexAchievementsPlugin) {
        this.plugin = flexAchievementsPlugin;
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if ((string.equalsIgnoreCase("fa") || string.equalsIgnoreCase("fach") || string.equalsIgnoreCase("flexachievements")) && stringArray.length > 0 && stringArray[0].equalsIgnoreCase("reload") && commandSender.hasPermission("flexachievements.admin")) {
            this.plugin.reloadAll();
            commandSender.sendMessage(this.plugin.lang().msg(commandSender instanceof Player ? (Player) commandSender : null, "command.reload-success"));
            return true;
        }
        if (!(commandSender instanceof Player)) {
            commandSender.sendMessage(this.plugin.lang().raw((Player) null, "command.player-only", ""));
            return true;
        }
        Player player = (Player)commandSender;
        this.plugin.gui().openMain(player);
        return true;
    }
}
