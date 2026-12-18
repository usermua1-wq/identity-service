import { Button, Card, Empty, Space, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { catalogApi, classesApi, teachersApi } from '../../api/endpoints';
import type { ScheduleEntry } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { CLASS_STATUS, WEEKDAYS, formatDate, shortTime, weekdayName } from '../labels';

/**
 * Lịch tổng: the weekly timetable of open classes. Columns are the days of the week, rows are rooms.
 * Both filters take several values: the room filter picks which rows show, the teacher filter picks which class
 * cards show. Empty selection means all. With no room chosen, only rooms that have a card are shown.
 */
export function TimetablePage() {
  const [roomIds, setRoomIds] = useState<string[]>([]);
  const [teacherIds, setTeacherIds] = useState<string[]>([]);
  const { data: rooms, reload: reloadRooms } = useAsync(catalogApi.rooms, []);
  const { data: teachers, reload: reloadTeachers } = useAsync(() => teachersApi.list({ status: 'ACTIVE', size: 100 }), []);
  const { data: entries, loading, reload } = useAsync(() => classesApi.timetable({}), []);
  // Reloads from the server, e.g. after a class was closed or changed in another tab.
  const search = () => Promise.all([reload(), reloadRooms(), reloadTeachers()]);

  const visible = useMemo(
    () =>
      (entries ?? []).filter(
        (e) =>
          (teacherIds.length === 0 || teacherIds.includes(e.teacherId)) &&
          (roomIds.length === 0 || roomIds.includes(e.roomId)),
      ),
    [entries, roomIds, teacherIds],
  );

  // cell[roomId][weekday] = the cards in that room on that day, earliest first
  const cells = useMemo(() => {
    const map = new Map<string, Map<number, ScheduleEntry[]>>();
    for (const e of visible) {
      const byDay = map.get(e.roomId) ?? new Map<number, ScheduleEntry[]>();
      byDay.set(e.weekday, [...(byDay.get(e.weekday) ?? []), e]);
      map.set(e.roomId, byDay);
    }
    for (const byDay of map.values()) {
      for (const list of byDay.values()) list.sort((a, b) => a.startTime.localeCompare(b.startTime));
    }
    return map;
  }, [visible]);

  const shownRooms = (rooms ?? [])
    .filter((r) => (roomIds.length > 0 ? roomIds.includes(r.id) : cells.has(r.id)))
    .sort((a, b) => a.name.localeCompare(b.name, 'vi', { numeric: true }));

  const roomOptions = (rooms ?? []).map((r) => ({ value: r.id, label: r.name }));
  const teacherOptions = (teachers?.items ?? []).map((t) => ({ value: t.id, label: t.fullName || t.username }));

  const card = (e: ScheduleEntry) => (
    <div key={`${e.classId}-${e.weekday}-${e.startTime}`} style={{ padding: 8, border: '1px solid #f0f0f0', borderRadius: 6, marginBottom: 8, background: '#fff' }}>
      <Typography.Text strong>
        {shortTime(e.startTime)}–{shortTime(e.endTime)}
      </Typography.Text>
      <div>
        <Link to={`/admin/classes/${e.classId}`}>{e.className}</Link>
      </div>
      <Typography.Text type="secondary" style={{ fontSize: 12 }}>
        {e.teacherName} · {formatDate(e.startDate)}–{formatDate(e.endDate)}
      </Typography.Text>
      {e.status === 'UPCOMING' && (
        <div>
          <Tag color={CLASS_STATUS.UPCOMING.color}>{CLASS_STATUS.UPCOMING.label}</Tag>
        </div>
      )}
    </div>
  );

  const cellStyle = { border: '1px solid #f0f0f0', borderRadius: 6, padding: 6, background: '#fafafa', minHeight: 56 };

  return (
    <Card>
      <Typography.Title level={4} style={{ marginTop: 0 }}>
        Lịch tổng
      </Typography.Title>
      <Space wrap style={{ marginBottom: 16 }}>
        <Select
          mode="multiple"
          allowClear
          maxTagCount="responsive"
          placeholder="Tất cả phòng"
          options={roomOptions}
          value={roomIds}
          onChange={setRoomIds}
          style={{ width: 260 }}
        />
        <Select
          mode="multiple"
          allowClear
          maxTagCount="responsive"
          placeholder="Tất cả giáo viên"
          options={teacherOptions}
          value={teacherIds}
          onChange={setTeacherIds}
          style={{ width: 300 }}
        />
        <Button type="primary" loading={loading} onClick={() => void search()}>
          Tìm kiếm
        </Button>
      </Space>
      {!loading && shownRooms.length === 0 ? (
        <Empty description="Không có lớp nào khớp bộ lọc" />
      ) : (
        <div style={{ overflowX: 'auto' }}>
          <div style={{ display: 'grid', gridTemplateColumns: '120px repeat(7, minmax(150px, 1fr))', gap: 8, minWidth: 1180 }}>
            <div />
            {WEEKDAYS.map((day) => (
              <div key={day} style={{ fontWeight: 600, textAlign: 'center' }}>
                {weekdayName(day)}
              </div>
            ))}
            {shownRooms.map((room) => (
              <div key={room.id} style={{ display: 'contents' }}>
                <div style={{ fontWeight: 600, alignSelf: 'start', paddingTop: 6 }}>
                  {room.name}
                  <div>
                    <Typography.Text type="secondary" style={{ fontSize: 12, fontWeight: 400 }}>
                      {room.capacity} chỗ
                    </Typography.Text>
                  </div>
                </div>
                {WEEKDAYS.map((day) => (
                  <div key={day} style={cellStyle}>
                    {(cells.get(room.id)?.get(day) ?? []).map(card)}
                  </div>
                ))}
              </div>
            ))}
          </div>
        </div>
      )}
    </Card>
  );
}
