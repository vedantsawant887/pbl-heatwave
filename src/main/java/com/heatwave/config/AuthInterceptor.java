package com.heatwave.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.heatwave.exception.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String SESSION_USER_ID = "USER_ID";
    public static final String SESSION_CSRF_TOKEN = "CSRF_TOKEN";
    public static final String CSRF_HEADER_NAME = "X-CSRF-Token";

    private static final Set<String> STATE_MODIFYING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private final ObjectMapper objectMapper;

    public AuthInterceptor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();
        String method = request.getMethod().toUpperCase();

        // Allow CORS preflight requests
        if ("OPTIONS".equals(method)) {
            return true;
        }

        // Allow health check and error path
        if (uri.startsWith("/api/health") || uri.startsWith("/error")) {
            return true;
        }

        // Auth bootstrap endpoints
        if (uri.startsWith("/api/auth/")) {
            // CSRF validation is required on modifying auth requests (register, login, logout)
            if (STATE_MODIFYING_METHODS.contains(method)) {
                if (!validateCsrfToken(request)) {
                    sendJsonError(response, HttpStatus.FORBIDDEN, "Invalid or missing CSRF token");
                    return false;
                }
            }
            return true;
        }

        // Private API endpoints (/api/profile, /api/weather, /api/planner, etc.)
        if (uri.startsWith("/api/")) {
            HttpSession session = request.getSession(false);
            if (session == null || session.getAttribute(SESSION_USER_ID) == null) {
                sendJsonError(response, HttpStatus.UNAUTHORIZED, "Authentication required. Please log in.");
                return false;
            }

            // CSRF validation on mutating actions
            if (STATE_MODIFYING_METHODS.contains(method)) {
                if (!validateCsrfToken(request)) {
                    sendJsonError(response, HttpStatus.FORBIDDEN, "Invalid or missing CSRF token");
                    return false;
                }
            }
        }

        return true;
    }

    private boolean validateCsrfToken(HttpServletRequest request) {
        String clientToken = request.getHeader(CSRF_HEADER_NAME);
        if (clientToken == null || clientToken.trim().isEmpty()) {
            return false;
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }

        String sessionToken = (String) session.getAttribute(SESSION_CSRF_TOKEN);
        if (sessionToken == null || sessionToken.trim().isEmpty()) {
            return false;
        }

        return MessageDigest.isEqual(
                clientToken.trim().getBytes(StandardCharsets.UTF_8),
                sessionToken.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    private void sendJsonError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        ErrorResponse errorResponse = new ErrorResponse(status.value(), status.getReasonPhrase(), message);
        response.getWriter().write(objectMapper.writeValueAsString(errorResponse));
    }
}
