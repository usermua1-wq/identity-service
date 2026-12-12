import { describe, expect, it } from 'vitest';
import type { StudentScore } from '../../api/types';
import { progressSeries } from './progress';

const score = (testId: string, classId: string, date: string, value: number, max = 10): StudentScore => ({
  testId,
  classId,
  className: classId === 'm' ? 'Toán 9A' : 'Lý 9B',
  testName: `Bài ${testId}`,
  date,
  maxScore: max,
  score: value,
  published: true,
});

describe('progressSeries', () => {
  it('orders each class by test date, whatever order the scores come in', () => {
    const series = progressSeries([
      score('3', 'm', '2026-12-21', 9),
      score('1', 'm', '2026-12-14', 6),
      score('2', 'm', '2026-12-16', 15, 20),
    ]);
    expect(series).toHaveLength(1);
    expect(series[0].points.map((p) => p.date)).toEqual(['2026-12-14', '2026-12-16', '2026-12-21']);
  });

  it('puts every score on a 10-point axis and keeps classes apart', () => {
    const series = progressSeries([score('1', 'm', '2026-12-14', 15, 20), score('2', 'p', '2026-12-15', 4)]);
    expect(series.map((s) => s.className)).toEqual(['Lý 9B', 'Toán 9A']);
    expect(series[1].points[0].value).toBe(7.5);
    expect(series[0].points[0].value).toBe(4);
  });

  it('keeps the given order for two tests on the same day', () => {
    const series = progressSeries([score('a', 'm', '2026-12-14', 5), score('b', 'm', '2026-12-14', 7)]);
    expect(series[0].points.map((p) => p.testId)).toEqual(['a', 'b']);
  });
});
