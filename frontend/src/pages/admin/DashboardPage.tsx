import { Card, Col, Empty, Row, Spin, Table, Typography } from 'antd';
import { useState } from 'react';
import { dashboardApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';

/** Grades 6 → 12 take the rainbow in order: đỏ, cam, vàng, lục, lam, chàm, tím. */
const RAINBOW = ['#e53935', '#fb8c00', '#fdd835', '#43a047', '#1e88e5', '#3949ab', '#8e24aa'];
const OTHER_COLOR = '#bdbdbd';

interface Slice {
  key: string;
  label: string;
  count: number;
  color: string;
}

const SIZE = 280;
const R = 130;
const INNER = 78;

function point(r: number, angle: number) {
  // angle in degrees, 0 = top, clockwise
  const rad = ((angle - 90) * Math.PI) / 180;
  return [SIZE / 2 + r * Math.cos(rad), SIZE / 2 + r * Math.sin(rad)];
}

function arc(start: number, end: number) {
  if (end - start >= 359.999) end = start + 359.999; // a full circle can't be drawn as one arc
  const large = end - start > 180 ? 1 : 0;
  const [x1, y1] = point(R, start);
  const [x2, y2] = point(R, end);
  const [x3, y3] = point(INNER, end);
  const [x4, y4] = point(INNER, start);
  return `M${x1},${y1} A${R},${R} 0 ${large} 1 ${x2},${y2} L${x3},${y3} A${INNER},${INNER} 0 ${large} 0 ${x4},${y4} Z`;
}

const percent = (count: number, total: number) => (total ? `${((count * 100) / total).toFixed(1)}%` : '0%');

function GradePie({ slices, total }: { slices: Slice[]; total: number }) {
  const [hover, setHover] = useState<string>();
  const shown = slices.filter((s) => s.count > 0);
  const hovered = shown.find((s) => s.key === hover);
  let angle = 0;
  return (
    <svg
      viewBox={`0 0 ${SIZE} ${SIZE}`}
      width="100%"
      style={{ maxWidth: SIZE, display: 'block', margin: '0 auto' }}
      role="img"
      aria-label={`Tổng ${total} học sinh, chia theo khối lớp`}
    >
      {shown.map((s) => {
        const start = angle;
        angle += (s.count / total) * 360;
        const mid = (start + angle) / 2;
        const [lx, ly] = point((R + INNER) / 2, mid);
        const big = angle - start >= 18;
        return (
          <g key={s.key} onMouseEnter={() => setHover(s.key)} onMouseLeave={() => setHover(undefined)}>
            <path
              d={arc(start, angle)}
              fill={s.color}
              stroke="#fff"
              strokeWidth={2}
              opacity={hover && hover !== s.key ? 0.45 : 1}
              style={{ cursor: 'default', transition: 'opacity .15s' }}
            >
              <title>{`${s.label}: ${s.count} học sinh (${percent(s.count, total)})`}</title>
            </path>
            {big && (
              <text
                x={lx}
                y={ly}
                textAnchor="middle"
                dominantBaseline="central"
                fontSize={12}
                fontWeight={600}
                fill="#fff"
                stroke="rgba(0,0,0,.35)"
                strokeWidth={2}
                paintOrder="stroke"
                pointerEvents="none"
              >
                {percent(s.count, total)}
              </text>
            )}
          </g>
        );
      })}
      <text x={SIZE / 2} y={SIZE / 2 - 10} textAnchor="middle" fontSize={34} fontWeight={600} fill="rgba(0,0,0,.88)">
        {hovered ? hovered.count : total}
      </text>
      <text x={SIZE / 2} y={SIZE / 2 + 18} textAnchor="middle" fontSize={13} fill="rgba(0,0,0,.55)">
        {hovered ? `${hovered.label} · ${percent(hovered.count, total)}` : 'học sinh'}
      </text>
    </svg>
  );
}

export function DashboardPage() {
  const { data, loading } = useAsync(() => dashboardApi.studentsByGrade(), []);

  const slices: Slice[] = data
    ? [
        ...data.grades.map((g, i) => ({
          key: String(g.grade),
          label: `Lớp ${g.grade}`,
          count: g.count,
          color: RAINBOW[i % RAINBOW.length],
        })),
        ...(data.other > 0 ? [{ key: 'other', label: 'Khác / chưa ghi', count: data.other, color: OTHER_COLOR }] : []),
      ]
    : [];
  const total = data?.total ?? 0;

  return (
    <Card>
      <Typography.Title level={4}>Tổng quan</Typography.Title>
      <Card size="small" title={`Học sinh đang học theo khối · tổng ${total}`}>
        {loading && !data ? (
          <Spin />
        ) : total === 0 ? (
          <Empty description="Chưa có học sinh đang học" />
        ) : (
          <Row gutter={[32, 16]} align="middle">
            <Col xs={24} md={10}>
              <GradePie slices={slices} total={total} />
            </Col>
            <Col xs={24} md={14}>
              <Table<Slice>
                size="small"
                rowKey="key"
                pagination={false}
                dataSource={slices}
                columns={[
                  {
                    title: 'Khối',
                    render: (_, s) => (
                      <span>
                        <span
                          style={{
                            display: 'inline-block',
                            width: 12,
                            height: 12,
                            borderRadius: 3,
                            background: s.color,
                            marginRight: 8,
                            verticalAlign: -1,
                          }}
                        />
                        {s.label}
                      </span>
                    ),
                  },
                  { title: 'Số học sinh', dataIndex: 'count', align: 'right' },
                  { title: 'Tỉ lệ', align: 'right', render: (_, s) => percent(s.count, total) },
                ]}
                summary={() => (
                  <Table.Summary.Row>
                    <Table.Summary.Cell index={0}>
                      <b>Tổng</b>
                    </Table.Summary.Cell>
                    <Table.Summary.Cell index={1} align="right">
                      <b>{total}</b>
                    </Table.Summary.Cell>
                    <Table.Summary.Cell index={2} align="right">
                      <b>100%</b>
                    </Table.Summary.Cell>
                  </Table.Summary.Row>
                )}
              />
              <Typography.Text type="secondary" style={{ display: 'block', marginTop: 8 }}>
                Khối lấy từ ô "Lớp ở trường" của học sinh (số đầu tiên, ví dụ "Lớp 9", "10A1"). Chỉ đếm học sinh đang học.
              </Typography.Text>
            </Col>
          </Row>
        )}
      </Card>
    </Card>
  );
}
