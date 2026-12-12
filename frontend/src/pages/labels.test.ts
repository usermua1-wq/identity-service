import { describe, expect, it } from 'vitest';
import { formatSchedule, weekdayLabel } from './labels';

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
