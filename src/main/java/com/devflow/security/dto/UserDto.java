package com.devflow.security.dto;

import com.devflow.security.model.Role;
import com.devflow.security.model.User;

import java.util.UUID;

public record UserDto(
        UUID id,
        String username,
        String email,
        String fullName,
        Role role
) {
    public static UserDto fromEntity(User user) {
        return new UserDto(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getRole()
        );
    }
}
