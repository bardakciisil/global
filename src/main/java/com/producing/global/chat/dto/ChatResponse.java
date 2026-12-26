package com.producing.global.chat.dto;

import java.time.Instant;
import java.util.UUID;

import com.producing.global.chat.Chat;

public record ChatResponse(
    UUID id,
    UUID workspaceId,
    String title,
    Instant createdAt,
    Instant lastMessageAt
) {
    public static ChatResponse from(Chat chat) {
        return new ChatResponse(chat.getId(), chat.getWorkspaceId(), chat.getTitle(),
                chat.getCreatedAt(), chat.getLastMessageAt());
    }
}
