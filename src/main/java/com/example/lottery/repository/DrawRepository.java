package com.example.lottery.repository;

import com.example.lottery.domain.Draw;
import com.example.lottery.domain.DrawStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DrawRepository {
    public Draw insert(Connection connection, Draw draw) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO draws (id, status, winning_combination, created_at, completed_at)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            statement.setObject(1, draw.id());
            statement.setString(2, draw.status().name());
            statement.setString(3, draw.winningCombination());
            setInstant(statement, 4, draw.createdAt());
            setInstant(statement, 5, draw.completedAt());
            statement.executeUpdate();
            return draw;
        }
    }

    public Draw findById(Connection connection, UUID id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, status, winning_combination, created_at, completed_at
                FROM draws
                WHERE id = ?
                """)) {
            statement.setObject(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return map(resultSet);
            }
        }
    }

    public List<Draw> findActive(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, status, winning_combination, created_at, completed_at
                FROM draws
                WHERE status = ?
                ORDER BY created_at DESC
                """)) {
            statement.setString(1, DrawStatus.ACTIVE.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Draw> draws = new ArrayList<>();
                while (resultSet.next()) {
                    draws.add(map(resultSet));
                }
                return draws;
            }
        }
    }

    public void markCompleted(Connection connection, UUID drawId, String winningCombination, Instant completedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE draws
                SET status = ?, winning_combination = ?, completed_at = ?
                WHERE id = ?
                """)) {
            statement.setString(1, DrawStatus.COMPLETED.name());
            statement.setString(2, winningCombination);
            setInstant(statement, 3, completedAt);
            statement.setObject(4, drawId);
            int updated = statement.executeUpdate();
            if (updated == 0) {
                throw new SQLException("Draw not found: " + drawId);
            }
        }
    }

    private Draw map(ResultSet resultSet) throws SQLException {
        return new Draw(
                resultSet.getObject("id", UUID.class),
                DrawStatus.valueOf(resultSet.getString("status")),
                resultSet.getString("winning_combination"),
                toInstant(resultSet.getTimestamp("created_at")),
                toInstant(resultSet.getTimestamp("completed_at"))
        );
    }

    private void setInstant(PreparedStatement statement, int index, Instant value) throws SQLException {
        if (value == null) {
            statement.setNull(index, java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
        } else {
            statement.setTimestamp(index, Timestamp.from(value));
        }
    }

    private Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
