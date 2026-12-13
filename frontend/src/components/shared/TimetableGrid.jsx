import React from 'react';
import { Clock, MapPin, User } from 'lucide-react';
import { Card, Badge, EmptyState } from '../ui/UI';

const DAYS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];

export function TimetableGrid({ slots = [], showFaculty = true, showSection = true }) {
  if (!slots.length) {
    return (
      <Card>
        <EmptyState title="No timetable slots found" description="Scheduled weekly classes will appear here once configured." />
      </Card>
    );
  }

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
      {DAYS.map((day) => {
        const daySlots = slots.filter((s) => s.dayOfWeek === day);
        return (
          <Card key={day} className="p-4 flex flex-col">
            <div className="flex items-center justify-between pb-3 mb-3 border-b border-slate-100 dark:border-slate-800">
              <h3 className="font-display text-sm font-bold tracking-wide text-slate-900 dark:text-white">
                {day.charAt(0) + day.slice(1).toLowerCase()}
              </h3>
              <Badge variant={daySlots.length ? 'blue' : 'neutral'}>{daySlots.length} classes</Badge>
            </div>
            {daySlots.length === 0 ? (
              <p className="text-xs text-slate-400 py-4 text-center">No scheduled classes</p>
            ) : (
              <div className="space-y-2.5">
                {daySlots.map((s) => (
                  <div
                    key={s.id}
                    className="rounded-xl border border-slate-200/80 dark:border-slate-800 bg-slate-50/70 dark:bg-slate-800/40 p-3 space-y-1.5"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="text-xs font-bold text-slate-900 dark:text-white">{s.subjectName}</p>
                        <p className="text-[11px] font-semibold text-blue-600 dark:text-blue-400">{s.subjectCode}</p>
                      </div>
                      {showSection && (
                        <Badge variant="neutral">
                          {s.departmentCode} · S{s.semesterNumber}-{s.sectionName}
                        </Badge>
                      )}
                    </div>
                    <div className="flex flex-wrap items-center gap-3 text-[11px] text-slate-500 dark:text-slate-400 pt-1">
                      <span className="inline-flex items-center gap-1">
                        <Clock className="h-3 w-3" /> {String(s.startTime).slice(0, 5)} – {String(s.endTime).slice(0, 5)}
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <MapPin className="h-3 w-3" /> {s.classroom}
                      </span>
                      {showFaculty && (
                        <span className="inline-flex items-center gap-1">
                          <User className="h-3 w-3" /> {s.facultyName}
                        </span>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        );
      })}
    </div>
  );
}
