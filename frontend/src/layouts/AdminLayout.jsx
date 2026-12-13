import React from 'react';
import {
  LayoutDashboard, Building2, GraduationCap, Users, UserPlus, ClipboardList,
  Calendar, CheckSquare, FileSpreadsheet, AlertTriangle, Bell, Sparkles,
  ShieldAlert, Settings
} from 'lucide-react';
import { PortalLayout } from '../components/layout/PortalLayout';

const ADMIN_NAV = [
  { label: 'Dashboard', to: '/admin/dashboard', icon: LayoutDashboard },
  {
    label: 'Academic Management',
    groupKey: 'Academic',
    icon: Building2,
    children: [
      { label: 'Departments', to: '/admin/departments' },
      { label: 'Semesters', to: '/admin/semesters' },
      { label: 'Sections', to: '/admin/sections' },
      { label: 'Subjects', to: '/admin/subjects' },
      { label: 'Academic Years', to: '/admin/academic-years' },
    ],
  },
  {
    label: 'Student Management',
    groupKey: 'Students',
    icon: GraduationCap,
    children: [
      { label: 'All Students', to: '/admin/students' },
      { label: 'Add Student', to: '/admin/students/add' },
      { label: 'Import Students', to: '/admin/students/import' },
    ],
  },
  {
    label: 'Faculty Management',
    groupKey: 'Faculty',
    icon: Users,
    children: [
      { label: 'All Faculty', to: '/admin/faculty' },
      { label: 'Add Faculty', to: '/admin/faculty/add' },
    ],
  },
  { label: 'Faculty Allocation', to: '/admin/allocations', icon: UserPlus },
  { label: 'Student Enrollment', to: '/admin/enrollments', icon: ClipboardList },
  { label: 'Timetable Management', to: '/admin/timetable', icon: Calendar },
  { label: 'Attendance Management', to: '/admin/attendance', icon: CheckSquare },
  { label: 'Reports', to: '/admin/reports', icon: FileSpreadsheet },
  { label: 'Low Attendance', to: '/admin/low-attendance', icon: AlertTriangle },
  { label: 'Notifications', to: '/admin/notifications', icon: Bell },
  { label: 'AI Analytics', to: '/admin/ai-analytics', icon: Sparkles },
  { label: 'Audit Logs', to: '/admin/audit-logs', icon: ShieldAlert },
  { label: 'Settings', to: '/admin/settings', icon: Settings },
];

export function AdminLayout({ children }) {
  return (
    <PortalLayout roleTheme="admin" navItems={ADMIN_NAV}>
      {children}
    </PortalLayout>
  );
}
