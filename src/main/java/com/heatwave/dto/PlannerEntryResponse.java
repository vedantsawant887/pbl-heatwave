package com.heatwave.dto;

import com.heatwave.model.PlannerEntry;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class PlannerEntryResponse {
    private Long planId;
    private Long userId;
    private String activity;
    private LocalDate planDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer durationHours;
    private String city;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private LocalDateTime createdAt;

    public PlannerEntryResponse() {
    }

    public PlannerEntryResponse(Long planId, Long userId, String activity, LocalDate planDate,
                                LocalTime startTime, LocalTime endTime, Integer durationHours,
                                String city, BigDecimal latitude, BigDecimal longitude,
                                LocalDateTime createdAt) {
        this.planId = planId;
        this.userId = userId;
        this.activity = activity;
        this.planDate = planDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.durationHours = durationHours;
        this.city = city;
        this.latitude = latitude;
        this.longitude = longitude;
        this.createdAt = createdAt;
    }

    public static PlannerEntryResponse fromEntity(PlannerEntry entry) {
        if (entry == null) return null;
        LocalTime calculatedEnd = entry.getStartTime() != null && entry.getDurationHours() != null
                ? entry.getStartTime().plusHours(entry.getDurationHours())
                : null;
        return new PlannerEntryResponse(
                entry.getPlanId(),
                entry.getUserId(),
                entry.getActivity(),
                entry.getPlanDate(),
                entry.getStartTime(),
                calculatedEnd,
                entry.getDurationHours(),
                entry.getCity(),
                entry.getLatitude(),
                entry.getLongitude(),
                entry.getCreatedAt()
        );
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getActivity() {
        return activity;
    }

    public void setActivity(String activity) {
        this.activity = activity;
    }

    public LocalDate getPlanDate() {
        return planDate;
    }

    public void setPlanDate(LocalDate planDate) {
        this.planDate = planDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public Integer getDurationHours() {
        return durationHours;
    }

    public void setDurationHours(Integer durationHours) {
        this.durationHours = durationHours;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public void setLatitude(BigDecimal latitude) {
        this.latitude = latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public void setLongitude(BigDecimal longitude) {
        this.longitude = longitude;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
