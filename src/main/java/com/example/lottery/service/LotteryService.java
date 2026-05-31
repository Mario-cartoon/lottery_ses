package com.example.lottery.service;

import com.example.lottery.db.Database;
import com.example.lottery.domain.Draw;
import com.example.lottery.domain.DrawStatus;
import com.example.lottery.domain.Ticket;
import com.example.lottery.domain.TicketStatus;
import com.example.lottery.repository.DrawRepository;
import com.example.lottery.repository.TicketRepository;
import com.example.lottery.web.ApiException;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

public final class LotteryService {
    private static final int COMBINATION_SIZE = 6;
    private static final int MIN_NUMBER = 1;
    private static final int MAX_NUMBER = 36;

    private final Database database;
    private final DrawRepository drawRepository;
    private final TicketRepository ticketRepository;
    private final Random random = new Random();

    public LotteryService(Database database, DrawRepository drawRepository, TicketRepository ticketRepository) {
        this.database = database;
        this.drawRepository = drawRepository;
        this.ticketRepository = ticketRepository;
    }

    public Draw createDraw() {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Draw draw = new Draw(UUID.randomUUID(), DrawStatus.ACTIVE, null, Instant.now(), null);
                Draw created = drawRepository.insert(connection, draw);
                connection.commit();
                return created;
            } catch (Exception e) {
                rollbackQuietly(connection);
                if (e instanceof ApiException apiException) {
                    throw apiException;
                }
                throw new ApiException(500, "database_error", e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new ApiException(500, "database_error", e.getMessage(), e);
        }
    }

    public List<Draw> getActiveDraws() {
        try (Connection connection = database.getConnection()) {
            return drawRepository.findActive(connection);
        } catch (SQLException e) {
            throw new ApiException(500, "database_error", e.getMessage(), e);
        }
    }

    public Ticket createTicket(UUID drawId, String userId, List<Integer> numbers) {
        validateUserId(userId);
        List<Integer> normalized = normalizeNumbers(numbers);
        String normalizedCsv = join(normalized);

        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Draw draw = drawRepository.findById(connection, drawId);
                if (draw == null) {
                    throw new ApiException(404, "draw_not_found", "Draw not found");
                }
                if (draw.status() != DrawStatus.ACTIVE) {
                    throw new ApiException(409, "draw_completed", "Tickets can be created only for active draws");
                }

                Ticket ticket = new Ticket(UUID.randomUUID(), drawId, userId, normalizedCsv, TicketStatus.PENDING, Instant.now(), Instant.now());
                Ticket created = ticketRepository.insert(connection, ticket);
                connection.commit();
                return created;
            } catch (Exception e) {
                rollbackQuietly(connection);
                if (e instanceof ApiException apiException) {
                    throw apiException;
                }
                throw new ApiException(500, "database_error", e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new ApiException(500, "database_error", e.getMessage(), e);
        }
    }

    public DrawCompletionResponse completeDraw(UUID drawId) {
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Draw draw = drawRepository.findById(connection, drawId);
                if (draw == null) {
                    throw new ApiException(404, "draw_not_found", "Draw not found");
                }

                if (draw.status() == DrawStatus.COMPLETED) {
                    List<Ticket> tickets = ticketRepository.findByDrawId(connection, drawId);
                    connection.commit();
                    return new DrawCompletionResponse(draw, tickets, draw.winningCombination());
                }

                List<Integer> winningNumbers = generateWinningNumbers();
                String winningCombination = join(winningNumbers);
                List<Ticket> tickets = ticketRepository.findByDrawId(connection, drawId);
                Instant completedAt = Instant.now();

                for (Ticket ticket : tickets) {
                    TicketStatus status = Objects.equals(ticket.numbers(), winningCombination) ? TicketStatus.WIN : TicketStatus.LOSE;
                    ticketRepository.updateStatus(connection, ticket.id(), status, completedAt);
                }

                drawRepository.markCompleted(connection, drawId, winningCombination, completedAt);
                Draw completed = new Draw(draw.id(), DrawStatus.COMPLETED, winningCombination, draw.createdAt(), completedAt);
                List<Ticket> updatedTickets = ticketRepository.findByDrawId(connection, drawId);
                connection.commit();
                return new DrawCompletionResponse(completed, updatedTickets, winningCombination);
            } catch (Exception e) {
                rollbackQuietly(connection);
                if (e instanceof ApiException apiException) {
                    throw apiException;
                }
                throw new ApiException(500, "database_error", e.getMessage(), e);
            }
        } catch (SQLException e) {
            throw new ApiException(500, "database_error", e.getMessage(), e);
        }
    }

    public TicketResponse getTicket(UUID ticketId) {
        try (Connection connection = database.getConnection()) {
            Ticket ticket = ticketRepository.findById(connection, ticketId);
            if (ticket == null) {
                throw new ApiException(404, "ticket_not_found", "Ticket not found");
            }
            Draw draw = drawRepository.findById(connection, ticket.drawId());
            return new TicketResponse(ticket, draw);
        } catch (SQLException e) {
            throw new ApiException(500, "database_error", e.getMessage(), e);
        }
    }

    private void validateUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ApiException(400, "validation_error", "userId must not be blank");
        }
    }

    private List<Integer> normalizeNumbers(List<Integer> numbers) {
        if (numbers == null) {
            throw new ApiException(400, "validation_error", "numbers must not be null");
        }
        if (numbers.size() != COMBINATION_SIZE) {
            throw new ApiException(400, "validation_error", "numbers must contain exactly " + COMBINATION_SIZE + " values");
        }
        HashSet<Integer> unique = new HashSet<>();
        for (Integer number : numbers) {
            if (number == null) {
                throw new ApiException(400, "validation_error", "numbers must not contain null values");
            }
            if (number < MIN_NUMBER || number > MAX_NUMBER) {
                throw new ApiException(400, "validation_error", "numbers must be in range " + MIN_NUMBER + ".." + MAX_NUMBER);
            }
            if (!unique.add(number)) {
                throw new ApiException(400, "validation_error", "numbers must be unique");
            }
        }
        ArrayList<Integer> normalized = new ArrayList<>(unique);
        Collections.sort(normalized);
        return normalized;
    }

    private List<Integer> generateWinningNumbers() {
        ArrayList<Integer> pool = new ArrayList<>();
        for (int number = MIN_NUMBER; number <= MAX_NUMBER; number++) {
            pool.add(number);
        }
        Collections.shuffle(pool, random);
        ArrayList<Integer> winning = new ArrayList<>(pool.subList(0, COMBINATION_SIZE));
        Collections.sort(winning);
        return winning;
    }

    private String join(List<Integer> numbers) {
        return String.join(",", numbers.stream().map(String::valueOf).toList());
    }

    private void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // best effort
        }
    }

    public record DrawCompletionResponse(Draw draw, List<Ticket> tickets, String winningCombination) {
    }

    public record TicketResponse(Ticket ticket, Draw draw) {
    }
}
