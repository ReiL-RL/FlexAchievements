package ru.flexachievements.service;

import org.bukkit.entity.Player;
import ru.flexachievements.FlexAchievementsPlugin;
import ru.flexachievements.gui.AchievementGui;
import ru.flexachievements.lang.LangManager;
import ru.flexachievements.util.Text;
import ru.flexachievements.vanilla.VanillaAdvancementManager;

import java.util.Locale;

public final class DisplayModeService {
    private final FlexAchievementsPlugin plugin;
    private final AchievementGui gui;
    private final VanillaAdvancementManager vanillaAdvancements;
    private final LangManager lang;

    public DisplayModeService(FlexAchievementsPlugin plugin, AchievementGui gui, VanillaAdvancementManager vanillaAdvancements, LangManager lang) {
        this.plugin = plugin;
        this.gui = gui;
        this.vanillaAdvancements = vanillaAdvancements;
        this.lang = lang;
    }

    public boolean isCustomGuiEnabled() {
        try { return plugin.getConfig().getBoolean("display-modes.gui.enabled", plugin.getConfig().getBoolean("commands.open-menu.enabled", true)); } catch (Throwable t) { return true; }
    }

    public String defaultOpenView() {
        try { return plugin.getConfig().getString("display-modes.open-command.default", "both").toLowerCase(Locale.ROOT); } catch (Throwable t) { return "both"; }
    }

    public boolean allowPlayerChoiceForOpenCommand() {
        try { return plugin.getConfig().getBoolean("display-modes.open-command.allow-player-choice", true); } catch (Throwable t) { return true; }
    }

    public boolean isVanillaEnabled() {
        try { return plugin.getConfig().getBoolean("display-modes.vanilla.enabled", plugin.getConfig().getBoolean("vanilla-advancements.enabled", true)); } catch (Throwable t) { return true; }
    }

    public void openAchievementView(Player player, String requestedView) {
        boolean guiEnabled = isCustomGuiEnabled();
        boolean vanillaEnabled = isVanillaEnabled();
        if (!allowPlayerChoiceForOpenCommand()) requestedView = null;
        String view = requestedView == null || requestedView.trim().isEmpty() ? defaultOpenView() : requestedView.toLowerCase(Locale.ROOT);
        if (!view.equals("gui") && !view.equals("vanilla") && !view.equals("both")) view = "both";

        if (view.equals("gui") && !guiEnabled) {
            if (plugin.isChatNotificationEnabled("messages.chat.display-mode-feedback", false)) player.sendMessage(resolveConfigOrLang(player, "display-modes.gui.disabled-message", "display.gui-disabled"));
            return;
        }
        if (view.equals("vanilla") && !vanillaEnabled) {
            if (plugin.isChatNotificationEnabled("messages.chat.display-mode-feedback", false)) player.sendMessage(resolveConfigOrLang(player, "display-modes.vanilla.disabled-message", "display.vanilla-disabled"));
            return;
        }

        if (view.equals("both")) {
            boolean any = false;
            if (guiEnabled) {
                gui.openMain(player);
                any = true;
            }
            if (vanillaEnabled) {
                if (vanillaAdvancements != null) vanillaAdvancements.syncUnlockedForPlayer(player);
                if (plugin.isChatNotificationEnabled("messages.chat.vanilla-open-hint", false)) player.sendMessage(resolveConfigOrLang(player, "display-modes.vanilla.open-message", "display.vanilla-open-hint"));
                any = true;
            }
            if (!any && plugin.isChatNotificationEnabled("messages.chat.display-mode-feedback", false)) player.sendMessage(lang.msg(player, "display.both-disabled"));
            return;
        }

        if (view.equals("gui")) {
            gui.openMain(player);
            return;
        }

        if (vanillaAdvancements != null) vanillaAdvancements.syncUnlockedForPlayer(player);
        if (plugin.isChatNotificationEnabled("messages.chat.vanilla-open-hint", false)) player.sendMessage(resolveConfigOrLang(player, "display-modes.vanilla.open-message", "display.vanilla-open-hint"));
    }

    public String resolveConfigOrLang(Player player, String configPath, String langPath) {
        String fallback = lang.raw(player, langPath, "");
        return Text.render(player, plugin.getConfig().getString(configPath, fallback));
    }
}
