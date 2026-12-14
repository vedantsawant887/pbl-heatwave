# Heatwave Safety Information System — Full-Stack Java Edition

A complete, production-ready, full-stack web application designed to monitor live meteorological conditions, estimate forecast-based heat risk, provide dynamic safety advisories, and suggest safe outdoor activity windows.

Built with **Java 21**, **Spring Boot 3.5.16**, **Spring JDBC (JdbcTemplate)**, **MySQL 8**, **HTML5/CSS3/Vanilla JavaScript**, **Chart.js 4**, and the **Open-Meteo Forecast API**.

---

## 1. Fixed Technology Stack

- **Backend Runtime**: Java 21
- **Framework**: Spring Boot 3.5.16 (Maven)
- **Database**: MySQL 8 using Spring JDBC (`JdbcTemplate`) & `mysql-connector-j`
- **Security & Session**: Session-based auth (`HttpSession`), BCrypt password hashing (`spring-security-crypto`), and custom Cryptographic CSRF token verification
- **Validation**: Jakarta Bean Validation (`spring-boot-starter-validation`)
- **HTTP Client**: Spring `RestTemplate` with connection and read timeouts
- **External Meteorological API**: Open-Meteo Global Forecast API (`https://api.open-meteo.com/v1/forecast`)
- **Frontend**: Single-origin architecture served from `src/main/resources/static/` using semantic HTML5, CSS3 Custom Properties (Design System), and Vanilla JavaScript
- **Visualization**: Chart.js 4 (loaded from pinned CDN `https://cdn.jsdelivr.net/npm/chart.js@4.4.2/dist/chart.umd.min.js`)

---

## 2. Database Setup

### Step 1: Create the MySQL Database
Log into your MySQL server and execute:

```sql
CREATE DATABASE IF NOT EXISTS heatwave_safety 
CHARACTER SET utf8mb4 
COLLATE utf8mb4_unicode_ci;
```

Or run via the command line:
```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS heatwave_safety CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
```

### Step 2: Automatic Table Initialization
The application contains `schema.sql` (configured with `spring.sql.init.mode=always`). When the Spring Boot application starts, it automatically creates the required tables and indexes if they do not already exist:

- **`users`**:
  - `user_id`: BIGINT AUTO_INCREMENT PRIMARY KEY
  - `full_name`: VARCHAR(100) NOT NULL
  - `email`: VARCHAR(150) NOT NULL UNIQUE (indexed)
  - `password_hash`: VARCHAR(255) NOT NULL (BCrypt hashed)
  - `city`: VARCHAR(100) NOT NULL
  - `latitude`: DECIMAL(9, 6) NOT NULL
  - `longitude`: DECIMAL(9, 6) NOT NULL
  - `created_at`: TIMESTAMP DEFAULT CURRENT_TIMESTAMP
  - `updated_at`: TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP

- **`planner_entries`**:
  - `plan_id`: BIGINT AUTO_INCREMENT PRIMARY KEY
  - `user_id`: BIGINT NOT NULL, FOREIGN KEY referencing `users(user_id)` ON DELETE CASCADE
  - `activity`: VARCHAR(50) NOT NULL
  - `plan_date`: DATE NOT NULL
  - `start_time`: TIME NOT NULL
  - `duration_hours`: INT NOT NULL
  - `city`: VARCHAR(100) NOT NULL
  - `latitude`: DECIMAL(9, 6) NOT NULL
  - `longitude`: DECIMAL(9, 6) NOT NULL
  - `created_at`: TIMESTAMP DEFAULT CURRENT_TIMESTAMP
  - Indexes: `idx_planner_user (user_id)`, `idx_planner_user_date (user_id, plan_date)`

---

## 3. Configuration & Environment Variables

The application is configured in `src/main/resources/application.properties`. You can customize the database credentials using environment variables:

| Environment Variable | Default Value | Description |
| :--- | :--- | :--- |
| `DB_URL` | `jdbc:mysql://localhost:3306/heatwave_safety?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata` | JDBC connection string |
| `DB_USER` | `root` | MySQL username |
| `DB_PASSWORD` | *(empty string)* | MySQL password |
| `PORT` / `server.port` | `8080` | Web server port |

Example for running with a custom MySQL password:
```bash
export DB_PASSWORD="your_mysql_password"
mvn spring-boot:run
```

---

## 4. Build and Run Instructions

### Prerequisites
- JDK 21 (or compatible OpenJDK)
- Apache Maven 3.8+
- MySQL 8.x running locally

### Compile and Package
```bash
mvn -DskipTests package
```

### Run Application
You can run via Spring Boot Maven plugin:
```bash
mvn spring-boot:run
```

Or run the packaged JAR directly:
```bash
java -jar target/heatwave-safety-system-1.0.0.jar
```

### Open the Application
Navigate to:
```
http://localhost:8080/
```
The application will automatically check your session and redirect to `dashboard.html` if authenticated, or `login.html` if unauthenticated.

---

## 5. REST API Reference

All requests and responses use JSON format. Mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`) require the `X-CSRF-Token` header, which is retrieved via `/api/auth/csrf`.

| Endpoint | Method | Auth Required | Description |
| :--- | :---: | :---: | :--- |
| `/api/health` | GET | No | Service health check |
| `/api/auth/csrf` | GET | No | Generates/retrieves active session CSRF token |
| `/api/auth/me` | GET | No | Checks current session authentication status |
| `/api/auth/register` | POST | No | Registers a new user account and starts a session |
| `/api/auth/login` | POST | No | Authenticates credentials and regenerates session ID |
| `/api/auth/logout` | POST | Yes | Invalidates active user session |
| `/api/profile` | GET | Yes | Retrieves current user's profile and saved location |
| `/api/profile` | PUT | Yes | Updates name, email, and preferred city/coordinates |
| `/api/weather/overview` | GET | Yes | Fetches normalized Open-Meteo forecast, heat-risk, and advisories |
| `/api/planner/suggestions` | GET | Yes | Evaluates contiguous windows for selected activity and duration |
| `/api/planner` | GET | Yes | Lists saved plans for the authenticated user |
| `/api/planner` | POST | Yes | Saves an activity plan to the database |
| `/api/planner/{planId}` | DELETE | Yes | Deletes a plan owned by the authenticated user |

---

## 6. Heat-Risk Scoring Logic & Limitations

The heat-risk score is a **transparent, rule-based estimate (0–100)** calculated using meteorological forecast variables:

$$\text{Effective Temperature} = \max(\text{Apparent Temperature}, \text{Air Temperature})$$

1. **Temperature Baseline**:
   - $\le 22^\circ\text{C}$: $0 - 18$ points
   - $22^\circ\text{C} - 28^\circ\text{C}$: $18 - 30$ points
   - $28^\circ\text{C} - 34^\circ\text{C}$: $30 - 51$ points
   - $34^\circ\text{C} - 40^\circ\text{C}$: $51 - 75$ points
   - $40^\circ\text{C} - 45^\circ\text{C}$: $75 - 94$ points
   - $> 45^\circ\text{C}$: up to $100$ points
2. **Humidity Multiplier**: High relative humidity ($>70\%$ with temperatures above $28^\circ\text{C}$) impedes evaporative cooling through sweat, adding up to 5 points.
3. **Solar UV Index Adjustment**: Solar UV Index $\ge 6.0$ adds 2 to 4 points to account for direct radiant solar heating.
4. **Risk Bands**:
   - **Low (0 – 29)**: Minimal thermal stress.
   - **Moderate (30 – 54)**: Caution during prolonged outdoor exertion.
   - **High (55 – 79)**: Significant fatigue and dehydration risk; schedule tasks for cooler hours.
   - **Very High (80 – 100)**: Severe heat hazard; outdoor exertion strictly discouraged during peak hours.

> **Important Advisory Notice**:
> This calculation is a deterministic rule-based estimate based on forecast data for activity planning. It is **not** a machine learning model, **not** a clinical medical assessment, and **not** an official India Meteorological Department (IMD) warning.

---

## 7. Weather-Aware Activity Planner

The planner optimizes outdoor routines by inspecting contiguous 1, 2, or 3-hour windows between **05:00 and 22:00** across the 7-day forecast.

- **Supported Activities**: Walking, Running, Cycling, Outdoor sports, Outdoor work, Commuting.
- **Exertion Accounting**: High-exertion activities (Running, Outdoor sports, Outdoor work) incur steep thermal penalties when apparent temperatures exceed $24^\circ\text{C}$ and UV exceeds $6.0$.
- **Window Scoring**: Balances temperature, feels-like, UV radiation, precipitation probability, and solar apex avoidance (11:00 AM – 3:30 PM).
- **Distinguishable Recommendations**: Recommends the top 3 distinct windows (e.g., early morning, twilight/sunset) with explanations.
- **Database Persistence**: Users can save recommended windows directly to their personal schedule and delete them with database-enforced ownership checks.

---

## 8. Supported Predefined Indian Locations

1. **Mumbai** (18.9388, 72.8354)
2. **Dombivli** (19.2183, 73.0867)
3. **Thane** (19.2183, 72.9781)
4. **Pune** (18.5204, 73.8567)
5. **Nashik** (19.9975, 73.7898)
6. **Nagpur** (21.1458, 79.0882)
7. **Delhi** (28.6139, 77.2090)
8. **Bengaluru** (12.9716, 77.5946)
9. **Hyderabad** (17.3850, 78.4867)
10. **Chennai** (13.0827, 80.2707)
11. **Kolkata** (22.5726, 88.3639)
12. **Ahmedabad** (23.0225, 72.5714)
