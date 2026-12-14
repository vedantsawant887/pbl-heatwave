/**
 * Authentication Controller (Login & Registration)
 * Heatwave Safety Information System
 */

document.addEventListener("DOMContentLoaded", async () => {
    // Populate location dropdown
    utils.populateCityDropdown("regCitySelect", "Mumbai");

    // Fetch initial CSRF token
    await api.getCsrfToken();

    // Check if user is already logged in
    try {
        const me = await api.get("/api/auth/me");
        if (me && me.authenticated) {
            window.location.replace("dashboard.html");
            return;
        }
    } catch (e) {
        // Proceed on unauthenticated
    }

    // Check if redirected due to expired session
    const urlParams = new URLSearchParams(window.location.search);
    if (urlParams.get("expired") === "true") {
        utils.showAlert("authAlertContainer", "Your session has expired. Please sign in again.", "warning");
    }

    // Tabs Toggle
    const tabLogin = document.getElementById("tabLogin");
    const tabRegister = document.getElementById("tabRegister");
    const formLogin = document.getElementById("formLogin");
    const formRegister = document.getElementById("formRegister");
    const authSubtitle = document.getElementById("authSubtitle");

    function setTab(isLogin) {
        utils.clearAlert("authAlertContainer");
        if (isLogin) {
            tabLogin.classList.add("active");
            tabLogin.setAttribute("aria-selected", "true");
            tabRegister.classList.remove("active");
            tabRegister.setAttribute("aria-selected", "false");
            formLogin.style.display = "block";
            formRegister.style.display = "none";
            authSubtitle.textContent = "Access your personalized heat advisory and activity planner";
        } else {
            tabRegister.classList.add("active");
            tabRegister.setAttribute("aria-selected", "true");
            tabLogin.classList.remove("active");
            tabLogin.setAttribute("aria-selected", "false");
            formRegister.style.display = "block";
            formLogin.style.display = "none";
            authSubtitle.textContent = "Register to monitor real-time weather risks and optimize outdoor plans";
        }
    }

    tabLogin.addEventListener("click", () => setTab(true));
    tabRegister.addEventListener("click", () => setTab(false));

    // Password Visibility Toggles
    document.querySelectorAll(".password-toggle-btn").forEach(btn => {
        btn.addEventListener("click", () => {
            const targetId = btn.getAttribute("data-target");
            const input = document.getElementById(targetId);
            if (!input) return;
            if (input.type === "password") {
                input.type = "text";
                btn.textContent = "Hide";
            } else {
                input.type = "password";
                btn.textContent = "Show";
            }
        });
    });

    // Login Form Submit
    formLogin.addEventListener("submit", async (e) => {
        e.preventDefault();
        utils.clearAlert("authAlertContainer");

        const email = document.getElementById("loginEmail").value.trim();
        const password = document.getElementById("loginPassword").value;

        if (!email || !password) {
            utils.showAlert("authAlertContainer", "Please enter both your email address and password.");
            return;
        }

        const btn = document.getElementById("btnLoginSubmit");
        setButtonLoading(btn, true);

        try {
            const res = await api.post("/api/auth/login", { email, password });
            if (res && res.success) {
                window.location.href = "dashboard.html";
            } else {
                utils.showAlert("authAlertContainer", res?.message || "Invalid email or password.");
            }
        } catch (err) {
            utils.showAlert("authAlertContainer", err.message || "Sign in failed. Please verify credentials.");
        } finally {
            setButtonLoading(btn, false);
        }
    });

    // Register Form Submit
    formRegister.addEventListener("submit", async (e) => {
        e.preventDefault();
        utils.clearAlert("authAlertContainer");

        const fullName = document.getElementById("regFullName").value.trim();
        const email = document.getElementById("regEmail").value.trim();
        const password = document.getElementById("regPassword").value;
        const coords = utils.getSelectedCoordinates("regCitySelect");

        if (!fullName || !email || !password || !coords) {
            utils.showAlert("authAlertContainer", "Please fill in all required fields.");
            return;
        }

        if (password.length < 6) {
            utils.showAlert("authAlertContainer", "Password must be at least 6 characters long.");
            return;
        }

        const btn = document.getElementById("btnRegisterSubmit");
        setButtonLoading(btn, true);

        try {
            const res = await api.post("/api/auth/register", {
                fullName,
                email,
                password,
                city: coords.name,
                latitude: coords.latitude,
                longitude: coords.longitude
            });

            if (res && res.success) {
                window.location.href = "dashboard.html";
            } else {
                utils.showAlert("authAlertContainer", res?.message || "Registration failed.");
            }
        } catch (err) {
            utils.showAlert("authAlertContainer", err.message || "Registration failed. An account with this email may already exist.");
        } finally {
            setButtonLoading(btn, false);
        }
    });

    function setButtonLoading(button, isLoading) {
        const textSpan = button.querySelector(".btn-text");
        const spinnerSpan = button.querySelector(".btn-spinner");
        button.disabled = isLoading;
        if (textSpan) textSpan.style.display = isLoading ? "none" : "inline";
        if (spinnerSpan) spinnerSpan.style.display = isLoading ? "inline" : "none";
    }
});
