# SMART ATTEND — Smart Attendance Management System

**Institution:** Kishkinda University, Ballari  
**Stack:** React (Vite + Tailwind CSS + Framer Motion + Recharts) · Java 21+ / Spring Boot 3.4 · Spring Security + JWT + BCrypt · MySQL 8+ (with H2 `dev` profile) · Groq AI (Backend-Only) · Cloudflare Turnstile · JavaMailSender SMTP · OpenPDF & Apache POI · ZXing QR

---

## Architecture Overview

- **`frontend/`**: Responsive React SaaS platform featuring:
  - Animated `Smart attend` intro -> **Institution URL Setup** (`https://<subdomain>.smartattend.com`) -> **Common University Login** (full-screen Kishkinda University campus visual + Cloudflare Turnstile CAPTCHA) -> **Mandatory First-Login Password Change** -> role-scoped **Faculty** and **Student** portals.
  - Separate **Administrator Portal Login** at `/admin` (`/admin/login`) with strict role enforcement.
- **`backend/`**: Java Spring Boot REST API with role-based authorization (`@PreAuthorize`), IDOR ownership guards, Cloudflare Turnstile server-side verification, `SecureRandom` 14-character temporary password generation, transaction-safe sequential ID generation (`KUB25CSE001`, `KUB001`), synchronous verified `JavaMailSender` SMTP delivery, audit logging, dynamic expiring QR attendance, PDF/Excel reports, and backend-verified Groq AI analytics.
- **`database/`**: Normalized MySQL schema (`database/schema.sql`) and clean system settings bootstrap (`database/seed.sql`) with zero demo users or fake data.

---

## Setup & Execution

### 1. Database Setup (MySQL)

```sql
SOURCE database/schema.sql;
SOURCE database/seed.sql;
```

### 2. Backend Environment Configuration (`backend/.env`)

Copy `backend/.env.example` to `backend/.env` and set your credentials before starting:

```env
DB_URL=jdbc:mysql://localhost:3306/smartattend?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
DB_USERNAME=root
DB_PASSWORD=your_mysql_password

INITIAL_ADMIN_EMAIL=dvnsabhiram071@gmail.com
INITIAL_ADMIN_PASSWORD=your_strong_initial_admin_password

JWT_SECRET=replace-with-a-long-256-bit-random-secret
GROQ_API_KEY=your_groq_api_key

MAIL_HOST=smtp.gmail.com
MAIL_PORT=587
MAIL_USERNAME=your_smtp_email
MAIL_PASSWORD=your_smtp_app_password
MAIL_FROM=your_smtp_email
MAIL_FROM_NAME=SMART ATTEND - Kishkinda University

TURNSTILE_SITE_KEY=your_cloudflare_turnstile_site_key
TURNSTILE_SECRET_KEY=your_cloudflare_turnstile_secret_key

PORTAL_BASE_URL=http://localhost:5173
```

### 3. Run Backend & Frontend

```bash
# Backend (MySQL default profile, or add --spring.profiles.active=dev for local H2 MySQL mode)
cd backend
mvn spring-boot:run

# Frontend
cd frontend
npm install
npm run dev
```

### 4. Run Tests & Production Builds

```bash
cd backend && mvn test
cd frontend && npm run build
```
