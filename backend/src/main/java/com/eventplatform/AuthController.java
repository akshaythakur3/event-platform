package com.eventplatform;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
class AuthController {
    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    ApiDtos.AuthResponse signup(@Valid @RequestBody ApiDtos.SignupRequest request) {
        return authService.signup(request);
    }

    @PostMapping("/login")
    ApiDtos.AuthResponse login(@Valid @RequestBody ApiDtos.LoginRequest request) {
        return authService.login(request);
    }
}
