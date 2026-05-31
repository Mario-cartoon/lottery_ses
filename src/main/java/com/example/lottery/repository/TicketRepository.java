package com.example.lottery.repository;

import com.example.lottery.domain.Ticket;
import com.example.lottery.domain.TicketStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TicketRepository {
    public Ticket insert(Connection connection, Ticket ticket) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO tickets (id, draw_id, user_id, numbers, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setObject(1, ticket.id());
            statement.setObject(2, ticket.drawId());
            statement.setString(3, ticket.userId());
            statement.setString(4, ticket.numbers());
            statement.setString(5, ticket.status().name());
            statement.setTimestamp(6, Timestamp.from(ticket.createdAt()));
            statement.setTimestamp(7, Timestamp.from(ticket.updatedAt()));
            statement.executeUpdate();
            return ticket;
        }
    }

    public Ticket findById(Connection connection, UUID ticketId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, draw_id, user_id, numbers, status, created_at, updated_at
                FROM tickets
                WHERE id = ?
                """)) {
            statement.setObject(1, ticketId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return map(resultSet);
            }
        }
    }

    public List<Ticket> findByDrawId(Connection connection, UUID drawId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT id, draw_id, user_id, numbers, status, created_at, updated_at
                FROM tickets
                WHERE draw_id = ?
                ORDER BY created_at ASC
                """)) {
            statement.setObject(1, drawId);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Ticket> tickets = new ArrayList<>();
                while (resultSet.next()) {
                    tickets.add(map(resultSet));
                }
                return tickets;
            }
        }
    }

    public void updateStatus(Connection connection, UUID ticketId, TicketStatus status, Instant updatedAt) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE tickets
                SET status = ?, updated_at = ?
                WHERE id = ?
                """)) {
            statement.setString(1, status.name());
            statement.setTimestamp(2, Timestamp.from(updatedAt));
            statement.setObject(3, ticketId);
            statement.executeUpdate();
        }
    }

    private Ticket map(ResultSet resultSet) throws SQLException {
        return new Ticket(
                resultSet.getObject("id", UUID.class),
                resultSet.getObject("draw_id", UUID.class),
                resultSet.getString("user_id"),
                resultSet.getString("numbers"),
                TicketStatus.valueOf(resultSet.getString("status")),
                toInstant(resultSet.getTimestamp("created_at")),
                toInstant(resultSet.getTimestamp("updated_at"))
        );
    }

    private Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
