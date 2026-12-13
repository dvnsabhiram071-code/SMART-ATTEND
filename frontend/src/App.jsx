import React, { useEffect } from 'react';
import { Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { Capacitor } from '@capacitor/core';
import { App as CapacitorApp } from '@capacitor/app';
import { useAuth } from './context/AuthContext';
import { AdminLayout } from './layouts/AdminLayout';
import { FacultyLayout } from './layouts/FacultyLayout';
import { StudentLayout } from './layouts/StudentLayout';

// Public & Auth Pages
import { HomePage } from './pages/public/HomePage';
import { InstitutionUrlPage } from './pages/public/InstitutionUrlPage';
import {
  AboutPage,
  FeaturesPage,
  HowItWorksPage,
  ContactPage,
  PrivacyPolicyPage,
  TermsPage,
} from './pages/public/PublicPages';
import { LoginPage } from './pages/auth/LoginPage';
import { ForgotPasswordPage } from './pages/auth/ForgotPasswordPage';
import { MandatoryPasswordChangePage } from './pages/auth/MandatoryPasswordChangePage';

// Admin Portal
import { AdminDashboard } from './pages/admin/AdminDashboard';
import { AcademicManagementPage } from './pages/admin/AcademicManagementPage';
import { StudentsPage } from './pages/admin/StudentsPage';
import { FacultyPage } from './pages/admin/FacultyPage';
import { FacultyAllocationPage, StudentEnrollmentPage } from './pages/admin/AllocationsAndEnrollmentsPage';
import { AdminTimetablePage } from './pages/admin/AdminTimetablePage';
import { AdminAttendancePage } from './pages/admin/AdminAttendancePage';
import { LowAttendancePage, AuditLogsPage, AdminSettingsPage } from './pages/admin/AdminOperationsPages';

// Faculty Portal
import { FacultyDashboard } from './pages/faculty/FacultyDashboard';
import {
  FacultyProfilePage,
  FacultySubjectsPage,
  FacultySectionsPage,
  FacultyTimetablePage,
  FacultyStudentsPage,
} from './pages/faculty/FacultyCatalogPages';
import { MarkAttendancePage } from './pages/faculty/MarkAttendancePage';
import { QRAttendancePage } from './pages/faculty/QRAttendancePage';
import { FacultyHistoryPage } from './pages/faculty/FacultyHistoryPage';

// Student Portal
import { StudentDashboard } from './pages/student/StudentDashboard';
import {
  StudentProfilePage,
  StudentMyAttendancePage,
  StudentSubjectsPage,
  StudentCalendarPage,
} from './pages/student/StudentAnalyticsPages';
import { StudentTimetablePage, StudentHistoryPage, StudentAlertsPage } from './pages/student/StudentMorePages';

// Shared Portal Views
import { ReportsView } from './components/shared/ReportsView';
import { NotificationsView } from './components/shared/NotificationsView';
import { AIAssistantView } from './components/shared/AIAssistantView';
import { SettingsView } from './components/shared/SettingsView';

function ProtectedRoute({ allowedRole, children }) {
  const { user, loading } = useAuth();
  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-slate-50 dark:bg-slate-950">
        <div className="h-8 w-8 animate-spin rounded-full border-4 border-blue-600 border-t-transparent" />
      </div>
    );
  }
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  if (user.mustChangePassword) {
    return <Navigate to="/change-password-required" replace />;
  }
  if (allowedRole && user.role !== allowedRole) {
    const fallback =
      user.role === 'ADMIN'
        ? '/admin/dashboard'
        : user.role === 'FACULTY'
        ? '/faculty/dashboard'
        : '/student/dashboard';
    return <Navigate to={fallback} replace />;
  }
  return children;
}

function PasswordChangeGate() {
  const { user, loading } = useAuth();
  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center bg-slate-50 dark:bg-slate-950">
        <div className="h-8 w-8 animate-spin rounded-full border-4 border-blue-600 border-t-transparent" />
      </div>
    );
  }
  if (!user) return <Navigate to="/login" replace />;
  if (!user.mustChangePassword) {
    const target =
      user.role === 'ADMIN'
        ? '/admin/dashboard'
        : user.role === 'FACULTY'
        ? '/faculty/dashboard'
        : '/student/dashboard';
    return <Navigate to={target} replace />;
  }
  return <MandatoryPasswordChangePage />;
}

const FACULTY_REPORT_TYPES = [
  { value: 'DAILY', label: 'Daily Report' },
  { value: 'WEEKLY', label: 'Weekly Report' },
  { value: 'MONTHLY', label: 'Monthly Report' },
  { value: 'STUDENT', label: 'Student Report' },
  { value: 'SUBJECT', label: 'Subject Report' },
  { value: 'ABSENT', label: 'Absent Student Report' },
];

const STUDENT_REPORT_TYPES = [
  { value: 'STUDENT', label: 'Overall Report' },
  { value: 'SUBJECT', label: 'Subject-wise Report' },
  { value: 'MONTHLY', label: 'Monthly Report' },
];

export default function App() {
  const navigate = useNavigate();
  const location = useLocation();

  useEffect(() => {
    if (!Capacitor.isNativePlatform()) return undefined;
    let listener;
    CapacitorApp.addListener('backButton', ({ canGoBack }) => {
      const rootPaths = ['/', '/login', '/institution-setup', '/admin/dashboard', '/faculty/dashboard', '/student/dashboard'];
      if (canGoBack && !rootPaths.includes(location.pathname)) {
        navigate(-1);
      } else {
        CapacitorApp.exitApp();
      }
    }).then((handle) => {
      listener = handle;
    });
    return () => {
      if (listener) listener.remove();
    };
  }, [navigate, location.pathname]);

  return (
    <Routes>
      {/* Public Website & Onboarding */}
      <Route path="/" element={<HomePage />} />
      <Route path="/institution-setup" element={<InstitutionUrlPage />} />
      <Route path="/about" element={<AboutPage />} />
      <Route path="/features" element={<FeaturesPage />} />
      <Route path="/how-it-works" element={<HowItWorksPage />} />
      <Route path="/contact" element={<ContactPage />} />
      <Route path="/privacy-policy" element={<PrivacyPolicyPage />} />
      <Route path="/terms" element={<TermsPage />} />

      {/* Authentication */}
      <Route path="/login" element={<LoginPage />} />
      <Route path="/admin/login" element={<Navigate to="/login" replace />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/change-password-required" element={<PasswordChangeGate />} />

      {/* Admin Portal */}
      <Route
        path="/admin/*"
        element={
          <ProtectedRoute allowedRole="ADMIN">
            <AdminLayout>
              <Routes>
                <Route path="dashboard" element={<AdminDashboard />} />
                <Route path="academic" element={<AcademicManagementPage initialTab="departments" />} />
                <Route path="departments" element={<AcademicManagementPage initialTab="departments" />} />
                <Route path="semesters" element={<AcademicManagementPage initialTab="semesters" />} />
                <Route path="sections" element={<AcademicManagementPage initialTab="sections" />} />
                <Route path="subjects" element={<AcademicManagementPage initialTab="subjects" />} />
                <Route path="academic-years" element={<AcademicManagementPage initialTab="years" />} />
                <Route path="students" element={<StudentsPage />} />
                <Route path="students/add" element={<StudentsPage initialAction="add" />} />
                <Route path="students/import" element={<StudentsPage initialAction="import" />} />
                <Route path="faculty" element={<FacultyPage />} />
                <Route path="faculty/add" element={<FacultyPage initialAction="add" />} />
                <Route path="allocations" element={<FacultyAllocationPage />} />
                <Route path="enrollments" element={<StudentEnrollmentPage />} />
                <Route path="timetable" element={<AdminTimetablePage />} />
                <Route path="attendance" element={<AdminAttendancePage />} />
                <Route path="reports" element={<ReportsView roleTheme="admin" />} />
                <Route path="low-attendance" element={<LowAttendancePage />} />
                <Route path="notifications" element={<NotificationsView roleTheme="admin" canCompose />} />
                <Route
                  path="ai-analytics"
                  element={
                    <AIAssistantView
                      roleTheme="admin"
                      title="University AI Analytics"
                      subtitle="Groq AI insights across departments, semesters, and low-attendance cohorts"
                    />
                  }
                />
                <Route path="audit-logs" element={<AuditLogsPage />} />
                <Route path="settings" element={<AdminSettingsPage />} />
                <Route path="*" element={<Navigate to="/admin/dashboard" replace />} />
              </Routes>
            </AdminLayout>
          </ProtectedRoute>
        }
      />

      {/* Faculty Portal */}
      <Route
        path="/faculty/*"
        element={
          <ProtectedRoute allowedRole="FACULTY">
            <FacultyLayout>
              <Routes>
                <Route path="dashboard" element={<FacultyDashboard />} />
                <Route path="profile" element={<FacultyProfilePage />} />
                <Route path="subjects" element={<FacultySubjectsPage />} />
                <Route path="sections" element={<FacultySectionsPage />} />
                <Route path="timetable" element={<FacultyTimetablePage />} />
                <Route path="mark-attendance" element={<MarkAttendancePage />} />
                <Route path="qr-attendance" element={<QRAttendancePage />} />
                <Route path="students" element={<FacultyStudentsPage />} />
                <Route path="history" element={<FacultyHistoryPage />} />
                <Route path="reports" element={<ReportsView roleTheme="faculty" allowedTypes={FACULTY_REPORT_TYPES} />} />
                <Route
                  path="ai-assistant"
                  element={
                    <AIAssistantView
                      roleTheme="faculty"
                      title="AI Attendance Assistant"
                      subtitle="Verified class attendance summaries, absent student analysis, and teaching insights"
                    />
                  }
                />
                <Route path="notifications" element={<NotificationsView roleTheme="faculty" />} />
                <Route path="settings" element={<SettingsView roleTheme="faculty" />} />
                <Route path="*" element={<Navigate to="/faculty/dashboard" replace />} />
              </Routes>
            </FacultyLayout>
          </ProtectedRoute>
        }
      />

      {/* Student Portal */}
      <Route
        path="/student/*"
        element={
          <ProtectedRoute allowedRole="STUDENT">
            <StudentLayout>
              <Routes>
                <Route path="dashboard" element={<StudentDashboard />} />
                <Route path="profile" element={<StudentProfilePage />} />
                <Route path="attendance" element={<StudentMyAttendancePage />} />
                <Route path="subjects" element={<StudentSubjectsPage />} />
                <Route path="calendar" element={<StudentCalendarPage />} />
                <Route path="timetable" element={<StudentTimetablePage />} />
                <Route path="history" element={<StudentHistoryPage />} />
                <Route path="alerts" element={<StudentAlertsPage />} />
                <Route
                  path="ai-assistant"
                  element={
                    <AIAssistantView
                      roleTheme="student"
                      title="AI Attendance Advisor"
                      subtitle="Ask about your subject attendance, recovery plan for 75%, or monthly summary"
                    />
                  }
                />
                <Route path="reports" element={<ReportsView roleTheme="student" allowedTypes={STUDENT_REPORT_TYPES} />} />
                <Route path="notifications" element={<NotificationsView roleTheme="student" />} />
                <Route path="settings" element={<SettingsView roleTheme="student" />} />
                <Route path="*" element={<Navigate to="/student/dashboard" replace />} />
              </Routes>
            </StudentLayout>
          </ProtectedRoute>
        }
      />

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
