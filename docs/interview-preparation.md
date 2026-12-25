# CivicFix — Interview Preparation Guide

Everything below is explained at fresher level, using *this project's actual code* as the example.

---

## 1. Java concepts used

### OOP
- **Classes/objects**: `Complaint`, `User`, `Department` are plain Java classes with private fields + getters/setters (JavaBeans style — required for JSON serialization and JDBC mapping).
- **Encapsulation**: fields are `private`; access only via getters/setters.
- **Constructor injection**: every service/repository takes dependencies via its constructor — e.g. `AdminService(ComplaintRepository, …)`. This makes the class testable (you can pass mocks) and dependencies explicit.

### Collections
- `List`, `Map`, `Optional`, `Set` are used throughout. Key examples:
  - `Optional<User>` from `findByEmail()` — forces you to handle "maybe absent" instead of null crashes.
  - `Map<String, Long>` for dashboard stats (`GROUP BY` results).
  - `Map<ComplaintStatus, Set<ComplaintStatus>>` inside `TransitionRules` — a lookup table of allowed transitions.

### Exception handling
- **Checked vs unchecked**: our code throws unchecked exceptions (`IllegalArgumentException`, custom `ResourceNotFoundException`, `InvalidStatusTransitionException`).
- **Custom exceptions**: `ResourceNotFoundException` → 404, `DuplicateResourceException` → 409, `InvalidStatusTransitionException` → 409, all mapped centrally in `GlobalExceptionHandler` — controllers never write try/catch.
- **try-with-resources / finally**: used implicitly by JdbcTemplate; `ActiveAccountFilter` pattern shows filter-chain error handling.

### Interfaces & polymorphism
- Repositories aren't behind interfaces (kept simple), but Spring Security's `UserDetailsService` **is** an interface — `CustomUserDetailsService implements UserDetailsService` and `SecurityUser implements UserDetails`. Spring calls *your* implementation without knowing the concrete class — that's the **Strategy/Adapter** pattern.

### Dependency injection (the core Spring idea)
- You never write `new AdminService(...)` in production code. You annotate the class `@Service`/`@Repository`, Spring creates **one shared instance (bean)** and injects it where needed. `@Autowired` on constructors (or just the constructor itself in Spring 4.3+) wires it automatically.
- **Why it matters for interviews**: loose coupling (swap implementations), testability (inject mocks).

---

## 2. Spring Boot concepts used

### Layers
- `@RestController` + `@RequestMapping`/`@GetMapping`/`@PostMapping` — HTTP endpoints.
- `@Service` — business logic (`@Transactional` methods).
- `@Repository` — data access (with JdbcTemplate).
- `@Component` — the security filter.

### DTOs vs entities
- **Entity/model** (`Complaint`, `User`) mirrors DB rows.
- **DTO** (`ComplaintRequest`, `ComplaintResponse`, `UserResponse`) is the API contract. `UserResponse` literally has **no password field**, so hashes can't leak — a design-level security choice.

### Validation
- `jakarta.validation` annotations on DTO fields: `@NotBlank`, `@Email`, `@Size`, `@NotNull`, `@Pattern`. `@Valid` on the controller parameter triggers it; failures → 400 with `fieldErrors` via `MethodArgumentNotValidException` handler.

### Exception handling
- `@RestControllerAdvice` + `@ExceptionHandler` — one class maps every exception type to an HTTP status + JSON body. Interview tip: "global exception handling keeps controllers clean and gives consistent API errors."

### Spring Security (the biggest interview topic here)
- **Authentication vs authorization**: authentication = "who are you" (login, session); authorization = "what may you do" (`hasRole`, service checks).
- **`UserDetailsService`**: `loadUserByUsername(email)` loads the user; `SecurityUser implements UserDetails` adapts our `User` to Spring's interface (`getAuthorities()` returns `ROLE_CITIZEN` etc.).
- **`AuthenticationManager.authenticate(...)`** verifies the password — BCrypt comparison happens inside `DaoAuthenticationProvider`.
- **Session persistence**: `HttpSessionSecurityContextRepository.saveContext()` writes the SecurityContext into the HTTP session; `SecurityContextHolderFilter` restores it on each request.
- **Session fixation**: `request.changeSessionId()` after login gives the session a new ID so an attacker can't fixate it.
- **Logout**: Spring's `LogoutFilter` intercepts `POST /api/auth/logout`, invalidates the session, deletes `JSESSIONID`.
- **`isEnabled()`**: returning `user.isActive()` makes deactivated accounts fail login with `DisabledException`.
- **`ActiveAccountFilter`**: a `OncePerRequestFilter` placed after `SecurityContextHolderFilter` re-checks `is_active` from the DB on *every* request — closes the "still-valid session after deactivation" hole. Explain it as "defense in depth + immediate revocation without a session registry."
- **CSRF**: `CookieCsrfTokenRepository.withHttpOnlyFalse()` stores the token in a readable `XSRF-TOKEN` cookie; clients echo it in `X-XSRF-TOKEN`. Stateless APIs can disable CSRF; **session-cookie APIs cannot** — this is a classic interview question.
- **CORS**: explicit origin list + `allowCredentials=true`. Never `*` with credentials — browsers reject it anyway.

### Transactions
- `@Transactional` on service methods that do multiple writes (status + history; complaint + attachment + history). Any `RuntimeException` → automatic rollback. Interview tip: "it works via AOP proxy — the method runs inside a transaction boundary managed by `PlatformTransactionManager`."

### File upload
- `spring.servlet.multipart.max-file-size=5MB`; `MultipartFile` in controllers; `FileStorageService` validates extension **and magic bytes** (real file signature, not just the claimed type), generates UUID filenames, blocks path traversal.

---

## 3. Spring JDBC (JdbcTemplate) concepts used

This project deliberately avoids JPA — great interview differentiator. Be ready to explain:

- **`JdbcTemplate`**: Spring's helper that handles connection/statement/exception boilerplate. You write SQL strings + parameters; it does the plumbing.
- **Prepared statements / `?` params**: `jdbcTemplate.update("… WHERE id = ?", id)` — parameters are bound safely → **SQL-injection-proof**. Rule: never concatenate user input into SQL.
- **`RowMapper`**: `(rs, rowNum) -> { … }` converts each `ResultSet` row into a Java object — our repositories all use this.
- **`queryForObject` / `query` / `update`**: single value / list / write operations.
- **`GeneratedKeyHolder`**: captures auto-increment IDs after INSERT (with `Statement.RETURN_GENERATED_KEYS`).
- **Dynamic SQL with safe params**: `ComplaintRepository.search()` builds `WHERE` clauses in a `StringBuilder` but keeps **every value as a `?` parameter** collected in an `ArrayList<Object>` — filtering without injection.
- **Pagination in SQL**: `LIMIT ? OFFSET ?` + separate `COUNT(*)` — efficient; no in-memory paging.
- **Joins**: detail queries JOIN `users`/`departments` to fetch display names in one query (avoids N+1).
- **Aggregates**: `COUNT(*)`, `GROUP BY status/category/department`, `AVG(TIMESTAMPDIFF(...))`, conditional `SUM(status='X')` for staff workload — all real SQL in `ComplaintRepository`/`StaffAssignmentRepository`.
- **Upsert**: `INSERT … ON DUPLICATE KEY UPDATE` used in `staff_assignments` (though reassignment currently uses delete+insert for clarity).
- **Transactions at JDBC level**: `@Transactional` maps to JDBC commit/rollback via Spring's transaction manager.

### Why JdbcTemplate over JPA (likely follow-up)
"Full control over SQL, no ORM magic, easier to explain, lighter footprint; the trade-off is manual mapping which RowMapper handles cleanly."

---

## 4. MySQL concepts used

- **Primary keys**: auto-increment BIGINTs; `user_roles.user_id` is itself the PK → one role per user **enforced by the database**.
- **Foreign keys**: every relationship constrained (`complaints.citizen_id → users.id`, etc.) — referential integrity.
- **UNIQUE constraints**: email, department name, complaint code — duplicates rejected at DB level even if app code misses it.
- **ENUMs**: `status`, `priority`, `file_type` — value-level constraints.
- **Indexes**: on FK columns and query paths (status, citizen_id, sla_due_at).
- **Transactions**: multi-table writes commit/rollback together.
- **Migrations**: additive `ALTER TABLE … ADD COLUMN` scripts in `db/` — never destructive.
- **Aggregates**: `COUNT`, `GROUP BY`, `AVG`, `TIMESTAMPDIFF` for dashboard stats.
- **`ON DUPLICATE KEY UPDATE`** and `INSERT … SELECT … WHERE NOT EXISTS` in seeds.

---

## 5. React concepts used

- **Components & JSX**: every page is a function component returning JSX.
- **Props**: data flows down — e.g. `ComplaintDetail` receives `complaintId`, `actions`, `onComplaint`.
- **`useState`**: local state (form fields, loading, errors, modal visibility).
- **`useEffect`**: side effects — fetch on mount (`[]` deps), refetch on id change.
- **Custom hook pattern**: `useAuth()` exposes `{user, login, logout}` from `AuthContext` — Context API for global auth state without prop drilling.
- **Context API**: `AuthProvider` wraps the app; `useContext` consumers read it.
- **React Router 7**: `BrowserRouter`, nested `<Routes>`/`<Route>` with `<Outlet/>` — `ProtectedRoute` → `Layout` → `RoleRoute` composition.
- **Protected routes**: guards redirect anonymous → `/login` (with `?from`), wrong role → `/unauthorized`. UI-level only — backend still enforces.
- **Axios**: single instance (`withCredentials`), **request interceptor** adds the CSRF header, **response interceptor** normalizes errors into friendly `Error` objects with `.status`/`.data`.
- **`FormData`**: multipart uploads for complaint photos and staff proof — bypasses JSON; browser sets the boundary.
- **Conditional rendering**: action buttons appear only for valid lifecycle states (mirrors `TransitionRules` — backend remains authoritative).
- **Derived data**: staff dashboard counts computed from the fetched assignments array.

---

## 6. Testing concepts used

- **JUnit 5**: `@Test`, `@BeforeEach`, assertions (`assertEquals`, `assertThrows`, `assertTrue`).
- **Mockito**: `@Mock`, `@InjectMocks`-style manual construction, `when().thenReturn()`, `verify()`, `never()`, `ArgumentCaptor`, `any()/eq()` matchers.
- **Unit vs integration**: service tests mock repositories (fast, logic-only); `AuthControllerIntegrationTest` uses `@WebMvcTest` + `MockMvc` to run the **real security filter chain** without a DB.
- **Real vs mock encoder**: `AdminUserServiceTest` uses a *real* `BCryptPasswordEncoder` to prove passwords are genuinely hashed.

---

## 7. The 2-minute explanation

> "CivicFix is a civic-issue management platform. Citizens register and report problems with photos; admins verify and assign them to departments and field staff; staff must upload photo proof to start and finish work; citizens confirm or reopen. Backend is Spring Boot with plain JdbcTemplate — no JPA — on MySQL. Auth is session-based Spring Security with BCrypt, CSRF, session-fixation protection, and a filter that re-checks account status every request. The complaint lifecycle is a nine-state machine enforced in the service layer with every transition written to an audit table in the same transaction. SLA deadlines are priority-based and recalculated on priority changes. Frontend is a React SPA with Axios session credentials, CSRF interceptor, Context auth and role-based routes. 79 automated tests cover services, transitions, file validation and the security chain."

## 8. The 5-minute explanation (add these details)

- Schema: 9 tables, normalized roles, `user_roles` PK enforcing single role, `staff_assignments` as current-state + `complaint_history` as audit.
- Lifecycle enforcement: `TransitionRules` map per role; illegal jumps → 409.
- Transactions: `@Transactional` around status+history, assignment+status, upload+metadata.
- File security: extension + magic-byte signature + 5MB + UUID names + path-traversal guard + authorized download endpoint (no public `/uploads`).
- Rollback file cleanup via `TransactionSynchronization` — DB rolls back, disk file gets deleted.
- Assignment hardening: staff must be active, belong to the target department; reassignment deletes old rows so previous staff lose access instantly.
- Avg resolution time computed from `complaint_history` timestamps, not `updated_at`.
- Dashboard: all real SQL aggregates — `GROUP BY`, conditional `SUM`, `AVG(TIMESTAMPDIFF)`.
- Security layers: URL role rules → principal identity → service ownership checks → DB constraints.

## 9. 30 likely interview questions

**Architecture**
1. *Walk me through a request from React to MySQL.* → Axios → Vite proxy → Security chain (CORS→CSRF→context→ActiveAccountFilter→authz) → controller → service (rules+tx) → repository (JdbcTemplate SQL) → MySQL.
2. *Why three layers for authorization?* → URL rules stop wrong roles early; principal identity prevents trusting client IDs; service checks enforce ownership/assignment; DB constraints are the last backstop.
3. *Why not JPA?* → explicit SQL control, no lazy-loading surprises, easier to explain; RowMapper handles mapping.
4. *Why sessions instead of JWT?* → server-side revocation (deactivation works instantly), no token storage, simpler for a portfolio; trade-off is sticky-session/scaling concerns.

**Spring/Security**
5. *How does login work?* → `AuthenticationManager` verifies BCrypt via `DaoAuthenticationProvider` → build SecurityContext → create session → `changeSessionId()` → `saveContext()` into session.
6. *What is CSRF and why is it needed here?* → forged cross-site requests ride the ambient session cookie; token in `XSRF-TOKEN` cookie must be echoed in `X-XSRF-TOKEN` header — browsers can't read/set it cross-origin for attackers.
7. *How do you stop a deactivated user mid-session?* → `isEnabled()` only runs at login, so `ActiveAccountFilter` re-reads `is_active` per request, invalidates session, returns 401.
8. *How are roles represented?* → `ROLE_CITIZEN/STAFF/ADMIN` authorities from `user_roles`+`roles`; `hasRole("ADMIN")` on `/api/admin/**`.
5b. *How do you prevent privilege escalation?* → registration hardcodes CITIZEN; staff creation is admin-only and sets role server-side; no endpoint accepts a role field.

**JDBC/SQL**
9. *How do you prevent SQL injection?* → every value is a `?` bind parameter; dynamic filters collect params in a list — SQL string contains no user data.
10. *How do you get the new ID after INSERT?* → `GeneratedKeyHolder` + `Statement.RETURN_GENERATED_KEYS`.
11. *What is a RowMapper?* → converts each result row to an object; used for all entity mapping.
12. *How is pagination done?* → `LIMIT ? OFFSET ?` in SQL + `COUNT(*)` — page/size clamped in the DTO.
13. *How are dashboard stats computed?* → `COUNT(*)`, `GROUP BY`, conditional `SUM(status='X')`, `AVG(TIMESTAMPDIFF(SECOND,…)/3600)` — all SQL, nothing hardcoded.
14. *Why is avg resolution from history, not updated_at?* → `updated_at` changes on any later edit; `complaint_history` records the true transition timestamp.

**Business logic**
15. *How is the lifecycle enforced?* → `TransitionRules` whitelist per role; invalid → `InvalidStatusTransitionException` → 409.
16. *What happens on reassignment?* → old `staff_assignments` rows deleted (access revoked), new row inserted, history entry written — one transaction.
17. *How are complaint codes unique under concurrency?* → derived from auto-increment PK after insert; UNIQUE constraint is the backstop.
18. *How is SLA calculated?* → priority→days map at assignment; recalculated from "now" on priority change for assigned complaints.
19. *How are uploads secured?* → extension + magic bytes + size + UUID name + no public path + authorized download.
20. *What happens if a transaction fails after file upload?* → `TransactionSynchronization` deletes the file on rollback — no orphans.

**React**
21. *How does the frontend know who's logged in after refresh?* → `AuthContext` calls `/api/auth/me` on mount; session cookie restores state.
22. *How is CSRF handled in Axios?* → interceptor reads `XSRF-TOKEN` cookie → sets `X-XSRF-TOKEN` header on mutations.
23. *Why `withCredentials`?* → tells the browser to send the session cookie cross-origin.
24. *How do protected routes work?* → `ProtectedRoute`/`RoleRoute` wrappers check `useAuth()`; backend still enforces — UI is convenience only.
25. *How are file uploads done?* → `FormData` + `multipart/form-data`; axios sets the boundary automatically.

**Testing**
26. *Unit vs integration test?* → unit = service+mocked repos (logic); integration = `@WebMvcTest`+`MockMvc` runs real security chain without DB.
27. *What does `verify()` do?* → asserts a mock method was called with expected args — proves side effects happened.
28. *Why a real BCrypt encoder in one test?* → proves passwords are genuinely hashed, not stored plain — cheap enough to run for real.

**Misc**
29. *Biggest technical challenge?* → session deactivation enforcement + rollback-safe file cleanup — both solved without extra infrastructure.
30. *What would you improve next?* → email/SMS notifications, scheduled SLA alerts, S3 storage, WebSocket status updates, pagination on staff assignments, refresh-token-free hardening, load testing.

## 10. Honest limitations (say these proactively)

- Real-MySQL end-to-end run pending your local DB credentials (all logic is unit/integration tested; SQL verified by inspection + defensive parameterization).
- One extra indexed DB read per authenticated request (ActiveAccountFilter) — acceptable; a TTL cache could optimize.
- `staffWorkloadFor` reuses the all-staff query — fine at portfolio scale.
- No automated frontend unit tests (kept dependency-light; manual checklist provided).
- Single-node deployment assumptions (session affinity if scaled horizontally).
- `dateFrom/dateTo` filters are browser-local-time ISO strings.
