# HealthCare+ Deployment Guide

Step-by-step guide for deploying HealthCare+ to **Render** (Spring Boot Backend + PostgreSQL Database) and **Vercel** (React + Vite Frontend), or running locally using **Docker Compose**.

---

## 1. Local Deployment with Docker Compose

To run the complete system locally with MySQL, backend, and frontend:

```bash
docker compose up --build
```

- **Frontend**: http://localhost:5173
- **Backend API**: http://localhost:8080
- **API Health Check**: http://localhost:8080/health
- **Swagger UI**: http://localhost:8080/swagger-ui/index.html
- **MySQL**: localhost:3306

---

## 2. Deploy Backend & Database on Render

### Step 2.1: Create PostgreSQL Database on Render
1. Log into your [Render Dashboard](https://dashboard.render.com).
2. Click **New +** -> **PostgreSQL**.
3. Set the following fields:
   - **Name**: `healthcare-db`
   - **Database**: `healthcare_system`
   - **User**: `healthcare_user`
   - **Region**: Choose the region closest to your users (e.g., `Oregon`).
4. Click **Create Database**.
5. Once provisioned, locate the **Internal Database URL** (or hostname, port, database, user, password).

### Step 2.2: Create Backend Web Service on Render
1. Click **New +** -> **Web Service**.
2. Connect your Git repository.
3. Select **Docker** as the runtime.
4. Set **Dockerfile Path**: `Dockerfile`.
5. Under **Health Check Path**, enter: `/health`.
6. Add the following **Environment Variables** in the Render Web Service dashboard:

| Variable Name | Required | Example / Description |
|---|---|---|
| `DB_URL` | **Yes** | `jdbc:postgresql://<host>:<port>/<dbname>` (derived from Render PostgreSQL) |
| `DB_USERNAME` | **Yes** | Render PostgreSQL user |
| `DB_PASSWORD` | **Yes** | Render PostgreSQL password |
| `DB_DRIVER` | **Yes** | `org.postgresql.Driver` |
| `DB_DIALECT` | **Yes** | `org.hibernate.dialect.PostgreSQLDialect` |
| `JWT_SECRET` | **Yes** | Strong secret string with **minimum 32 characters** |
| `APP_SECURITY_ENABLED` | **Yes** | `true` |
| `CORS_ALLOWED_ORIGINS` | **Yes** | `https://<your-vercel-domain>.vercel.app,http://localhost:5173` |
| `SEED_DB` | No | `true` to auto-seed initial demo dataset; `false` to skip |
| `RAZORPAY_MODE` | No | `simulated` (default) |
| `TWILIO_MODE` | No | `simulated` (default) |
| `GEMINI_API_KEY` | No | (Optional) Your Google Gemini API key |
| `GOOGLE_CLIENT_ID` | No | (Optional) Your Google OAuth Client ID |
| `MAIL_USERNAME` | No | (Optional) SMTP sender email |
| `MAIL_PASSWORD` | No | (Optional) SMTP app password |

7. Click **Create Web Service**.
8. Once deployment finishes, note your backend URL: `https://<your-render-service>.onrender.com`.
9. Test the health endpoint: `https://<your-render-service>.onrender.com/health`.

---

## 3. Deploy Frontend on Vercel

### Step 3.1: Connect Project to Vercel
1. Log into your [Vercel Dashboard](https://vercel.com).
2. Click **Add New...** -> **Project**.
3. Import your Git repository.
4. Configure the project settings:
   - **Framework Preset**: `Vite`
   - **Root Directory**: `frontend`
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`

### Step 3.2: Configure Environment Variables on Vercel
Before clicking Deploy, expand **Environment Variables** and add:

| Variable Name | Required | Value |
|---|---|---|
| `VITE_API_URL` | **Yes** | `https://<your-render-service>.onrender.com` (Your Render backend URL without trailing slash) |
| `VITE_GOOGLE_CLIENT_ID` | No | (Optional) Your Google OAuth Client ID matching backend |

5. Click **Deploy**.
6. Once deployed, copy your production frontend URL (e.g. `https://healthcare-plus.vercel.app`).

### Step 3.3: Link CORS Origins
1. Return to your Render backend service dashboard.
2. Update `CORS_ALLOWED_ORIGINS` to include your Vercel URL:
   ```
   https://healthcare-plus.vercel.app,http://localhost:5173
   ```
3. Save changes (Render will trigger a quick zero-downtime redeploy).

---

## 4. Post-Deployment Verification Checklist

1. [ ] **Health Endpoint**: `curl https://<backend>/health` returns `{"status":"UP"}`.
2. [ ] **Swagger Documentation**: Open `https://<backend>/swagger-ui/index.html`.
3. [ ] **Frontend Routing**: Navigate to `/login`, `/register`, and reload any route (handled by `vercel.json` rewrites).
4. [ ] **Public Browsing**: View doctors and specializations without logging in.
5. [ ] **Authentication**: Log in with demo accounts (e.g., `admin@healthcare.com` / `admin123`).
