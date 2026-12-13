-- ============================================================================
-- SMART ATTEND - Smart Attendance Management System
-- Kishkinda University, Ballari
-- Normalized MySQL 8.0+ Schema
-- ============================================================================

CREATE DATABASE IF NOT EXISTS smartattend
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE smartattend;

-- 1. users
CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_code VARCHAR(32) NOT NULL UNIQUE,
  email VARCHAR(150) NOT NULL UNIQUE,
  mobile_number VARCHAR(20) NULL UNIQUE,
  institution_subdomain VARCHAR(64) NULL,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('ADMIN', 'FACULTY', 'STUDENT') NOT NULL,
  status ENUM('PENDING_ACTIVATION', 'ACTIVE', 'INACTIVE', 'LOCKED') NOT NULL DEFAULT 'PENDING_ACTIVATION',
  must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
  temp_password_expires_at DATETIME NULL,
  email_delivery_status ENUM('PENDING', 'SENT', 'FAILED', 'NOT_APPLICABLE') DEFAULT 'NOT_APPLICABLE',
  email_delivery_error VARCHAR(500) NULL,
  full_name VARCHAR(150) NOT NULL,
  profile_picture_url VARCHAR(500) NULL,
  notify_email BOOLEAN NOT NULL DEFAULT TRUE,
  notify_in_app BOOLEAN NOT NULL DEFAULT TRUE,
  last_login_at DATETIME NULL,
  last_password_changed_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_users_role_status (role, status),
  INDEX idx_users_email (email),
  INDEX idx_users_mobile (mobile_number)
) ENGINE=InnoDB;

-- 2. departments
CREATE TABLE IF NOT EXISTS departments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  code VARCHAR(16) NOT NULL UNIQUE,
  name VARCHAR(150) NOT NULL UNIQUE,
  description VARCHAR(500) NULL,
  head_name VARCHAR(150) NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 3. academic_years
CREATE TABLE IF NOT EXISTS academic_years (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  year_label VARCHAR(32) NOT NULL UNIQUE,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_academic_years_active (is_active)
) ENGINE=InnoDB;

-- 4. semesters
CREATE TABLE IF NOT EXISTS semesters (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  semester_number INT NOT NULL UNIQUE,
  name VARCHAR(64) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

-- 5. sections
CREATE TABLE IF NOT EXISTS sections (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(16) NOT NULL,
  department_id BIGINT NOT NULL,
  semester_id BIGINT NOT NULL,
  capacity INT NOT NULL DEFAULT 60,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_sections_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
  CONSTRAINT fk_sections_sem FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE RESTRICT,
  CONSTRAINT uk_section_dept_sem_name UNIQUE (department_id, semester_id, name)
) ENGINE=InnoDB;

-- 6. subjects
CREATE TABLE IF NOT EXISTS subjects (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  subject_code VARCHAR(32) NOT NULL UNIQUE,
  name VARCHAR(150) NOT NULL,
  credits INT NOT NULL DEFAULT 4,
  department_id BIGINT NOT NULL,
  semester_id BIGINT NOT NULL,
  description VARCHAR(500) NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  CONSTRAINT fk_subjects_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
  CONSTRAINT fk_subjects_sem FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE RESTRICT,
  INDEX idx_subjects_dept_sem (department_id, semester_id)
) ENGINE=InnoDB;

-- 7. students
CREATE TABLE IF NOT EXISTS students (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE,
  student_id VARCHAR(32) NOT NULL UNIQUE,
  full_name VARCHAR(150) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  mobile_number VARCHAR(20) NOT NULL UNIQUE,
  gender ENUM('MALE', 'FEMALE', 'OTHER') NOT NULL,
  date_of_birth DATE NULL,
  admission_year INT NOT NULL,
  department_id BIGINT NOT NULL,
  current_semester_id BIGINT NOT NULL,
  current_section_id BIGINT NOT NULL,
  address VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_students_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_students_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
  CONSTRAINT fk_students_sem FOREIGN KEY (current_semester_id) REFERENCES semesters(id) ON DELETE RESTRICT,
  CONSTRAINT fk_students_sec FOREIGN KEY (current_section_id) REFERENCES sections(id) ON DELETE RESTRICT,
  INDEX idx_students_dept_sem_sec (department_id, current_semester_id, current_section_id)
) ENGINE=InnoDB;

-- 8. faculty
CREATE TABLE IF NOT EXISTS faculty (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE,
  faculty_id VARCHAR(32) NOT NULL UNIQUE,
  full_name VARCHAR(150) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  mobile_number VARCHAR(20) NOT NULL UNIQUE,
  department_id BIGINT NOT NULL,
  designation VARCHAR(100) NOT NULL,
  qualification VARCHAR(150) NULL,
  joined_date DATE NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_faculty_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_faculty_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
  INDEX idx_faculty_dept (department_id)
) ENGINE=InnoDB;

-- 9. student_enrollments
CREATE TABLE IF NOT EXISTS student_enrollments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  student_id BIGINT NOT NULL,
  department_id BIGINT NOT NULL,
  semester_id BIGINT NOT NULL,
  section_id BIGINT NOT NULL,
  academic_year_id BIGINT NOT NULL,
  status ENUM('ACTIVE', 'PROMOTED', 'TRANSFERRED', 'COMPLETED', 'DROPPED') NOT NULL DEFAULT 'ACTIVE',
  enrolled_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  notes VARCHAR(500) NULL,
  CONSTRAINT fk_enroll_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
  CONSTRAINT fk_enroll_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
  CONSTRAINT fk_enroll_sem FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE RESTRICT,
  CONSTRAINT fk_enroll_sec FOREIGN KEY (section_id) REFERENCES sections(id) ON DELETE RESTRICT,
  CONSTRAINT fk_enroll_ay FOREIGN KEY (academic_year_id) REFERENCES academic_years(id) ON DELETE RESTRICT,
  INDEX idx_enroll_student_status (student_id, status),
  INDEX idx_enroll_dept_sem_sec (department_id, semester_id, section_id)
) ENGINE=InnoDB;

-- 10. faculty_assignments
CREATE TABLE IF NOT EXISTS faculty_assignments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  faculty_id BIGINT NOT NULL,
  department_id BIGINT NOT NULL,
  semester_id BIGINT NOT NULL,
  section_id BIGINT NOT NULL,
  subject_id BIGINT NOT NULL,
  academic_year_id BIGINT NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_fa_faculty FOREIGN KEY (faculty_id) REFERENCES faculty(id) ON DELETE CASCADE,
  CONSTRAINT fk_fa_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
  CONSTRAINT fk_fa_sem FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE RESTRICT,
  CONSTRAINT fk_fa_sec FOREIGN KEY (section_id) REFERENCES sections(id) ON DELETE RESTRICT,
  CONSTRAINT fk_fa_sub FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE RESTRICT,
  CONSTRAINT fk_fa_ay FOREIGN KEY (academic_year_id) REFERENCES academic_years(id) ON DELETE RESTRICT,
  CONSTRAINT uk_faculty_assignment UNIQUE (faculty_id, department_id, semester_id, section_id, subject_id, academic_year_id),
  INDEX idx_fa_faculty (faculty_id, active)
) ENGINE=InnoDB;

-- 11. class_sessions
CREATE TABLE IF NOT EXISTS class_sessions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  faculty_assignment_id BIGINT NOT NULL,
  session_date DATE NOT NULL,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  topic VARCHAR(255) NULL,
  room VARCHAR(64) NULL,
  session_type ENUM('MANUAL', 'QR') NOT NULL DEFAULT 'MANUAL',
  status ENUM('SCHEDULED', 'OPEN', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'COMPLETED',
  created_by_user_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_cs_assignment FOREIGN KEY (faculty_assignment_id) REFERENCES faculty_assignments(id) ON DELETE CASCADE,
  CONSTRAINT fk_cs_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_cs_date_assignment (session_date, faculty_assignment_id)
) ENGINE=InnoDB;

-- 12. attendance
CREATE TABLE IF NOT EXISTS attendance (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  class_session_id BIGINT NOT NULL,
  student_id BIGINT NOT NULL,
  status ENUM('PRESENT', 'ABSENT', 'LATE', 'EXCUSED') NOT NULL DEFAULT 'ABSENT',
  marked_by_user_id BIGINT NULL,
  marked_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  remarks VARCHAR(255) NULL,
  CONSTRAINT fk_att_session FOREIGN KEY (class_session_id) REFERENCES class_sessions(id) ON DELETE CASCADE,
  CONSTRAINT fk_att_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
  CONSTRAINT fk_att_marker FOREIGN KEY (marked_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT uk_attendance_session_student UNIQUE (class_session_id, student_id),
  INDEX idx_att_student (student_id, status)
) ENGINE=InnoDB;

-- 13. timetables
CREATE TABLE IF NOT EXISTS timetables (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  department_id BIGINT NOT NULL,
  semester_id BIGINT NOT NULL,
  section_id BIGINT NOT NULL,
  subject_id BIGINT NOT NULL,
  faculty_id BIGINT NOT NULL,
  academic_year_id BIGINT NOT NULL,
  day_of_week ENUM('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY') NOT NULL,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  classroom VARCHAR(64) NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_tt_dept FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE RESTRICT,
  CONSTRAINT fk_tt_sem FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE RESTRICT,
  CONSTRAINT fk_tt_sec FOREIGN KEY (section_id) REFERENCES sections(id) ON DELETE RESTRICT,
  CONSTRAINT fk_tt_sub FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE RESTRICT,
  CONSTRAINT fk_tt_fac FOREIGN KEY (faculty_id) REFERENCES faculty(id) ON DELETE RESTRICT,
  CONSTRAINT fk_tt_ay FOREIGN KEY (academic_year_id) REFERENCES academic_years(id) ON DELETE RESTRICT,
  INDEX idx_tt_day_faculty (day_of_week, faculty_id),
  INDEX idx_tt_day_section (day_of_week, department_id, semester_id, section_id)
) ENGINE=InnoDB;

-- 14. qr_sessions
CREATE TABLE IF NOT EXISTS qr_sessions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  class_session_id BIGINT NOT NULL UNIQUE,
  token VARCHAR(128) NOT NULL UNIQUE,
  created_by_faculty_id BIGINT NOT NULL,
  expires_at DATETIME NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  scan_count INT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  closed_at DATETIME NULL,
  CONSTRAINT fk_qr_cs FOREIGN KEY (class_session_id) REFERENCES class_sessions(id) ON DELETE CASCADE,
  CONSTRAINT fk_qr_faculty FOREIGN KEY (created_by_faculty_id) REFERENCES faculty(id) ON DELETE CASCADE,
  INDEX idx_qr_token_active (token, active)
) ENGINE=InnoDB;

-- 15. qr_attendance_scans
CREATE TABLE IF NOT EXISTS qr_attendance_scans (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  qr_session_id BIGINT NOT NULL,
  student_id BIGINT NOT NULL,
  scanned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  ip_address VARCHAR(64) NULL,
  user_agent VARCHAR(255) NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'RECORDED',
  CONSTRAINT fk_qrs_session FOREIGN KEY (qr_session_id) REFERENCES qr_sessions(id) ON DELETE CASCADE,
  CONSTRAINT fk_qrs_student FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
  CONSTRAINT uk_qr_scan_unique UNIQUE (qr_session_id, student_id)
) ENGINE=InnoDB;

-- 16. notifications
CREATE TABLE IF NOT EXISTS notifications (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  title VARCHAR(200) NOT NULL,
  message TEXT NOT NULL,
  type ENUM('ANNOUNCEMENT', 'TIMETABLE', 'ATTENDANCE_ALERT', 'SYSTEM', 'FACULTY_MSG') NOT NULL DEFAULT 'ANNOUNCEMENT',
  target_audience ENUM('ALL', 'ALL_STUDENTS', 'ALL_FACULTY', 'DEPARTMENT', 'SECTION', 'USER') NOT NULL DEFAULT 'ALL',
  target_department_id BIGINT NULL,
  target_section_id BIGINT NULL,
  recipient_user_id BIGINT NULL,
  sender_user_id BIGINT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_notif_dept FOREIGN KEY (target_department_id) REFERENCES departments(id) ON DELETE SET NULL,
  CONSTRAINT fk_notif_sec FOREIGN KEY (target_section_id) REFERENCES sections(id) ON DELETE SET NULL,
  CONSTRAINT fk_notif_recipient FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_notif_sender FOREIGN KEY (sender_user_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_notif_recipient (recipient_user_id, is_read),
  INDEX idx_notif_audience (target_audience, created_at)
) ENGINE=InnoDB;

-- 17. email_verifications
CREATE TABLE IF NOT EXISTS email_verifications (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  email VARCHAR(150) NOT NULL,
  otp_code VARCHAR(16) NOT NULL,
  token VARCHAR(128) NOT NULL UNIQUE,
  purpose ENUM('ACTIVATION', 'EMAIL_VERIFY') NOT NULL DEFAULT 'ACTIVATION',
  expires_at DATETIME NOT NULL,
  verified BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ev_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_ev_email_otp (email, otp_code)
) ENGINE=InnoDB;

-- 18. password_resets
CREATE TABLE IF NOT EXISTS password_resets (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  email VARCHAR(150) NOT NULL,
  otp_code VARCHAR(16) NOT NULL,
  reset_token VARCHAR(128) NOT NULL UNIQUE,
  expires_at DATETIME NOT NULL,
  used BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_pr_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_pr_email_otp (email, otp_code)
) ENGINE=InnoDB;

-- 19. attendance_audit
CREATE TABLE IF NOT EXISTS attendance_audit (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  attendance_id BIGINT NULL,
  class_session_id BIGINT NOT NULL,
  student_id BIGINT NOT NULL,
  old_status VARCHAR(32) NULL,
  new_status VARCHAR(32) NOT NULL,
  changed_by_user_id BIGINT NOT NULL,
  reason VARCHAR(500) NOT NULL,
  changed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_aa_att FOREIGN KEY (attendance_id) REFERENCES attendance(id) ON DELETE SET NULL,
  CONSTRAINT fk_aa_cs FOREIGN KEY (class_session_id) REFERENCES class_sessions(id) ON DELETE CASCADE,
  CONSTRAINT fk_aa_stu FOREIGN KEY (student_id) REFERENCES students(id) ON DELETE CASCADE,
  CONSTRAINT fk_aa_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
  INDEX idx_aa_changed_at (changed_at)
) ENGINE=InnoDB;

-- 20. login_history
CREATE TABLE IF NOT EXISTS login_history (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NULL,
  identifier_used VARCHAR(150) NOT NULL,
  role VARCHAR(32) NULL,
  ip_address VARCHAR(64) NULL,
  user_agent VARCHAR(500) NULL,
  success BOOLEAN NOT NULL,
  failure_reason VARCHAR(255) NULL,
  login_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_lh_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_lh_login_at (login_at),
  INDEX idx_lh_user (user_id)
) ENGINE=InnoDB;

-- 21. system_settings
CREATE TABLE IF NOT EXISTS system_settings (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  setting_key VARCHAR(100) NOT NULL UNIQUE,
  setting_value VARCHAR(1000) NOT NULL,
  description VARCHAR(500) NULL,
  updated_by VARCHAR(100) NULL,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- Transaction-safe ID sequence counter table for KUB25CSE052 & KUB001
CREATE TABLE IF NOT EXISTS id_sequences (
  sequence_key VARCHAR(64) PRIMARY KEY,
  next_val BIGINT NOT NULL DEFAULT 1
) ENGINE=InnoDB;

-- Optional Attendance Correction Requests table
CREATE TABLE IF NOT EXISTS attendance_correction_requests (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  attendance_id BIGINT NOT NULL,
  requested_by_user_id BIGINT NOT NULL,
  requested_status ENUM('PRESENT', 'ABSENT', 'LATE', 'EXCUSED') NOT NULL,
  reason VARCHAR(500) NOT NULL,
  status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'PENDING',
  reviewed_by_user_id BIGINT NULL,
  review_notes VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  reviewed_at DATETIME NULL,
  CONSTRAINT fk_acr_att FOREIGN KEY (attendance_id) REFERENCES attendance(id) ON DELETE CASCADE,
  CONSTRAINT fk_acr_req_user FOREIGN KEY (requested_by_user_id) REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_acr_rev_user FOREIGN KEY (reviewed_by_user_id) REFERENCES users(id) ON DELETE SET NULL
) ENGINE=InnoDB;

-- 22. account_audit_logs
CREATE TABLE IF NOT EXISTS account_audit_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  target_user_id BIGINT NULL,
  target_user_code VARCHAR(32) NOT NULL,
  target_email VARCHAR(150) NOT NULL,
  target_role VARCHAR(24) NOT NULL,
  action ENUM('ADMIN_INITIALIZED', 'ACCOUNT_CREATED', 'CREDENTIALS_RESENT', 'FIRST_LOGIN_PASSWORD_CHANGED', 'STATUS_CHANGED') NOT NULL,
  actor_user_code VARCHAR(32) NOT NULL,
  details VARCHAR(500) NULL,
  email_delivery_status ENUM('PENDING', 'SENT', 'FAILED', 'NOT_APPLICABLE') NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_aal_target_user FOREIGN KEY (target_user_id) REFERENCES users(id) ON DELETE SET NULL,
  INDEX idx_account_audit_created (created_at),
  INDEX idx_account_audit_target (target_user_code)
) ENGINE=InnoDB;

-- 23. contact_messages
CREATE TABLE IF NOT EXISTS contact_messages (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(150) NOT NULL,
  email VARCHAR(150) NOT NULL,
  subject VARCHAR(200) NOT NULL,
  message TEXT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;
