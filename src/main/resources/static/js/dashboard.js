/**
 * Live Weather Dashboard & Heat Risk Visualizer
 * Heatwave Safety Information System
 */

document.addEventListener("DOMContentLoaded", async () => {
    utils.setupLogoutButton();
    utils.setupMobileMenu();

    // Check session
    let currentUser = null;
    try {
        const me = await api.get("/api/auth/me");
        if (!me || !me.authenticated) {
            window.location.replace("login.html");
            return;
        }
        currentUser = me.user;
        renderUserHeader(currentUser);
    } catch (e) {
        window.location.replace("login.html");
        return;
    }

    // Set current date in navbar
    const now = new Date();
    const dateOptions = { weekday: "short", month: "short", day: "numeric", year: "numeric" };
    document.getElementById("navDateDisplay").textContent = now.toLocaleDateString("en-US", dateOptions);

    // Load weather overview
    await loadWeatherOverview();
});

function renderUserHeader(user) {
    if (!user) return;
    document.getElementById("sidebarUserName").textContent = user.fullName;
    document.getElementById("sidebarUserCity").textContent = user.city;
    document.getElementById("navCityBadge").textContent = user.city;
}

let tempChartInstance = null;
let humidityUvChartInstance = null;

async function loadWeatherOverview() {
    const loadingState = document.getElementById("dashboardLoadingState");
    const content = document.getElementById("dashboardContent");
    const alertContainer = document.getElementById("dashboardAlertContainer");

    loadingState.style.display = "flex";
    content.style.display = "none";
    utils.clearAlert("dashboardAlertContainer");

    try {
        const res = await api.get("/api/weather/overview");
        if (!res || !res.success || !res.data) {
            throw new Error(res?.message || "Failed to retrieve weather overview.");
        }

        const data = res.data;
        renderCurrentWeather(data);
        renderHeatRisk(data.heatRisk);
        renderMetrics(data.current);
        renderCharts(data.hourly);
        renderForecastStrip(data.daily);
        renderRecommendations(data.recommendations);

        if (data.source) {
            document.getElementById("lblSource").textContent = data.source;
        }

        loadingState.style.display = "none";
        content.style.display = "block";
    } catch (err) {
        loadingState.style.display = "none";
        alertContainer.innerHTML = `
            <div class="alert alert-danger" style="display: flex; justify-content: space-between; align-items: center;">
                <div>
                    <strong>Unable to load weather forecast:</strong>
                    <span>${err.message || "The meteorological data service is unreachable."}</span>
                </div>
                <button id="btnRetryWeather" class="btn btn-secondary btn-sm" style="margin-left: 1rem;">Retry</button>
            </div>
        `;
        document.getElementById("btnRetryWeather")?.addEventListener("click", loadWeatherOverview);
    }
}

function renderCurrentWeather(data) {
    const cur = data.current;
    document.getElementById("cwCityName").textContent = data.city;
    document.getElementById("cwCoordinates").textContent = `${data.latitude}, ${data.longitude}`;
    document.getElementById("cwTemp").textContent = `${Math.round(cur.temperature)}°C`;
    document.getElementById("cwCondition").textContent = cur.weatherDescription;
    document.getElementById("cwFeelsLike").textContent = `Feels like: ${Math.round(cur.apparentTemperature)}°C`;
    document.getElementById("cwUpdatedAt").textContent = data.updatedAt;
    document.getElementById("cwTimezone").textContent = data.timezone;
}

function renderHeatRisk(risk) {
    if (!risk) return;

    const scoreVal = document.getElementById("riskScoreValue");
    const bandPill = document.getElementById("riskBandPill");
    const progressFill = document.getElementById("riskProgressFill");
    const desc = document.getElementById("riskDescription");

    scoreVal.textContent = risk.score;
    bandPill.textContent = risk.level + " Heat Risk";
    desc.textContent = risk.description;

    // Set colors according to level
    let bgPill = "#ecfdf5";
    let textPill = "#065f46";
    let borderPill = "#a7f3d0";
    let barColor = risk.color || "#10b981";

    if (risk.level === "Moderate") {
        bgPill = "#fffbeb";
        textPill = "#92400e";
        borderPill = "#fde68a";
    } else if (risk.level === "High") {
        bgPill = "#fff7ed";
        textPill = "#9a3412";
        borderPill = "#fed7aa";
    } else if (risk.level === "Very High") {
        bgPill = "#fef2f2";
        textPill = "#991b1b";
        borderPill = "#fecaca";
    }

    bandPill.style.backgroundColor = bgPill;
    bandPill.style.color = textPill;
    bandPill.style.border = `1px solid ${borderPill}`;

    progressFill.style.width = `${Math.min(100, Math.max(0, risk.score))}%`;
    progressFill.style.backgroundColor = barColor;
    scoreVal.style.color = barColor;
}

function renderMetrics(cur) {
    document.getElementById("metricHumidity").textContent = `${cur.relativeHumidity}%`;
    document.getElementById("metricUv").textContent = cur.uvIndex.toFixed(1);
    document.getElementById("metricWind").textContent = `${cur.windSpeed.toFixed(1)} km/h`;
    document.getElementById("metricPrecip").textContent = `${cur.precipitation.toFixed(1)} mm`;

    // UV indicator label
    const uvLabel = document.getElementById("metricUvLabel");
    if (cur.uvIndex >= 8.0) {
        uvLabel.textContent = "Very High solar UV intensity";
        uvLabel.style.color = "#dc2626";
    } else if (cur.uvIndex >= 6.0) {
        uvLabel.textContent = "High solar UV intensity";
        uvLabel.style.color = "#ea580c";
    } else if (cur.uvIndex >= 3.0) {
        uvLabel.textContent = "Moderate solar UV intensity";
        uvLabel.style.color = "#d97706";
    } else {
        uvLabel.textContent = "Low solar UV exposure";
        uvLabel.style.color = "#64748b";
    }
}

function renderCharts(hourly) {
    if (!window.Chart) {
        console.warn("Chart.js failed to load from CDN. Fallback active.");
        return;
    }

    const labels = hourly.map(h => h.formattedHour);
    const temps = hourly.map(h => h.temperature);
    const feelsLike = hourly.map(h => h.apparentTemperature);
    const humidities = hourly.map(h => h.relativeHumidity);
    const uvs = hourly.map(h => h.uvIndex);

    // 1. Temperature & Feels Like Line Chart
    const ctxTemp = document.getElementById("tempChart")?.getContext("2d");
    if (ctxTemp) {
        if (tempChartInstance) tempChartInstance.destroy();
        tempChartInstance = new Chart(ctxTemp, {
            type: "line",
            data: {
                labels,
                datasets: [
                    {
                        label: "Air Temperature (°C)",
                        data: temps,
                        borderColor: "#2563eb",
                        backgroundColor: "rgba(37, 99, 235, 0.08)",
                        tension: 0.35,
                        fill: true,
                        pointRadius: 2,
                        pointHoverRadius: 5
                    },
                    {
                        label: "Feels Like (°C)",
                        data: feelsLike,
                        borderColor: "#ea580c",
                        borderDash: [4, 4],
                        tension: 0.35,
                        fill: false,
                        pointRadius: 2,
                        pointHoverRadius: 5
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { position: "top", labels: { boxWidth: 12, font: { size: 12 } } },
                    tooltip: { mode: "index", intersect: false }
                },
                scales: {
                    y: {
                        ticks: { callback: v => v + "°C" },
                        grid: { color: "rgba(0,0,0,0.05)" }
                    },
                    x: {
                        grid: { display: false },
                        ticks: { maxTicksLimit: 12 }
                    }
                }
            }
        });
    }

    // 2. Humidity & UV Index Chart
    const ctxHumUv = document.getElementById("humidityUvChart")?.getContext("2d");
    if (ctxHumUv) {
        if (humidityUvChartInstance) humidityUvChartInstance.destroy();
        humidityUvChartInstance = new Chart(ctxHumUv, {
            type: "line",
            data: {
                labels,
                datasets: [
                    {
                        label: "Relative Humidity (%)",
                        data: humidities,
                        borderColor: "#0284c7",
                        backgroundColor: "rgba(2, 132, 199, 0.1)",
                        tension: 0.3,
                        yAxisID: "yHumidity",
                        pointRadius: 2
                    },
                    {
                        label: "UV Index",
                        data: uvs,
                        borderColor: "#f59e0b",
                        backgroundColor: "rgba(245, 158, 11, 0.1)",
                        tension: 0.3,
                        yAxisID: "yUv",
                        pointRadius: 2
                    }
                ]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: { position: "top", labels: { boxWidth: 12, font: { size: 12 } } },
                    tooltip: { mode: "index", intersect: false }
                },
                scales: {
                    yHumidity: {
                        type: "linear",
                        position: "left",
                        min: 0,
                        max: 100,
                        ticks: { callback: v => v + "%" },
                        grid: { color: "rgba(0,0,0,0.05)" }
                    },
                    yUv: {
                        type: "linear",
                        position: "right",
                        min: 0,
                        max: 12,
                        ticks: { callback: v => v },
                        grid: { drawOnChartArea: false }
                    },
                    x: {
                        grid: { display: false },
                        ticks: { maxTicksLimit: 12 }
                    }
                }
            }
        });
    }
}

function renderForecastStrip(daily) {
    const container = document.getElementById("forecastDaysGrid");
    if (!container || !daily) return;

    container.innerHTML = "";
    daily.forEach(day => {
        const card = document.createElement("div");
        card.className = "forecast-day-card";
        card.innerHTML = `
            <div class="forecast-day-title">${day.dayOfWeek}</div>
            <div class="forecast-day-date">${day.date.substring(5)}</div>
            <div class="forecast-icon-wrap">${getWeatherIconSvg(day.weatherCode)}</div>
            <div class="forecast-temps">
                <span class="forecast-temp-max">${Math.round(day.maxTemp)}°</span>
                <span class="forecast-temp-min">${Math.round(day.minTemp)}°</span>
            </div>
            <div class="forecast-meta">${day.weatherDescription}</div>
            <div class="forecast-meta" style="color: ${day.precipitationProbabilityMax > 30 ? '#2563eb' : 'var(--text-muted)'};">
                Rain: ${day.precipitationProbabilityMax}%
            </div>
        `;
        container.appendChild(card);
    });
}

function renderRecommendations(recommendations) {
    const container = document.getElementById("recommendationsList");
    if (!container || !recommendations) return;

    container.innerHTML = "";
    recommendations.forEach(text => {
        const item = document.createElement("div");
        item.className = "recommendation-item";
        item.innerHTML = `
            <svg class="recommendation-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"></path>
            </svg>
            <div>${escapeHtml(text)}</div>
        `;
        container.appendChild(item);
    });
}

function getWeatherIconSvg(code) {
    if (code === 0) {
        // Sun
        return `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#f59e0b" stroke-width="2"><circle cx="12" cy="12" r="5"></circle><line x1="12" y1="1" x2="12" y2="3"></line><line x1="12" y1="21" x2="12" y2="23"></line><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"></line><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"></line><line x1="1" y1="12" x2="3" y2="12"></line><line x1="21" y1="12" x2="23" y2="12"></line><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"></line><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"></line></svg>`;
    } else if (code <= 3) {
        // Cloud
        return `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#64748b" stroke-width="2"><path d="M18 10h-1.26A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z"></path></svg>`;
    } else if (code >= 51 && code <= 82) {
        // Rain
        return `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#2563eb" stroke-width="2"><path d="M20 16.58A5 5 0 0 0 18 7h-1.26A8 8 0 1 0 4 15.25"></path><line x1="8" y1="19" x2="8" y2="21"></line><line x1="12" y1="17" x2="12" y2="21"></line><line x1="16" y1="19" x2="16" y2="21"></line></svg>`;
    } else if (code >= 95) {
        // Storm
        return `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#9333ea" stroke-width="2"><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"></polygon></svg>`;
    }
    // Default sun/cloud
    return `<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#0284c7" stroke-width="2"><circle cx="12" cy="12" r="4"></circle><path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M6.34 17.66l-1.41 1.41M19.07 4.93l-1.41 1.41"></path></svg>`;
}

function escapeHtml(str) {
    if (!str) return "";
    return str
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}
