# CivicFix — Database Design

MySQL 8 · InnoDB · schema in `schema.sql` · seeds in `data.sql` · migrations in `db/`.

## Entity-relationship overview

```
roles ──< user_roles >── users ──< complaints >── departments
  (1 role/user)              │            │
                             │            ├──< complaint_history
                             │            ├──< complaint_comments
                             │            └──< complaint_attachments
                             └──< staff_assignments >── complaints
                                  (staff_id + department_id + complaint_id)
```

## Tables

### `roles`
| col | type | notes |
|---|---|---|
| id | BIGINT PK AI | |
| name | VARCHAR(30) UNIQUE | `CITIZEN`, `ADMIN`, `STAFF` |

### `users`
| col | type | notes |
|---|---|---|
| id | BIGINT PK AI | |
| name, email UNIQUE, phone | | email is the login username |
| password_hash | VARCHAR(255) | **BCrypt only — never plain text** |
| department_id | BIGINT NULL FK→departments | meaningful for STAFF |
| is_active | TINYINT(1) DEFAULT 1 | 0 = cannot log in / filtered out |
| created_at, updated_at | TIMESTAMP | |

### `user_roles`
`user_id` PK + FK, `role_id` FK — **user_id is the primary key, so MySQL itself enforces at most one role per user.**

### `departments`
`id`, `name` UNIQUE, `description`, `is_active`, `created_at`. Never deleted — deactivated instead so complaint history survives.

### `complaints`
| col | notes |
|---|---|
| id, complaint_code UNIQUE | code generated as `CF-YYYY-<id padded>` after insert |
| citizen_id FK→users | reporter |
| category, description, location | category is app-level enum string |
| latitude, longitude DECIMAL(10,7) | optional geo-tag |
| priority ENUM | LOW/MEDIUM/HIGH/CRITICAL (default MEDIUM) |
| status ENUM(9 values) | lifecycle state machine |
| department_id FK NULL | set at assignment |
| sla_due_at TIMESTAMP NULL | set at assignment / priority change |
| resolution_remarks | reject reason or staff remarks |
| created_at, updated_at | `updated_at` bumps on ANY update — **not** used for resolution-time stats |

### `staff_assignments`
`id`, UNIQUE(`complaint_id`,`staff_id`), `complaint_id` FK, `staff_id` FK, `department_id` FK, `assigned_by` FK→users, `assigned_at`. Holds **current** assignments only — reassignment deletes old rows.

### `complaint_history` — audit trail
`complaint_id` FK, `changed_by` FK→users, `from_status`, `to_status`, `remarks`, `created_at`. Written in the same transaction as every status change. Also records priority changes (from_status = to_status) and is the source of truth for **actual resolution timestamps** used by avg-resolution stats.

### `complaint_comments`
`complaint_id` FK, `author_id` FK, `message`, `created_at`.

### `complaint_attachments`
`complaint_id` FK, `file_name` (UUID on disk), `original_name`, `file_path` (internal only — never exposed), `file_type` ENUM(`REPORT`,`WORK_START`,`WORK_COMPLETION`,`RESOLUTION`,`OTHER`), `file_size`, `content_type`, `uploaded_by` FK, `created_at`.

## Indexes & constraints

- FKs on every relationship; UNIQUE on `users.email`, `roles.name`, `departments.name`, `complaints.complaint_code`, `staff_assignments(complaint_id, staff_id)`.
- Query indexes support: citizen's complaints (`citizen_id`), staff lookups (`staff_assignments.staff_id`), overdue scan (`sla_due_at`), history per complaint.

## Status ENUM

`SUBMITTED, UNDER_REVIEW, VERIFIED, ASSIGNED, IN_PROGRESS, RESOLVED, CITIZEN_CONFIRMED, REJECTED, REOPENED`

Valid transitions are enforced in `TransitionRules` (service layer), not by the DB — the ENUM only constrains values.

## Migrations

| Script | Purpose |
|---|---|
| `schema.sql` + `data.sql` | Fresh install (current version) |
| `db/migration_v1_to_v2.sql` | Old `issues` schema → complaints + new enum values |
| `db/migration_v2_to_v3.sql` | Adds `is_active` to `users` and `departments` (additive, data-safe) |

All migrations are additive `ALTER TABLE`s — no DROP of populated tables.
