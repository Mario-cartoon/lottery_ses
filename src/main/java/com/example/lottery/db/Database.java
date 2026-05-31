package com.example.lottery.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database {
    private final String jdbcUrl;
    private final String user;
    private final String password;

    public Database(String jdbcUrl, String user, String password) {
        this.jdbcUrl = jdbcUrl;
        this.user = user;
        this.password = password;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, user, password);
    }

    public void testConnection() throws SQLException {
        try (Connection connection = getConnection()) {
            connection.isValid(2);
        }
    }

    public void initSchema() throws SQLException {
        try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS draws (
                        id UUID PRIMARY KEY,
                        status VARCHAR(16) NOT NULL,
                        winning_combination VARCHAR(64),
                        created_at TIMESTAMPTZ NOT NULL,
                        completed_at TIMESTAMPTZ
                    )
                    """);

            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS tickets (
                        id UUID PRIMARY KEY,
                        draw_id UUID NOT NULL REFERENCES draws(id) ON DELETE CASCADE,
                        user_id VARCHAR(128) NOT NULL,
                        numbers VARCHAR(64) NOT NULL,
                        status VARCHAR(16) NOT NULL,
                        created_at TIMESTAMPTZ NOT NULL,
                        updated_at TIMESTAMPTZ NOT NULL
                    )
                    """);

            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_draws_status ON draws(status)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_tickets_draw_id ON tickets(draw_id)");
        }
    }
}
