package com.producing.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
    String endpoint,
    String region,
    String bucket,
    String keyId,
    String applicationKey,
    boolean pathStyleaccess,
    String keyPrefix
) {
    
}

