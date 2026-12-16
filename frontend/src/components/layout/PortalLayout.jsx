import React, { useState } from 'react';
import { NavLink, useNavigate } from 'react-router-dom';
import { Bell, LogOut, Menu, Moon, Sun, X, ChevronDown, ChevronRight } from 'lucide-react';
import { SmartAttendLogo } from '../ui/Logo';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../context/ThemeContext';

const THEME_CONFIG = {
  admin: {
    sidebarBg: 'bg-slate-950 text-slate-200 border-slate-800',
    activeItem: 'bg-blue-700 text-white shadow-sm',
    hoverItem: 'hover:bg-slate-800/70 text-slate-300 hover:text-white',
    badge: 'bg-blue-500/20 text-blue-300 border border-blue-500/30',
    accentRing: 'ring-blue-600',
    portalLabel: 'Admin Portal',
  },
  faculty: {
    sidebarBg: 'bg-emerald-950 text-emerald-100 border-emerald-900',
    activeItem: 'bg-emerald-600 text-white shadow-sm',
    hoverItem: 'hover:bg-emerald-900/70 text-emerald-200 hover:text-white',
    badge: 'bg-emerald-500/20 text-emerald-200 border border-emerald-500/30',
    accentRing: 'ring-emerald-600',
    portalLabel: 'Faculty Portal',
  },
  student: {
    sidebarBg: 'bg-[#1e103c] text-violet-100 border-violet-900/60',
    activeItem: 'bg-violet-600 text-white shadow-sm',
    hoverItem: 'hover:bg-violet-900/60 text-violet-200 hover:text-white',
    badge: 'bg-violet-500/20 text-violet-200 border border-violet-500/30',
    accentRing: 'ring-violet-600',
    portalLabel: 'Student Portal',
  },
};

export function PortalLayout({ roleTheme = 'admin', navItems, children }) {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [openGroups, setOpenGroups] = useState({ Academic: true, Students: true, Faculty: true });
  const { user, logout } = useAuth();
  const { dark, toggleTheme } = useTheme();
  const navigate = useNavigate();

  const cfg = THEME_CONFIG[roleTheme] || THEME_CONFIG.admin;

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const toggleGroup = (label) => setOpenGroups((prev) => ({ ...prev, [label]: !prev[label] }));

  const renderNav = (onNavigate) => (
    <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-1 no-scrollbar">
      {navItems.map((item) => {
        if (item.children) {
          const isOpen = !!openGroups[item.groupKey || item.label];
          const Icon = item.icon;
          return (
            <div key={item.label} className="space-y-1">
              <button
                onClick={() => toggleGroup(item.groupKey || item.label)}
                className={`w-full flex items-center justify-between px-3 py-2 rounded-xl text-xs font-semibold transition-colors ${cfg.hoverItem}`}
              >
                <span className="flex items-center gap-2.5">
                  <Icon className="h-4 w-4 shrink-0" />
                  <span>{item.label}</span>
                </span>
                {isOpen ? <ChevronDown className="h-3.5 w-3.5 opacity-70" /> : <ChevronRight className="h-3.5 w-3.5 opacity-70" />}
              </button>
              {isOpen && (
                <div className="pl-5 space-y-0.5">
                  {item.children.map((sub) => (
                    <NavLink
                      key={sub.to}
                      to={sub.to}
                      end
                      onClick={onNavigate}
                      className={({ isActive }) =>
                        `block px-3 py-1.5 rounded-lg text-xs font-medium transition-colors ${
                          isActive ? cfg.activeItem : cfg.hoverItem
                        }`
                      }
                    >
                      {sub.label}
                    </NavLink>
                  ))}
                </div>
              )}
            </div>
          );
        }

        const Icon = item.icon;
        return (
          <NavLink
            key={item.to}
            to={item.to}
            onClick={onNavigate}
            className={({ isActive }) =>
              `flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-semibold transition-colors ${
                isActive ? cfg.activeItem : cfg.hoverItem
              }`
            }
          >
            <Icon className="h-4 w-4 shrink-0" />
            <span className="truncate">{item.label}</span>
          </NavLink>
        );
      })}
    </nav>
  );

  return (
    <div className="min-h-screen flex bg-slate-50 dark:bg-slate-950 text-slate-900 dark:text-slate-100">
      {/* Desktop Sidebar */}
      <aside className={`hidden lg:flex lg:flex-col lg:w-64 lg:fixed lg:inset-y-0 border-r ${cfg.sidebarBg}`}>
        <div className="p-4 border-b border-white/10">
          <SmartAttendLogo darkText size="sm" variant={roleTheme} />
          <div className="mt-3">
            <span className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[10px] font-bold uppercase tracking-wider ${cfg.badge}`}>
              {cfg.portalLabel}
            </span>
          </div>
        </div>

        {renderNav(undefined)}

        <div className="p-3 border-t border-white/10">
          <button
            onClick={handleLogout}
            className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-semibold transition-colors ${cfg.hoverItem}`}
          >
            <LogOut className="h-4 w-4" />
            <span>Logout</span>
          </button>
        </div>
      </aside>

      {/* Mobile Drawer */}
      {sidebarOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="fixed inset-0 bg-slate-900/60" onClick={() => setSidebarOpen(false)} />
          <aside className={`relative w-64 max-w-full flex flex-col ${cfg.sidebarBg}`}>
            <div className="p-4 flex items-center justify-between border-b border-white/10">
              <SmartAttendLogo darkText size="sm" variant={roleTheme} />
              <button
                type="button"
                aria-label="Close navigation menu"
                onClick={() => setSidebarOpen(false)}
                className="p-1 text-white/70 hover:text-white"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            {renderNav(() => setSidebarOpen(false))}
            <div className="p-3 border-t border-white/10">
              <button
                onClick={handleLogout}
                className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-semibold ${cfg.hoverItem}`}
              >
                <LogOut className="h-4 w-4" />
                <span>Logout</span>
              </button>
            </div>
          </aside>
        </div>
      )}

      {/* Main Content */}
      <div className="flex-1 lg:pl-64 flex flex-col min-w-0">
        <header className="sticky top-0 z-30 min-h-[4rem] pt-[env(safe-area-inset-top)] border-b border-slate-200/80 dark:border-slate-800 bg-white/90 dark:bg-slate-900/90 backdrop-blur-md px-3.5 sm:px-6 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              aria-label="Open navigation menu"
              onClick={() => setSidebarOpen(true)}
              className="lg:hidden p-2 rounded-xl border border-slate-200 dark:border-slate-700"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div className="hidden sm:block truncate">
              <span className="text-xs font-semibold text-slate-400 uppercase tracking-wider">Kishkinda University, Ballari</span>
              <span className="mx-2 text-slate-300 dark:text-slate-700">·</span>
              <span className="text-xs font-semibold text-slate-600 dark:text-slate-300">{cfg.portalLabel}</span>
            </div>
          </div>

          <div className="flex items-center gap-2 sm:gap-2.5">
            <button
              type="button"
              onClick={toggleTheme}
              aria-label="Toggle theme"
              className="p-2 rounded-xl border border-slate-200 dark:border-slate-700 text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800"
            >
              {dark ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </button>

            <button
              type="button"
              aria-label="Open notifications"
              onClick={() => navigate(`/${roleTheme}/notifications`)}
              className="p-2 rounded-xl border border-slate-200 dark:border-slate-700 text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 relative"
            >
              <Bell className="h-4 w-4" />
            </button>

            <div className="flex items-center gap-2.5 pl-2 border-l border-slate-200 dark:border-slate-800">
              <div className="h-8 w-8 rounded-full bg-slate-900 dark:bg-slate-700 text-white text-xs font-bold flex items-center justify-center shrink-0">
                {user?.fullName?.charAt(0) || 'U'}
              </div>
              <div className="hidden md:block leading-tight text-left">
                <p className="text-xs font-semibold text-slate-900 dark:text-white truncate max-w-[140px]">
                  {user?.fullName}
                </p>
                <p className="text-[11px] font-medium text-slate-500 dark:text-slate-400">{user?.userCode}</p>
              </div>
            </div>
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-6 lg:p-8 pb-[calc(1rem+env(safe-area-inset-bottom))] max-w-[1440px] w-full mx-auto overflow-x-hidden">
          {children}
        </main>
      </div>
    </div>
  );
}
