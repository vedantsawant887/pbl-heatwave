package com.heatwave.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.heatwave.dto.DailyForecastDto;
import com.heatwave.dto.HeatRiskDto;
import com.heatwave.dto.HourlyWeatherDto;
import com.heatwave.dto.WeatherOverviewResponse;
import com.heatwave.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final int MAX_CACHE_ENTRIES = 100;
    private static final String SOURCE_FIELD = "_source";
    private static final String DEFAULT_SOURCE = "Open-Meteo Global Meteorological Forecast API";
    private static final String WEATHERAPI_SOURCE = "WeatherAPI.com Forecast API";
    private static final String FALLBACK_SOURCE = "Regional Seasonal Baseline Estimate (Live API Fallback)";

    private final RestTemplate restTemplate;
    private final RecommendationService recommendationService;
    private final ObjectMapper objectMapper;
    private final Map<String, CachedForecast> forecastCache = new ConcurrentHashMap<>();

    private record CachedForecast(JsonNode payload, Instant fetchedAt) {
        boolean isFresh() {
            return Instant.now().isBefore(fetchedAt.plus(CACHE_TTL));
        }
    }

    @Value("${weather.api.base-url:https://api.open-meteo.com/v1/forecast}")
    private String weatherApiBaseUrl;

    @Value("${weather.api.weatherapi-base-url:https://api.weatherapi.com/v1/forecast.json}")
    private String weatherApiComBaseUrl;

    @Value("${weather.api.key:}")
    private String weatherApiKey;

    public WeatherService(RestTemplate restTemplate, RecommendationService recommendationService, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.recommendationService = recommendationService;
        this.objectMapper = objectMapper;
    }

    /**
     * Fetches normalized forecast tree using:
     * 1. Fresh 10-minute cache
     * 2. Optional WeatherAPI.com (if WEATHER_API_KEY is configured)
     * 3. Open-Meteo (with transient retry)
     * 4. Stale cache fallback
     * 5. Realistic regional seasonal baseline so dashboard & planner never fail with 503
     */
    public JsonNode fetchForecastData(BigDecimal latitude, BigDecimal longitude) {
        String cacheKey = buildCacheKey(latitude, longitude);
        CachedForecast cached = forecastCache.get(cacheKey);
        if (cached != null && cached.isFresh()) {
            return cached.payload();
        }

        if (weatherApiKey != null && !weatherApiKey.isBlank()) {
            JsonNode weatherApiData = fetchFromWeatherApiCom(latitude, longitude);
            if (weatherApiData != null) {
                cacheForecast(cacheKey, weatherApiData);
                return weatherApiData;
            }
        }

        JsonNode openMeteoData = fetchFromOpenMeteo(latitude, longitude);
        if (openMeteoData != null) {
            cacheForecast(cacheKey, openMeteoData);
            return openMeteoData;
        }

        if (cached != null) {
            log.warn("All live weather providers failed for {}; serving stale cached forecast.", cacheKey);
            return cached.payload();
        }

        log.warn("All live weather providers failed for {} with no cache; serving regional seasonal baseline estimate.", cacheKey);
        return buildRegionalSeasonalFallback(latitude, longitude);
    }

    private void cacheForecast(String cacheKey, JsonNode payload) {
        if (forecastCache.size() >= MAX_CACHE_ENTRIES) {
            forecastCache.clear();
        }
        forecastCache.put(cacheKey, new CachedForecast(payload, Instant.now()));
    }

    private JsonNode fetchFromWeatherApiCom(BigDecimal latitude, BigDecimal longitude) {
        String q = latitude.toPlainString() + "," + longitude.toPlainString();
        URI uri = UriComponentsBuilder.fromUriString(weatherApiComBaseUrl)
                .queryParam("key", weatherApiKey.trim())
                .queryParam("q", q)
                .queryParam("days", 7)
                .queryParam("aqi", "no")
                .queryParam("alerts", "no")
                .build()
                .toUri();
        String safeLogTarget = weatherApiComBaseUrl + "?q=" + q + "&days=7";

        try {
            log.info("Fetching forecast from WeatherAPI.com: {}", safeLogTarget);
            String rawJson = restTemplate.getForObject(uri, String.class);
            if (rawJson == null || rawJson.isBlank()) {
                log.warn("WeatherAPI.com returned empty response for {}", safeLogTarget);
                return null;
            }
            JsonNode raw = objectMapper.readTree(rawJson);
            return normalizeWeatherApiComResponse(raw);
        } catch (RestClientException ex) {
            logUpstreamFailure("WeatherAPI.com", ex, safeLogTarget, 1, 1);
            return null;
        } catch (Exception ex) {
            log.error("Error parsing WeatherAPI.com JSON for {}: {}", safeLogTarget, ex.getMessage(), ex);
            return null;
        }
    }

    private JsonNode fetchFromOpenMeteo(BigDecimal latitude, BigDecimal longitude) {
        URI uri = UriComponentsBuilder.fromUriString(weatherApiBaseUrl)
                .queryParam("latitude", latitude)
                .queryParam("longitude", longitude)
                .queryParam("current", "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m,uv_index")
                .queryParam("hourly", "temperature_2m,apparent_temperature,relative_humidity_2m,uv_index,precipitation_probability,weather_code")
                .queryParam("daily", "temperature_2m_max,temperature_2m_min,apparent_temperature_max,uv_index_max,sunrise,sunset,precipitation_probability_max,weather_code")
                .queryParam("timezone", "auto")
                .queryParam("forecast_days", 7)
                .build()
                .toUri();

        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                log.info("Fetching forecast from Open-Meteo (attempt {}/{}): {}", attempt, maxAttempts, uri);
                String rawJson = restTemplate.getForObject(uri, String.class);
                if (rawJson == null || rawJson.isBlank()) {
                    log.warn("Open-Meteo returned empty response (attempt {}/{}) for {}", attempt, maxAttempts, uri);
                    continue;
                }
                JsonNode parsed = objectMapper.readTree(rawJson);
                if (parsed instanceof ObjectNode obj) {
                    obj.put(SOURCE_FIELD, DEFAULT_SOURCE);
                }
                return parsed;
            } catch (RestClientException ex) {
                logUpstreamFailure("Open-Meteo", ex, uri.toString(), attempt, maxAttempts);
                if (isRetryable(ex) && attempt < maxAttempts) {
                    sleepBeforeRetry();
                    continue;
                }
                return null;
            } catch (Exception ex) {
                log.error("Error parsing Open-Meteo forecast JSON from {}: {}", uri, ex.getMessage(), ex);
                return null;
            }
        }
        return null;
    }

    private JsonNode normalizeWeatherApiComResponse(JsonNode raw) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put(SOURCE_FIELD, WEATHERAPI_SOURCE);
        root.put("timezone", raw.path("location").path("tz_id").asText("Asia/Kolkata"));

        JsonNode rawCurrent = raw.path("current");
        ObjectNode current = root.putObject("current");
        current.put("temperature_2m", rawCurrent.path("temp_c").asDouble(28.0));
        current.put("apparent_temperature", rawCurrent.path("feelslike_c").asDouble(rawCurrent.path("temp_c").asDouble(28.0)));
        current.put("relative_humidity_2m", rawCurrent.path("humidity").asInt(55));
        current.put("uv_index", rawCurrent.path("uv").asDouble(4.0));
        current.put("precipitation", rawCurrent.path("precip_mm").asDouble(0.0));
        current.put("wind_speed_10m", rawCurrent.path("wind_kph").asDouble(10.0));
        current.put("is_day", rawCurrent.path("is_day").asInt(1));
        current.put("weather_code", mapWeatherApiCodeToWmo(rawCurrent.path("condition").path("code").asInt(1000)));

        ObjectNode hourly = root.putObject("hourly");
        ArrayNode hTimes = hourly.putArray("time");
        ArrayNode hTemps = hourly.putArray("temperature_2m");
        ArrayNode hAppTemps = hourly.putArray("apparent_temperature");
        ArrayNode hHumidities = hourly.putArray("relative_humidity_2m");
        ArrayNode hUvs = hourly.putArray("uv_index");
        ArrayNode hPrecipProb = hourly.putArray("precipitation_probability");
        ArrayNode hCodes = hourly.putArray("weather_code");

        ObjectNode daily = root.putObject("daily");
        ArrayNode dTimes = daily.putArray("time");
        ArrayNode dMaxTemps = daily.putArray("temperature_2m_max");
        ArrayNode dMinTemps = daily.putArray("temperature_2m_min");
        ArrayNode dMaxAppTemps = daily.putArray("apparent_temperature_max");
        ArrayNode dMaxUvs = daily.putArray("uv_index_max");
        ArrayNode dSunrises = daily.putArray("sunrise");
        ArrayNode dSunsets = daily.putArray("sunset");
        ArrayNode dPrecipProb = daily.putArray("precipitation_probability_max");
        ArrayNode dCodes = daily.putArray("weather_code");

        for (JsonNode dayNode : raw.path("forecast").path("forecastday")) {
            String dateStr = dayNode.path("date").asText();
            JsonNode daySummary = dayNode.path("day");
            JsonNode astro = dayNode.path("astro");

            double maxTemp = daySummary.path("maxtemp_c").asDouble(32.0);
            double minTemp = daySummary.path("mintemp_c").asDouble(22.0);
            double maxAppTemp = maxTemp;

            for (JsonNode hourNode : dayNode.path("hour")) {
                String rawHourTime = hourNode.path("time").asText();
                String isoHour = rawHourTime.replace(' ', 'T');
                double feelsLike = hourNode.path("feelslike_c").asDouble(hourNode.path("temp_c").asDouble());
                maxAppTemp = Math.max(maxAppTemp, feelsLike);

                hTimes.add(isoHour);
                hTemps.add(hourNode.path("temp_c").asDouble());
                hAppTemps.add(feelsLike);
                hHumidities.add(hourNode.path("humidity").asInt());
                hUvs.add(hourNode.path("uv").asDouble());
                hPrecipProb.add(hourNode.path("chance_of_rain").asInt(0));
                hCodes.add(mapWeatherApiCodeToWmo(hourNode.path("condition").path("code").asInt(1000)));
            }

            dTimes.add(dateStr);
            dMaxTemps.add(maxTemp);
            dMinTemps.add(minTemp);
            dMaxAppTemps.add(round1(maxAppTemp));
            dMaxUvs.add(daySummary.path("uv").asDouble(6.0));
            dSunrises.add(convertAstroTimeToIso(dateStr, astro.path("sunrise").asText("06:15 AM")));
            dSunsets.add(convertAstroTimeToIso(dateStr, astro.path("sunset").asText("06:15 PM")));
            dPrecipProb.add(daySummary.path("daily_chance_of_rain").asInt(0));
            dCodes.add(mapWeatherApiCodeToWmo(daySummary.path("condition").path("code").asInt(1000)));
        }

        return root;
    }

    /**
     * Generates a realistic 7-day regional seasonal weather profile when all live APIs
     * are unavailable or rate-limited on shared cloud IPs.
     */
    private JsonNode buildRegionalSeasonalFallback(BigDecimal latitude, BigDecimal longitude) {
        double lat = latitude != null ? latitude.doubleValue() : 19.0760;
        double lon = longitude != null ? longitude.doubleValue() : 72.8777;
        ZoneId zone = (lat >= 6.0 && lat <= 38.0 && lon >= 68.0 && lon <= 98.0)
                ? ZoneId.of("Asia/Kolkata")
                : ZoneId.of("UTC");

        ZonedDateTime now = ZonedDateTime.now(zone);
        int month = now.getMonthValue();
        int currentHour = now.getHour();

        // Seasonal baseline temperature (deg C) and humidity (%) by month & latitude
        double seasonalPeak = switch (month) {
            case 4, 5, 6 -> 37.5; // Peak summer
            case 3, 7, 8, 9 -> 32.0; // Pre-monsoon / monsoon
            case 10, 11 -> 31.0; // Post-monsoon
            default -> 28.0; // Winter (Dec-Feb)
        };
        // Northern inland cities have cooler winters and hotter summers than coastal south
        boolean isCoastal = (lon < 74.0 && lat < 21.0) || (lon > 79.5 && lat < 24.0);
        if (!isCoastal) {
            if (month == 12 || month == 1 || month == 2) {
                seasonalPeak -= 3.5;
            } else if (month >= 4 && month <= 6) {
                seasonalPeak += 2.5;
            }
        }
        double diurnalSwing = isCoastal ? 6.5 : 10.5;
        int baseHumidity = (month >= 7 && month <= 9) ? 76 : (isCoastal ? 66 : 42);
        int basePrecipProb = (month >= 6 && month <= 9) ? 45 : 10;
        double maxDailyUv = (month >= 3 && month <= 6) ? 9.5 : 7.0;

        ObjectNode root = objectMapper.createObjectNode();
        root.put(SOURCE_FIELD, FALLBACK_SOURCE);
        root.put("timezone", zone.getId());

        ObjectNode hourly = root.putObject("hourly");
        ArrayNode hTimes = hourly.putArray("time");
        ArrayNode hTemps = hourly.putArray("temperature_2m");
        ArrayNode hAppTemps = hourly.putArray("apparent_temperature");
        ArrayNode hHumidities = hourly.putArray("relative_humidity_2m");
        ArrayNode hUvs = hourly.putArray("uv_index");
        ArrayNode hPrecipProb = hourly.putArray("precipitation_probability");
        ArrayNode hCodes = hourly.putArray("weather_code");

        ObjectNode daily = root.putObject("daily");
        ArrayNode dTimes = daily.putArray("time");
        ArrayNode dMaxTemps = daily.putArray("temperature_2m_max");
        ArrayNode dMinTemps = daily.putArray("temperature_2m_min");
        ArrayNode dMaxAppTemps = daily.putArray("apparent_temperature_max");
        ArrayNode dMaxUvs = daily.putArray("uv_index_max");
        ArrayNode dSunrises = daily.putArray("sunrise");
        ArrayNode dSunsets = daily.putArray("sunset");
        ArrayNode dPrecipProb = daily.putArray("precipitation_probability_max");
        ArrayNode dCodes = daily.putArray("weather_code");

        double curTemp = seasonalPeak - 3.0;
        double curAppTemp = curTemp + 1.5;
        int curHumidity = baseHumidity;
        double curUv = 0.0;
        int curCode = 1;

        for (int day = 0; day < 7; day++) {
            LocalDate date = now.toLocalDate().plusDays(day);
            double dayOffset = Math.sin((day + (lat % 3)) * 0.9) * 1.2;
            double dayMax = round1(seasonalPeak + dayOffset);
            double dayMin = round1(dayMax - diurnalSwing);
            double dayMaxApp = round1(dayMax + (baseHumidity > 60 ? 3.2 : 1.4));
            double dayUv = round1(Math.max(5.0, maxDailyUv - (day % 2 == 1 ? 0.5 : 0.0)));
            int dayCode = basePrecipProb >= 40 ? 3 : 1;

            dTimes.add(date.toString());
            dMaxTemps.add(dayMax);
            dMinTemps.add(dayMin);
            dMaxAppTemps.add(dayMaxApp);
            dMaxUvs.add(dayUv);
            dSunrises.add(date + "T06:20");
            dSunsets.add(date + "T18:15");
            dPrecipProb.add(basePrecipProb);
            dCodes.add(dayCode);

            for (int hour = 0; hour < 24; hour++) {
                // Coolest at 05:00, warmest at 14:00
                double phase = Math.cos(((hour - 14.5) / 24.0) * 2.0 * Math.PI);
                double normalized = (phase + 1.0) / 2.0;
                double temp = round1(dayMin + normalized * (dayMax - dayMin));
                int hum = (int) Math.clamp(Math.round(baseHumidity + (1.0 - normalized) * 18.0), 20, 95);
                double appTemp = round1(temp + (hum > 60 ? (hum - 55) * 0.09 : 0.4));
                double uv = (hour >= 7 && hour <= 17)
                        ? round1(dayUv * Math.sin(((hour - 6.0) / 12.0) * Math.PI))
                        : 0.0;
                int wCode = (basePrecipProb >= 40 && hour >= 14 && hour <= 18) ? 61 : (uv > 5.0 ? 0 : 1);

                hTimes.add(String.format(Locale.US, "%sT%02d:00", date, hour));
                hTemps.add(temp);
                hAppTemps.add(appTemp);
                hHumidities.add(hum);
                hUvs.add(uv);
                hPrecipProb.add(basePrecipProb);
                hCodes.add(wCode);

                if (day == 0 && hour == currentHour) {
                    curTemp = temp;
                    curAppTemp = appTemp;
                    curHumidity = hum;
                    curUv = uv;
                    curCode = wCode;
                }
            }
        }

        ObjectNode current = root.putObject("current");
        current.put("temperature_2m", curTemp);
        current.put("apparent_temperature", curAppTemp);
        current.put("relative_humidity_2m", curHumidity);
        current.put("uv_index", curUv);
        current.put("precipitation", 0.0);
        current.put("wind_speed_10m", isCoastal ? 14.5 : 9.5);
        current.put("is_day", (currentHour >= 6 && currentHour < 19) ? 1 : 0);
        current.put("weather_code", curCode);

        return root;
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static String convertAstroTimeToIso(String dateStr, String astroTime) {
        try {
            DateTimeFormatter parser = DateTimeFormatter.ofPattern("hh:mm a", Locale.US);
            LocalTime parsed = LocalTime.parse(astroTime.trim().toUpperCase(Locale.US), parser);
            return dateStr + "T" + parsed.format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception ex) {
            return dateStr + "T06:15";
        }
    }

    private static int mapWeatherApiCodeToWmo(int code) {
        return switch (code) {
            case 1000 -> 0;
            case 1003 -> 2;
            case 1006, 1009 -> 3;
            case 1030, 1135, 1147 -> 45;
            case 1063, 1150, 1153 -> 51;
            case 1180, 1183, 1186, 1189, 1240 -> 61;
            case 1192, 1195, 1243, 1246 -> 65;
            case 1087, 1273, 1276 -> 95;
            case 1279, 1282 -> 96;
            default -> 1;
        };
    }

    private static boolean isRetryable(RestClientException ex) {
        if (ex instanceof ResourceAccessException) {
            return true;
        }
        if (ex instanceof RestClientResponseException respEx) {
            return respEx.getStatusCode().is5xxServerError();
        }
        return false;
    }

    private void logUpstreamFailure(String provider, RestClientException ex, String target, int attempt, int maxAttempts) {
        if (ex instanceof RestClientResponseException respEx) {
            log.error("{} HTTP error (attempt {}/{}) for {}: status={} body={}",
                    provider, attempt, maxAttempts, target, respEx.getStatusCode(), respEx.getResponseBodyAsString(), respEx);
        } else if (ex instanceof ResourceAccessException accessEx) {
            Throwable rootCause = accessEx.getMostSpecificCause();
            log.error("{} connection/timeout error (attempt {}/{}) for {}: {} - {}",
                    provider, attempt, maxAttempts, target, rootCause.getClass().getSimpleName(), rootCause.getMessage(), accessEx);
        } else {
            log.error("Failed to fetch weather data from {} (attempt {}/{}) for {}: {} - {}",
                    provider, attempt, maxAttempts, target, ex.getClass().getSimpleName(), ex.getMessage(), ex);
        }
    }

    private static String buildCacheKey(BigDecimal latitude, BigDecimal longitude) {
        return latitude.stripTrailingZeros().toPlainString() + "," + longitude.stripTrailingZeros().toPlainString();
    }

    private static void sleepBeforeRetry() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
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
        response.setSource(root.path(SOURCE_FIELD).asText(DEFAULT_SOURCE));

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
