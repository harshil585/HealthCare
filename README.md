# HealthCare+ — Healthcare Management & Telemedicine Backend

## About This Project

HealthCare+ is a full-stack clinic management and telemedicine platform built with **Java 17+ / Spring Boot 3.2.5** (Spring Security 6, Spring Data JPA) and a **React 19 / Vite 8** frontend. It enables patients to search verified doctors, inspect real-time availability, book appointments, join Jitsi video consultations, get AI-assisted specialist recommendations, and leave reviews, while doctors manage schedules and clinical summaries and admins oversee approvals and operations. I implemented the Spring Boot backend architecture, REST APIs, relational data modelling with MySQL/PostgreSQL persistence, stateless JWT authentication with role-based access control, the appointment/slot booking lifecycle, and the Gemini AI symptom-triage integration with heuristic fallback. The hardest technical problem I solved was preventing double-booking under concurrent requests: I built a 3-minute temporary slot reservation lock using atomic conditional JPA `UPDATE` queries (`reserveSlotAtomicallyForUser` and `claimSlotForBooking`), converted `Appointment.slot` from `@OneToOne` to `@ManyToOne` so cancelled slots can be re-booked safely, and verified concurrency safety with 16-thread integration tests on H2. Next, I would add Flyway/Liquibase versioned migrations, server-side JWT refresh/revocation, and distributed locking for multi-instance horizontal scaling.

---

## 1. Features

### Patient Workflows
- Self-registration (`POST /auth/patient/register`, `POST /auth/register`) and login (`POST /auth/login` or Google OAuth `POST /auth/google` when configured).
- Browse approved, active doctors by specialization or hospital (`GET /doctor`, `GET /doctor/specialization/{specializationId}`, `GET /doctor/hospital/{hospitalId}`).
- Inspect available slots by date (`GET /slot/available/{doctorId}/date?date=YYYY-MM-DD`), reserve a slot for 3 minutes (`POST /slot/{id}/reserve`), release a lock (`POST /slot/{id}/release`), and book (`POST /appointment/book`), reschedule (`PUT /appointment/{id}/reschedule`), or cancel (`DELETE /appointment/{id}`).
- Access auto-generated Jitsi video consultation URLs (`meetingUrl`), clinical summaries, in-app notifications (`/notification/**`), and submit post-consultation reviews (`POST /review/add`).
- AI symptom analyzer (`POST /integration/ai/analyze`) powered by Google Gemini 1.5 Flash when `GEMINI_API_KEY` is configured, with a deterministic clinical heuristic fallback.

### Doctor Workflows
- Manage profile details and consultation fees (`PUT /doctor/{id}`), recurring multi-shift weekly schedules with optional break windows (`POST /slot/availability/doctor/{doctorId}`), blocked holiday dates (`POST /slot/blocked-dates/doctor/{doctorId}`), and slot generation (`POST /slot/availability/doctor/{doctorId}/generate`).
- View assigned and upcoming appointments (`GET /appointment/doctor/{doctorId}`, `GET /appointment/doctor/{doctorId}/upcoming`), update meeting URLs (`PUT /appointment/{id}/meeting`), write clinical summaries (`PUT /appointment/{id}/summary`), and mark visits completed (`PUT /appointment/{id}/complete`).

### Administrator Workflows
- Create, edit, approve, reject, activate, and deactivate doctors (`POST /doctor`, `PUT /doctor/{id}/approve|reject|activate|deactivate`).
- Full CRUD for hospitals (`/hospital/**`) and medical specializations (`/specialization/**`).
- View all patients (`GET /patient`) and appointments (`GET /appointment`), and update appointment statuses (`PUT /appointment/{id}/status`).

### Scheduled Jobs & Integrations
- **Background Schedulers**: `AppointmentScheduler` runs every 60 seconds to mark missed `BOOKED` appointments (2 hours past `slot.endTime`) as `NO_SHOW`; `SlotGenerationScheduler` maintains a rolling 30-day slot window at startup and daily at midnight (`0 0 0 * * ?`).
- **Notifications & Payments**: Asynchronous email (Spring Mail / SMTP) and SMS (Twilio SDK, `simulated` by default) dispatch; Razorpay order/verification/webhook endpoints (`simulated` by default, HMAC-SHA256 verification in `real` mode).

---

## 2. Technology Stack

| Layer | Technologies | Version / Notes |
|---|---|---|
| **Backend Core** | Java, Spring Boot | Java 17 target (runs on OpenJDK 21 locally), Spring Boot `3.2.5` |
| **Web & Validation** | `spring-boot-starter-web`, `spring-boot-starter-validation`, Springdoc OpenAPI UI | Springdoc `2.5.0` |
| **Security & Auth** | `spring-boot-starter-security`, JJWT (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`), `google-api-client` | JJWT `0.12.5`, Google API Client `2.7.2` |
| **Data & ORM** | `spring-boot-starter-data-jpa`, Hibernate ORM, MySQL Connector/J, PostgreSQL Driver | Hibernate `6.4.4.Final`, MySQL (local/prod), PostgreSQL (cloud) |
| **Integrations** | `spring-boot-starter-mail`, Twilio Java SDK, Google Gemini REST API (`RestTemplate`) | Twilio `10.1.0` |
| **Backend Testing** | JUnit 5, Mockito, Spring Boot Test, MockMvc, H2 Database | H2 in-memory (`MODE=MySQL`) in `test` scope |
| **Frontend** | React, React Router DOM, Axios, Vite, Tailwind CSS, ESLint | React `19.2.4`, Vite `8.0.5`, Tailwind `4.2.4`, ESLint `9.39.4` |
| **Containers & CI** | Docker Compose, Render (`render.yaml`), GitHub Actions (`.github/workflows/ci.yml`) | Multi-stage Dockerfiles |

---

## 3. Architecture & Project Structure

```text
Health_Care/
├── .github/workflows/ci.yml        # GitHub Actions: backend mvn test + frontend build
├── .env.example                    # Environment variable template (placeholders only)
├── DEPLOY.md                       # Docker Compose, Render, and Vercel deployment guide
├── Dockerfile                      # Multi-stage backend container build
├── docker-compose.yml              # Local MySQL + backend + frontend stack
├── render.yaml                     # Render PostgreSQL + backend blueprint
├── README.md                       # Primary project documentation
├── frontend/                       # React + Vite SPA client
│   ├── .env.example
│   ├── src/                        # Pages, components, contexts, Axios API client
│   └── tests/frontend.test.mjs     # Node built-in unit tests
└── healthcare-system/              # Spring Boot backend
    ├── mvnw / mvnw.cmd             # Maven Wrapper
    ├── pom.xml                     # Dependencies & Java 17 build config
    └── src/
        ├── main/java/com/healthcare/healthcare_system/
        │   ├── HealthcareSystemApplication.java  # Entry point + .env auto-loader
        │   ├── config/             # SecurityConfig, CorsConfig, SwaggerConfig, DatabaseSeeder
        │   ├── controller/         # 12 REST controllers
        │   ├── dto/                # Request/Response DTOs with Bean Validation
        │   ├── entity/             # 10 JPA entities
        │   ├── exception/          # GlobalExceptionHandler, ResourceNotFoundException
        │   ├── filter/             # JwtAuthenticationFilter
        │   ├── repository/         # 10 Spring Data JPA repositories
        │   ├── scheduler/          # AppointmentScheduler, SlotGenerationScheduler
        │   ├── service/            # Business logic, concurrency, AI, notifications, payments
        │   └── util/               # JwtUtil, SecurityUtils
        ├── main/resources/application.properties
        ├── test/java/com/healthcare/healthcare_system/
        │   ├── HealthcareSystemApplicationTests.java
        │   ├── config/SecurityMockMvcTest.java
        │   ├── integration/AppointmentBookingIntegrationTest.java
        │   └── service/            # AuthServiceTest, AppointmentServiceTest, SlotServiceTest, SlotConcurrencyIntegrationTest
        └── test/resources/application.properties # Isolated H2 test config
```

### Layered Request Flow
`HTTP Request` -> `SecurityConfig` (CORS + Stateless Session) -> `JwtAuthenticationFilter` (Bearer JWT verification) -> `REST Controller` (`@Valid` DTO binding) -> `Service` (`@Transactional`, `SecurityUtils` ownership checks) -> `Spring Data JPA Repository` -> `MySQL / PostgreSQL` (or `H2` in tests) -> `DTO Response` / `GlobalExceptionHandler`.

---

## 4. Database Configuration & Data Modelling

- **Local / Production**: Configured via `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_DRIVER`, and `DB_DIALECT` in `healthcare-system/src/main/resources/application.properties` (defaults to MySQL `jdbc:mysql://localhost:3306/healthcare_system`; supports PostgreSQL via `org.postgresql.Driver` and `org.hibernate.dialect.PostgreSQLDialect`). Schema updates run via `spring.jpa.hibernate.ddl-auto=update`.
- **Automated Tests**: Configured in `healthcare-system/src/test/resources/application.properties` to use an isolated **H2 in-memory database** (`jdbc:h2:mem:healthcare_test;MODE=MySQL`) with `ddl-auto=create-drop`, requiring no external MySQL/PostgreSQL credentials.

### Core JPA Entities (11 Tables)
1. **`Users` (`User`)**: `user_id` (PK), `name`, `email` (unique), `password` (`WRITE_ONLY` in JSON), `phone`, `role` (`ADMIN`, `DOCTOR`, `PATIENT`), `is_active`, `google_id` (`@JsonIgnore`), `auth_provider`, `profile_picture`, `created_at`.
2. **`Patients` (`Patient`)**: `id` (PK), `name`, `phone`, `age`, `gender` (`MALE`, `FEMALE`, `OTHER`), `profile_picture`, `user_id` (FK -> `Users`).
3. **`Doctors` (`Doctor`)**: `doctor_id` (PK), `user_id` (`@OneToOne` -> `Users`), `specialization_id` (`@ManyToOne` -> `Specializations`), `hospital_id` (`@ManyToOne` -> `Hospitals`), `experience_years`, `license_number`, `document_url`, `biography`, `consultation_fee`, `languages`, `qualification`, `gender`, `profile_picture`, `status` (`PENDING`, `APPROVED`, `REJECTED`), `is_active`, `average_rating`, `review_count`.
4. **`Hospitals` (`Hospital`)**: `hospital_id` (PK), `name`, `address`, `city`, `state`, `country`, `contact_number`, `description`, `image_url`, `latitude`, `longitude`.
5. **`Specializations` (`Specialization`)**: `specialization_id` (PK), `name`, `description`.
6. **`doctor_availability` (`DoctorAvailability`)**: `id` (PK), `doctor_id` (FK), `day_of_week`, `start_time`, `end_time`, `break_start_time`, `break_end_time`, `slot_duration_minutes`, `is_active` (supports multiple non-overlapping shifts per day).
7. **`doctor_blocked_dates` (`DoctorBlockedDate`)**: `id` (PK), `doctor_id` (FK), `blocked_date`, `reason` (unique per `(doctor_id, blocked_date)`).
8. **`slots` (`Slot`)**: `slot_id` (PK), `doctor_id` (FK), `slot_date`, `start_time`, `end_time`, `is_booked`, `reserved_until`, `reserved_by_email`, `created_at` (unique constraint on `(doctor_id, slot_date, start_time)`).
9. **`Appointments` (`Appointment`)**: `appointment_id` (PK), `patient_id` (FK), `doctor_id` (FK), `slot_id` (`@ManyToOne` -> `slots.slot_id` so cancelled slots can be re-booked), `status` (`BOOKED`, `CANCELLED`, `COMPLETED`, `NO_SHOW`), `symptoms`, `summary`, `meeting_url`, `medical_history_pdf`, `created_at`.
10. **`Reviews` (`Review`)**: `review_id` (PK), `patient_id` (FK), `doctor_id` (FK), `rating`, `review_text`, `created_at`.
11. **`in_app_notifications` (`InAppNotification`)**: `notification_id` (PK), `user_id` (FK -> `Users`), `message`, `is_read`, `created_at`.

### Concurrent Slot Reservation Mechanism
1. Clicking a slot triggers `POST /slot/{id}/reserve`. `SlotService.reserveSlot` verifies the slot is unbooked, the doctor is `APPROVED` and active, and the slot is in the future, then executes an atomic conditional JPA update (`SlotRepository.reserveSlotAtomicallyForUser`) setting `reserved_until = now + 3 minutes` and `reserved_by_email` to the caller's email only if `is_booked = false` and no active reservation by another user exists.
2. Confirming the booking triggers `POST /appointment/book`. `AppointmentService.bookAppointment` executes `SlotRepository.claimSlotForBooking`, which atomically marks `is_booked = true` and clears reservation fields only if the slot is unbooked and either unreserved, expired (`reserved_until < now`), or reserved by the caller.
3. Conflicting concurrent reserve or book calls receive `0` updated rows and fail fast with `409 Conflict`, ensuring at most one booking succeeds per slot. Cancelled appointments mark `status = CANCELLED` and reset `is_booked = false`, allowing future patients to re-book the slot safely (`Appointment.slot` is `@ManyToOne`).

---

## 5. Prerequisites

- **Java JDK**: 17 or higher (tested with OpenJDK 21; Maven targets Java 17)
- **Maven**: Included via `./mvnw` / `mvnw.cmd` in `healthcare-system/`
- **Node.js & npm**: Node 18+ (CI uses Node 20; frontend tested on Node 22)
- **Database**: MySQL 8.0+ (or PostgreSQL) for running the server locally; H2 runs automatically for tests
- **Docker** *(optional)*: For `docker compose up --build`

---

## 6. Environment Variables

Copy `.env.example` to `.env` in the repository root and `frontend/.env.example` to `frontend/.env`. `HealthcareSystemApplication` automatically reads `.env` (in the working directory or parent directory) on startup when OS environment variables are not already set. Never commit `.env` files.

| Variable | Required | Default / Placeholder | Purpose |
|---|---|---|---|
| `DB_URL` | **Yes** | `jdbc:mysql://localhost:3306/healthcare_system` | JDBC connection URL (MySQL or PostgreSQL) |
| `DB_USERNAME` | **Yes** | `root` | Database username |
| `DB_PASSWORD` | **Yes** (if DB requires auth) | `your_database_password_here` | Database password |
| `DB_DRIVER` | No | `com.mysql.cj.jdbc.Driver` | `org.postgresql.Driver` for PostgreSQL |
| `DB_DIALECT` | No | `org.hibernate.dialect.MySQLDialect` | `org.hibernate.dialect.PostgreSQLDialect` for PostgreSQL |
| `JWT_SECRET` | **Yes** | `your_minimum_32_character_jwt_secret_key_here` | HMAC signing key; **startup aborts if < 32 characters** |
| `JWT_EXPIRATION_MS` | No | `86400000` | JWT expiration in milliseconds (24 hours) |
| `APP_SECURITY_ENABLED` | No | `true` | Enables Spring Security filter chain |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:5173,http://localhost:3000` | Comma-separated allowed frontend origins |
| `SEED_DB` | No | `false` (`true` in `docker-compose.yml`) | Set `true` only once on an empty DB to seed initial demo records |
| `FORCE_SEED` | No | `false` | **Warning:** `true` clears all tables before seeding; keep `false` |
| `GEMINI_API_KEY` | Optional | *(blank)* | Enables live Gemini 1.5 Flash calls; falls back to local heuristic engine if blank |
| `GOOGLE_CLIENT_ID` | Optional | *(blank)* | Enables Google ID token verification; `POST /auth/google` returns `503` if blank |
| `MAIL_HOST` / `MAIL_PORT` | Optional | `smtp.gmail.com` / `587` | SMTP server configuration |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | Optional | *(blank)* | Gmail/SMTP credentials; emails are skipped/logged in simulated mode if blank |
| `TWILIO_MODE` | Optional | `simulated` | `simulated` or `real` (with `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_PHONE_NUMBER`) |
| `RAZORPAY_MODE` | Optional | `simulated` | `simulated` or `real` (with `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`) |
| `VITE_API_URL` | Frontend | `http://localhost:8080` | Backend base URL for Vite frontend |
| `VITE_GOOGLE_CLIENT_ID` | Frontend (Optional) | *(blank)* | Public Google OAuth client ID matching backend `GOOGLE_CLIENT_ID` |

---

## 7. How to Run Locally

### Option A: Run Backend & Frontend Directly

1. **Create the MySQL database**:
   ```sql
   CREATE DATABASE IF NOT EXISTS healthcare_system;
   ```
2. **Configure environment files**:
   - Copy `.env.example` to `.env` at the repo root and set `DB_PASSWORD` and a 32+ character `JWT_SECRET` (set `SEED_DB=true` only for initial empty-DB demo data, or `false` on subsequent runs).
   - Copy `frontend/.env.example` to `frontend/.env`.
3. **Start the Spring Boot backend**:
   ```powershell
   cd healthcare-system
   ./mvnw spring-boot:run
   ```
   - Backend API: `http://localhost:8080`
   - Health Check: `http://localhost:8080/health`
   - Swagger UI: `http://localhost:8080/swagger-ui/index.html`
4. **Start the React frontend**:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   - Frontend UI: `http://localhost:5173`

### Option B: Docker Compose

```bash
docker compose up --build
```
Starts MySQL 8.0 (`3306`), Spring Boot backend (`8080`), and Vite frontend (`5173`). See [DEPLOY.md](DEPLOY.md) for Render + Vercel deployment instructions.

---

## 8. How to Run Tests

### Backend Tests (Isolated H2 Database — No External DB or API Keys Needed)
```powershell
cd healthcare-system
./mvnw test
```
Verified test suite (**40 tests run, 0 failures, 0 errors, 0 skipped**):
- `SecurityMockMvcTest` (10 tests): Auth, RBAC (`401`/`403`), IDOR prevention, DTO password non-disclosure, validation (`400`), privilege-escalation blocking.
- `AppointmentServiceTest` (10 tests): Booking, conflict handling (`409`), doctor approval guard (`400`), cancellation (`NO_SHOW` & 2-hour lock guards), completion, rescheduling.
- `AuthServiceTest` (8 tests): Registration, duplicate email (`409`), login/wrong password/missing user (`401`), patient/doctor registration, invalid age validation (`400`).
- `SlotServiceTest` (8 tests): Atomic reservation (`reserveSlot`), concurrent conflict (`409`), expired lock recovery, release, bulk slots, break windows, blocked dates.
- `SlotConcurrencyIntegrationTest` (2 integration tests on H2):
  - 16 parallel threads calling `slotService.reserveSlot` -> strictly 1 succeeds, 15 fail with `409 Conflict`.
  - 16 parallel threads calling `appointmentService.bookAppointment` -> strictly 1 succeeds, 15 fail with `409 Conflict`, 1 `Appointment` row persisted.
- `AppointmentBookingIntegrationTest` (1 end-to-end HTTP integration test on H2): Full lifecycle from admin doctor creation and multi-shift schedule generation through patient reservation, second-patient `409 Conflict`, cancellation, slot re-booking, doctor completion/summary, patient review, and deactivation.
- `HealthcareSystemApplicationTests` (1 test): Spring Boot context startup on H2.

### Frontend Checks
```powershell
cd frontend
npm run lint
npm test
npm run build
```
Verified checks: `eslint .` (0 errors, 0 warnings), `node --test tests/frontend.test.mjs` (5/5 passing), and `vite build` (production bundle succeeds).

---

## 9. Example API Request and Response

### 1. Login (`POST /auth/login`)

**Request:**
```http
POST /auth/login HTTP/1.1
Content-Type: application/json

{
  "email": "patient@example.com",
  "password": "SecurePassword123!"
}
```

**Response (`200 OK`, `AuthResponse`):**
```json
{
  "token": "<jwt_bearer_token>",
  "user": {
    "userId": 12,
    "name": "Alice Patient",
    "email": "patient@example.com",
    "phone": "555-0101",
    "role": "PATIENT",
    "isActive": true,
    "profilePicture": null,
    "authProvider": "LOCAL"
  }
}
```

### 2. Reserve a Slot for 3 Minutes (`POST /slot/{id}/reserve`)

**Request:**
```http
POST /slot/41/reserve HTTP/1.1
Authorization: Bearer <jwt_bearer_token>
```

**Response (`200 OK`, `SlotDTO`):**
```json
{
  "slotId": 41,
  "slotDate": "2026-12-12",
  "startTime": "10:00:00",
  "endTime": "10:30:00",
  "isBooked": false,
  "createdAt": "2026-12-11T10:00:00",
  "reservedUntil": "2026-12-11T14:28:00",
  "doctorId": 2
}
```

### 3. Book an Appointment (`POST /appointment/book`)

`AppointmentController.book` accepts query parameters (`@RequestParam`):

**Request:**
```http
POST /appointment/book?patientId=5&doctorId=2&slotId=41&symptoms=Persistent%20mild%20chest%20discomfort HTTP/1.1
Authorization: Bearer <jwt_bearer_token>
```

**Response (`200 OK`, `AppointmentDTO`):**
```json
{
  "appointmentId": 108,
  "status": "BOOKED",
  "createdAt": "2026-12-11T14:26:12",
  "patient": {
    "id": 5,
    "name": "Alice Patient",
    "phone": "555-0101",
    "age": 29,
    "profilePicture": null,
    "gender": "FEMALE",
    "user": {
      "userId": 12,
      "name": "Alice Patient",
      "email": "patient@example.com",
      "phone": "555-0101",
      "role": "PATIENT",
      "isActive": true,
      "profilePicture": null,
      "authProvider": "LOCAL"
    }
  },
  "doctor": {
    "doctorId": 2,
    "user": {
      "userId": 8,
      "name": "Dr. Arjun Mehta",
      "email": null,
      "phone": null,
      "role": "DOCTOR",
      "isActive": true,
      "profilePicture": null,
      "authProvider": "LOCAL"
    },
    "status": "APPROVED",
    "isActive": true,
    "consultationFee": 600
  },
  "slot": {
    "slotId": 41,
    "slotDate": "2026-12-12",
    "startTime": "10:00:00",
    "endTime": "10:30:00",
    "isBooked": true,
    "createdAt": "2026-12-11T10:00:00",
    "reservedUntil": null,
    "doctorId": 2
  },
  "meetingUrl": "https://meet.jit.si/healthcareplus-dr--arjun-mehta-41",
  "summary": null,
  "symptoms": "Persistent mild chest discomfort",
  "medicalHistoryPdf": null
}
```

---

## 10. Error Handling and Validation

Bean Validation (`@Valid`) and `GlobalExceptionHandler` return structured JSON error responses without exposing stack traces:

- **`400 Bad Request`** — Invalid DTO fields (e.g., malformed email or blank password on `POST /auth/login`):
  ```json
  {
    "timestamp": "2026-12-11T14:30:00",
    "status": 400,
    "error": "Bad Request",
    "message": "Invalid email format",
    "path": "/auth/login",
    "validationErrors": {
      "email": "Invalid email format",
      "password": "Password is required"
    }
  }
  ```
- **`401 Unauthorized`** — Invalid login credentials or deactivated account (`isActive == false`).
- **`403 Forbidden`** — Role mismatch or ownership (IDOR) violation enforced by `SecurityConfig` and `SecurityUtils.requireOwnerOrAdmin`.
- **`404 Not Found`** — Missing doctor, patient, slot, or appointment (`ResourceNotFoundException` or `ResponseStatusException`).
- **`409 Conflict`** — Duplicate email registration, overlapping slot creation, or concurrent slot reservation/booking collision (`"Slot is already booked or currently reserved by another patient"`).
- **`500 Internal Server Error`** — Generic `"An unexpected internal error occurred"` without leaking exception internals.

---

## 11. Security and Configuration Notes

- **Stateless JWT & Password Hashing**: `JwtUtil` signs HS256 tokens using `JWT_SECRET` (validated via `@PostConstruct` to be at least 32 characters; startup fails fast otherwise). Passwords are hashed with `BCryptPasswordEncoder`, `User.password` uses `@JsonProperty(access = WRITE_ONLY)`, `User.googleId` uses `@JsonIgnore`, and controllers return DTOs instead of raw JPA entities.
- **Role & Ownership Enforcement**: Public signup endpoints force `PATIENT` (or `PENDING` `DOCTOR` via `/auth/doctor/register`) and never allow `ADMIN` self-registration. Endpoints enforce Spring Security role rules and `SecurityUtils.requireOwnerOrAdmin` ownership checks.
- **External Integrations**: Google OAuth verifies ID tokens server-side and returns `503` if `GOOGLE_CLIENT_ID` is unconfigured. Gemini AI, SMTP Mail, Twilio SMS, and Razorpay default to safe fallback/simulated modes when keys are absent.
- **Secrets Hygiene**: `.env`, `frontend/.env`, and local credential note files are excluded via `.gitignore`; only `.env.example` templates with placeholders are committed. *(Note: Early project commits before security hardening contained hardcoded test/development credentials that were subsequently removed in commit `e12af9b`; any keys from prior history should be treated as rotated.)*

---

## 12. Known Limitations and Future Improvements

### Known Limitations
- **Test vs. Runtime Database**: Automated tests execute against H2 in-memory (`MODE=MySQL`), whereas local/production runs use MySQL or PostgreSQL. Live external APIs (Gemini, Google OAuth, Gmail SMTP, Twilio real SMS, Razorpay real mode) are not exercised in automated CI without credentials.
- **Schema Management**: Uses Hibernate `spring.jpa.hibernate.ddl-auto=update` rather than versioned migration scripts.
- **Stateless JWT Logout**: Client logout clears `localStorage`; issued tokens remain valid until expiration (`JWT_EXPIRATION_MS`) as there is no server-side revocation list.
- **Single-Instance Locking & Scheduling**: Atomic DB row updates and `@Scheduled` jobs target single-node or standard RDBMS deployments rather than a distributed lock coordinator.

### Future Improvements
- Introduce Flyway or Liquibase migrations for deterministic schema versioning across environments.
- Add refresh tokens, server-side token revocation, and password-reset endpoints.
- Integrate signed Cloudinary uploads in place of mock upload previews.
- Add distributed locking (e.g., Redis/Redisson) and ShedLock for scheduled jobs if scaling to multiple backend instances.
- Add React code-splitting (`React.lazy`) to reduce the main frontend bundle size.

---

## 13. AI Tools Disclosure

In the spirit of transparent engineering, the following AI tools were used during development and submission preparation:

- **GitHub Copilot**: Used for inline code completion and boilerplate assistance during initial full-stack development.
- **Claude / Cursor**: Used during development for code exploration, debugging assistance, and refactoring suggestions.
- **Antigravity (AI Coding Assistant)**: Used during the post-development audit and submission preparation phase to inspect the codebase, diagnose security/concurrency/persistence issues, expand automated unit and integration tests, clean up temporary artifacts, and prepare repository documentation.
