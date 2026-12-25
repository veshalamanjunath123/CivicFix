# CivicFix — Smart Civic Issue Reporting & Resolution Platform

A full-stack civic complaint management system where **citizens report public-infrastructure problems** (potholes, broken streetlights, drainage issues…) and **government staff resolve them** through a controlled, auditable workflow.

> Built as a portfolio project demonstrating session-based Spring Security, JDBC-only data access, enforced state machines, file-upload security and a role-based React UI.

---

## Problem statement

Citizens have no structured channel to report civic issues, and there is no accountability trail showing *who* handled a complaint, *when*, and *what proof of work* was provided. CivicFix solves this with a role-based workflow, mandatory photo evidence at every work stage, SLA tracking and a complete audit history.

## Objectives

- Let any citizen register and submit a complaint with a photo — **no admin involvement needed to start**.
- Route complaints through a strict lifecycle enforced in the service layer.
- Require photo proof when staff start and complete work.
- Give admins real-time dashboards, SLA/overdue tracking and staff workload analytics.
- Keep every action auditable via `complaint_history`.

## Main features

| Area | Features |
|---|---|
| Citizen | Register/login, submit complaint (multipart + photo), filter/paginate own complaints, detail view with timeline, comments, confirm resolution, reopen with reason |
| Staff | View only own assignments, start work (photo required), complete work (photo + remarks required), comment |
| Admin | Review → verify → reject(with reason) → assign(dept + staff + priority), change priority (SLA recalculated), departments CRUD, staff & citizen account management, workload stats, overdue list, dashboard analytics |
| Platform | Session auth (no JWT), BCrypt, CSRF protection, role-based routing, secure attachment downloads, file signature validation |

## Technology stack

**Backend** — Java 17 · Spring Boot 3.5.16 · Spring MVC · **Spring JDBC (JdbcTemplate only — no JPA/Hibernate)** · MySQL 8 · Spring Security (session auth) · BCrypt · Maven · JUnit 5 + Mockito

**Frontend** — React 18 · JavaScript · Vite · React Router 7 · Axios · CSS3 design system · lucide-react icons

## Architecture

```
React SPA (Vite, :3000)  ──/api proxy──▶  Spring Boot (:8080)  ──▶  MySQL (civicfix_db)
        session cookie JSESSIONID + XSRF-TOKEN (CSRF)         JdbcTemplate parameterized SQL
```

- Controllers handle HTTP only; services hold business logic + authorization; repositories hold all SQL.
- Authentication is **server-side session** based — no tokens in localStorage.
- Files are stored on disk as UUID names; only metadata + secure download URLs in the DB/API.

See [`docs/architecture.md`](docs/architecture.md) for the full picture.

## Database design

9 tables: `roles`, `users`, `user_roles` (one role/user), `departments`, `staff_assignments`, `complaints`, `complaint_history`, `complaint_comments`, `complaint_attachments`.

See [`docs/database-design.md`](docs/database-design.md) for ERD, columns and constraints.

## Repository layout

```
backend/src/main/java/com/civicfix/
  config/       SecurityConfig (session+CSRF+CORS), WebConfig removed
  controller/   Auth, Complaint, Admin, Staff, Attachment controllers
  service/      AuthService, ComplaintService, AdminService, AdminUserService,
                DepartmentService, StaffService, TransitionRules, FileStorageService
  repository/   JdbcTemplate repositories (User, Role, Complaint, History,
                Comment, Attachment, Department, StaffAssignment)
  model/        Entities (User, Complaint, Department, …)
  dto/          Request/response objects (never expose entities or passwords)
  security/     SecurityUser, CustomUserDetailsService, ActiveAccountFilter
  exception/    GlobalExceptionHandler + typed exceptions
frontend/src/
  api/          axios instance (withCredentials + CSRF interceptor) + 4 API modules
  context/      AuthContext (session restore via /api/auth/me)
  components/   Layout, route guards, StatusBadge, Pagination, Modal, shared ComplaintDetail
  pages/        auth/, citizen/, staff/, admin/, common/
```

## API overview

~30 REST endpoints under `/api/**`. Highlights:

- `POST /api/auth/register|login`, `POST /api/auth/logout`, `GET /api/auth/me`
- `POST /api/complaints` (multipart), `GET /api/complaints/my` (filters+pagination)
- `POST /api/complaints/{id}/comments|confirm|reopen`
- `POST /api/admin/complaints/{id}/review|verify|reject|assign`, `PATCH …/priority`
- `GET/POST/PUT/PATCH /api/admin/departments|staff|citizens`, `GET …/workload`, `GET …/dashboard/stats`
- `GET /api/staff/assignments`, `POST …/{id}/start|complete` (multipart proof)
- `GET /api/attachments/{id}/download` (authorized)

Full reference: [`docs/api-documentation.md`](docs/api-documentation.md)

## Authentication & authorization

- **Session-based**: login creates an HTTP session, rotates the session ID (fixation protection) and stores the SecurityContext server-side. `JSESSIONID` cookie is `HttpOnly`, `SameSite=Lax`.
- **CSRF**: enabled via `CookieCsrfTokenRepository`; the `XSRF-TOKEN` cookie is echoed back in the `X-XSRF-TOKEN` header by an Axios interceptor.
- **Roles**: `CITIZEN` (own complaints only), `STAFF` (assigned complaints only), `ADMIN` (everything). Enforced at three layers: URL rules → `@AuthenticationPrincipal` identity → service-level ownership checks.
- **Deactivation**: `ActiveAccountFilter` re-checks `is_active` on every authenticated request — a deactivated user loses access immediately, not just at next login.
- Public registration **always** creates CITIZEN accounts; staff/admin accounts are admin-created only.

## Complaint lifecycle

```
SUBMITTED ──review──▶ UNDER_REVIEW ──verify──▶ VERIFIED ──assign──▶ ASSIGNED
    │                      │                                          │ start(work)
    └──reject──▶ REJECTED  └──reject──▶ REJECTED                IN_PROGRESS
                                                                    │ complete(work+remarks)
                                                              RESOLVED ──citizen confirm──▶ CITIZEN_CONFIRMED
                                                                   │ citizen reopen
                                                              REOPENED ──re-assign──▶ ASSIGNED
```

Transitions are whitelisted per role in `TransitionRules`; every change writes a `complaint_history` row inside the same `@Transactional` block as the status update.

## SLA

Set at assignment: `sla_due_at = now + {CRITICAL:1d, HIGH:3d, MEDIUM:7d, LOW:14d}`. Changing priority on an assigned complaint **recalculates** the SLA from that moment. Overdue = `sla_due_at < NOW()` and status not terminal.

## Installation

### Prerequisites

- JDK 17+ (developed on JDK 25 — `java.version=17` target works on both)
- Maven 3.9+
- MySQL 8+
- Node.js 18+

### 1. Database setup (MySQL Workbench or CLI)

```sql
CREATE DATABASE IF NOT EXISTS civicfix_db;
CREATE USER IF NOT EXISTS 'civicfix'@'localhost' IDENTIFIED BY 'choose_a_strong_password';
GRANT ALL PRIVILEGES ON civicfix_db.* TO 'civicfix'@'localhost';
FLUSH PRIVILEGES;
```

Then run, in order:

```
schema.sql   -- creates all 9 tables (run once on a fresh DB)
data.sql     -- seeds roles, departments and demo accounts
```

Both scripts contain `USE civicfix_db;` — run them against your MySQL server as an admin user. For an **existing** database created by an older version, apply the scripts in `db/` (`migration_v1_to_v2.sql`, `migration_v2_to_v3.sql`) instead — they are additive and preserve data.

### 2. Backend

```powershell
cd backend
$env:DB_USERNAME="civicfix"; $env:DB_PASSWORD="choose_a_strong_password"
mvn spring-boot:run          # http://localhost:8080
```

### 3. Frontend

```powershell
cd frontend
npm install
npm run dev                  # http://localhost:3000 (proxies /api -> :8080)
```

Production frontend build: `npm run build` → serve `frontend/dist` statically (see `docs/deployment.md`).

## Environment variables

| Variable | Purpose | Default |
|---|---|---|
| `DB_USERNAME` | MySQL user | `root` |
| `DB_PASSWORD` | MySQL password | **required** |
| `COOKIE_SECURE` | `Secure` flag on session cookie — set `true` behind HTTPS | `false` |
| `VITE_API_URL` | Frontend axios base URL for split-origin deployments | `''` (same-origin/proxy) |

## Demo accounts (local development only — change before any real use)

| Role | Email | Password |
|---|---|---|
| ADMIN | `admin@civicfix.app` | `Admin@123` |
| STAFF | `staff@civicfix.app` | `Staff@123` |
| CITIZEN | `citizen@civicfix.app` | `Citizen@123` |

> ⚠️ These are seeded with BCrypt hashes for local demos. **Never deploy with them.**

## Testing

```powershell
cd backend; mvn clean test    # 79 tests: unit (Mockito) + MockMvc integration
cd frontend; npm run lint     # ESLint (react + react-hooks)
npm run build                 # production bundle check
```

See [`docs/testing-guide.md`](docs/testing-guide.md).

## Demo

A step-by-step demo script is in [`docs/demo-script.md`](docs/demo-script.md). Screenshots can be added under `docs/screenshots/`.

## Future improvements

Email notifications on status changes · scheduled SLA breach alerts · file-storage abstraction (S3) · complaint upvoting · map view for geo-tagged complaints · refresh-token-free SPA session hardening · pagination on staff assignments endpoint · admin audit-log page.

## License

Portfolio project — all rights reserved.
