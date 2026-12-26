package com.producing.global.document;

import lombok.Getter;

/** A processing failure whose message is safe and useful to show to the user. */
@Getter
public class IngestionException extends RuntimeException {

    private final String code;

    public IngestionException(String code, String message) {
        super(message);
        this.code = code;
    }

}
