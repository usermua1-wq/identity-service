import { Card, Empty, Grid, List, Segmented, Space, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { catalogApi, classesApi, teachersApi } from '../../api/endpoints';
import type { ScheduleEntry } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { CLASS_STATUS, WEEKDAYS, formatDate, shortTime, weekdayName } from '../labels';

/** Lịch tổng: the weekly timetable of open classes, by room or by teacher. */
export function TimetablePage() {
  const screens = Grid.useBreakpoint();
  const [by, setBy] = useState<'room' | 'teacher'>('room');
  const [selected, setSelected] = useState<string>();
  const { data: rooms } = useAsync(catalogApi.rooms, []);
  const { data: teachers } = useAsync(() => teachersApi.list({ status: 'ACTIVE', size: 100 }), []);
  const { data: entries, loading } = useAsync(
    () => classesApi.timetable(by === 'room' ? { roomId: selected } : { teacherId: selected }),
    [by, selected],
  );

  const choices =
    by === 'room'
      ? (rooms ?? []).map((r) => ({ value: r.id, label: r.name }))
      : (teachers?.items ?? []).map((t) => ({ value: t.id, label: t.fullName || t.username }));
  const byDay = new Map<number, ScheduleEntry[]>(WEEKDAYS.map((d) => [d, []]));
  for (const entry of entries ?? []) byDay.get(entry.weekday)?.push(entry);

  const entryView = (e: ScheduleEntry) => (
    <div key={`${e.classId}-${e.weekday}-${e.startTime}`} style={{ padding: 8, border: '1px solid #f0f0f0', borderRadius: 6, marginBottom: 8 }}>
      <Typography.Text strong>
        {shortTime(e.startTime)}–{shortTime(e.endTime)}
      </Typography.Text>
      <div>
        <Link to={`/admin/classes/${e.classId}`}>{e.className}</Link>
      </div>
      <Typography.Text type="secondary" style={{ fontSize: 12 }}>
        {by === 'room' ? e.teacherName : e.roomName} · {formatDate(e.startDate)}–{formatDate(e.endDate)}
      </Typography.Text>
      {e.status === 'UPCOMING' && (
        <div>
          <Tag color={CLASS_STATUS.UPCOMING.color}>{CLASS_STATUS.UPCOMING.label}</Tag>
        </div>
      )}
    </div>
  );

  return (
    <Card>
      <Typography.Title level={4} style={{ marginTop: 0 }}>
        Lịch tổng
      </Typography.Title>
      <Space wrap style={{ marginBottom: 16 }}>
        <Segmented
          value={by}
          options={[
            { value: 'room', label: 'Theo phòng' },
            { value: 'teacher', label: 'Theo giáo viên' },
          ]}
          onChange={(value) => {
            setBy(value as 'room' | 'teacher');
            setSelected(undefined);
          }}
        />
        <Select
          allowClear
          placeholder={by === 'room' ? 'Tất cả phòng' : 'Tất cả giáo viên'}
          options={choices}
          value={selected}
          onChange={setSelected}
          style={{ width: 220 }}
        />
      </Space>
      {!loading && (entries ?? []).length === 0 ? (
        <Empty description="Chưa có lớp nào đang mở" />
      ) : screens.lg ? (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, minmax(0, 1fr))', gap: 8 }}>
          {WEEKDAYS.map((day) => (
            <div key={day}>
              <div style={{ fontWeight: 600, marginBottom: 8, textAlign: 'center' }}>{weekdayName(day)}</div>
              {byDay.get(day)!.map(entryView)}
            </div>
          ))}
        </div>
      ) : (
        <List
          loading={loading}
          dataSource={WEEKDAYS.filter((d) => byDay.get(d)!.length > 0)}
          renderItem={(day) => (
            <List.Item style={{ display: 'block' }}>
              <div style={{ fontWeight: 600, marginBottom: 8 }}>{weekdayName(day)}</div>
              {byDay.get(day)!.map(entryView)}
            </List.Item>
          )}
        />
      )}
    </Card>
  );
}
