package com.producing.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.chat")
public record ChatProperties(
    int topK,
    double similarityThreshold,
    int historyMessages
) {
}
