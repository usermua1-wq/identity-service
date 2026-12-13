import { Button, Card, DatePicker, Empty, Form, Grid, List, Modal, Space, Typography } from 'antd';
import { Select } from '../../components/Select';
import dayjs from 'dayjs';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { catalogApi, classesApi, sessionsApi, teachersApi } from '../../api/endpoints';
import type { Session } from '../../api/types';
import { SessionTags } from '../../components/SessionTags';
import { WeekNav } from '../../components/WeekNav';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { ISO_DATE, WEEKDAYS, shortTime, weekStart, weekdayName } from '../labels';

/** AD-06: the real sessions of a week (moved, cancelled, makeups and substitutes included). */
export function SessionsPage() {
  const screens = Grid.useBreakpoint();
  const run = useRunner();
  const [monday, setMonday] = useState(() => weekStart(dayjs()));
  const [filter, setFilter] = useState<{ classId?: string; teacherId?: string; roomId?: string }>({});
  const [generating, setGenerating] = useState(false);
  const [form] = Form.useForm();
  const { data: classes } = useAsync(() => classesApi.list({ size: 200 }), []);
  const { data: teachers } = useAsync(() => teachersApi.list({ size: 200 }), []);
  const { data: rooms } = useAsync(catalogApi.rooms, []);
  const { data: sessions, loading, reload } = useAsync(
    () => sessionsApi.list({ from: monday.format(ISO_DATE), to: monday.add(6, 'day').format(ISO_DATE), ...filter }),
    [monday.valueOf(), filter],
  );

  const byDay = new Map<number, Session[]>(WEEKDAYS.map((d) => [d, []]));
  for (const s of sessions ?? []) {
    const d = dayjs(s.date).day();
    byDay.get(d === 0 ? 8 : d + 1)?.push(s);
  }
  const dateOf = (weekday: number) => monday.add(weekday - 2, 'day');

  const block = (s: Session) => (
    <Link key={s.id} to={`/admin/sessions/${s.id}`} style={{ color: 'inherit' }}>
      <div
        style={{
          padding: 8,
          border: '1px solid #f0f0f0',
          borderRadius: 6,
          marginBottom: 8,
          opacity: s.status === 'CANCELLED' ? 0.6 : 1,
        }}
      >
        <Typography.Text strong delete={s.status === 'CANCELLED'}>
          {shortTime(s.startTime)}–{shortTime(s.endTime)}
        </Typography.Text>
        <div>{s.className}</div>
        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
          {s.roomName} · {s.teacherName}
        </Typography.Text>
        <div>
          <SessionTags session={s} hideScheduled />
        </div>
      </div>
    </Link>
  );

  return (
    <Card
      title="Buổi học"
      extra={<Button onClick={() => setGenerating(true)}>Sinh buổi học</Button>}
    >
      <Space wrap style={{ marginBottom: 16 }}>
        <WeekNav monday={monday} onChange={setMonday} />
        <Select
          allowClear
          showSearch={{ optionFilterProp: 'label' }}
          placeholder="Tất cả lớp"
          style={{ width: 200 }}
          options={(classes?.items ?? []).map((c) => ({ value: c.id, label: c.name }))}
          onChange={(classId) => setFilter({ ...filter, classId })}
        />
        <Select
          allowClear
          showSearch={{ optionFilterProp: 'label' }}
          placeholder="Tất cả giáo viên"
          style={{ width: 180 }}
          options={(teachers?.items ?? []).map((t) => ({ value: t.id, label: t.fullName || t.username }))}
          onChange={(teacherId) => setFilter({ ...filter, teacherId })}
        />
        <Select
          allowClear
          placeholder="Tất cả phòng"
          style={{ width: 140 }}
          options={(rooms ?? []).map((r) => ({ value: r.id, label: r.name }))}
          onChange={(roomId) => setFilter({ ...filter, roomId })}
        />
      </Space>
      {!loading && (sessions ?? []).length === 0 ? (
        <Empty description="Không có buổi học nào trong tuần" />
      ) : screens.lg ? (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, minmax(0, 1fr))', gap: 8 }}>
          {WEEKDAYS.map((day) => (
            <div key={day}>
              <div style={{ fontWeight: 600, marginBottom: 8, textAlign: 'center' }}>
                {weekdayName(day)} {dateOf(day).format('DD/MM')}
              </div>
              {byDay.get(day)!.map(block)}
            </div>
          ))}
        </div>
      ) : (
        <List
          loading={loading}
          dataSource={WEEKDAYS.filter((d) => byDay.get(d)!.length > 0)}
          renderItem={(day) => (
            <List.Item style={{ display: 'block' }}>
              <div style={{ fontWeight: 600, marginBottom: 8 }}>
                {weekdayName(day)} {dateOf(day).format('DD/MM')}
              </div>
              {byDay.get(day)!.map(block)}
            </List.Item>
          )}
        />
      )}
      <Modal
        open={generating}
        title="Sinh buổi học từ lịch cố định"
        okText="Sinh buổi"
        cancelText="Đóng"
        onCancel={() => setGenerating(false)}
        onOk={async () => {
          const values = await form.validateFields();
          const [from, to] = values.range as [dayjs.Dayjs, dayjs.Dayjs];
          let created = 0;
          const ok = await run(
            async () => {
              created = (await sessionsApi.generate(from.format(ISO_DATE), to.format(ISO_DATE), values.classId)).created;
            },
            'Đã sinh buổi học',
            reload,
          );
          if (ok) {
            Modal.info({ title: `Đã tạo ${created} buổi mới`, content: 'Buổi đã có sẵn không bị tạo lại.' });
            setGenerating(false);
          }
        }}
      >
        <Typography.Paragraph type="secondary">
          Hệ thống tự sinh trước vài tuần mỗi đêm. Dùng chức năng này khi cần sinh xa hơn. Chạy lại không tạo trùng.
        </Typography.Paragraph>
        <Form form={form} layout="vertical">
          <Form.Item name="range" label="Khoảng ngày" rules={[{ required: true, message: 'Chọn khoảng ngày' }]}>
            <DatePicker.RangePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="classId" label="Lớp (để trống = tất cả lớp đang mở)">
            <Select
              allowClear
              showSearch={{ optionFilterProp: 'label' }}
              options={(classes?.items ?? []).filter((c) => c.status !== 'CLOSED').map((c) => ({ value: c.id, label: c.name }))}
            />
          </Form.Item>
        </Form>
      </Modal>
    </Card>
  );
}
