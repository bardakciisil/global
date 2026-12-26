package com.producing.global.user.dto;

import com.producing.global.user.User;
import java.time.Instant;
import java.util.UUID;

public record UserResponse(
    UUID id,
    String email,
    String fullName,
    String role,
    Boolean emailVerified,
    boolean guest,
    Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
            user.getId(),
            user.getEmail(),
            user.getFullName(),
            user.getRole().name(),
            user.isEmailVerified(),
            user.isGuest(),
            user.getCreatedAt()
        );
    }
}
