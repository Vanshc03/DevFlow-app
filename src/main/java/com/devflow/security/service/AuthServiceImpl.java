package com.devflow.security.service;

import com.devflow.incident.exception.ResourceNotFoundException;
import com.devflow.security.dto.AuthResponse;
import com.devflow.security.dto.LoginRequest;
import com.devflow.security.dto.RegisterRequest;
import com.devflow.security.dto.UserDto;
import com.devflow.security.jwt.JwtService;
import com.devflow.security.model.Role;
import com.devflow.security.model.User;
import com.devflow.security.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @Override
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username().trim())) {
            throw new IllegalArgumentException("Username '" + request.username().trim() + "' is already taken");
        }

        if (userRepository.existsByEmail(request.email().trim().toLowerCase())) {
            throw new IllegalArgumentException("Email '" + request.email().trim().toLowerCase() + "' is already registered");
        }

        Role role = request.role() != null ? request.role() : Role.ENGINEER;

        User user = User.builder()
                .username(request.username().trim())
                .email(request.email().trim().toLowerCase())
                .password(passwordEncoder.encode(request.password()))
                .fullName(request.fullName().trim())
                .role(role)
                .enabled(true)
                .build();

        User savedUser = userRepository.save(user);
        log.info("Registered new user: {} with role: {}", savedUser.getUsername(), savedUser.getRole());

        String token = jwtService.generateToken(savedUser);
        return AuthResponse.of(token, jwtService.getExpirationMs(), UserDto.fromEntity(savedUser));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String identifier = request.usernameOrEmail().trim();

        User user = userRepository.findByUsernameOrEmail(identifier, identifier.toLowerCase())
                .orElseThrow(() -> new IllegalArgumentException("Invalid username/email or password"));

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getUsername(), request.password())
        );

        String token = jwtService.generateToken(user);
        log.info("User logged in successfully: {}", user.getUsername());
        return AuthResponse.of(token, jwtService.getExpirationMs(), UserDto.fromEntity(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDto getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResourceNotFoundException("No authenticated user found in context");
        }

        String username = authentication.getName();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));

        return UserDto.fromEntity(user);
    }
}
