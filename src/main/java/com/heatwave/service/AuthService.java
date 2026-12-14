package com.heatwave.service;

import com.heatwave.config.AuthInterceptor;
import com.heatwave.dto.AuthRequest;
import com.heatwave.dto.RegisterRequest;
import com.heatwave.dto.UserResponse;
import com.heatwave.exception.ConflictException;
import com.heatwave.exception.UnauthorizedException;
import com.heatwave.model.User;
import com.heatwave.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request, HttpServletRequest httpRequest) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with email '" + normalizedEmail + "' already exists.");
        }

        String hashedPassword = passwordEncoder.encode(request.getPassword());
        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(hashedPassword);
        user.setCity(request.getCity().trim());
        user.setLatitude(request.getLatitude());
        user.setLongitude(request.getLongitude());

        User created = userRepository.create(user);

        // Auto-login after registration with session regeneration
        HttpSession session = httpRequest.getSession(false);
        String csrfToken = null;
        if (session != null) {
            csrfToken = (String) session.getAttribute(AuthInterceptor.SESSION_CSRF_TOKEN);
            session.invalidate();
        }
        HttpSession newSession = httpRequest.getSession(true);
        newSession.setAttribute(AuthInterceptor.SESSION_USER_ID, created.getUserId());
        if (csrfToken == null) {
            csrfToken = UUID.randomUUID().toString();
        }
        newSession.setAttribute(AuthInterceptor.SESSION_CSRF_TOKEN, csrfToken);

        return UserResponse.fromUser(created);
    }

    public UserResponse login(AuthRequest request, HttpServletRequest httpRequest) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password."));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password.");
        }

        // Regenerate session ID to prevent session fixation attacks
        HttpSession session = httpRequest.getSession(false);
        String csrfToken = null;
        if (session != null) {
            csrfToken = (String) session.getAttribute(AuthInterceptor.SESSION_CSRF_TOKEN);
            session.invalidate();
        }
        HttpSession newSession = httpRequest.getSession(true);
        newSession.setAttribute(AuthInterceptor.SESSION_USER_ID, user.getUserId());
        if (csrfToken == null) {
            csrfToken = UUID.randomUUID().toString();
        }
        newSession.setAttribute(AuthInterceptor.SESSION_CSRF_TOKEN, csrfToken);

        return UserResponse.fromUser(user);
    }

    public void logout(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    public String getOrCreateCsrfToken(HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(true);
        String token = (String) session.getAttribute(AuthInterceptor.SESSION_CSRF_TOKEN);
        if (token == null || token.isBlank()) {
            token = UUID.randomUUID().toString();
            session.setAttribute(AuthInterceptor.SESSION_CSRF_TOKEN, token);
        }
        return token;
    }

    public UserResponse getCurrentUser(Long userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findById(userId)
                .map(UserResponse::fromUser)
                .orElse(null);
    }
}
