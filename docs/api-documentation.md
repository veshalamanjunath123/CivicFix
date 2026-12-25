# CivicFix — API Documentation

Base URL: `http://localhost:8080/api` (dev: Vite proxies `/api` on :3000).

**Auth**: session cookie `JSESSIONID` (`HttpOnly`) + CSRF header `X-XSRF-TOKEN` (value of the `XSRF-TOKEN` cookie) on every POST/PUT/PATCH/DELETE.

**Errors**: `{ "status": int, "message": string, "fieldErrors"?: [{field,message}], "timestamp": … }`

## Auth — `/api/auth` (public)

| Method | Path | Body | Response |
|---|---|---|---|
| POST | `/register` | `{name*, email*, password* (8–72), phone?}` | 201 `UserResponse` — always CITIZEN |
| POST | `/login` | `{email*, password*}` | 200 `UserResponse`; sets session + rotates session id |
| POST | `/logout` | — (CSRF required) | 200; invalidates session |
| GET | `/me` | — | 200 `UserResponse` / 401 anonymous |

`UserResponse` = `{id, name, email, phone, role, departmentId, isActive}` — **no password field exists**.

## Complaints — `/api/complaints` (authenticated)

| Method | Path | Notes |
|---|---|---|
| POST | `/` | multipart: `category*, description*, location*, latitude?, longitude?, image?` → 201 `ComplaintResponse` |
| GET | `/my` | query: `category,status,priority,departmentId,location,dateFrom,dateTo,page,size` → `PageResponse<ComplaintResponse>` |
| GET | `/my/stats` | → `{SUBMITTED:n, …, TOTAL:n}` |
| GET | `/{id}` | detail + `attachments[]` (owner / admin / assigned staff) |
| GET | `/{id}/history` | `HistoryResponse[]` timeline |
| GET/POST | `/{id}/comments` | GET list / POST `{message}` → 201 |
| POST | `/{id}/confirm` | owner only, RESOLVED → CITIZEN_CONFIRMED |
| POST | `/{id}/reopen` | owner only, `{reason?}` → REOPENED |

`ComplaintResponse` = `{id, complaintCode, citizenId, citizenName, category, description, location, priority, status, departmentId, departmentName, slaDueAt, resolutionRemarks, createdAt, updatedAt, attachments:[{id,fileType,url,createdAt}]}` — `url` = `/api/attachments/{id}/download`.

## Staff — `/api/staff/**` (ROLE_STAFF)

| Method | Path | Notes |
|---|---|---|
| GET | `/assignments` | all complaints assigned to me → `ComplaintResponse[]` |
| GET | `/assignments/{complaintId}` | detail (must be assigned to me) |
| POST | `/assignments/{id}/start` | multipart `proof` photo — ASSIGNED→IN_PROGRESS |
| POST | `/assignments/{id}/complete` | multipart `proof` + `remarks` — IN_PROGRESS→RESOLVED |

## Admin — `/api/admin/**` (ROLE_ADMIN)

| Method | Path | Notes |
|---|---|---|
| GET | `/complaints` | same filters as `/my` → `PageResponse` |
| GET | `/complaints/overdue` | past-SLA, non-terminal → `ComplaintResponse[]` |
| POST | `/complaints/{id}/review` | SUBMITTED→UNDER_REVIEW |
| POST | `/complaints/{id}/verify` | UNDER_REVIEW→VERIFIED |
| POST | `/complaints/{id}/reject` | `{reason*}` — SUBMITTED/UNDER_REVIEW→REJECTED |
| POST | `/complaints/{id}/assign` | `{departmentId*, staffId?, priority?}` — VERIFIED/REOPENED→ASSIGNED; sets SLA |
| PATCH | `/complaints/{id}/priority` | `{priority}` — recalculates SLA if assigned |
| GET | `/dashboard/stats` | `DashboardStats` |
| GET/POST | `/departments` | list / `{name*, description?}` → 201 |
| GET/PUT | `/departments/{id}` | detail / `{name?, description?}` |
| PATCH | `/departments/{id}/active` | `{active}` |
| GET/POST | `/staff` | list / `{name*, email*, password*, phone?, departmentId*}` → 201 |
| GET/PUT | `/staff/{id}` | detail / `{name?, phone?, departmentId?}` |
| PATCH | `/staff/{id}/active` | `{active}` |
| GET | `/staff/workload`, `/staff/{id}/workload` | `StaffWorkload[]` |
| GET | `/citizens`, `/citizens/{id}` | `UserResponse` list/detail |
| PATCH | `/citizens/{id}/active` | `{active}` |

`DashboardStats` = `{totalComplaints, byStatus{}, byCategory{}, byDepartment{}, overdueCount, resolvedCount, avgResolutionHours}`.
`StaffWorkload` = `{staffId, staffName, email, departmentName, totalAssigned, inProgress, resolved, confirmed}`.

## Attachments — `/api/attachments/{id}/download` (authenticated + per-complaint authorized)

Streams the image bytes. The same `requireAccess` rules as complaint detail apply.

## Status codes

`200` ok · `201` created · `400` validation/business rule · `401` unauthenticated (or deactivated) · `403` authenticated but not permitted · `404` not found · `409` invalid state transition / duplicate · `500` unexpected.
