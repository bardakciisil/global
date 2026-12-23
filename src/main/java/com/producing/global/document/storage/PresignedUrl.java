package com.producing.global.document.storage;

import java.time.Instant;

public record PresignedUrl(String url, Instant expiredAt) {

}
