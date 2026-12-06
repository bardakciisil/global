package com.producing.global.common;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Error details carried inside {@link ApiResponse} when a request fails.
 *
 * code    - stable, machine-readable identifier (e.g. "EMAIL_TAKEN", "VALIDATION_FAILED")
 * message - human-readable description
 * details - optional per-field problems (e.g. from @Valid)
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiError(
    String code,
    String message,
    List<FieldError> details
) {

    public record FieldError(String field, String message) {
    }

    public static ApiError of(String code, String message) {
        return new ApiError(code, message, List.of());
    }

    public static ApiError of(ErrorCode code, String message) {
        return of(code.name(), message);
    }

    public static ApiError of(ErrorCode code, String message, List<FieldError> details) {
        return of(code.name(), message, details);
    }

    public static ApiError of(String code, String message, List<FieldError> details) {
        return new ApiError(code, message, details == null ? List.of() : List.copyOf(details));
    }
}
