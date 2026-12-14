package com.heatwave.dto;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class WeatherOverviewResponse {
    private String city;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private String timezone;
    private String updatedAt;
    private String source;
    private CurrentWeather current;
    private HeatRiskDto heatRisk;
    private List<HourlyWeatherDto> hourly = new ArrayList<>();
    private List<DailyForecastDto> daily = new ArrayList<>();
    private List<String> recommendations = new ArrayList<>();

    public WeatherOverviewResponse() {
    }

    public static class CurrentWeather {
        private Double temperature;
        private Double apparentTemperature;
        private Integer relativeHumidity;
        private Double uvIndex;
        private Double precipitation;
        private Double windSpeed;
        private Integer weatherCode;
        private String weatherDescription;
        private Integer isDay;

        public CurrentWeather() {
        }

        public CurrentWeather(Double temperature, Double apparentTemperature, Integer relativeHumidity,
                              Double uvIndex, Double precipitation, Double windSpeed, Integer weatherCode,
                              String weatherDescription, Integer isDay) {
            this.temperature = temperature;
            this.apparentTemperature = apparentTemperature;
            this.relativeHumidity = relativeHumidity;
            this.uvIndex = uvIndex;
            this.precipitation = precipitation;
            this.windSpeed = windSpeed;
            this.weatherCode = weatherCode;
            this.weatherDescription = weatherDescription;
            this.isDay = isDay;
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

        public Double getPrecipitation() {
            return precipitation;
        }

        public void setPrecipitation(Double precipitation) {
            this.precipitation = precipitation;
        }

        public Double getWindSpeed() {
            return windSpeed;
        }

        public void setWindSpeed(Double windSpeed) {
            this.windSpeed = windSpeed;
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

        public Integer getIsDay() {
            return isDay;
        }

        public void setIsDay(Integer isDay) {
            this.isDay = isDay;
        }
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

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public CurrentWeather getCurrent() {
        return current;
    }

    public void setCurrent(CurrentWeather current) {
        this.current = current;
    }

    public HeatRiskDto getHeatRisk() {
        return heatRisk;
    }

    public void setHeatRisk(HeatRiskDto heatRisk) {
        this.heatRisk = heatRisk;
    }

    public List<HourlyWeatherDto> getHourly() {
        return hourly;
    }

    public void setHourly(List<HourlyWeatherDto> hourly) {
        this.hourly = hourly;
    }

    public List<DailyForecastDto> getDaily() {
        return daily;
    }

    public void setDaily(List<DailyForecastDto> daily) {
        this.daily = daily;
    }

    public List<String> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<String> recommendations) {
        this.recommendations = recommendations;
    }
}
