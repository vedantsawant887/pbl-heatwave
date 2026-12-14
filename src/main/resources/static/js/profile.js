/**
 * Profile Settings Controller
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
        updateUserHeader(currentUser);
    } catch (e) {
        window.location.replace("login.html");
        return;
    }

    // Load profile data
    await loadUserProfile();

    // City Dropdown Change Handler
    const citySelect = document.getElementById("profileCitySelect");
    citySelect.addEventListener("change", () => {
        const coords = utils.getSelectedCoordinates("profileCitySelect");
        if (coords) {
            document.getElementById("profileLat").value = coords.latitude.toFixed(4);
            document.getElementById("profileLon").value = coords.longitude.toFixed(4);
        }
    });

    // Profile Form Submit
    const form = document.getElementById("formProfile");
    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        utils.clearAlert("profileAlertContainer");

        const fullName = document.getElementById("profileFullName").value.trim();
        const email = document.getElementById("profileEmail").value.trim();
        const coords = utils.getSelectedCoordinates("profileCitySelect");

        if (!fullName || !email || !coords) {
            utils.showAlert("profileAlertContainer", "Please fill in all required fields.");
            return;
        }

        const btn = document.getElementById("btnSaveProfile");
        setButtonLoading(btn, true);

        try {
            const res = await api.put("/api/profile", {
                fullName,
                email,
                city: coords.name,
                latitude: coords.latitude,
                longitude: coords.longitude
            });

            if (res && res.success && res.data) {
                utils.showAlert("profileAlertContainer", "Profile and preferences updated successfully!", "success");
                updateUserHeader(res.data);
            } else {
                throw new Error(res?.message || "Failed to update profile.");
            }
        } catch (err) {
            utils.showAlert("profileAlertContainer", err.message || "Failed to update profile. Email may already be taken.");
        } finally {
            setButtonLoading(btn, false);
        }
    });
});

async function loadUserProfile() {
    try {
        const res = await api.get("/api/profile");
        if (!res || !res.success || !res.data) {
            throw new Error(res?.message || "Failed to retrieve profile.");
        }

        const user = res.data;
        document.getElementById("profileFullName").value = user.fullName;
        document.getElementById("profileEmail").value = user.email;

        utils.populateCityDropdown("profileCitySelect", user.city);
        document.getElementById("profileLat").value = parseFloat(user.latitude).toFixed(4);
        document.getElementById("profileLon").value = parseFloat(user.longitude).toFixed(4);

        updateUserHeader(user);
    } catch (err) {
        utils.showAlert("profileAlertContainer", err.message || "Error loading profile details.");
    }
}

function updateUserHeader(user) {
    if (!user) return;
    document.getElementById("sidebarUserName").textContent = user.fullName;
    document.getElementById("sidebarUserCity").textContent = user.city;
    document.getElementById("navCityBadge").textContent = user.city;
}

function setButtonLoading(button, isLoading) {
    const textSpan = button.querySelector(".btn-text");
    const spinnerSpan = button.querySelector(".btn-spinner");
    button.disabled = isLoading;
    if (textSpan) textSpan.style.display = isLoading ? "none" : "inline";
    if (spinnerSpan) spinnerSpan.style.display = isLoading ? "inline" : "none";
}
