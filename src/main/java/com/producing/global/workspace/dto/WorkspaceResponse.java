package com.producing.global.workspace.dto;

import java.time.Instant;
import java.util.UUID;

import com.producing.global.workspace.Workspace;

public record WorkspaceResponse(
        UUID id,
        String name,
        String description,
        int docCount,
        int chatCount,
        long bytesUsed,
        Instant createdAt,
        Instant updatedAt) {

    public static WorkspaceResponse from(Workspace ws) {
        return new WorkspaceResponse(
                ws.getId(),
                ws.getName(),
                ws.getDescription(),
                ws.getDocCount(),
                ws.getChatCount(),
                ws.getBytesUsed(),
                ws.getCreatedAt(),
                ws.getUpdatedAt());
    }

}
