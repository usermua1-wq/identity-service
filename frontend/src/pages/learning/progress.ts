import type { StudentScore } from '../../api/types';

export interface ProgressPoint {
  testId: string;
  date: string;
  label: string;
  score: number;
  maxScore: number;
  /** The score out of 10, so tests with different max scores share one axis. */
  value: number;
}

export interface ProgressSeries {
  classId: string;
  className: string;
  points: ProgressPoint[];
}

/** PH-07: one line per class, points oldest first (by test date, then the order they came in). */
export function progressSeries(scores: StudentScore[]): ProgressSeries[] {
  const byClass = new Map<string, ProgressSeries>();
  scores.forEach((s) => {
    const series = byClass.get(s.classId) ?? { classId: s.classId, className: s.className, points: [] };
    series.points.push({
      testId: s.testId,
      date: s.date,
      label: s.testName,
      score: s.score,
      maxScore: s.maxScore,
      value: Math.round((s.score / s.maxScore) * 100) / 10,
    });
    byClass.set(s.classId, series);
  });
  const all = [...byClass.values()];
  all.forEach((series) => {
    const order = new Map(series.points.map((p, i) => [p.testId, i]));
    series.points.sort((a, b) => a.date.localeCompare(b.date) || order.get(a.testId)! - order.get(b.testId)!);
  });
  return all.sort((a, b) => a.className.localeCompare(b.className, 'vi'));
}
