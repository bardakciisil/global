package com.producing.global.document.dto;

import java.time.Instant;
import java.util.UUID;

import com.producing.global.document.Document;

public record DocumentResponse (
    UUID id,
    String displayName,
    String originalFilename,
    String sourceType,
    String mimeType,
    long sizeBytes,
    String status,
    Integer pageCount,
    Integer charCount,
    String errorCode,
    String errorMessage,
    Instant createdAt,
    Instant updatedAt
) {
    public static DocumentResponse from(Document doc){
        return new DocumentResponse(
            doc.getId(),
            doc.getDisplayName(),
            doc.getOriginalFilename(),
            doc.getSourceType().name(),
            doc.getMimeType(),
            doc.getSizeBytes(),
            doc.getStatus().name(),
            doc.getPageCount(),
            doc.getCharCount(),
            doc.getErrorCode(),
            doc.getErrorMessage(),
            doc.getCreatedAt(),
            doc.getUpdatedAt()
            );
    }
}
