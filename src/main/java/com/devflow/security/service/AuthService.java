package com.devflow.security.service;

import com.devflow.security.dto.AuthResponse;
import com.devflow.security.dto.LoginRequest;
import com.devflow.security.dto.RegisterRequest;
import com.devflow.security.dto.UserDto;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
    UserDto getCurrentUser();
}
