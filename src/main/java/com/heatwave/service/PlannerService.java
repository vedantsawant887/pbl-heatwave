package com.heatwave.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.heatwave.dto.PlannerEntryRequest;
import com.heatwave.dto.PlannerEntryResponse;
import com.heatwave.dto.PlannerSuggestionDto;
import com.heatwave.exception.BadRequestException;
import com.heatwave.exception.ResourceNotFoundException;
import com.heatwave.model.PlannerEntry;
import com.heatwave.model.User;
import com.heatwave.repository.PlannerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class PlannerService {

    public static final Set<String> SUPPORTED_ACTIVITIES = Set.of(
            "Walking", "Running", "Cycling", "Outdoor sports", "Outdoor work", "Commuting"
    );

    private final PlannerRepository plannerRepository;
    private final WeatherService weatherService;

    public PlannerService(PlannerRepository plannerRepository, WeatherService weatherService) {
        this.plannerRepository = plannerRepository;
        this.weatherService = weatherService;
    }

    public List<PlannerSuggestionDto> getSuggestions(User user, LocalDate date, String activity, int durationHours) {
        // Validate activity
        String matchedActivity = SUPPORTED_ACTIVITIES.stream()
                .filter(a -> a.equalsIgnoreCase(activity.trim()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "Unsupported activity '" + activity + "'. Supported: " + String.join(", ", SUPPORTED_ACTIVITIES)
                ));

        // Validate duration
        if (durationHours < 1 || durationHours > 3) {
            throw new BadRequestException("Duration must be 1, 2, or 3 hours.");
        }

        // Fetch forecast from Open-Meteo
        JsonNode root = weatherService.fetchForecastData(user.getLatitude(), user.getLongitude());
        JsonNode hourly = root.path("hourly");
        JsonNode times = hourly.path("time");
        JsonNode temps = hourly.path("temperature_2m");
        JsonNode appTemps = hourly.path("apparent_temperature");
        JsonNode uvs = hourly.path("uv_index");
        JsonNode precipProbs = hourly.path("precipitation_probability");
        JsonNode codes = hourly.path("weather_code");

        if (times.isEmpty() || times.size() == 0) {
            throw new BadRequestException("No forecast timeline available for the selected location.");
        }

        // Filter hours matching requested date
        String targetDateStr = date.toString();
        List<Integer> targetHourIndices = new ArrayList<>();
        for (int i = 0; i < times.size(); i++) {
            String timeStr = times.path(i).asText();
            if (timeStr.startsWith(targetDateStr)) {
                targetHourIndices.add(i);
            }
        }

        if (targetHourIndices.isEmpty()) {
            throw new BadRequestException("Selected date " + date + " is outside the available 7-day forecast window.");
        }

        // Candidate contiguous windows between sensible hours (05:00 to 22:00)
        List<CandidateWindow> candidates = new ArrayList<>();
        int availableHours = targetHourIndices.size();

        for (int i = 0; i <= availableHours - durationHours; i++) {
            int startIdx = targetHourIndices.get(i);
            String startTimeStr = times.path(startIdx).asText();
            int hourOfDay = Integer.parseInt(startTimeStr.substring(11, 13));

            // Strictly evaluate sensible daytime / evening hours (05:00 to 21:00)
            if (hourOfDay < 5 || (hourOfDay + durationHours) > 22) {
                continue;
            }

            double sumTemp = 0.0;
            double sumAppTemp = 0.0;
            double maxUv = 0.0;
            int sumPrecipProb = 0;
            int maxCode = 0;

            for (int d = 0; d < durationHours; d++) {
                int curIdx = targetHourIndices.get(i + d);
                sumTemp += temps.path(curIdx).asDouble(28.0);
                sumAppTemp += appTemps.path(curIdx).asDouble(28.0);
                maxUv = Math.max(maxUv, uvs.path(curIdx).asDouble(0.0));
                sumPrecipProb += precipProbs.path(curIdx).asInt(0);
                maxCode = Math.max(maxCode, codes.path(curIdx).asInt(0));
            }

            double avgTemp = Math.round((sumTemp / durationHours) * 10.0) / 10.0;
            double avgAppTemp = Math.round((sumAppTemp / durationHours) * 10.0) / 10.0;
            int avgPrecipProb = sumPrecipProb / durationHours;

            int score = scoreWindow(matchedActivity, avgTemp, avgAppTemp, maxUv, avgPrecipProb, maxCode, hourOfDay);

            LocalTime startTime = LocalTime.of(hourOfDay, 0);
            LocalTime endTime = startTime.plusHours(durationHours);

            candidates.add(new CandidateWindow(
                    startTime, endTime, score, avgTemp, avgAppTemp, maxUv, avgPrecipProb, maxCode, hourOfDay
            ));
        }

        // Sort candidates descending by quality score
        candidates.sort(Comparator.comparingInt(CandidateWindow::score).reversed());

        // Select up to 3 non-overlapping or clearly distinct time windows
        List<CandidateWindow> selected = new ArrayList<>();
        for (CandidateWindow cand : candidates) {
            boolean overlaps = false;
            for (CandidateWindow sel : selected) {
                // If windows overlap significantly, skip to maintain distinguishable alternatives
                if (Math.abs(cand.hourOfDay() - sel.hourOfDay()) < durationHours) {
                    overlaps = true;
                    break;
                }
            }
            if (!overlaps) {
                selected.add(cand);
            }
            if (selected.size() == 3) {
                break;
            }
        }

        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("h:mm a");
        List<PlannerSuggestionDto> suggestions = new ArrayList<>();

        for (CandidateWindow win : selected) {
            String label = determineQualityLabel(win.score());
            String explanation = buildExplanation(matchedActivity, win, label);
            String formattedWindow = win.startTime().format(timeFmt) + " – " + win.endTime().format(timeFmt);

            suggestions.add(new PlannerSuggestionDto(
                    win.startTime(),
                    win.endTime(),
                    formattedWindow,
                    win.score(),
                    label,
                    win.avgTemp(),
                    win.avgAppTemp(),
                    win.maxUv(),
                    win.avgPrecipProb(),
                    win.maxCode(),
                    WeatherService.mapWeatherCode(win.maxCode()),
                    explanation
            ));
        }

        return suggestions;
    }

    private int scoreWindow(String activity, double avgTemp, double avgAppTemp,
                            double maxUv, int precipProb, int weatherCode, int hourOfDay) {
        double score = 100.0;

        // Exertion category: High (Running, Outdoor sports, Outdoor work), Moderate (Cycling), Light (Walking, Commuting)
        boolean isHighExertion = activity.equals("Running") || activity.equals("Outdoor sports") || activity.equals("Outdoor work");
        boolean isModerateExertion = activity.equals("Cycling");

        // Temperature and Heat-Stress Deductions
        if (isHighExertion) {
            if (avgAppTemp > 24.0) {
                score -= (avgAppTemp - 24.0) * 3.8;
            }
            if (avgAppTemp > 35.0) {
                score -= 20.0; // Severe high exertion thermal penalty
            }
        } else if (isModerateExertion) {
            if (avgAppTemp > 26.0) {
                score -= (avgAppTemp - 26.0) * 3.0;
            }
        } else {
            // Walking / Commuting
            if (avgAppTemp > 28.0) {
                score -= (avgAppTemp - 28.0) * 2.2;
            }
        }

        // UV Index Deductions
        if (maxUv >= 8.0) {
            score -= isHighExertion ? 22.0 : 16.0;
        } else if (maxUv >= 5.0) {
            score -= isHighExertion ? 12.0 : 8.0;
        } else if (maxUv >= 3.0) {
            score -= 4.0;
        }

        // Precipitation Probability Deductions
        if (precipProb >= 60) {
            score -= 30.0;
        } else if (precipProb >= 30) {
            score -= 12.0;
        }

        // Rain/Storm WMO Codes
        if (weatherCode >= 61 && weatherCode <= 65) {
            score -= 35.0; // Rain
        } else if (weatherCode >= 80 && weatherCode <= 82) {
            score -= 25.0; // Showers
        } else if (weatherCode >= 95) {
            score -= 45.0; // Thunderstorm
        }

        // Time-of-day bonuses
        if (hourOfDay >= 6 && hourOfDay <= 8) {
            score += 5.0; // Prime morning window
        } else if (hourOfDay >= 17 && hourOfDay <= 19) {
            score += 4.0; // Twilight cooling
        } else if (hourOfDay >= 11 && hourOfDay <= 15) {
            score -= 14.0; // Midday solar apex penalty
        }

        return (int) Math.round(Math.clamp(score, 15.0, 100.0));
    }

    private String determineQualityLabel(int score) {
        if (score >= 82) return "Optimal Window";
        if (score >= 68) return "Good Conditions";
        if (score >= 50) return "Acceptable";
        return "Caution Advised";
    }

    private String buildExplanation(String activity, CandidateWindow win, String label) {
        StringBuilder sb = new StringBuilder();
        if (win.hourOfDay() < 10) {
            sb.append("Early morning slot with cooler air (").append(win.avgTemp()).append("°C) ");
            if (win.maxUv() <= 3.0) {
                sb.append("and minimal UV exposure (").append(win.maxUv()).append("), ");
            }
            sb.append("ideal for ").append(activity.toLowerCase()).append(" before solar heat peaks.");
        } else if (win.hourOfDay() >= 16) {
            sb.append("Late afternoon/evening slot with descending solar radiation and lower UV (")
                    .append(win.maxUv()).append("), suitable for ").append(activity.toLowerCase()).append(".");
        } else {
            sb.append("Midday window with ").append(win.avgTemp()).append("°C (feels like ")
                    .append(win.avgAppTemp()).append("°C) and UV ").append(win.maxUv()).append(". ");
            if (win.score() < 55) {
                sb.append("Thermal stress is elevated; carry sufficient water and take shaded breathers.");
            } else {
                sb.append("Fair conditions; hydrate continuously.");
            }
        }

        if (win.avgPrecipProb() >= 40) {
            sb.append(" Note: ").append(win.avgPrecipProb()).append("% chance of precipitation; carry rain protection.");
        }
        return sb.toString();
    }

    private record CandidateWindow(
            LocalTime startTime,
            LocalTime endTime,
            int score,
            double avgTemp,
            double avgAppTemp,
            double maxUv,
            int avgPrecipProb,
            int maxCode,
            int hourOfDay
    ) {}

    // Database-backed saved plans
    public List<PlannerEntryResponse> getUserPlans(Long userId) {
        return plannerRepository.findByUserId(userId).stream()
                .map(PlannerEntryResponse::fromEntity)
                .toList();
    }

    @Transactional
    public PlannerEntryResponse createPlan(Long userId, PlannerEntryRequest request) {
        // Validate activity
        String matchedActivity = SUPPORTED_ACTIVITIES.stream()
                .filter(a -> a.equalsIgnoreCase(request.getActivity().trim()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Unsupported activity: " + request.getActivity()));

        PlannerEntry entry = new PlannerEntry();
        entry.setUserId(userId);
        entry.setActivity(matchedActivity);
        entry.setPlanDate(request.getPlanDate());
        entry.setStartTime(request.getStartTime());
        entry.setDurationHours(request.getDurationHours());
        entry.setCity(request.getCity().trim());
        entry.setLatitude(request.getLatitude());
        entry.setLongitude(request.getLongitude());

        PlannerEntry created = plannerRepository.create(entry);
        return PlannerEntryResponse.fromEntity(created);
    }

    @Transactional
    public void deletePlan(Long planId, Long userId) {
        // Enforce user ownership
        boolean deleted = plannerRepository.deleteByIdAndUserId(planId, userId);
        if (!deleted) {
            throw new ResourceNotFoundException("Planner entry not found or you do not have permission to delete it.");
        }
    }
}
