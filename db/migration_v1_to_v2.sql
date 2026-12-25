-- =====================================================================
-- CivicFix migration: complaint_attachments.file_type enum change
-- (PROOF_START/PROOF_END -> WORK_START/WORK_COMPLETION)
--
-- SAFE for existing data: existing rows are remapped FIRST while the old
-- enum still accepts the old values, then the column is altered.
-- Run in MySQL Workbench / mysql client against civicfix_db.
-- For a completely fresh setup, just run schema.sql + data.sql instead.
-- =====================================================================

USE civicfix_db;

-- 1. Remap old enum values to the new names (preserves all rows).
UPDATE complaint_attachments SET file_type = 'WORK_START'      WHERE file_type = 'PROOF_START';
UPDATE complaint_attachments SET file_type = 'WORK_COMPLETION' WHERE file_type = 'PROOF_END';

-- 2. Alter the column to the new enum.
ALTER TABLE complaint_attachments
  MODIFY COLUMN file_type
    ENUM('REPORT','WORK_START','WORK_COMPLETION','RESOLUTION','OTHER')
    NOT NULL DEFAULT 'REPORT';
