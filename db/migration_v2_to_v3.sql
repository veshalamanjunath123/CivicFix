-- =====================================================================
-- CivicFix migration v2 -> v3: active/inactive flags
-- Adds is_active to users and departments. Fully backward compatible:
-- existing rows default to active (1). Safe to run on live data.
-- For a fresh install, schema.sql already contains these columns.
-- =====================================================================

USE civicfix_db;

ALTER TABLE users
  ADD COLUMN is_active TINYINT(1) NOT NULL DEFAULT 1 AFTER department_id;

ALTER TABLE departments
  ADD COLUMN is_active TINYINT(1) NOT NULL DEFAULT 1 AFTER description;
