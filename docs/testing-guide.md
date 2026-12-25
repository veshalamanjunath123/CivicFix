# CivicFix — Testing Guide

## Backend — `cd backend && mvn clean test`

**79 tests, all passing.** Two styles, explained for beginners:

### Unit tests (JUnit 5 + Mockito) — `src/test/java/com/civicfix/service/`

- `@ExtendWith(MockitoExtension.class)` — tells Mockito to create mocks before each test.
- `@Mock` — a fake repository; no real DB needed.
- The service is built by hand in `@BeforeEach` with the mocks injected (constructor injection).
- `when(repo.findById(5L)).thenReturn(Optional.of(c))` — "when this is called, pretend it returns this".
- `verify(repo).updateStatus(5L, "VERIFIED")` — "assert this method WAS called with these args".
- `assertThrows(X.class, () -> service.foo())` — "this must throw X".
- `ArgumentCaptor` — captures an argument to assert on values computed inside the method (e.g. SLA timestamp).

| Test class | Covers |
|---|---|
| `TransitionRulesTest` | every allowed/forbidden status transition per role |
| `ComplaintServiceTest` | creation, ownership, filters, confirm/reopen, comments |
| `AdminServiceTest` | review/verify/reject/assign/priority, SLA calc, inactive staff/dept rejection, reassignment cleanup |
| `AdminUserServiceTest` | staff creation (real BCrypt encoder!), duplicate email, dept rules, citizen ops |
| `DepartmentServiceTest` | create/update/activate, duplicate names, self-rename |
| `StaffServiceTest` | start/complete work, mandatory photo/remarks, assignment checks |
| `FileStorageServiceTest` | extension, magic-byte signature, size, path traversal, rollback cleanup |
| `AuthServiceTest` | register (always CITIZEN), duplicate email |

### Integration test — `controller/AuthControllerIntegrationTest`

`@WebMvcTest(AuthController.class)` + real `SecurityConfig` + `ActiveAccountFilter`: exercises the **actual security filter chain** — login, session persistence across requests, logout invalidation, CSRF rejection, role authorization (401/403), and the new **deactivation-kills-session** behavior.

## Frontend — `cd frontend`

```powershell
npm run lint     # ESLint: react + react-hooks rules — currently clean
npm run build    # production bundle must succeed
```

No unit-test runner is configured (kept dependency-light). Manual verification checklist: `docs/demo-script.md`.

## What is and isn't covered

- ✅ Service logic, transitions, authorization rules, file validation, security filter chain — automated.
- ⚠️ Repository SQL is mocked in unit tests; it has been written defensively (parameterized, RowMapper) but **real-MySQL execution is pending** until you run `schema.sql`/`data.sql` and start the backend. The integration test covers the web/security layer without a DB.
