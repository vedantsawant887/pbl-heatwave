/**
 * Centralized API Client & Utilities
 * Heatwave Safety Information System
 */

const PREDEFINED_CITIES = [
    { name: "Mumbai", latitude: 18.9388, longitude: 72.8354 },
    { name: "Dombivli", latitude: 19.2183, longitude: 73.0867 },
    { name: "Thane", latitude: 19.2183, longitude: 72.9781 },
    { name: "Pune", latitude: 18.5204, longitude: 73.8567 },
    { name: "Nashik", latitude: 19.9975, longitude: 73.7898 },
    { name: "Nagpur", latitude: 21.1458, longitude: 79.0882 },
    { name: "Delhi", latitude: 28.6139, longitude: 77.2090 },
    { name: "Bengaluru", latitude: 12.9716, longitude: 77.5946 },
    { name: "Hyderabad", latitude: 17.3850, longitude: 78.4867 },
    { name: "Chennai", latitude: 13.0827, longitude: 80.2707 },
    { name: "Kolkata", latitude: 22.5726, longitude: 88.3639 },
    { name: "Ahmedabad", latitude: 23.0225, longitude: 72.5714 }
];

const api = (function () {
    let cachedCsrfToken = null;

    /**
     * Obtains and retains CSRF token from backend
     */
    async function getCsrfToken() {
        if (cachedCsrfToken) return cachedCsrfToken;
        try {
            const res = await fetch("/api/auth/csrf", {
                method: "GET",
                credentials: "same-origin"
            });
            if (res.ok) {
                const data = await res.json();
                cachedCsrfToken = data.csrfToken;
                return cachedCsrfToken;
            }
        } catch (e) {
            console.error("Failed to fetch CSRF token:", e);
        }
        return null;
    }

    /**
     * Executes HTTP fetch request with session credentials and CSRF header
     */
    async function request(endpoint, options = {}) {
        const method = (options.method || "GET").toUpperCase();
        const customHeaders = options.headers ? { ...options.headers } : {};
        const headers = { ...customHeaders };

        // If mutating method, attach CSRF token
        if (["POST", "PUT", "PATCH", "DELETE"].includes(method)) {
            const token = await getCsrfToken();
            if (token) {
                headers["X-CSRF-Token"] = token;
            }
        }

        if (options.body && !(options.body instanceof FormData)) {
            headers["Content-Type"] = "application/json";
        }

        const fetchOptions = {
            ...options,
            method,
            headers,
            credentials: "same-origin"
        };

        try {
            const response = await fetch(endpoint, fetchOptions);

            // Handle unauthorized session
            if (response.status === 401) {
                const isAuthPage = window.location.pathname.endsWith("login.html") || window.location.pathname.endsWith("index.html");
                if (!isAuthPage) {
                    window.location.href = "login.html?expired=true";
                    return null;
                }
            }

            // Parse response body
            let json = null;
            const contentType = response.headers.get("content-type");
            if (contentType && contentType.includes("application/json")) {
                json = await response.json();
            }

            if (!response.ok) {
                let errorMsg = "An error occurred while processing your request.";
                if (json) {
                    if (json.message) errorMsg = json.message;
                    else if (json.error) errorMsg = json.error;
                }
                const error = new Error(errorMsg);
                error.status = response.status;
                error.data = json;
                throw error;
            }

            return json;
        } catch (err) {
            throw err;
        }
    }

    return {
        get: (endpoint, headers = {}) => request(endpoint, { method: "GET", headers }),
        post: (endpoint, body, headers = {}) => request(endpoint, { method: "POST", body: JSON.stringify(body), headers }),
        put: (endpoint, body, headers = {}) => request(endpoint, { method: "PUT", body: JSON.stringify(body), headers }),
        delete: (endpoint, headers = {}) => request(endpoint, { method: "DELETE", headers }),
        getCsrfToken,
        setCsrfToken: (token) => { cachedCsrfToken = token; }
    };
})();

/**
 * Common DOM and helper utilities
 */
const utils = {
    populateCityDropdown: function (selectElementId, selectedCityName) {
        const select = document.getElementById(selectElementId);
        if (!select) return;

        select.innerHTML = "";
        PREDEFINED_CITIES.forEach(city => {
            const option = document.createElement("option");
            option.value = city.name;
            option.textContent = city.name;
            option.dataset.lat = city.latitude;
            option.dataset.lon = city.longitude;
            if (selectedCityName && selectedCityName.toLowerCase() === city.name.toLowerCase()) {
                option.selected = true;
            }
            select.appendChild(option);
        });
    },

    getSelectedCoordinates: function (selectElementId) {
        const select = document.getElementById(selectElementId);
        if (!select) return null;
        const opt = select.selectedOptions[0];
        if (!opt) return null;
        return {
            name: opt.value,
            latitude: parseFloat(opt.dataset.lat),
            longitude: parseFloat(opt.dataset.lon)
        };
    },

    showAlert: function (containerId, message, type = "danger") {
        const container = document.getElementById(containerId);
        if (!container) return;
        container.innerHTML = `
            <div class="alert alert-${type}">
                <span>${message}</span>
            </div>
        `;
    },

    clearAlert: function (containerId) {
        const container = document.getElementById(containerId);
        if (container) container.innerHTML = "";
    },

    setupLogoutButton: function (btnId = "btnLogout") {
        const btn = document.getElementById(btnId);
        if (!btn) return;
        btn.addEventListener("click", async (e) => {
            e.preventDefault();
            try {
                await api.post("/api/auth/logout");
            } catch (err) {
                console.warn("Logout error:", err);
            } finally {
                window.location.href = "login.html";
            }
        });
    },

    setupMobileMenu: function () {
        const btn = document.getElementById("btnMobileMenu");
        const sidebar = document.querySelector(".sidebar");
        if (btn && sidebar) {
            btn.addEventListener("click", () => {
                sidebar.classList.toggle("mobile-open");
            });
        }
    }
};
