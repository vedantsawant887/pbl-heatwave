package com.heatwave.dto;

public class HeatRiskDto {
    private int score;
    private String level;
    private String color;
    private String description;
    private String advisory;

    public HeatRiskDto() {
    }

    public HeatRiskDto(int score, String level, String color, String description, String advisory) {
        this.score = score;
        this.level = level;
        this.color = color;
        this.description = description;
        this.advisory = advisory;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAdvisory() {
        return advisory;
    }

    public void setAdvisory(String advisory) {
        this.advisory = advisory;
    }
}
