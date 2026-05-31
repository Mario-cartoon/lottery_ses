package com.example.lottery.domain;

import java.time.Instant;
import java.util.UUID;

public record Ticket(
        UUID id,
        UUID drawId,
        String userId,
        String numbers,
        TicketStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
