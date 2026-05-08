package ru.flexachievements.reload;

import ru.flexachievements.FlexAchievementsPlugin;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public final class AutoReloadWatcher implements Runnable {
    private final FlexAchievementsPlugin plugin;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private Thread thread;
    private WatchService watchService;
    private long lastReload = 0L;

    private static final Set<String> WATCHED = new HashSet<>(Arrays.asList(
            "config.yml", "achievements.yml", "categories.yml"
    ));

    private AutoReloadWatcher(FlexAchievementsPlugin plugin) {
        this.plugin = plugin;
    }

    public static AutoReloadWatcher start(FlexAchievementsPlugin plugin) {
        boolean enabled = true;
        try {
            enabled = plugin.getConfig().getBoolean("auto-reload.enabled", true);
        } catch (Throwable ignored) {}
        if (!enabled) return null;

        AutoReloadWatcher watcher = new AutoReloadWatcher(plugin);
        watcher.thread = new Thread(watcher, "FlexAchievements-AutoReload");
        watcher.thread.setDaemon(true);
        watcher.thread.start();
        return watcher;
    }

    public void stop() {
        running.set(false);
        try { if (watchService != null) watchService.close(); } catch (Throwable ignored) {}
        try { if (thread != null) thread.interrupt(); } catch (Throwable ignored) {}
    }

    @Override
    public void run() {
        try {
            File folder = plugin.getDataFolder();
            if (folder == null) return;
            if (!folder.exists()) folder.mkdirs();
            Path dir = folder.toPath();
            watchService = FileSystems.getDefault().newWatchService();
            dir.register(watchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY);
            plugin.getLogger().info("[AutoReload] Watching config.yml, achievements.yml and categories.yml");

            while (running.get()) {
                WatchKey key = watchService.take();
                boolean changed = false;
                for (WatchEvent<?> event : key.pollEvents()) {
                    Object ctx = event.context();
                    if (ctx == null) continue;
                    String fileName = String.valueOf(ctx);
                    if (WATCHED.contains(fileName)) changed = true;
                }
                key.reset();
                if (changed) requestReload();
            }
        } catch (ClosedWatchServiceException ignored) {
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Throwable t) {
            try { plugin.getLogger().log(Level.WARNING, "[AutoReload] Watcher stopped: " + t.getClass().getSimpleName(), t); } catch (Throwable ignored) {}
        }
    }

    private void requestReload() {
        long debounceMs = 1200L;
        try { debounceMs = Math.max(250L, plugin.getConfig().getLong("auto-reload.debounce-ms", 1200L)); } catch (Throwable ignored) {}
        long now = System.currentTimeMillis();
        if (now - lastReload < debounceMs) return;
        lastReload = now;

        plugin.runSync(new Runnable() {
            @Override public void run() {
                try {
                    plugin.reloadAll();
                    boolean datapack = true;
                    try { datapack = plugin.getConfig().getBoolean("auto-reload.regenerate-datapack", true); } catch (Throwable ignored) {}
                    if (datapack) plugin.rebuildVanilla(true);
                    plugin.getLogger().info("[AutoReload] Config reloaded" + (datapack ? " and datapack regenerated." : "."));
                } catch (Throwable t) {
                    plugin.getLogger().log(Level.WARNING, "[AutoReload] Reload failed: " + t.getClass().getSimpleName(), t);
                }
            }
        });
    }
}
