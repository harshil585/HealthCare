# HealthCare+ Enterprise Clinical Management Platform

HealthCare+ is a full-stack, enterprise-grade healthcare management and telemedicine platform engineered with Spring Boot 3 and React (Vite). The system provides secure role-based clinical orchestration for patients, doctors, and hospital administrators. It features concurrent appointment booking with database-level race condition prevention, doctor verification workflows, Jitsi video consultation link generation, and in-app notifications, backed by stateless JWT authentication and an automated continuous integration pipeline.

---

## 🌐 Live Demo
* **Live Application URL**: [https://healthcareplus-demo.example.com](https://healthcareplus-demo.example.com) *(Placeholder: update with production URL)*
* **Backend API Health**: [https://healthcare-backend.onrender.com/health](https://healthcare-backend.onrender.com/health)

---

## 🏗️ Architecture Diagram

```mermaid
graph TD
    subgraph Client ["Frontend (React 19 + Vite)"]
        UI["React SPA / Tailwind CSS"]
        Axios["API Client (Axios Interceptors)"]
        UI --> Axios
    end

    subgraph Security ["Security & Auth Layer"]
        CORS["CORS Filter"]
        JWTF["JwtAuthenticationFilter"]
        SecConfig["Spring Security 6 (Stateless RBAC)"]
        CORS --> JWTF --> SecConfig
    end

    subgraph Backend ["Spring Boot 3.2.5 Backend"]
        Controllers["REST Controllers (12 Modules / 69 Endpoints)"]
        Services["Business Service Layer"]
        Repos["Spring Data JPA Repositories"]
        Controllers --> Services --> Repos
    end

    subgraph Database ["Persistence Layer"]
        MySQL[("MySQL 8.0 (Local / Production)")]
        Postgres[("PostgreSQL (Cloud / Render)")]
        H2[("H2 In-Memory (Test Scope)")]
    end

    subgraph External ["External Integrations & Fallbacks"]
        Jitsi["Jitsi Meet (Virtual Consultations)"]
        Gemini["Google Gemini AI (Live / Heuristic)"]
        Twilio["Twilio SMS (Real / Simulated)"]
        Mail["SMTP Gateway (Gmail / Mock)"]
    end

    Axios -->|"HTTPS + JWT Bearer"| CORS
    SecConfig --> Controllers
    Repos --> MySQL
    Repos --> Postgres
    Repos -.-> H2
    Services --> Jitsi
    Services --> Gemini
    Services --> Twilio
    Services --> Mail
```

---

## ✨ Core Features (Real Implementations)

* **Role-Based Access Control (RBAC)**: Fine-grained permissions enforced across `ADMIN`, `DOCTOR`, and `PATIENT` roles using Spring Security 6 and JJWT 0.12.x.
* **Strict Patient Data Ownership**: Service-layer authorization guarantees that patients cannot access, inspect, reschedule, or cancel other patients' appointments.
* **Atomic Concurrency Protection**: High-contention appointment slot reservations protected via database-level conditional atomic updates, guaranteeing zero double-bookings under concurrent load.
* **Doctor Profile Verification**: Two-step administrative verification lifecycle (`PENDING` -> `APPROVED` / `REJECTED`) controlling appointment availability.
* **Doctor Availability & Slot Generation**: Recurring weekly template schedules with automated slot sliding window generation.
* **Virtual Consultation Telemedicine**: Automated generation of secure, room-isolated Jitsi video conference endpoints for booked appointments.
* **Comprehensive In-App Notification System**: Real-time persistent notifications and read-tracking for patients and doctors.
* **Automated Swagger/OpenAPI Documentation**: Interactive endpoint testing and contract documentation via Springdoc OpenAPI 3.

---

## 🛠️ Tech Stack & Versions

| Layer | Technologies & Dependencies | Version |
|---|---|---|
| **Backend Core** | Java, Spring Boot | Java 17/21, Spring Boot `3.2.5` |
| **Security** | Spring Security, JJWT (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`) | JJWT `0.12.5` |
| **Data & Persistence** | Spring Data JPA, Hibernate, MySQL Connector/J, PostgreSQL Driver | Hibernate 6.4, MySQL 8, Postgres 42.7 |
| **Testing** | JUnit 5, Mockito, Spring Boot Test, MockMvc, H2 In-Memory DB | H2 `2.2.224`, Mockito 5.7 |
| **Frontend Core** | React, Vite | React `19.0.0`, Vite `8.0.5` |
| **Styling & UI** | Tailwind CSS, Lucide React, Canvas Confetti | Tailwind `4.0.0`, Lucide `0.475` |
| **Container & CI** | Docker, Docker Compose, GitHub Actions | Multi-stage Alpine images |

---

## ⚙️ How to Run Locally

### Prerequisites
* JDK 17 or higher
* Node.js 18+ and npm
* MySQL 8.0 (or run via Docker Compose)

### 1. Environment Configuration
Copy `.env.example` in the repository root to `.env`:
```bash
cp .env.example .env
```
Ensure you set a valid `JWT_SECRET` (at least 32 characters long) and your database credentials.

### 2. Run with Docker Compose (Recommended)
Launch MySQL, the Spring Boot backend, and the React frontend in one command:
```bash
docker compose up --build
```
* **Frontend**: http://localhost:5173
* **Backend**: http://localhost:8080
* **API Documentation**: http://localhost:8080/swagger-ui/index.html

### 3. Run Manually (Local Development)

#### Backend:
```bash
cd healthcare-system
# Run with default profile (Security ON, connects to DB_URL from environment)
./mvnw spring-boot:run

# Or run with dev profile (app.security.enabled=false for open API testing):
./mvnw spring-boot:run -Dspring-boot.run.arguments="--app.security.enabled=false"
```

#### Frontend:
```bash
cd frontend
npm install
npm run dev
```

---

## 🧪 Testing

The backend includes a comprehensive, isolated test suite running on an in-memory **H2 database** requiring no external database or credentials:
* **SlotService Unit Tests**: Slot reservation, lock release, expired lock expiration, bulk generation.
* **AppointmentService Unit Tests**: Booking lifecycle, slot release on cancellation, rescheduling, status verification.
* **AuthService Unit Tests**: Registration, duplicate email rejection, invalid password rejection, doctor & patient provisioning.
* **Security MockMvc Tests**: 401/403 validation for unauthenticated and unauthorized requests, role enforcement, public route verification.
* **Concurrency Integration Test**: 16 concurrent threads contesting a single appointment slot; verifies atomic mutual exclusion and fast HTTP 409 conflict handling.

### Run Backend Tests:
```bash
cd healthcare-system
./mvnw test
```

### Run Frontend Production Build Check:
```bash
cd frontend
npm run build
```

---

## 📡 REST API Overview

The platform exposes **69 REST endpoints** structured across 12 functional modules:

| Module | Base Path | Endpoints | Access Control |
|---|---|---|---|
| **Authentication** | `/auth` | 5 | Public (`/login`, `/register`, `/google`, etc.) |
| **Doctors** | `/doctor` | 9 | Public (`GET`), Doctor (`PUT`), Admin (`approve`/`reject`) |
| **Hospitals** | `/hospital` | 6 | Public (`GET`), Admin (`POST`, `PUT`, `DELETE`) |
| **Specializations** | `/specialization` | 5 | Public (`GET`), Admin (`POST`, `PUT`, `DELETE`) |
| **Slots & Availability** | `/slot` | 12 | Authenticated / Doctor / Admin |
| **Appointments** | `/appointment` | 10 | Authenticated (Patient / Doctor / Admin with ownership checks) |
| **Patients** | `/patient` | 4 | Authenticated (Patient ownership / Admin) |
| **Reviews** | `/review` | 3 | Authenticated |
| **In-App Notifications**| `/notification` | 4 | Authenticated |
| **Integrations** | `/integration` | 7 | Authenticated / Public webhook |
| **Health Monitoring** | `/health`, `/actuator/health` | 2 | Public |
| **Admin Debug** | `/test`, `/debug/db` | 2 | Admin Only |

Full interactive OpenAPI/Swagger documentation is available at `/swagger-ui/index.html`.

---

## 🗄️ Database Schema Overview

The relational database architecture is modeled with JPA/Hibernate entities:

1. **`users`**: Central credentials and authentication entity (`user_id`, `email`, `password`, `role`, `google_id`, `auth_provider`).
2. **`patients`**: Patient clinical profile (`id`, `name`, `phone`, `age`, `gender`, `user_id`).
3. **`doctors`**: Physician credentials (`doctor_id`, `experience_years`, `license_number`, `status`, `specialization_id`, `hospital_id`, `user_id`).
4. **`hospitals`**: Healthcare facility records (`hospital_id`, `name`, `address`, `city`, `contact_number`).
5. **`specializations`**: Medical disciplines (`specialization_id`, `name`, `description`).
6. **`doctor_availability`**: Weekly recurring scheduling rules (`id`, `doctor_id`, `day_of_week`, `start_time`, `end_time`, `slot_duration_minutes`, `is_active`).
7. **`slots`**: Discrete consultation time blocks (`slot_id`, `doctor_id`, `slot_date`, `start_time`, `end_time`, `is_booked`, `reserved_until`).
8. **`appointments`**: Clinical consultation records (`appointment_id`, `patient_id`, `doctor_id`, `slot_id` *(unique)*, `status`, `meeting_url`, `symptoms`, `summary`).
9. **`reviews`**: Patient feedback and doctor ratings (`id`, `patient_id`, `doctor_id`, `rating`, `review_text`).
10. **`in_app_notifications`**: Notification dispatch records (`notification_id`, `user_id`, `message`, `is_read`, `created_at`).

---

## 🔬 Simulated Integrations

To ensure honest documentation and seamless demonstration in offline/evaluation environments:

1. **Payment Gateway (Razorpay)**: Payment order creation and cryptographic signature verification operate in a client/server simulated mode. A visible **Demo mode** badge is displayed during checkout.
2. **Cloud Document Storage**: Medical document and profile uploads feature simulated latency and generated preview URLs with an explicit **Demo mode** indicator.
3. **SMS Alerts (Twilio)**: Configured with `TWILIO_MODE=simulated` by default. When valid Twilio credentials are not configured, messages log cleanly to the application output without failing requests.
4. **AI Clinical Assistant (Google Gemini)**: Analyzes patient symptoms and drafts consultation summaries via Gemini 1.5 Flash when an API key is provided; otherwise, it degrades gracefully to an internal heuristic symptom classification engine.

---

## ⚠️ Known Limitations

* **Simulated Payments**: Financial transactions do not process real credit cards or UPI accounts.
* **Local In-Memory Cache**: Slot reservations use database row locks rather than a distributed cache such as Redis.
* **Email Rate Limits**: Live email notifications depend on external SMTP configurations and provider sending limits.
