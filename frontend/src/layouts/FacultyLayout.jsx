import React from 'react';
import {
  LayoutDashboard, User, BookOpen, Layers, Calendar, ClipboardCheck,
  QrCode, Users, History, FileSpreadsheet, Sparkles, Bell, Settings
} from 'lucide-react';
import { PortalLayout } from '../components/layout/PortalLayout';

const FACULTY_NAV = [
  { label: 'Dashboard', to: '/faculty/dashboard', icon: LayoutDashboard },
  { label: 'My Profile', to: '/faculty/profile', icon: User },
  { label: 'My Subjects', to: '/faculty/subjects', icon: BookOpen },
  { label: 'My Assigned Sections', to: '/faculty/sections', icon: Layers },
  { label: 'My Timetable', to: '/faculty/timetable', icon: Calendar },
  { label: 'Mark Attendance', to: '/faculty/mark-attendance', icon: ClipboardCheck },
  { label: 'QR Attendance', to: '/faculty/qr-attendance', icon: QrCode },
  { label: 'Student List', to: '/faculty/students', icon: Users },
  { label: 'Attendance History', to: '/faculty/history', icon: History },
  { label: 'Reports', to: '/faculty/reports', icon: FileSpreadsheet },
  { label: 'AI Attendance Assistant', to: '/faculty/ai-assistant', icon: Sparkles },
  { label: 'Notifications', to: '/faculty/notifications', icon: Bell },
  { label: 'Settings', to: '/faculty/settings', icon: Settings },
];

export function FacultyLayout({ children }) {
  return (
    <PortalLayout roleTheme="faculty" navItems={FACULTY_NAV}>
      {children}
    </PortalLayout>
  );
}
