package com.heatwave.dto;

public class HourlyWeatherDto {
    private String time;
    private String formattedHour;
    private Double temperature;
    private Double apparentTemperature;
    private Integer relativeHumidity;
    private Double uvIndex;
    private Integer precipitationProbability;
    private Integer weatherCode;
    private String weatherDescription;

    public HourlyWeatherDto() {
    }

    public HourlyWeatherDto(String time, String formattedHour, Double temperature, Double apparentTemperature,
                            Integer relativeHumidity, Double uvIndex, Integer precipitationProbability,
                            Integer weatherCode, String weatherDescription) {
        this.time = time;
        this.formattedHour = formattedHour;
        this.temperature = temperature;
        this.apparentTemperature = apparentTemperature;
        this.relativeHumidity = relativeHumidity;
        this.uvIndex = uvIndex;
        this.precipitationProbability = precipitationProbability;
        this.weatherCode = weatherCode;
        this.weatherDescription = weatherDescription;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public String getFormattedHour() {
        return formattedHour;
    }

    public void setFormattedHour(String formattedHour) {
        this.formattedHour = formattedHour;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public Double getApparentTemperature() {
        return apparentTemperature;
    }

    public void setApparentTemperature(Double apparentTemperature) {
        this.apparentTemperature = apparentTemperature;
    }

    public Integer getRelativeHumidity() {
        return relativeHumidity;
    }

    public void setRelativeHumidity(Integer relativeHumidity) {
        this.relativeHumidity = relativeHumidity;
    }

    public Double getUvIndex() {
        return uvIndex;
    }

    public void setUvIndex(Double uvIndex) {
        this.uvIndex = uvIndex;
    }

    public Integer getPrecipitationProbability() {
        return precipitationProbability;
    }

    public void setPrecipitationProbability(Integer precipitationProbability) {
        this.precipitationProbability = precipitationProbability;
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
