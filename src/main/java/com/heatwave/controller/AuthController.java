package com.heatwave.controller;

import com.heatwave.config.AuthInterceptor;
import com.heatwave.dto.ApiResponse;
import com.heatwave.dto.AuthRequest;
import com.heatwave.dto.RegisterRequest;
import com.heatwave.dto.UserResponse;
import com.heatwave.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(@Valid @RequestBody RegisterRequest request,
                                                              HttpServletRequest httpRequest) {
        UserResponse response = authService.register(request, httpRequest);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Registration successful.", response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<UserResponse>> login(@Valid @RequestBody AuthRequest request,
                                                           HttpServletRequest httpRequest) {
        UserResponse response = authService.login(request, httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Login successful.", response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest httpRequest) {
        authService.logout(httpRequest);
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully."));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> getCurrentUser(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            Long userId = (Long) session.getAttribute(AuthInterceptor.SESSION_USER_ID);
            if (userId != null) {
                UserResponse user = authService.getCurrentUser(userId);
                if (user != null) {
                    return ResponseEntity.ok(Map.of(
                            "authenticated", true,
                            "user", user
                    ));
                }
            }
        }
        return ResponseEntity.ok(Map.of(
                "authenticated", false,
                "user", ""
        ));
    }

    @GetMapping("/csrf")
    public ResponseEntity<Map<String, String>> getCsrfToken(HttpServletRequest httpRequest) {
        String token = authService.getOrCreateCsrfToken(httpRequest);
        return ResponseEntity.ok(Map.of("csrfToken", token));
    }
}
