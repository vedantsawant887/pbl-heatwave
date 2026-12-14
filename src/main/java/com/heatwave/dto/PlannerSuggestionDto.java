package com.heatwave.dto;

import java.time.LocalTime;

public class PlannerSuggestionDto {
    private LocalTime startTime;
    private LocalTime endTime;
    private String formattedWindow;
    private int score;
    private String qualityLabel;
    private double avgTemperature;
    private double avgApparentTemperature;
    private double maxUvIndex;
    private int precipitationProbability;
    private int weatherCode;
    private String weatherDescription;
    private String explanation;

    public PlannerSuggestionDto() {
    }

    public PlannerSuggestionDto(LocalTime startTime, LocalTime endTime, String formattedWindow,
                                int score, String qualityLabel, double avgTemperature,
                                double avgApparentTemperature, double maxUvIndex,
                                int precipitationProbability, int weatherCode,
                                String weatherDescription, String explanation) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.formattedWindow = formattedWindow;
        this.score = score;
        this.qualityLabel = qualityLabel;
        this.avgTemperature = avgTemperature;
        this.avgApparentTemperature = avgApparentTemperature;
        this.maxUvIndex = maxUvIndex;
        this.precipitationProbability = precipitationProbability;
        this.weatherCode = weatherCode;
        this.weatherDescription = weatherDescription;
        this.explanation = explanation;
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

    public String getFormattedWindow() {
        return formattedWindow;
    }

    public void setFormattedWindow(String formattedWindow) {
        this.formattedWindow = formattedWindow;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public String getQualityLabel() {
        return qualityLabel;
    }

    public void setQualityLabel(String qualityLabel) {
        this.qualityLabel = qualityLabel;
    }

    public double getAvgTemperature() {
        return avgTemperature;
    }

    public void setAvgTemperature(double avgTemperature) {
        this.avgTemperature = avgTemperature;
    }

    public double getAvgApparentTemperature() {
        return avgApparentTemperature;
    }

    public void setAvgApparentTemperature(double avgApparentTemperature) {
        this.avgApparentTemperature = avgApparentTemperature;
    }

    public double getMaxUvIndex() {
        return maxUvIndex;
    }

    public void setMaxUvIndex(double maxUvIndex) {
        this.maxUvIndex = maxUvIndex;
    }

    public int getPrecipitationProbability() {
        return precipitationProbability;
    }

    public void setPrecipitationProbability(int precipitationProbability) {
        this.precipitationProbability = precipitationProbability;
    }

    public int getWeatherCode() {
        return weatherCode;
    }

    public void setWeatherCode(int weatherCode) {
        this.weatherCode = weatherCode;
    }

    public String getWeatherDescription() {
        return weatherDescription;
    }

    public void setWeatherDescription(String weatherDescription) {
        this.weatherDescription = weatherDescription;
    }

    public String getExplanation() {
        return explanation;
    }

    public void setExplanation(String explanation) {
        this.explanation = explanation;
    }
}
