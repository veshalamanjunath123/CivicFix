# CivicFix — Architecture

## High-level flow

```
┌────────────────────┐         HTTPS/HTTP          ┌──────────────────────────┐
│  React SPA (Vite)  │  ─── /api/* (cookie auth) ─▶ │  Spring Boot 3.5 (MVC)   │
│  React Router 7    │                              │  Security filter chain   │
│  Axios + AuthCtx   │  ◀── JSON / ApiError ──────  │  Controllers → Services  │
└────────────────────┘                              │       → Repositories     │
                                                    └───────────┬──────────────┘
                                                                │ JDBC (PreparedStatements)
                                                                ▼
                                                     ┌──────────────────────┐
                                                     │  MySQL 8  civicfix_db│
                                                     │  9 tables, FKs, idx  │
                                                     └──────────────────────┘
                                                    ┌──────────────────────┐
                                                    │  Local disk uploads/ │
                                                    │  UUID filenames only │
                                                    └──────────────────────┘
```

## Request lifecycle (authenticated call)

1. **Browser** sends `JSESSIONID` cookie + `X-XSRF-TOKEN` header (Axios interceptor).
2. **Spring Security filter chain** (`SecurityConfig`):
   - CORS check (explicit localhost origins, `allowCredentials=true`)
   - CSRF validation (cookie-vs-header token)
   - `SecurityContextHolderFilter` restores the session's SecurityContext
   - **`ActiveAccountFilter`** — re-reads `users.is_active`; deactivated → session invalidated + 401
   - Authorization: `/api/admin/**` → `ROLE_ADMIN`, `/api/staff/**` → `ROLE_STAFF`, rest authenticated
3. **Controller** binds DTOs (`@Valid`), extracts the user via `@AuthenticationPrincipal SecurityUser` — **never** from request params.
4. **Service** enforces business rules: lifecycle transitions (`TransitionRules`), ownership/assignment checks, SLA math, BCrypt hashing, file validation.
5. **Repository** runs parameterized `JdbcTemplate` SQL; `RowMapper` → model; `GeneratedKeyHolder` for IDs.
6. **`@Transactional`** wraps multi-write operations (status + history, assignment + status, upload + metadata).
7. **`GlobalExceptionHandler`** maps typed exceptions → clean JSON `ApiError` (400/401/403/404/409/500).

## Package responsibilities

| Package | Responsibility |
|---|---|
| `controller` | HTTP in/out only — no business logic |
| `service` | Business rules, authorization, transactions |
| `repository` | All SQL via JdbcTemplate |
| `model` | DB-row shaped entities |
| `dto` | API contracts; responses never include passwords/paths |
| `security` | UserDetails adapter, per-request active-account filter |
| `exception` | Typed exceptions → HTTP status mapping |

## Frontend architecture

- **`api/`** — one Axios instance (`withCredentials`, CSRF interceptor, error normalization) + thin per-domain modules. Components never call `axios` directly.
- **`context/AuthContext`** — session state; `GET /api/auth/me` on boot restores login after refresh.
- **Route guards** — `ProtectedRoute` (any user) + `RoleRoute` (per-role sections) composed around a shared `Layout`.
- **`ComplaintDetail`** — one shared component renders complaint+history+comments for all 3 roles; each role page injects its own action panel.

## Key design decisions

- **Session auth over JWT** — simpler, revocable server-side, no token storage risk. Trade-off: sticky sessions / shared session store needed for multi-instance deploys.
- **JdbcTemplate over JPA** — explicit SQL, full control, portfolio-friendly; cost is manual mapping.
- **`staff_assignments` = current state only** — reassignment deletes old rows (old staff instantly loses access); audit trail lives in `complaint_history`.
- **UUID filenames on disk** — original names never touch the filesystem; downloads go through an authorized endpoint, never a public `/uploads` path.
- **Rollback file cleanup** — `TransactionSynchronization` deletes newly-written files only if the DB transaction rolls back.
