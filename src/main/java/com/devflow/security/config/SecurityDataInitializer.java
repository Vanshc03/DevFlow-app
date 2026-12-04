package com.devflow.security.config;

import com.devflow.security.model.Role;
import com.devflow.security.model.User;
import com.devflow.security.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SecurityDataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        seedUserIfNotExists("admin", "admin@devflow.local", "admin123", "DevFlow Admin", Role.ADMIN);
        seedUserIfNotExists("engineer", "engineer@devflow.local", "engineer123", "DevFlow Lead Engineer", Role.ENGINEER);
        seedUserIfNotExists("viewer", "viewer@devflow.local", "viewer123", "DevFlow Viewer", Role.VIEWER);
    }

    private void seedUserIfNotExists(String username, String email, String rawPassword, String fullName, Role role) {
        if (!userRepository.existsByUsername(username)) {
            User user = User.builder()
                    .username(username)
                    .email(email)
                    .password(passwordEncoder.encode(rawPassword))
                    .fullName(fullName)
                    .role(role)
                    .enabled(true)
                    .build();
            userRepository.save(user);
            log.info("Initialized default {} user: '{}'", role, username);
        }
    }
}
