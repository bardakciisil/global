package com.producing.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.ocr")
public record OcrProperties(
    String command,
    String languages,
    int maxPages
) {
}
