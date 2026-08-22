package com.loganalyzer.service;

import com.loganalyzer.dto.AuthResponse;
import com.loganalyzer.dto.LoginRequest;
import com.loganalyzer.dto.RegisterRequest;

public interface AuthService {
    AuthResponse registerUser(RegisterRequest registerRequest);
    AuthResponse loginUser(LoginRequest loginRequest);
}
