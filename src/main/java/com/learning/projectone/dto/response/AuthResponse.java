package com.learning.projectone.dto.response;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UserProfileResponse user
) {
}

