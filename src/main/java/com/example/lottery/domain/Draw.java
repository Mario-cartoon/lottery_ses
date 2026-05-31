package com.example.lottery.domain;

import java.time.Instant;
import java.util.UUID;

public record Draw(
        UUID id,
        DrawStatus status,
        String winningCombination,
        Instant createdAt,
        Instant completedAt
) {
}
