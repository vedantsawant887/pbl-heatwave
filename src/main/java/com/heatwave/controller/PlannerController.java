package com.heatwave.controller;

import com.heatwave.config.AuthInterceptor;
import com.heatwave.dto.ApiResponse;
import com.heatwave.dto.PlannerEntryRequest;
import com.heatwave.dto.PlannerEntryResponse;
import com.heatwave.dto.PlannerSuggestionDto;
import com.heatwave.model.User;
import com.heatwave.service.PlannerService;
import com.heatwave.service.UserService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/planner")
public class PlannerController {

    private final PlannerService plannerService;
    private final UserService userService;

    public PlannerController(PlannerService plannerService, UserService userService) {
        this.plannerService = plannerService;
        this.userService = userService;
    }

    @GetMapping("/suggestions")
    public ResponseEntity<ApiResponse<List<PlannerSuggestionDto>>> getSuggestions(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam("activity") String activity,
            @RequestParam(value = "durationHours", defaultValue = "1") int durationHours,
            HttpSession session) {

        Long userId = (Long) session.getAttribute(AuthInterceptor.SESSION_USER_ID);
        User user = userService.getUserEntity(userId);

        List<PlannerSuggestionDto> suggestions = plannerService.getSuggestions(user, date, activity, durationHours);
        return ResponseEntity.ok(ApiResponse.ok("Activity time window recommendations generated.", suggestions));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<PlannerEntryResponse>>> getSavedPlans(HttpSession session) {
        Long userId = (Long) session.getAttribute(AuthInterceptor.SESSION_USER_ID);
        List<PlannerEntryResponse> plans = plannerService.getUserPlans(userId);
        return ResponseEntity.ok(ApiResponse.ok("Saved plans retrieved.", plans));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PlannerEntryResponse>> createPlan(
            @Valid @RequestBody PlannerEntryRequest request,
            HttpSession session) {

        Long userId = (Long) session.getAttribute(AuthInterceptor.SESSION_USER_ID);
        PlannerEntryResponse created = plannerService.createPlan(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Plan saved successfully.", created));
    }

    @DeleteMapping("/{planId}")
    public ResponseEntity<ApiResponse<Void>> deletePlan(@PathVariable("planId") Long planId,
                                                        HttpSession session) {
        Long userId = (Long) session.getAttribute(AuthInterceptor.SESSION_USER_ID);
        plannerService.deletePlan(planId, userId);
        return ResponseEntity.ok(ApiResponse.ok("Plan deleted successfully."));
    }
}
