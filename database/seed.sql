-- ============================================================================
-- SMART ATTEND - Production System Configuration Seed
-- Institution: Kishkinda University, Ballari
-- NOTE: Demo students, demo faculty, fake attendance, and hardcoded passwords
--       have been removed. Initial Admin is provisioned once from the backend
--       environment variable INITIAL_ADMIN_PASSWORD (dvnsabhiram071@gmail.com).
-- ============================================================================

USE smartattend;

INSERT IGNORE INTO system_settings (setting_key, setting_value, description, updated_by) VALUES
  ('INSTITUTION_NAME', 'Kishkinda University, Ballari', 'Official institution name', 'SYSTEM'),
  ('ATTENDANCE_THRESHOLD', '75', 'Minimum required attendance percentage', 'SYSTEM'),
  ('QR_DEFAULT_EXPIRY_MINUTES', '10', 'Default expiry for QR attendance sessions', 'SYSTEM'),
  ('SMTP_SENDER_NAME', 'SMART ATTEND - Kishkinda University', 'Display name for outgoing emails', 'SYSTEM');
