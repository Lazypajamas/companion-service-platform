package com.hzb.tutoring.controller;

import com.hzb.tutoring.common.ApiResponse;
import com.hzb.tutoring.dto.Requests;
import com.hzb.tutoring.dto.ViewModels;
import com.hzb.tutoring.security.AuthenticatedUser;
import com.hzb.tutoring.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<ViewModels.Auth> register(@Valid @RequestBody Requests.Register request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<ViewModels.Auth> login(@Valid @RequestBody Requests.Login request) {
        return ApiResponse.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ApiResponse<ViewModels.User> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(authService.user(user.id()));
    }
}

