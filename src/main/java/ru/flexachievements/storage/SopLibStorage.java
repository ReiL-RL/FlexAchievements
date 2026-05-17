package ru.flexachievements.storage;

import net.enelson.sopli.lib.SopLib;
import net.enelson.sopli.lib.database.DatabaseConfig;
import net.enelson.sopli.lib.database.SopDatabase;
import org.bukkit.configuration.file.FileConfiguration;
import ru.flexachievements.FlexAchievementsPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.AbstractMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SopLibStorage implements Storage {
    private final FlexAchievementsPlugin plugin;
    private final String type;
    private SopDatabase database;

    public SopLibStorage(FlexAchievementsPlugin plugin, String type) {
        this.plugin = plugin;
        this.type = type;
    }

    @Override
    public void init() {
        SopLib sopLib = SopLib.getInstance();
        if (sopLib == null) {
            throw new IllegalStateException("SopLib is not available");
        }
        this.database = sopLib.getDatabaseService().createDatabase(this.createConfig());
        this.bootstrap();
    }

    @Override
    public int getProgress(UUID uuid, String achievementId) {
        Integer value = this.queryInt("SELECT progress FROM fa_progress WHERE player_uuid = ? AND achievement_id = ?", uuid.toString(), achievementId);
        return value == null ? 0 : value;
    }

    @Override
    public int addProgress(UUID uuid, String achievementId, int amount) {
        return this.transaction(connection -> {
            int current = this.getProgress(connection, uuid, achievementId);
            int updated = current + amount;
            this.upsertProgress(connection, uuid, achievementId, updated);
            return updated;
        });
    }

    @Override
    public boolean isUnlocked(UUID uuid, String achievementId) {
        return this.exists("SELECT 1 FROM fa_unlocked WHERE player_uuid = ? AND achievement_id = ?", uuid.toString(), achievementId);
    }

    @Override
    public void unlock(UUID uuid, String achievementId) {
        this.execute("DELETE FROM fa_unlocked WHERE player_uuid = ? AND achievement_id = ?", uuid.toString(), achievementId);
        this.execute("INSERT INTO fa_unlocked (player_uuid, achievement_id, unlock_time) VALUES (?, ?, ?)", uuid.toString(), achievementId, System.currentTimeMillis());
    }

    @Override
    public int getLevel(UUID uuid) {
        return this.getLevelData(uuid)[0];
    }

    @Override
    public int getLevelXp(UUID uuid) {
        return this.getLevelData(uuid)[1];
    }

    @Override
    public void setLevelData(UUID uuid, int level, int xp) {
        this.execute("DELETE FROM fa_levels WHERE player_uuid = ?", uuid.toString());
        this.execute("INSERT INTO fa_levels (player_uuid, level, xp) VALUES (?, ?, ?)", uuid.toString(), level, xp);
    }

    @Override
    public boolean isLevelRewardClaimed(UUID uuid, int level) {
        return this.exists("SELECT 1 FROM fa_level_rewards WHERE player_uuid = ? AND level = ?", uuid.toString(), level);
    }

    @Override
    public void claimLevelReward(UUID uuid, int level) {
        this.execute("DELETE FROM fa_level_rewards WHERE player_uuid = ? AND level = ?", uuid.toString(), level);
        this.execute("INSERT INTO fa_level_rewards (player_uuid, level) VALUES (?, ?)", uuid.toString(), level);
    }

    @Override
    public String getLanguage(UUID uuid) {
        return this.queryString("SELECT language FROM fa_languages WHERE player_uuid = ?", uuid.toString());
    }

    @Override
    public void setLanguage(UUID uuid, String language) {
        this.execute("DELETE FROM fa_languages WHERE player_uuid = ?", uuid.toString());
        this.execute("INSERT INTO fa_languages (player_uuid, language) VALUES (?, ?)", uuid.toString(), language);
    }

    @Override
    public void resetProgress(UUID uuid, String achievementId) {
        this.execute("DELETE FROM fa_progress WHERE player_uuid = ? AND achievement_id = ?", uuid.toString(), achievementId);
        this.execute("DELETE FROM fa_unlocked WHERE player_uuid = ? AND achievement_id = ?", uuid.toString(), achievementId);
    }

    @Override
    public long getUnlockTime(UUID uuid, String achievementId) {
        Long value = this.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT unlock_time FROM fa_unlocked WHERE player_uuid = ? AND achievement_id = ?")) {
                statement.setString(1, uuid.toString());
                statement.setString(2, achievementId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? resultSet.getLong(1) : 0L;
                }
            }
        });
        return value == null ? 0L : value;
    }

    @Override
    public List<Map.Entry<UUID, Integer>> getTopPlayers(int limit) {
        return this.withConnection(connection -> {
            List<Map.Entry<UUID, Integer>> result = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT player_uuid, COUNT(*) as cnt FROM fa_unlocked GROUP BY player_uuid ORDER BY cnt DESC LIMIT ?")) {
                statement.setInt(1, limit);
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        try {
                            UUID uuid = UUID.fromString(rs.getString(1));
                            int count = rs.getInt(2);
                            result.add(new AbstractMap.SimpleEntry<>(uuid, count));
                        } catch (Throwable ignored) {}
                    }
                }
            }
            return result;
        });
    }

    @Override
    public void close() {
        if (this.database != null) {
            this.database.close();
            this.database = null;
        }
    }

    private DatabaseConfig createConfig() {
        FileConfiguration config = this.plugin.getConfig();
        if (this.type.contains("sqlite")) {
            File file = new File(this.plugin.getDataFolder(), "flexachievements.db");
            return DatabaseConfig.builder("jdbc:sqlite:" + file.getAbsolutePath().replace('\\', '/'))
                    .poolName("FlexAchievements-SQLite")
                    .maximumPoolSize(1)
                    .minimumIdle(1)
                    .build();
        }

        return DatabaseConfig.mysql(
                config.getString("storage.mysql.host", "localhost"),
                config.getInt("storage.mysql.port", 3306),
                config.getString("storage.mysql.database", "minecraft")
        ).credentials(
                config.getString("storage.mysql.user", "root"),
                config.getString("storage.mysql.password", "")
        ).poolName("FlexAchievements-MySQL")
                .property("useSSL", String.valueOf(config.getBoolean("storage.mysql.useSSL", false)))
                .build();
    }

    private void bootstrap() {
        this.executeRaw("CREATE TABLE IF NOT EXISTS fa_progress (player_uuid VARCHAR(36) NOT NULL, achievement_id VARCHAR(128) NOT NULL, progress INT NOT NULL, PRIMARY KEY (player_uuid, achievement_id))");
        this.executeRaw("CREATE TABLE IF NOT EXISTS fa_unlocked (player_uuid VARCHAR(36) NOT NULL, achievement_id VARCHAR(128) NOT NULL, unlock_time BIGINT NOT NULL DEFAULT 0, PRIMARY KEY (player_uuid, achievement_id))");
        this.executeRaw("CREATE TABLE IF NOT EXISTS fa_levels (player_uuid VARCHAR(36) NOT NULL PRIMARY KEY, level INT NOT NULL, xp INT NOT NULL)");
        this.executeRaw("CREATE TABLE IF NOT EXISTS fa_level_rewards (player_uuid VARCHAR(36) NOT NULL, level INT NOT NULL, PRIMARY KEY (player_uuid, level))");
        this.executeRaw("CREATE TABLE IF NOT EXISTS fa_languages (player_uuid VARCHAR(36) NOT NULL PRIMARY KEY, language VARCHAR(32) NOT NULL)");
        // Add unlock_time column if missing (migration for existing databases)
        try { this.executeRaw("ALTER TABLE fa_unlocked ADD COLUMN unlock_time BIGINT NOT NULL DEFAULT 0"); } catch (Throwable ignored) {}
    }

    private int[] getLevelData(UUID uuid) {
        return this.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT level, xp FROM fa_levels WHERE player_uuid = ?")) {
                statement.setString(1, uuid.toString());
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        return new int[]{resultSet.getInt(1), resultSet.getInt(2)};
                    }
                }
            }
            return new int[]{0, 0};
        });
    }

    private int getProgress(Connection connection, UUID uuid, String achievementId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT progress FROM fa_progress WHERE player_uuid = ? AND achievement_id = ?")) {
            statement.setString(1, uuid.toString());
            statement.setString(2, achievementId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt(1) : 0;
            }
        }
    }

    private void upsertProgress(Connection connection, UUID uuid, String achievementId, int progress) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement("DELETE FROM fa_progress WHERE player_uuid = ? AND achievement_id = ?");
             PreparedStatement insert = connection.prepareStatement("INSERT INTO fa_progress (player_uuid, achievement_id, progress) VALUES (?, ?, ?)")) {
            delete.setString(1, uuid.toString());
            delete.setString(2, achievementId);
            delete.executeUpdate();
            insert.setString(1, uuid.toString());
            insert.setString(2, achievementId);
            insert.setInt(3, progress);
            insert.executeUpdate();
        }
    }

    private boolean exists(String sql, Object... params) {
        Boolean value = this.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                this.bind(statement, params);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next();
                }
            }
        });
        return Boolean.TRUE.equals(value);
    }

    private Integer queryInt(String sql, Object... params) {
        return this.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                this.bind(statement, params);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? resultSet.getInt(1) : null;
                }
            }
        });
    }

    private String queryString(String sql, Object... params) {
        return this.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                this.bind(statement, params);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? resultSet.getString(1) : null;
                }
            }
        });
    }

    private void execute(String sql, Object... params) {
        this.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                this.bind(statement, params);
                statement.executeUpdate();
            }
            return null;
        });
    }

    private void executeRaw(String sql) {
        try {
            this.database.execute(sql);
        } catch (SQLException exception) {
            throw new IllegalStateException("Cannot execute SQL: " + sql, exception);
        }
    }

    private <T> T withConnection(SqlHandler<T> handler) {
        try {
            return this.database.withConnection(handler::handle);
        } catch (SQLException exception) {
            throw new IllegalStateException("Storage query failed", exception);
        }
    }

    private <T> T transaction(SqlHandler<T> handler) {
        try {
            return this.database.transaction(handler::handle);
        } catch (SQLException exception) {
            throw new IllegalStateException("Storage transaction failed", exception);
        }
    }

    private void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            statement.setObject(i + 1, params[i]);
        }
    }

    @FunctionalInterface
    private interface SqlHandler<T> {
        T handle(Connection connection) throws SQLException;
    }
}
