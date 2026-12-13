import React from 'react';
import {
  LayoutDashboard, User, BarChart3, BookOpen, CalendarDays, Clock,
  History, AlertTriangle, Sparkles, FileText, Bell, Settings
} from 'lucide-react';
import { PortalLayout } from '../components/layout/PortalLayout';

const STUDENT_NAV = [
  { label: 'Dashboard', to: '/student/dashboard', icon: LayoutDashboard },
  { label: 'My Profile', to: '/student/profile', icon: User },
  { label: 'My Attendance', to: '/student/attendance', icon: BarChart3 },
  { label: 'Subject-wise Attendance', to: '/student/subjects', icon: BookOpen },
  { label: 'Attendance Calendar', to: '/student/calendar', icon: CalendarDays },
  { label: 'My Timetable', to: '/student/timetable', icon: Clock },
  { label: 'Attendance History', to: '/student/history', icon: History },
  { label: 'Low Attendance Alerts', to: '/student/alerts', icon: AlertTriangle },
  { label: 'AI Attendance Assistant', to: '/student/ai-assistant', icon: Sparkles },
  { label: 'My Reports', to: '/student/reports', icon: FileText },
  { label: 'Notifications', to: '/student/notifications', icon: Bell },
  { label: 'Settings', to: '/student/settings', icon: Settings },
];

export function StudentLayout({ children }) {
  return (
    <PortalLayout roleTheme="student" navItems={STUDENT_NAV}>
      {children}
    </PortalLayout>
  );
}
