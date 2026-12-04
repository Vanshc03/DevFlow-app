package com.devflow.security.dto;

import com.devflow.security.model.Role;

import java.util.UUID;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UUID userId,
        String username,
        String email,
        String fullName,
        Role role
) {
    public static AuthResponse of(String token, long expiresInMs, UserDto user) {
        return new AuthResponse(
                token,
                "Bearer",
                expiresInMs,
                user.id(),
                user.username(),
                user.email(),
                user.fullName(),
                user.role()
        );
    }
}
