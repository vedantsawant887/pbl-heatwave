package com.heatwave.service;

import com.heatwave.dto.HeatRiskDto;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class RecommendationService {

    public static final String ADVISORY_NOTICE =
            "Advisory: This is a system-generated rule-based estimate based on forecast variables for planning purposes only and is not an official IMD warning.";

    public static final String LEVEL_LOW = "Low";
    public static final String LEVEL_MODERATE = "Moderate";
    public static final String LEVEL_HIGH = "High";
    public static final String LEVEL_VERY_HIGH = "Very High";

    public static final String COLOR_LOW = "#10b981";       // Emerald green
    public static final String COLOR_MODERATE = "#f59e0b";  // Amber
    public static final String COLOR_HIGH = "#ea580c";      // Orange
    public static final String COLOR_VERY_HIGH = "#dc2626";  // Red

    /**
     * Calculates transparent, rule-based heat risk score (0-100) and band.
     */
    public HeatRiskDto calculateRisk(double apparentTemperature, double airTemperature,
                                     int relativeHumidity, double uvIndex) {
        double effectiveTemp = Math.max(apparentTemperature, airTemperature);
        double rawScore = 0.0;

        // 1. Base score derived from temperature & apparent temperature
        if (effectiveTemp <= 22.0) {
            rawScore = Math.max(0.0, effectiveTemp * 0.8);
        } else if (effectiveTemp <= 28.0) {
            rawScore = 18.0 + (effectiveTemp - 22.0) * 2.0; // 18 - 30
        } else if (effectiveTemp <= 34.0) {
            rawScore = 30.0 + (effectiveTemp - 28.0) * 3.5; // 30 - 51
        } else if (effectiveTemp <= 40.0) {
            rawScore = 51.0 + (effectiveTemp - 34.0) * 4.0; // 51 - 75
        } else if (effectiveTemp <= 45.0) {
            rawScore = 75.0 + (effectiveTemp - 40.0) * 3.8; // 75 - 94
        } else {
            rawScore = 94.0 + (effectiveTemp - 45.0) * 1.5;
        }

        // 2. Humidity impact on heat dissipation
        if (relativeHumidity > 70 && effectiveTemp > 28.0) {
            rawScore += ((relativeHumidity - 70) / 30.0) * 5.0;
        } else if (relativeHumidity < 25 && effectiveTemp > 38.0) {
            rawScore += 2.0; // dry heat dehydration factor
        }

        // 3. Solar radiation / UV impact
        if (uvIndex >= 8.0) {
            rawScore += 4.0;
        } else if (uvIndex >= 6.0) {
            rawScore += 2.0;
        }

        int score = (int) Math.round(Math.clamp(rawScore, 0.0, 100.0));

        String level;
        String color;
        String description;

        if (score < 30) {
            level = LEVEL_LOW;
            color = COLOR_LOW;
            description = "Minimal heat stress expected under regular outdoor exposure.";
        } else if (score < 55) {
            level = LEVEL_MODERATE;
            color = COLOR_MODERATE;
            description = "Moderate heat stress possible during prolonged outdoor activity.";
        } else if (score < 80) {
            level = LEVEL_HIGH;
            color = COLOR_HIGH;
            description = "Significant heat risk. High likelihood of fatigue and heat cramps with prolonged exertion.";
        } else {
            level = LEVEL_VERY_HIGH;
            color = COLOR_VERY_HIGH;
            description = "Severe heat danger. High risk of heat exhaustion and heat stroke during physical activity.";
        }

        return new HeatRiskDto(score, level, color, description, ADVISORY_NOTICE);
    }

    /**
     * Generates personalized, condition-aware safety recommendations.
     */
    public List<String> generateRecommendations(HeatRiskDto risk, double temperature,
                                                double apparentTemperature, int relativeHumidity,
                                                double uvIndex, double precipitation, double windSpeed) {
        List<String> list = new ArrayList<>();

        // Hydration recommendations
        if (risk.getScore() >= 55) {
            list.add("Hydration: Drink at least 3 to 4 liters of cool water throughout the day. Do not wait until you feel thirsty.");
        } else if (risk.getScore() >= 30) {
            list.add("Hydration: Keep a reusable water bottle handy and maintain regular fluid intake.");
        } else {
            list.add("Hydration: Maintain adequate hydration with periodic water intake.");
        }

        // Activity and shade recommendations
        if (risk.getScore() >= 80) {
            list.add("Activity: Restrict outdoor physical activity between 11:00 AM and 4:30 PM. Remain in cool, shaded or air-conditioned environments.");
        } else if (risk.getScore() >= 55) {
            list.add("Activity: Reschedule strenuous outdoor sports or work to early morning (before 8:30 AM) or after 5:30 PM.");
        } else if (risk.getScore() >= 30) {
            list.add("Activity: Pace yourself during outdoor tasks and take regular rest pauses in shaded spots.");
        } else {
            list.add("Activity: Weather conditions are generally favorable for outdoor routines; maintain normal precautions.");
        }

        // Sun & UV protection
        if (uvIndex >= 8.0) {
            list.add("Sun Protection: Very High UV index (" + String.format("%.1f", uvIndex) + "). Apply broad-spectrum SPF 30+ sunscreen, wear UV-blocking sunglasses and a wide-brimmed hat.");
        } else if (uvIndex >= 5.0) {
            list.add("Sun Protection: Moderate to High UV levels. Consider sun protection if spending more than 20 minutes in direct sunlight.");
        }

        // Clothing advice
        if (temperature >= 30.0 || risk.getScore() >= 30) {
            list.add("Clothing: Wear lightweight, loose-fitting, light-colored cotton clothing to support natural perspiration and body cooling.");
        }

        // Humidity and ventilation
        if (relativeHumidity > 70 && temperature > 28.0) {
            list.add("Ventilation: High humidity (" + relativeHumidity + "%) limits sweat evaporation. Ensure indoor spaces have active air circulation or fans.");
        }

        // Weather specifics (rain/wind)
        if (precipitation > 0.5) {
            list.add("Precipitation Alert: Rainfall is expected today. Watch for wet walking surfaces and carry protective rain gear.");
        }
        if (windSpeed > 25.0) {
            list.add("Wind Note: Gusty winds (" + String.format("%.1f", windSpeed) + " km/h) may accelerate dehydration; keep fluids close at hand.");
        }

        // Vulnerable populations
        if (risk.getScore() >= 55) {
            list.add("Vulnerable Groups: Monitor elderly family members, young children and pets closely. Never leave anyone in a parked vehicle.");
        }

        return list;
    }
}
