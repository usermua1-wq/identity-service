import { Empty, Typography } from 'antd';
import dayjs from 'dayjs';
import type { ProgressSeries } from '../pages/learning/progress';
import { formatScoreOf } from '../pages/labels';

const W = 560;
const H = 220;
const PAD = { left: 32, right: 16, top: 16, bottom: 36 };

/** PH-07: a class's scores over time, on a 10-point axis, oldest on the left. Plain SVG, no chart library. */
export function ScoreChart({ series }: { series: ProgressSeries }) {
  const points = series.points;
  if (points.length === 0) return <Empty description="Chưa có điểm đã công bố" />;
  const innerW = W - PAD.left - PAD.right;
  const innerH = H - PAD.top - PAD.bottom;
  const x = (i: number) => PAD.left + (points.length === 1 ? innerW / 2 : (innerW * i) / (points.length - 1));
  const y = (v: number) => PAD.top + innerH - (innerH * v) / 10;
  const path = points.map((p, i) => `${i === 0 ? 'M' : 'L'}${x(i)},${y(p.value)}`).join(' ');
  return (
    <div>
      <Typography.Text strong>{series.className}</Typography.Text>
      <svg viewBox={`0 0 ${W} ${H}`} width="100%" role="img" aria-label={`Tiến bộ điểm lớp ${series.className}`}>
        {[0, 5, 10].map((v) => (
          <g key={v}>
            <line x1={PAD.left} x2={W - PAD.right} y1={y(v)} y2={y(v)} stroke="#e5e5e5" strokeDasharray={v === 5 ? '4 4' : undefined} />
            <text x={PAD.left - 6} y={y(v) + 4} fontSize={11} textAnchor="end" fill="#888">
              {v}
            </text>
          </g>
        ))}
        <path d={path} fill="none" stroke="#1677ff" strokeWidth={2} />
        {points.map((p, i) => (
          <g key={p.testId}>
            <circle cx={x(i)} cy={y(p.value)} r={4} fill={p.value < 5 ? '#ff4d4f' : '#1677ff'}>
              <title>{`${p.label} (${dayjs(p.date).format('DD/MM/YYYY')}): ${formatScoreOf(p.score, p.maxScore)}`}</title>
            </circle>
            <text x={x(i)} y={y(p.value) - 8} fontSize={11} textAnchor="middle" fill="#333">
              {p.value.toFixed(1).replace('.', ',')}
            </text>
            <text x={x(i)} y={H - PAD.bottom + 16} fontSize={11} textAnchor="middle" fill="#888">
              {dayjs(p.date).format('DD/MM')}
            </text>
          </g>
        ))}
      </svg>
      <Typography.Text type="secondary" style={{ fontSize: 12 }}>
        Điểm quy về thang 10; rê chuột (hoặc chạm) vào điểm để xem tên bài và điểm gốc.
      </Typography.Text>
    </div>
  );
}
