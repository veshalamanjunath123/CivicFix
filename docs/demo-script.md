# CivicFix — Demo Script & Screenshot Checklist

> Run the app first (README → Installation). Use the three seeded accounts.
> Capture real screenshots into `docs/screenshots/` named like `01-login.png`.

## 30-second pitch (interview opener)

> "CivicFix is a complaint-management platform I built end-to-end. Citizens report civic issues with photos; admins verify and route them to the right department and staff; staff must upload photo proof to start and finish work; citizens confirm or reopen. It's Spring Boot + JdbcTemplate + MySQL on the backend with session auth and CSRF, and a React SPA on the frontend. Every status change is written to an audit table inside the same database transaction."

## Demonstration checklist

| # | Action | Where | What to show |
|---|---|---|---|
| 1 | Register a new citizen | `/register` | Form validation, 201 response |
| 2 | Login as citizen | `citizen@civicfix.app` / `Citizen@123` | Lands on citizen dashboard; session persists on refresh (F5) |
| 3 | Submit complaint | "Report an Issue" | Multipart form + image preview → detail page with `CF-…` code |
| 4 | Track complaint | "My Complaints" | Filters (status/category/date), pagination, badges |
| 5 | Comment on complaint | detail → Comments | POST comment appears instantly |
| 6 | Login as admin | `admin@civicfix.app` / `Admin@123` | Admin dashboard: stat cards, by-status/category/department bars, staff workload |
| 7 | Review → verify | complaint detail → Admin actions | Buttons appear per lifecycle state |
| 8 | Assign | Assign modal | Department + staff dropdown filtered to that dept; SLA text on priority modal |
| 9 | Change priority | priority modal | Explains SLA recalculation (CRITICAL 1d etc.) |
| 10 | Reject flow | on a second complaint | Reason required; citizen sees remarks |
| 11 | Login as staff | `staff@civicfix.app` / `Staff@123` | Staff dashboard counts; only assigned complaints visible |
| 12 | Start work | assignment → Start work | Photo required — try submitting without one (error) |
| 13 | Complete work | → Mark complete | Photo + remarks → status RESOLVED |
| 14 | Citizen confirms | back as citizen | Confirm resolution → CITIZEN_CONFIRMED |
| 15 | Reopen flow | on another resolved complaint | Reopen with reason → REOPENED → admin re-assigns |
| 16 | Departments | Admin → Departments | Create/edit/activate-deactivate |
| 17 | Staff mgmt | Admin → Staff | Create staff (BCrypt, dept required), workload column, deactivate |
| 18 | Citizens mgmt | Admin → Citizens | List + activate/deactivate |
| 19 | Overdue | Admin → Complaints | Red OVERDUE panel when SLA passes |
| 20 | Security | DevTools → Application → Cookies | `JSESSIONID` HttpOnly; `XSRF-TOKEN` readable; no tokens in localStorage |
| 21 | Deactivation | Admin deactivates staff → staff refreshes | Next request → 401 (ActiveAccountFilter) |
| 22 | Role guard | citizen visits `/admin` URL | Redirected to `/unauthorized` (403 page) |

## Screenshot list (save under `docs/screenshots/`)

`01-login.png` `02-register.png` `03-citizen-dashboard.png` `04-create-complaint.png` `05-my-complaints.png` `06-complaint-detail-citizen.png` `07-admin-dashboard.png` `08-admin-complaints.png` `09-assign-modal.png` `10-staff-dashboard.png` `11-staff-start-work.png` `12-staff-complete-work.png` `13-admin-departments.png` `14-admin-staff.png` `15-admin-citizens.png` `16-history-timeline.png`

## 2-minute interview explanation

> "CivicFix lets citizens report infrastructure issues with photo evidence. The backend is Spring Boot with plain JdbcTemplate — no JPA — against MySQL. Authentication is session-based Spring Security with BCrypt, CSRF tokens and an extra filter that re-checks account status on every request so deactivated users lose access instantly. Complaints move through a nine-state lifecycle enforced by a transition-rules class; every change writes to complaint_history inside the same transaction. Admins assign work to departments and staff with priority-based SLAs; staff must upload photos to start and finish. The React frontend uses Axios with credentials and a CSRF interceptor, Context for auth state, and role-based routes. I tested it with 79 JUnit/Mockito tests including MockMvc security-chain tests."
