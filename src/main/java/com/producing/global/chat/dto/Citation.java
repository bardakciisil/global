package com.producing.global.chat.dto;

import java.util.UUID;

/** A passage given to the model. The answer refers to it as [index]. */
public record Citation(
    int index,
    UUID documentId,
    String documentName,
    Integer pageNumber,
    String snippet
) {
}
