import { Card, DatePicker, Empty, List, Space, Statistic, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { familySessionsApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { ATTENDANCE_STATUS, formatDate, formatSessionTime, shortTime } from '../labels';
import { useChild } from './useChild';

/** PH-05: a month of attendance with totals; PH-06: the absences reported and their makeups. */
export function FamilyAttendancePage() {
  const { studentId, picker, empty } = useChild();
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const { data, loading } = useAsync(
    async () => (studentId ? familySessionsApi.attendance(studentId, month.format('YYYY-MM')) : undefined),
    [studentId, month.valueOf()],
  );
  const { data: absences, loading: loadingAbsences } = useAsync(
    async () => (studentId ? familySessionsApi.absences(studentId) : []),
    [studentId],
  );

  if (empty) return empty;
  const t = data?.totals;

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {picker}
      <Card
        size="small"
        title="Điểm danh"
        loading={loading}
        extra={
          <DatePicker
            picker="month"
            format="MM/YYYY"
            allowClear={false}
            value={month}
            onChange={(m) => m && setMonth(m.startOf('month'))}
          />
        }
      >
        {t && (
          <Space wrap size={24} style={{ marginBottom: 12 }}>
            <Statistic title="Có mặt" value={t.present} />
            <Statistic title="Đi muộn" value={t.late} />
            <Statistic title="Vắng có báo" value={t.absentNotified} />
            <Statistic title="Vắng không báo" value={t.absentUnnotified} />
            <Statistic title="Tỉ lệ đi học" value={t.rate ?? '—'} suffix={t.rate != null ? '%' : undefined} />
          </Space>
        )}
        {(data?.records ?? []).length === 0 ? (
          <Empty description="Chưa có điểm danh trong tháng" />
        ) : (
          <List
            dataSource={data?.records}
            renderItem={(r) => (
              <List.Item>
                <div>
                  <Typography.Text strong>
                    {formatDate(r.date)} {shortTime(r.startTime)}
                  </Typography.Text>{' '}
                  · {r.className}
                  {r.note && (
                    <div>
                      <Typography.Text type="secondary">{r.note}</Typography.Text>
                    </div>
                  )}
                </div>
                <Tag color={ATTENDANCE_STATUS[r.status].color}>{ATTENDANCE_STATUS[r.status].label}</Tag>
              </List.Item>
            )}
          />
        )}
      </Card>
      <Card size="small" title="Các buổi đã báo nghỉ" loading={loadingAbsences}>
        {(absences ?? []).length === 0 ? (
          <Empty description="Chưa báo nghỉ buổi nào" />
        ) : (
          <List
            dataSource={absences}
            renderItem={(a) => (
              <List.Item style={{ display: 'block' }}>
                <Typography.Text strong delete={a.status === 'CANCELLED'}>
                  {formatSessionTime(a.session)}
                </Typography.Text>{' '}
                · {a.session.className}
                {a.status === 'CANCELLED' && <Tag style={{ marginLeft: 6 }}>Đã hủy</Tag>}
                {a.reason && (
                  <div>
                    <Typography.Text type="secondary">Lý do: {a.reason}</Typography.Text>
                  </div>
                )}
                {a.status === 'ACTIVE' && (
                  <div>
                    {a.makeupSession ? (
                      <Tag color="purple">
                        Học bù: {formatSessionTime(a.makeupSession)} · {a.makeupSession.className} · phòng{' '}
                        {a.makeupSession.roomName}
                      </Tag>
                    ) : (
                      <Typography.Text type="secondary">Chưa xếp buổi bù</Typography.Text>
                    )}
                  </div>
                )}
              </List.Item>
            )}
          />
        )}
      </Card>
    </Space>
  );
}
