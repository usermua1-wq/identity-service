import dayjs from 'dayjs';
import { describe, expect, it } from 'vitest';
import { formatMoney, formatPeriod, formatSchedule, formatSessionTime, weekStart, weekdayLabel } from './labels';

describe('weekdayLabel', () => {
  it('uses the Vietnamese numbering with Sunday as CN', () => {
    expect(weekdayLabel(2)).toBe('T2');
    expect(weekdayLabel(7)).toBe('T7');
    expect(weekdayLabel(8)).toBe('CN');
  });
});

describe('formatSchedule', () => {
  it('groups days that share the same hours', () => {
    expect(
      formatSchedule([
        { weekday: 6, startTime: '18:00:00', endTime: '19:30:00' },
        { weekday: 2, startTime: '18:00', endTime: '19:30' },
        { weekday: 4, startTime: '18:00', endTime: '19:30' },
        { weekday: 8, startTime: '08:00', endTime: '09:30' },
      ]),
    ).toBe('T2, T4, T6 18:00–19:30 · CN 08:00–09:30');
  });

  it('is empty without slots', () => {
    expect(formatSchedule([])).toBe('');
  });
});

describe('session labels', () => {
  it('formats a session time with the weekday', () => {
    expect(formatSessionTime({ date: '2026-12-14', startTime: '18:00:00', endTime: '19:30:00' })).toBe(
      'T2 14/12 · 18:00–19:30',
    );
    expect(formatSessionTime({ date: '2026-12-20', startTime: '08:00', endTime: '09:30' })).toBe('CN 20/12 · 08:00–09:30');
  });

  it('finds the Monday of a week', () => {
    expect(weekStart(dayjs('2026-12-12')).format('YYYY-MM-DD')).toBe('2026-12-07');
    expect(weekStart(dayjs('2026-12-14')).format('YYYY-MM-DD')).toBe('2026-12-14');
    expect(weekStart(dayjs('2026-12-20')).format('YYYY-MM-DD')).toBe('2026-12-14');
  });
});

describe('money labels', () => {
  it('groups thousands with dots and keeps the sign', () => {
    expect(formatMoney(1250000)).toBe('1.250.000 đ');
    expect(formatMoney(0)).toBe('0 đ');
    expect(formatMoney(-92000)).toBe('−92.000 đ');
    expect(formatMoney(undefined)).toBe('—');
  });

  it('shows a month as MM/yyyy', () => {
    expect(formatPeriod('2027-01')).toBe('01/2027');
  });
});
