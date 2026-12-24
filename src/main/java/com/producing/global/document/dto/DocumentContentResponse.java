package com.producing.global.document.dto;

public record DocumentContentResponse(
    String content,
    int offset,
    int length,
    int totallength
) {
    
}
