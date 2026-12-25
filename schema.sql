-- =====================================================================
-- CivicFix - Database Schema (MySQL 8+)
-- Run this script once in MySQL Workbench or the mysql CLI.
-- Seed data (roles, departments, demo users) lives in data.sql.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS civicfix_db
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE civicfix_db;

-- ---------------------------------------------------------------------
-- 1. roles: lookup table for CITIZEN / ADMIN / STAFF
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS roles (
  id   BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(20) NOT NULL UNIQUE
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 2. departments: government departments complaints can be routed to
--    (must exist before users/complaints reference it)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS departments (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(120) NOT NULL UNIQUE,
  description VARCHAR(255) NULL,
  is_active   TINYINT(1)   NOT NULL DEFAULT 1,        -- 0 = deactivated department
  created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 3. users: every account (citizen, admin, staff)
--    department_id is only used for STAFF accounts.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  name          VARCHAR(120) NOT NULL,
  email         VARCHAR(190) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,          -- BCrypt hash, never plain text
  phone         VARCHAR(20)  NULL,
  department_id BIGINT       NULL,
  is_active     TINYINT(1)   NOT NULL DEFAULT 1,      -- 0 = deactivated account
  created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_users_department
    FOREIGN KEY (department_id) REFERENCES departments(id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 4. user_roles: links users to roles.
--    PRIMARY KEY on user_id alone enforces EXACTLY ONE role per user
--    at the database level (a second role for the same user would
--    violate the primary key). The many-to-many shape is kept so the
--    design can be relaxed later without restructuring.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_roles (
  user_id BIGINT NOT NULL PRIMARY KEY,
  role_id BIGINT NOT NULL,
  CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles(id)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------
-- 5. complaints: the core entity reported by citizens
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaints (
  id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
  complaint_code     VARCHAR(20)  NOT NULL UNIQUE,   -- e.g. CF-2026-0001
  citizen_id         BIGINT       NOT NULL,
  category           VARCHAR(50)  NOT NULL,          -- Pothole, Garbage, Streetlight, ...
  description        TEXT         NOT NULL,
  location           VARCHAR(255) NOT NULL,
  latitude           DECIMAL(10,7) NULL,             -- reserved for map features
  longitude          DECIMAL(10,7) NULL,
  priority           ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  status             ENUM('SUBMITTED','UNDER_REVIEW','VERIFIED','ASSIGNED','IN_PROGRESS',
                         'RESOLVED','CITIZEN_CONFIRMED','REJECTED','REOPENED')
                     NOT NULL DEFAULT 'SUBMITTED',
  department_id      BIGINT       NULL,
  sla_due_at         TIMESTAMP    NULL,             -- deadline for resolution tracking
  resolution_remarks TEXT         NULL,
  created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_complaints_citizen    FOREIGN KEY (citizen_id)    REFERENCES users(id),
  CONSTRAINT fk_complaints_department FOREIGN KEY (department_id) REFERENCES departments(id)
) ENGINE=InnoDB;

CREATE INDEX idx_complaints_citizen    ON complaints(citizen_id);
CREATE INDEX idx_complaints_status     ON complaints(status);
CREATE INDEX idx_complaints_category   ON complaints(category);
CREATE INDEX idx_complaints_department ON complaints(department_id);
CREATE INDEX idx_complaints_created_at ON complaints(created_at);

-- ---------------------------------------------------------------------
-- 6. staff_assignments: which staff member works on which complaint
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS staff_assignments (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  complaint_id  BIGINT NOT NULL,
  staff_id      BIGINT NOT NULL,
  department_id BIGINT NOT NULL,
  assigned_by   BIGINT NOT NULL,                     -- admin who made the assignment
  assigned_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uq_assignment (complaint_id, staff_id),
  CONSTRAINT fk_assign_complaint    FOREIGN KEY (complaint_id)  REFERENCES complaints(id) ON DELETE CASCADE,
  CONSTRAINT fk_assign_staff        FOREIGN KEY (staff_id)      REFERENCES users(id),
  CONSTRAINT fk_assign_department   FOREIGN KEY (department_id) REFERENCES departments(id),
  CONSTRAINT fk_assign_admin        FOREIGN KEY (assigned_by)   REFERENCES users(id)
) ENGINE=InnoDB;

CREATE INDEX idx_assignments_staff ON staff_assignments(staff_id);
CREATE INDEX idx_assignments_complaint ON staff_assignments(complaint_id);

-- ---------------------------------------------------------------------
-- 7. complaint_history: audit trail of every status transition
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_history (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  complaint_id BIGINT NOT NULL,
  changed_by   BIGINT NOT NULL,                      -- user who triggered the change
  from_status  VARCHAR(30) NULL,                     -- NULL for the initial SUBMITTED entry
  to_status    VARCHAR(30) NOT NULL,
  remarks      TEXT NULL,
  created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_history_complaint FOREIGN KEY (complaint_id) REFERENCES complaints(id) ON DELETE CASCADE,
  CONSTRAINT fk_history_user     FOREIGN KEY (changed_by)   REFERENCES users(id)
) ENGINE=InnoDB;

CREATE INDEX idx_history_complaint ON complaint_history(complaint_id);
CREATE INDEX idx_history_created  ON complaint_history(created_at);

-- ---------------------------------------------------------------------
-- 8. complaint_comments: citizen/staff/admin discussion on a complaint
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_comments (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  complaint_id BIGINT NOT NULL,
  author_id    BIGINT NOT NULL,
  message      TEXT NOT NULL,
  created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_comments_complaint FOREIGN KEY (complaint_id) REFERENCES complaints(id) ON DELETE CASCADE,
  CONSTRAINT fk_comments_author    FOREIGN KEY (author_id)    REFERENCES users(id)
) ENGINE=InnoDB;

CREATE INDEX idx_comments_complaint ON complaint_comments(complaint_id);

-- ---------------------------------------------------------------------
-- 9. complaint_attachments: report photos and proof-of-work photos
--    file_type: REPORT | PROOF_START | PROOF_END | RESOLUTION | OTHER
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS complaint_attachments (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  complaint_id BIGINT NOT NULL,
  file_path    VARCHAR(500) NOT NULL,                -- stored file name only, never a full path
  file_type    ENUM('REPORT','WORK_START','WORK_COMPLETION','RESOLUTION','OTHER') NOT NULL DEFAULT 'REPORT',
  uploaded_by  BIGINT NOT NULL,
  created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_attachments_complaint FOREIGN KEY (complaint_id) REFERENCES complaints(id) ON DELETE CASCADE,
  CONSTRAINT fk_attachments_user     FOREIGN KEY (uploaded_by)  REFERENCES users(id)
) ENGINE=InnoDB;

CREATE INDEX idx_attachments_complaint ON complaint_attachments(complaint_id);
