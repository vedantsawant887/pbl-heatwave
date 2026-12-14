package com.heatwave.dto;

public class DailyForecastDto {
    private String date;
    private String dayOfWeek;
    private Double minTemp;
    private Double maxTemp;
    private Double maxApparentTemp;
    private Double maxUvIndex;
    private Integer precipitationProbabilityMax;
    private String sunrise;
    private String sunset;
    private Integer weatherCode;
    private String weatherDescription;

    public DailyForecastDto() {
    }

    public DailyForecastDto(String date, String dayOfWeek, Double minTemp, Double maxTemp,
                            Double maxApparentTemp, Double maxUvIndex, Integer precipitationProbabilityMax,
                            String sunrise, String sunset, Integer weatherCode, String weatherDescription) {
        this.date = date;
        this.dayOfWeek = dayOfWeek;
        this.minTemp = minTemp;
        this.maxTemp = maxTemp;
        this.maxApparentTemp = maxApparentTemp;
        this.maxUvIndex = maxUvIndex;
        this.precipitationProbabilityMax = precipitationProbabilityMax;
        this.sunrise = sunrise;
        this.sunset = sunset;
        this.weatherCode = weatherCode;
        this.weatherDescription = weatherDescription;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(String dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public Double getMinTemp() {
        return minTemp;
    }

    public void setMinTemp(Double minTemp) {
        this.minTemp = minTemp;
    }

    public Double getMaxTemp() {
        return maxTemp;
    }

    public void setMaxTemp(Double maxTemp) {
        this.maxTemp = maxTemp;
    }

    public Double getMaxApparentTemp() {
        return maxApparentTemp;
    }

    public void setMaxApparentTemp(Double maxApparentTemp) {
        this.maxApparentTemp = maxApparentTemp;
    }

    public Double getMaxUvIndex() {
        return maxUvIndex;
    }

    public void setMaxUvIndex(Double maxUvIndex) {
        this.maxUvIndex = maxUvIndex;
    }

    public Integer getPrecipitationProbabilityMax() {
        return precipitationProbabilityMax;
    }

    public void setPrecipitationProbabilityMax(Integer precipitationProbabilityMax) {
        this.precipitationProbabilityMax = precipitationProbabilityMax;
    }

    public String getSunrise() {
        return sunrise;
    }

    public void setSunrise(String sunrise) {
        this.sunrise = sunrise;
    }

    public String getSunset() {
        return sunset;
    }

    public void setSunset(String sunset) {
        this.sunset = sunset;
    }

    public Integer getWeatherCode() {
        return weatherCode;
    }

    public void setWeatherCode(Integer weatherCode) {
        this.weatherCode = weatherCode;
    }

    public String getWeatherDescription() {
        return weatherDescription;
    }

    public void setWeatherDescription(String weatherDescription) {
        this.weatherDescription = weatherDescription;
    }
}
