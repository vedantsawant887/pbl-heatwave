/**
 * Weather-Aware Activity Planner Controller
 * Heatwave Safety Information System
 */

document.addEventListener("DOMContentLoaded", async () => {
    utils.setupLogoutButton();
    utils.setupMobileMenu();

    let currentUser = null;
    try {
        const me = await api.get("/api/auth/me");
        if (!me || !me.authenticated) {
            window.location.replace("login.html");
            return;
        }
        currentUser = me.user;
        document.getElementById("sidebarUserName").textContent = currentUser.fullName;
        document.getElementById("sidebarUserCity").textContent = currentUser.city;
        document.getElementById("navCityBadge").textContent = currentUser.city;
    } catch (e) {
        window.location.replace("login.html");
        return;
    }

    // Configure date picker constraints (next 7 days)
    const today = new Date();
    const minDateStr = formatDate(today);
    const maxDate = new Date();
    maxDate.setDate(today.getDate() + 6);
    const maxDateStr = formatDate(maxDate);

    const dateInput = document.getElementById("planDate");
    dateInput.min = minDateStr;
    dateInput.max = maxDateStr;

    // Default to tomorrow or today
    const tomorrow = new Date();
    tomorrow.setDate(today.getDate() + 1);
    dateInput.value = formatDate(tomorrow);

    // Initial load of saved plans
    await loadSavedPlans();

    // Refresh saved plans button
    document.getElementById("btnRefreshPlans")?.addEventListener("click", loadSavedPlans);

    // Form Query Submission
    const formQuery = document.getElementById("formPlannerQuery");
    formQuery.addEventListener("submit", async (e) => {
        e.preventDefault();
        utils.clearAlert("plannerAlertContainer");

        const selectedDate = dateInput.value;
        const activity = document.getElementById("planActivity").value;
        const duration = parseInt(document.getElementById("planDuration").value, 10);

        if (!selectedDate) {
            utils.showAlert("plannerAlertContainer", "Please select a date for your activity.");
            return;
        }

        const btn = document.getElementById("btnFindSlots");
        setButtonLoading(btn, true);

        const container = document.getElementById("suggestionsContainer");
        container.innerHTML = `
            <div class="loading-state">
                <div class="loading-spinner"></div>
                <span>Analyzing forecast variables and thermal conditions for ${escapeHtml(activity)}...</span>
            </div>
        `;

        try {
            const url = `/api/planner/suggestions?date=${encodeURIComponent(selectedDate)}&activity=${encodeURIComponent(activity)}&durationHours=${duration}`;
            const res = await api.get(url);

            if (!res || !res.success || !res.data) {
                throw new Error(res?.message || "Failed to generate recommendations.");
            }

            renderSuggestions(res.data, {
                activity,
                date: selectedDate,
                duration,
                user: currentUser
            });

            document.getElementById("suggestionStatusText").textContent =
                `Showing top window recommendations for ${selectedDate}`;
        } catch (err) {
            container.innerHTML = `
                <div class="empty-state">
                    <div class="empty-state-title" style="color: #dc2626;">Recommendation Request Failed</div>
                    <div class="empty-state-text">${escapeHtml(err.message || "Failed to analyze time windows.")}</div>
                </div>
            `;
        } finally {
            setButtonLoading(btn, false);
        }
    });
});

function renderSuggestions(slots, meta) {
    const container = document.getElementById("suggestionsContainer");
    if (!slots || slots.length === 0) {
        container.innerHTML = `
            <div class="empty-state">
                <div class="empty-state-title">No suitable time windows found</div>
                <div class="empty-state-text">Severe thermal stress or inclement weather makes outdoor exertion inadvisable on this date. Consider an indoor workout.</div>
            </div>
        `;
        return;
    }

    container.innerHTML = `<div class="suggestions-grid" id="slotsGrid"></div>`;
    const grid = document.getElementById("slotsGrid");

    slots.forEach(slot => {
        const card = document.createElement("div");
        card.className = "suggestion-card";

        let badgeBg = "#ecfdf5";
        let badgeColor = "#065f46";
        let badgeBorder = "#a7f3d0";

        if (slot.qualityLabel.includes("Caution")) {
            badgeBg = "#fff7ed";
            badgeColor = "#9a3412";
            badgeBorder = "#fed7aa";
        } else if (slot.qualityLabel.includes("Acceptable")) {
            badgeBg = "#fffbeb";
            badgeColor = "#92400e";
            badgeBorder = "#fde68a";
        }

        card.innerHTML = `
            <div>
                <div class="suggestion-header">
                    <span class="suggestion-window">${escapeHtml(slot.formattedWindow)}</span>
                    <span class="suggestion-score-badge" style="background-color: ${badgeBg}; color: ${badgeColor}; border: 1px solid ${badgeBorder};">
                        ${escapeHtml(slot.qualityLabel)}
                    </span>
                </div>

                <div class="suggestion-conditions" style="margin-top: 0.75rem;">
                    <div class="condition-item">
                        <span class="condition-label">Air Temp</span>
                        <span class="condition-val">${slot.avgTemperature}°C</span>
                    </div>
                    <div class="condition-item">
                        <span class="condition-label">Feels Like</span>
                        <span class="condition-val">${slot.avgApparentTemperature}°C</span>
                    </div>
                    <div class="condition-item">
                        <span class="condition-label">Max UV Index</span>
                        <span class="condition-val">${slot.maxUvIndex.toFixed(1)}</span>
                    </div>
                    <div class="condition-item">
                        <span class="condition-label">Rain Chance</span>
                        <span class="condition-val">${slot.precipitationProbability}%</span>
                    </div>
                </div>

                <p class="suggestion-explanation" style="margin-top: 0.75rem;">
                    ${escapeHtml(slot.explanation)}
                </p>
            </div>

            <button class="btn btn-primary btn-sm btn-save-slot" style="width: 100%;">
                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                    <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"></path>
                    <polyline points="17 21 17 13 7 13 7 21"></polyline>
                    <polyline points="7 3 7 8 15 8"></polyline>
                </svg>
                <span>Save to My Schedule</span>
            </button>
        `;

        const btnSave = card.querySelector(".btn-save-slot");
        btnSave.addEventListener("click", async () => {
            await handleSavePlan(btnSave, slot, meta);
        });

        grid.appendChild(card);
    });
}

async function handleSavePlan(button, slot, meta) {
    const originalText = button.innerHTML;
    button.disabled = true;
    button.innerHTML = `<span class="loading-spinner" style="width: 16px; height: 16px;"></span> Saving...`;

    try {
        const payload = {
            activity: meta.activity,
            planDate: meta.date,
            startTime: slot.startTime, // LocalTime "HH:mm:ss" or "HH:mm"
            durationHours: meta.duration,
            city: meta.user.city,
            latitude: meta.user.latitude,
            longitude: meta.user.longitude
        };

        const res = await api.post("/api/planner", payload);
        if (res && res.success) {
            button.className = "btn btn-secondary btn-sm";
            button.innerHTML = `✓ Saved to Schedule`;
            utils.showAlert("plannerAlertContainer", `Activity "${meta.activity}" on ${meta.date} saved successfully!`, "success");
            await loadSavedPlans();
        } else {
            throw new Error(res?.message || "Failed to save plan.");
        }
    } catch (err) {
        button.disabled = false;
        button.innerHTML = originalText;
        utils.showAlert("plannerAlertContainer", err.message || "Failed to save activity plan.");
    }
}

async function loadSavedPlans() {
    const container = document.getElementById("savedPlansContainer");
    if (!container) return;

    try {
        const res = await api.get("/api/planner");
        if (!res || !res.success || !res.data) {
            throw new Error(res?.message || "Failed to load saved plans.");
        }

        const plans = res.data;
        if (plans.length === 0) {
            container.innerHTML = `
                <div class="empty-state">
                    <svg class="empty-state-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                        <rect x="3" y="4" width="18" height="18" rx="2" ry="2"></rect>
                        <line x1="16" y1="2" x2="16" y2="6"></line>
                        <line x1="8" y1="2" x2="8" y2="6"></line>
                        <line x1="3" y1="10" x2="21" y2="10"></line>
                    </svg>
                    <div class="empty-state-title">No saved plans yet</div>
                    <div class="empty-state-text">Use the recommendation tool above to evaluate safe weather windows and save your preferred slots.</div>
                </div>
            `;
            return;
        }

        let tableHtml = `
            <div class="table-responsive">
                <table class="plans-table">
                    <thead>
                        <tr>
                            <th>Activity</th>
                            <th>Date</th>
                            <th>Time Window</th>
                            <th>Duration</th>
                            <th>Location</th>
                            <th>Created</th>
                            <th style="text-align: right;">Action</th>
                        </tr>
                    </thead>
                    <tbody>
        `;

        plans.forEach(p => {
            const timeRange = `${formatTime(p.startTime)} – ${formatTime(p.endTime)}`;
            const createdDate = p.createdAt ? p.createdAt.substring(0, 10) : "--";

            tableHtml += `
                <tr>
                    <td><strong>${escapeHtml(p.activity)}</strong></td>
                    <td>${escapeHtml(p.planDate)}</td>
                    <td>${escapeHtml(timeRange)}</td>
                    <td>${p.durationHours} ${p.durationHours === 1 ? 'Hour' : 'Hours'}</td>
                    <td>${escapeHtml(p.city)}</td>
                    <td><span style="color: var(--text-muted); font-size: 0.8rem;">${createdDate}</span></td>
                    <td style="text-align: right;">
                        <button class="btn btn-danger btn-sm btn-delete-plan" data-id="${p.planId}" title="Delete Plan">
                            Delete
                        </button>
                    </td>
                </tr>
            `;
        });

        tableHtml += `</tbody></table></div>`;
        container.innerHTML = tableHtml;

        // Wire up delete buttons
        container.querySelectorAll(".btn-delete-plan").forEach(btn => {
            btn.addEventListener("click", async () => {
                const planId = btn.getAttribute("data-id");
                if (confirm("Are you sure you want to remove this saved plan from your schedule?")) {
                    await handleDeletePlan(planId);
                }
            });
        });

    } catch (err) {
        container.innerHTML = `
            <div class="alert alert-danger">
                Failed to load saved plans: ${escapeHtml(err.message)}
            </div>
        `;
    }
}

async function handleDeletePlan(planId) {
    try {
        const res = await api.delete(`/api/planner/${planId}`);
        if (res && res.success) {
            utils.showAlert("plannerAlertContainer", "Plan removed successfully.", "success");
            await loadSavedPlans();
        } else {
            throw new Error(res?.message || "Failed to delete plan.");
        }
    } catch (err) {
        utils.showAlert("plannerAlertContainer", err.message || "Failed to remove plan.");
    }
}

function formatDate(date) {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, "0");
    const d = String(date.getDate()).padStart(2, "0");
    return `${y}-${m}-${d}`;
}

function formatTime(timeStr) {
    if (!timeStr) return "--:--";
    try {
        const parts = timeStr.split(":");
        let h = parseInt(parts[0], 10);
        const m = parts[1] || "00";
        const ampm = h >= 12 ? "PM" : "AM";
        h = h % 12;
        if (h === 0) h = 12;
        return `${h}:${m} ${ampm}`;
    } catch (e) {
        return timeStr;
    }
}

function setButtonLoading(button, isLoading) {
    const textSpan = button.querySelector(".btn-text");
    const spinnerSpan = button.querySelector(".btn-spinner");
    button.disabled = isLoading;
    if (textSpan) textSpan.style.display = isLoading ? "none" : "inline";
    if (spinnerSpan) spinnerSpan.style.display = isLoading ? "inline" : "none";
}

function escapeHtml(str) {
    if (!str) return "";
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#039;");
}
