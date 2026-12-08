package com.hussaincodes.orchard;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

final class OrchardStore implements AutoCloseable {
    private final Connection connection;

    OrchardStore() throws Exception {
        Path folder = Path.of(System.getProperty("user.home"), ".orbit-orchard");
        Files.createDirectories(folder);
        connection = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("orchard.db"));
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE IF NOT EXISTS level_progress (
                    level_no INTEGER PRIMARY KEY,
                    best_moves INTEGER NOT NULL,
                    cleared_at TEXT NOT NULL
                )
                """);
            statement.execute("""
                CREATE TABLE IF NOT EXISTS garden_runs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    level_no INTEGER NOT NULL,
                    moves INTEGER NOT NULL,
                    outcome TEXT NOT NULL CHECK (outcome IN ('cleared', 'reset')),
                    played_at TEXT NOT NULL
                )
                """);
            statement.execute("CREATE INDEX IF NOT EXISTS idx_garden_runs_level ON garden_runs(level_no, played_at)");
            statement.execute("PRAGMA user_version = 1");
        }
    }

    Map<Integer, Integer> loadBestMoves() throws SQLException {
        Map<Integer, Integer> result = new HashMap<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT level_no, best_moves FROM level_progress")) {
            while (rows.next()) result.put(rows.getInt(1), rows.getInt(2));
        }
        return result;
    }

    void recordRun(int level, int moves, boolean cleared) throws SQLException {
        boolean previousAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            String now = Instant.now().toString();
            try (PreparedStatement run = connection.prepareStatement(
                "INSERT INTO garden_runs(level_no, moves, outcome, played_at) VALUES (?, ?, ?, ?)")) {
                run.setInt(1, level);
                run.setInt(2, moves);
                run.setString(3, cleared ? "cleared" : "reset");
                run.setString(4, now);
                run.executeUpdate();
            }
            if (cleared) {
                try (PreparedStatement progress = connection.prepareStatement("""
                    INSERT INTO level_progress(level_no, best_moves, cleared_at) VALUES (?, ?, ?)
                    ON CONFLICT(level_no) DO UPDATE SET
                        best_moves = MIN(level_progress.best_moves, excluded.best_moves),
                        cleared_at = excluded.cleared_at
                    """)) {
                    progress.setInt(1, level);
                    progress.setInt(2, moves);
                    progress.setString(3, now);
                    progress.executeUpdate();
                }
            }
            connection.commit();
        } catch (SQLException error) {
            connection.rollback();
            throw error;
        } finally {
            connection.setAutoCommit(previousAutoCommit);
        }
    }

    int totalRuns() throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery("SELECT COUNT(*) FROM garden_runs")) {
            return row.next() ? row.getInt(1) : 0;
        }
    }

    @Override public void close() throws SQLException { connection.close(); }
}

