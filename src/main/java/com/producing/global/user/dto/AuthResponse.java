package com.producing.global.user.dto;

public record AuthResponse(
    String accessToken,
    UserResponse user
) {
    
}
