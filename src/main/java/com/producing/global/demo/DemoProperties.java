package com.producing.global.demo;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Lets visitors try the app without an account, within limits that keep the cost small. */
@ConfigurationProperties(prefix = "app.demo")
public record DemoProperties(
    boolean enabled,
    Duration lifetime,
    int maxDocuments,
    int maxQuestions,
    int maxQuestionsPerDay
) {
}
