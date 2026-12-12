import dayjs from 'dayjs';
import type {
  AttendanceStatus,
  ClassStatus,
  EnrollmentStatus,
  NotificationType,
  ScheduleSlot,
  Session,
  SessionStatus,
  StudentStatus,
  TeacherStatus,
  TeacherType,
} from '../api/types';

/** 2 = Monday ... 7 = Saturday, 8 = Sunday, as on the server. */
export const WEEKDAYS = [2, 3, 4, 5, 6, 7, 8];

export function weekdayLabel(weekday: number): string {
  return weekday === 8 ? 'CN' : `T${weekday}`;
}

export function weekdayName(weekday: number): string {
  return weekday === 8 ? 'Chủ nhật' : `Thứ ${weekday}`;
}

/** "18:00:00" or "18:00" → "18:00". */
export function shortTime(time: string): string {
  return time.slice(0, 5);
}

/**
 * Groups slots with the same hours: T2, T4, T6 18:00–19:30 · T7 08:00–09:30.
 */
export function formatSchedule(slots: ScheduleSlot[]): string {
  const groups = new Map<string, number[]>();
  for (const slot of [...slots].sort((a, b) => a.weekday - b.weekday)) {
    const hours = `${shortTime(slot.startTime)}–${shortTime(slot.endTime)}`;
    groups.set(hours, [...(groups.get(hours) ?? []), slot.weekday]);
  }
  return [...groups.entries()].map(([hours, days]) => `${days.map(weekdayLabel).join(', ')} ${hours}`).join(' · ');
}

export function formatDate(value?: string | null): string {
  return value ? dayjs(value).format('DD/MM/YYYY') : '—';
}

export const CLASS_STATUS: Record<ClassStatus, { label: string; color: string }> = {
  UPCOMING: { label: 'Sắp mở', color: 'blue' },
  ACTIVE: { label: 'Đang học', color: 'green' },
  CLOSED: { label: 'Đã đóng', color: 'default' },
};

export const ENROLLMENT_STATUS: Record<EnrollmentStatus, { label: string; color: string }> = {
  TRIAL: { label: 'Học thử', color: 'purple' },
  ACTIVE: { label: 'Đang học', color: 'green' },
  ON_HOLD: { label: 'Bảo lưu', color: 'orange' },
  LEFT: { label: 'Đã nghỉ', color: 'default' },
};

export const STUDENT_STATUS: Record<StudentStatus, { label: string; color: string }> = {
  ACTIVE: { label: 'Đang học', color: 'green' },
  INACTIVE: { label: 'Ngừng học', color: 'default' },
};

export const TEACHER_STATUS: Record<TeacherStatus, { label: string; color: string }> = {
  ACTIVE: { label: 'Đang cộng tác', color: 'green' },
  INACTIVE: { label: 'Ngừng cộng tác', color: 'default' },
};

export const TEACHER_TYPE: Record<TeacherType, string> = {
  FULL_TIME: 'Toàn thời gian',
  PART_TIME: 'Bán thời gian',
};

export function options<T extends string>(labels: Record<T, string | { label: string }>) {
  return (Object.keys(labels) as T[]).map((value) => {
    const entry = labels[value];
    return { value, label: typeof entry === 'string' ? entry : entry.label };
  });
}

export const SESSION_STATUS: Record<SessionStatus, { label: string; color: string }> = {
  SCHEDULED: { label: 'Sắp diễn ra', color: 'blue' },
  DONE: { label: 'Đã dạy', color: 'green' },
  CANCELLED: { label: 'Đã hủy', color: 'red' },
};

export const ATTENDANCE_STATUS: Record<AttendanceStatus, { label: string; short: string; color: string }> = {
  PRESENT: { label: 'Có mặt', short: 'Có', color: 'green' },
  LATE: { label: 'Đi muộn', short: 'Muộn', color: 'gold' },
  ABSENT_NOTIFIED: { label: 'Vắng có báo', short: 'Vắng CB', color: 'blue' },
  ABSENT_UNNOTIFIED: { label: 'Vắng không báo', short: 'Vắng KB', color: 'red' },
};

export const ATTENDANCE_ORDER: AttendanceStatus[] = ['PRESENT', 'LATE', 'ABSENT_NOTIFIED', 'ABSENT_UNNOTIFIED'];

export const NOTIFICATION_TYPE: Record<NotificationType, { label: string; color: string }> = {
  ABSENCE_ALERT: { label: 'Vắng không báo', color: 'red' },
  MAKEUP_SCHEDULED: { label: 'Lịch học bù', color: 'green' },
  MAKEUP_REMOVED: { label: 'Hủy học bù', color: 'default' },
};

/** "T2 14/12 · 18:00–19:30" */
export function formatSessionTime(s: Pick<Session, 'date' | 'startTime' | 'endTime'>): string {
  const day = dayjs(s.date);
  const weekday = day.day() === 0 ? 8 : day.day() + 1;
  return `${weekdayLabel(weekday)} ${day.format('DD/MM')} · ${shortTime(s.startTime)}–${shortTime(s.endTime)}`;
}

/** Monday of the week containing the date. */
export function weekStart(date: dayjs.Dayjs): dayjs.Dayjs {
  const offset = (date.day() + 6) % 7;
  return date.subtract(offset, 'day').startOf('day');
}

export const ISO_DATE = 'YYYY-MM-DD';
