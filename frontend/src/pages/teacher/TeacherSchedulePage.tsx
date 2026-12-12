import { Card, Empty, List, Space, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { teacherPortalApi } from '../../api/endpoints';
import type { Session } from '../../api/types';
import { SessionTags } from '../../components/SessionTags';
import { WeekNav } from '../../components/WeekNav';
import { useAsync } from '../../hooks/useAsync';
import { ISO_DATE, formatSessionTime, weekStart } from '../labels';

/** GV-01 / GV-02: today's sessions on top, then the week. Each opens the attendance screen. */
export function TeacherSchedulePage() {
  const [monday, setMonday] = useState(() => weekStart(dayjs()));
  const today = dayjs().format(ISO_DATE);
  const { data: todaySessions, loading: loadingToday } = useAsync(() => teacherPortalApi.sessions(today, today), [today]);
  const { data: week, loading } = useAsync(
    () => teacherPortalApi.sessions(monday.format(ISO_DATE), monday.add(6, 'day').format(ISO_DATE)),
    [monday.valueOf()],
  );

  const item = (s: Session) => (
    <List.Item style={{ display: 'block' }}>
      <Link to={`/teacher/sessions/${s.id}`} style={{ display: 'block', color: 'inherit' }}>
        <Typography.Text strong style={{ textDecoration: s.status === 'CANCELLED' ? 'line-through' : undefined }}>
          {formatSessionTime(s)}
        </Typography.Text>{' '}
        · {s.className}
        <div>
          <Typography.Text type="secondary">
            Phòng {s.roomName}
            {s.substitute && ` · GV dạy: ${s.teacherName} (lớp của ${s.classTeacherName})`}
          </Typography.Text>
        </div>
        <SessionTags session={s} hideScheduled />
        {s.note && <div><Typography.Text type="secondary">Ghi chú: {s.note}</Typography.Text></div>}
      </Link>
    </List.Item>
  );

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card title={`Hôm nay, ${dayjs().format('DD/MM/YYYY')}`} size="small" loading={loadingToday}>
        {(todaySessions ?? []).length === 0 ? (
          <Empty description="Hôm nay không có buổi dạy" />
        ) : (
          <List dataSource={todaySessions} renderItem={item} />
        )}
      </Card>
      <Card title="Lịch dạy theo tuần" size="small">
        <WeekNav monday={monday} onChange={setMonday} />
        <List
          style={{ marginTop: 12 }}
          loading={loading}
          locale={{ emptyText: 'Tuần này không có buổi dạy' }}
          dataSource={week ?? []}
          renderItem={item}
        />
      </Card>
    </Space>
  );
}
