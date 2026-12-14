package com.heatwave.controller;

import com.heatwave.config.AuthInterceptor;
import com.heatwave.dto.ApiResponse;
import com.heatwave.dto.WeatherOverviewResponse;
import com.heatwave.model.User;
import com.heatwave.service.UserService;
import com.heatwave.service.WeatherService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/weather")
public class WeatherController {

    private final WeatherService weatherService;
    private final UserService userService;

    public WeatherController(WeatherService weatherService, UserService userService) {
        this.weatherService = weatherService;
        this.userService = userService;
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<WeatherOverviewResponse>> getWeatherOverview(HttpSession session) {
        Long userId = (Long) session.getAttribute(AuthInterceptor.SESSION_USER_ID);
        User user = userService.getUserEntity(userId);
        WeatherOverviewResponse overview = weatherService.getWeatherOverview(user);
        return ResponseEntity.ok(ApiResponse.ok("Live weather overview loaded successfully.", overview));
    }
}
