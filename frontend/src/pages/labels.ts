import dayjs from 'dayjs';
import type {
  AttendanceStatus,
  ClassStatus,
  DiscountReason,
  EnrollmentStatus,
  FeeType,
  InvoiceLineKind,
  HomeworkStatus,
  InvoiceStatus,
  PaymentMethod,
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
  INVOICE_ISSUED: { label: 'Phiếu thu', color: 'blue' },
  PAYMENT_REMINDER: { label: 'Nhắc học phí', color: 'orange' },
  TEST_PUBLISHED: { label: 'Điểm kiểm tra', color: 'blue' },
  SCORE_CHANGED: { label: 'Sửa điểm', color: 'gold' },
  LOW_SCORE: { label: 'Điểm thấp', color: 'red' },
  HOMEWORK_MISSED: { label: 'Chưa làm bài', color: 'orange' },
  PAYMENT_DUE_SOON: { label: 'Sắp đến hạn học phí', color: 'gold' },
  ANNOUNCEMENT: { label: 'Thông báo', color: 'purple' },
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

/** 1250000 → "1.250.000 đ"; negative amounts keep their sign. */
export function formatMoney(amount?: number | null): string {
  if (amount == null) return '—';
  const sign = amount < 0 ? '−' : '';
  return `${sign}${Math.abs(amount).toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.')} đ`;
}

/** "2027-01" → "01/2027". */
export function formatPeriod(period: string): string {
  const [year, month] = period.split('-');
  return `${month}/${year}`;
}

export const INVOICE_STATUS: Record<InvoiceStatus, { label: string; color: string }> = {
  DRAFT: { label: 'Nháp', color: 'default' },
  ISSUED: { label: 'Chưa đóng', color: 'blue' },
  PARTIAL: { label: 'Đóng một phần', color: 'gold' },
  PAID: { label: 'Đã đóng đủ', color: 'green' },
  OVERDUE: { label: 'Quá hạn', color: 'red' },
  VOID: { label: 'Đã hủy', color: 'default' },
};

export const FEE_TYPE: Record<FeeType, string> = {
  MONTHLY: 'Theo tháng',
  PER_SESSION: 'Theo buổi',
};

export const PAYMENT_METHOD: Record<PaymentMethod, string> = {
  CASH: 'Tiền mặt',
  TRANSFER: 'Chuyển khoản',
};

export const DISCOUNT_REASON: Record<DiscountReason, string> = {
  SIBLING: 'Anh chị em',
  SCHOLARSHIP: 'Học bổng',
  PREPAID: 'Đóng trước',
  OTHER: 'Khác',
};

export const LINE_KIND: Record<InvoiceLineKind, string> = {
  CHARGE: 'Học phí',
  ADJUSTMENT: 'Điều chỉnh tháng trước',
  MANUAL: 'Điều chỉnh',
};

export const HOMEWORK_STATUS: Record<HomeworkStatus, { label: string; color: string }> = {
  DONE: { label: 'Đã làm', color: 'green' },
  LATE: { label: 'Nộp muộn', color: 'gold' },
  NOT_DONE: { label: 'Chưa làm', color: 'red' },
};

/** Scores are shown with one decimal, Vietnamese style: 7.5 → "7,5". */
export function formatScore(score?: number | null): string {
  if (score == null) return '—';
  return score.toFixed(1).replace('.', ',');
}

/** "7,5/10" */
export function formatScoreOf(score: number | null | undefined, max: number): string {
  return `${formatScore(score)}/${String(max).replace('.', ',')}`;
}

/** A subject with its school stage, e.g. "Toán (THCS)"; just the name when it has none. */
export function subjectLabel(subject: { name: string; grade?: string | null }): string {
  return subject.grade ? `${subject.name} (${subject.grade})` : subject.name;
}

/** Teaching registrations (beyond the spec). */
export const REGISTRATION_STATUS: Record<'OPEN' | 'USED' | 'EXPIRED', { label: string; color: string }> = {
  OPEN: { label: 'Chưa mở lớp', color: 'blue' },
  USED: { label: 'Đã mở lớp', color: 'green' },
  EXPIRED: { label: 'Hết hạn', color: 'default' },
};

/** "T2, T4, T6 17:30–19:00" for a registration. */
export function formatRegistrationTime(r: { weekdays: number[]; startTime: string; endTime: string }): string {
  return `${[...r.weekdays].sort((a, b) => a - b).map(weekdayLabel).join(', ')} ${shortTime(r.startTime)}–${shortTime(r.endTime)}`;
}
