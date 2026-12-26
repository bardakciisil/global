package com.producing.global.chat.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MessageResponse(
    UUID id,
    String role,
    String content,
    List<Citation> citations,
    Instant createdAt
) {
}
