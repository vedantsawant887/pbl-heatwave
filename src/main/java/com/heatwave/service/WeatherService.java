package com.heatwave.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.heatwave.dto.DailyForecastDto;
import com.heatwave.dto.HeatRiskDto;
import com.heatwave.dto.HourlyWeatherDto;
import com.heatwave.dto.WeatherOverviewResponse;
import com.heatwave.exception.ApiException;
import com.heatwave.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private final RestTemplate restTemplate;
    private final RecommendationService recommendationService;
    private final ObjectMapper objectMapper;

    @Value("${weather.api.base-url:https://api.open-meteo.com/v1/forecast}")
    private String weatherApiBaseUrl;

    public WeatherService(RestTemplate restTemplate, RecommendationService recommendationService, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.recommendationService = recommendationService;
        this.objectMapper = objectMapper;
    }

    /**
     * Fetches raw JSON forecast tree from Open-Meteo.
     */
    public JsonNode fetchForecastData(BigDecimal latitude, BigDecimal longitude) {
        try {
            URI uri = UriComponentsBuilder.fromHttpUrl(weatherApiBaseUrl)
                    .queryParam("latitude", latitude)
                    .queryParam("longitude", longitude)
                    .queryParam("current", "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m,uv_index")
                    .queryParam("hourly", "temperature_2m,apparent_temperature,relative_humidity_2m,uv_index,precipitation_probability,weather_code")
                    .queryParam("daily", "temperature_2m_max,temperature_2m_min,apparent_temperature_max,uv_index_max,sunrise,sunset,precipitation_probability_max,weather_code")
                    .queryParam("timezone", "auto")
                    .queryParam("forecast_days", 7)
                    .build()
                    .toUri();

            log.info("Fetching forecast from Open-Meteo: {}", uri);
            String rawJson = restTemplate.getForObject(uri, String.class);
            if (rawJson == null || rawJson.isBlank()) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Open-Meteo weather service returned an empty response.");
            }
            return objectMapper.readTree(rawJson);
        } catch (RestClientException ex) {
            log.error("Failed to fetch weather data from Open-Meteo", ex);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Live weather service is currently unreachable. Please check your connection or try again later.");
        } catch (Exception ex) {
            log.error("Error parsing weather forecast JSON", ex);
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "An error occurred while processing meteorological forecast data.");
        }
    }

    /**
     * Builds complete normalized WeatherOverviewResponse for a user's location.
     */
    public WeatherOverviewResponse getWeatherOverview(User user) {
        JsonNode root = fetchForecastData(user.getLatitude(), user.getLongitude());

        WeatherOverviewResponse response = new WeatherOverviewResponse();
        response.setCity(user.getCity());
        response.setLatitude(user.getLatitude());
        response.setLongitude(user.getLongitude());
        response.setTimezone(root.path("timezone").asText("Asia/Kolkata"));
        response.setUpdatedAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        response.setSource("Open-Meteo Global Meteorological Forecast API");

        // Parse current conditions
        JsonNode current = root.path("current");
        double temp = current.path("temperature_2m").asDouble(28.0);
        double feelsLike = current.path("apparent_temperature").asDouble(temp);
        int humidity = current.path("relative_humidity_2m").asInt(55);
        double uvIndex = current.path("uv_index").asDouble(4.0);
        double precip = current.path("precipitation").asDouble(0.0);
        double wind = current.path("wind_speed_10m").asDouble(10.0);
        int code = current.path("weather_code").asInt(0);
        int isDay = current.path("is_day").asInt(1);

        WeatherOverviewResponse.CurrentWeather cw = new WeatherOverviewResponse.CurrentWeather(
                temp, feelsLike, humidity, uvIndex, precip, wind, code, mapWeatherCode(code), isDay
        );
        response.setCurrent(cw);

        // Heat risk estimate & recommendations
        HeatRiskDto risk = recommendationService.calculateRisk(feelsLike, temp, humidity, uvIndex);
        response.setHeatRisk(risk);
        response.setRecommendations(recommendationService.generateRecommendations(
                risk, temp, feelsLike, humidity, uvIndex, precip, wind
        ));

        // Parse hourly forecast (next 24 hours)
        JsonNode hourly = root.path("hourly");
        JsonNode hTimes = hourly.path("time");
        JsonNode hTemps = hourly.path("temperature_2m");
        JsonNode hAppTemps = hourly.path("apparent_temperature");
        JsonNode hHumidities = hourly.path("relative_humidity_2m");
        JsonNode hUvs = hourly.path("uv_index");
        JsonNode hPrecipProb = hourly.path("precipitation_probability");
        JsonNode hCodes = hourly.path("weather_code");

        List<HourlyWeatherDto> hourlyList = new ArrayList<>();
        int count = Math.min(24, hTimes.size());
        for (int i = 0; i < count; i++) {
            String timeStr = hTimes.path(i).asText();
            String formattedHour = formatHourString(timeStr);
            double hTemp = hTemps.path(i).asDouble();
            double hAppTemp = hAppTemps.path(i).asDouble();
            int hHum = hHumidities.path(i).asInt();
            double hUv = hUvs.path(i).asDouble();
            int hProb = hPrecipProb.path(i).asInt();
            int hCode = hCodes.path(i).asInt();

            hourlyList.add(new HourlyWeatherDto(
                    timeStr, formattedHour, hTemp, hAppTemp, hHum, hUv, hProb, hCode, mapWeatherCode(hCode)
            ));
        }
        response.setHourly(hourlyList);

        // Parse daily forecast (7 days)
        JsonNode daily = root.path("daily");
        JsonNode dTimes = daily.path("time");
        JsonNode dMaxTemps = daily.path("temperature_2m_max");
        JsonNode dMinTemps = daily.path("temperature_2m_min");
        JsonNode dMaxAppTemps = daily.path("apparent_temperature_max");
        JsonNode dMaxUvs = daily.path("uv_index_max");
        JsonNode dSunrises = daily.path("sunrise");
        JsonNode dSunsets = daily.path("sunset");
        JsonNode dPrecipProb = daily.path("precipitation_probability_max");
        JsonNode dCodes = daily.path("weather_code");

        List<DailyForecastDto> dailyList = new ArrayList<>();
        int dayCount = dTimes.size();
        for (int i = 0; i < dayCount; i++) {
            String dateStr = dTimes.path(i).asText();
            String dayOfWeek = formatDayOfWeek(dateStr);
            double maxTemp = dMaxTemps.path(i).asDouble();
            double minTemp = dMinTemps.path(i).asDouble();
            double maxAppTemp = dMaxAppTemps.path(i).asDouble();
            double maxUv = dMaxUvs.path(i).asDouble();
            int pProb = dPrecipProb.path(i).asInt();
            String sunrise = dSunrises.path(i).asText();
            String sunset = dSunsets.path(i).asText();
            int dCode = dCodes.path(i).asInt();

            dailyList.add(new DailyForecastDto(
                    dateStr, dayOfWeek, minTemp, maxTemp, maxAppTemp, maxUv, pProb,
                    formatSunTime(sunrise), formatSunTime(sunset), dCode, mapWeatherCode(dCode)
            ));
        }
        response.setDaily(dailyList);

        return response;
    }

    public static String mapWeatherCode(int code) {
        return switch (code) {
            case 0 -> "Clear Sky";
            case 1 -> "Mainly Clear";
            case 2 -> "Partly Cloudy";
            case 3 -> "Overcast";
            case 45, 48 -> "Foggy";
            case 51, 53, 55 -> "Drizzle";
            case 56, 57 -> "Freezing Drizzle";
            case 61, 63 -> "Light to Moderate Rain";
            case 65 -> "Heavy Rain";
            case 66, 67 -> "Freezing Rain";
            case 71, 73, 75 -> "Snowfall";
            case 77 -> "Snow Grains";
            case 80, 81, 82 -> "Rain Showers";
            case 85, 86 -> "Snow Showers";
            case 95 -> "Thunderstorm";
            case 96, 99 -> "Thunderstorm with Hail";
            default -> "Fair";
        };
    }

    private String formatHourString(String isoTime) {
        try {
            LocalDateTime ldt = LocalDateTime.parse(isoTime);
            return ldt.format(DateTimeFormatter.ofPattern("h a"));
        } catch (Exception e) {
            return isoTime;
        }
    }

    private String formatDayOfWeek(String isoDate) {
        try {
            LocalDate ld = LocalDate.parse(isoDate);
            LocalDate today = LocalDate.now();
            if (ld.equals(today)) return "Today";
            if (ld.equals(today.plusDays(1))) return "Tomorrow";
            return ld.format(DateTimeFormatter.ofPattern("EEE, MMM d"));
        } catch (Exception e) {
            return isoDate;
        }
    }

    private String formatSunTime(String isoDateTime) {
        try {
            if (isoDateTime == null || isoDateTime.isBlank()) return "--:--";
            LocalDateTime ldt = LocalDateTime.parse(isoDateTime);
            return ldt.format(DateTimeFormatter.ofPattern("h:mm a"));
        } catch (Exception e) {
            return isoDateTime;
        }
    }
}
