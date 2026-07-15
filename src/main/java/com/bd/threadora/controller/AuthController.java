package com.bd.threadora.controller;


import com.bd.threadora.dto.auth.AuthResponse;
import com.bd.threadora.dto.auth.LoginRequest;
import com.bd.threadora.dto.auth.RegisterRequest;
import com.bd.threadora.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Registration and login - public, no token required")
@SecurityRequirements // overrides the global bearer requirement for this whole controller
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Register a new customer account", description = "Always creates a CUSTOMER role user; admin accounts are seeded directly in the DB.")
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @Operation(summary = "Log in and receive a JWT")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
