import { Button, DatePicker, Empty, Form, Input, InputNumber, List, Modal, Space, Table, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { adminLearningApi, learningApi } from '../../api/endpoints';
import type { ClassStats } from '../../api/types';
import { CommentSheetEditor } from '../../components/CommentSheetEditor';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { ISO_DATE, formatDate, formatScore } from '../labels';

type Mode = 'teacher' | 'admin';
const base = (mode: Mode) => (mode === 'teacher' ? '/teacher' : '/admin');

/** GV-07: the class's homework, newest due date first; the teacher adds new ones here. */
export function HomeworkTab({ classId, mode }: { classId: string; mode: Mode }) {
  const run = useRunner();
  const [adding, setAdding] = useState(false);
  const [form] = Form.useForm();
  const { data, loading, reload } = useAsync(
    () => (mode === 'teacher' ? learningApi.homework(classId) : adminLearningApi.homework(classId)),
    [classId, mode],
  );
  return (
    <Space orientation="vertical" style={{ width: '100%' }}>
      {mode === 'teacher' && (
        <Button
          type="primary"
          onClick={() => {
            form.resetFields();
            form.setFieldsValue({ dueDate: dayjs().add(2, 'day') });
            setAdding(true);
          }}
        >
          Giao bài tập
        </Button>
      )}
      <List
        loading={loading}
        dataSource={data ?? []}
        locale={{ emptyText: 'Chưa có bài tập' }}
        renderItem={(h) => (
          <List.Item extra={<Tag>{h.markedCount} đã chấm</Tag>}>
            <List.Item.Meta
              title={<Link to={`${base(mode)}/homework/${h.id}`}>{h.title}</Link>}
              description={`Giao ${formatDate(h.assignedOn)} · hạn ${formatDate(h.dueDate)}${dayjs().isAfter(dayjs(h.dueDate), 'day') ? ' (đã hết hạn)' : ''}`}
            />
          </List.Item>
        )}
      />
      <Modal
        open={adding}
        title="Giao bài tập"
        okText="Giao bài"
        cancelText="Đóng"
        onCancel={() => setAdding(false)}
        onOk={async () => {
          const v = await form.validateFields();
          const ok = await run(
            () =>
              learningApi.createHomework(classId, {
                title: v.title.trim(),
                description: v.description?.trim() || undefined,
                attachment: v.attachment?.trim() || undefined,
                dueDate: v.dueDate.format(ISO_DATE),
              }),
            'Đã giao bài tập',
            reload,
          );
          if (ok) setAdding(false);
        }}
      >
        <Form form={form} layout="vertical">
          <Form.Item name="title" label="Tên bài" rules={[{ required: true, message: 'Nhập tên bài' }]}>
            <Input maxLength={200} />
          </Form.Item>
          <Form.Item name="description" label="Nội dung">
            <Input.TextArea rows={3} maxLength={2000} />
          </Form.Item>
          <Form.Item
            name="attachment"
            label="Link tài liệu (Google Drive…)"
            rules={[{ pattern: /^https?:\/\/\S+$/, message: 'Link phải bắt đầu bằng http:// hoặc https://' }]}
          >
            <Input placeholder="https://" maxLength={1000} />
          </Form.Item>
          <Form.Item name="dueDate" label="Hạn nộp" rules={[{ required: true, message: 'Chọn hạn nộp' }]}>
            <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} disabledDate={(d) => d.isBefore(dayjs(), 'day')} />
          </Form.Item>
        </Form>
      </Modal>
    </Space>
  );
}

/** GV-08: the class's tests; a new one starts as a draft. */
export function TestsTab({ classId, mode }: { classId: string; mode: Mode }) {
  const run = useRunner();
  const [adding, setAdding] = useState(false);
  const [form] = Form.useForm();
  const { data, loading, reload } = useAsync(
    () => (mode === 'teacher' ? learningApi.tests(classId) : adminLearningApi.tests(classId)),
    [classId, mode],
  );
  return (
    <Space orientation="vertical" style={{ width: '100%' }}>
      {mode === 'teacher' && (
        <Button
          type="primary"
          onClick={() => {
            form.resetFields();
            form.setFieldsValue({ date: dayjs(), maxScore: 10 });
            setAdding(true);
          }}
        >
          Tạo bài kiểm tra
        </Button>
      )}
      <List
        loading={loading}
        dataSource={data ?? []}
        locale={{ emptyText: 'Chưa có bài kiểm tra' }}
        renderItem={(t) => (
          <List.Item extra={t.published ? <Tag color="green">Đã công bố</Tag> : <Tag>Nháp</Tag>}>
            <List.Item.Meta
              title={<Link to={`${base(mode)}/tests/${t.id}`}>{t.name}</Link>}
              description={`${formatDate(t.date)} · thang ${formatScore(t.maxScore)} · ${t.scoredCount} điểm đã nhập`}
            />
          </List.Item>
        )}
      />
      <Modal
        open={adding}
        title="Tạo bài kiểm tra"
        okText="Tạo"
        cancelText="Đóng"
        onCancel={() => setAdding(false)}
        onOk={async () => {
          const v = await form.validateFields();
          const ok = await run(
            () => learningApi.createTest(classId, { name: v.name.trim(), date: v.date.format(ISO_DATE), maxScore: v.maxScore }),
            'Đã tạo bài kiểm tra',
            reload,
          );
          if (ok) setAdding(false);
        }}
      >
        <Form form={form} layout="vertical">
          <Form.Item name="name" label="Tên bài kiểm tra" rules={[{ required: true, message: 'Nhập tên' }]}>
            <Input maxLength={200} placeholder="Ví dụ: Kiểm tra 15 phút chương 1" />
          </Form.Item>
          <Form.Item name="date" label="Ngày kiểm tra" rules={[{ required: true, message: 'Chọn ngày' }]}>
            <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="maxScore" label="Thang điểm" rules={[{ required: true, message: 'Nhập thang điểm' }]}>
            <InputNumber min={1} max={1000} precision={1} decimalSeparator="," style={{ width: '100%' }} />
          </Form.Item>
        </Form>
      </Modal>
    </Space>
  );
}

/** GV-06: monthly comments for everyone in the class that month. */
export function MonthlyCommentsTab({ classId, mode }: { classId: string; mode: Mode }) {
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const period = month.format('YYYY-MM');
  const { data, reload } = useAsync(
    () => (mode === 'teacher' ? learningApi.monthly(classId, period) : adminLearningApi.monthly(classId, period)),
    [classId, mode, period],
  );
  return (
    <Space orientation="vertical" style={{ width: '100%' }}>
      <DatePicker picker="month" format="MM/YYYY" allowClear={false} value={month} onChange={(m) => m && setMonth(m.startOf('month'))} />
      <CommentSheetEditor
        title={`Nhận xét tháng ${month.format('MM/YYYY')}`}
        sheet={data}
        save={mode === 'teacher' ? (items) => learningApi.saveMonthly(classId, period, items) : undefined}
        onSaved={() => void reload()}
        readOnlyReason={mode === 'admin' ? 'Admin chỉ xem; giáo viên của lớp viết nhận xét tháng.' : undefined}
      />
    </Space>
  );
}

/** GV-11: score progress per student, who is absent often, sessions taught this month. */
export function StatsTab({ classId }: { classId: string }) {
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const { data, loading } = useAsync(() => learningApi.stats(classId, month.format('YYYY-MM')), [classId, month.valueOf()]);
  const stats: ClassStats | undefined = data;
  return (
    <Space orientation="vertical" style={{ width: '100%' }}>
      <DatePicker picker="month" format="MM/YYYY" allowClear={false} value={month} onChange={(m) => m && setMonth(m.startOf('month'))} />
      {stats && (
        <Typography.Text>
          Tháng {month.format('MM/YYYY')}, bạn đã dạy <b>{stats.sessionsTaught}</b> buổi (mọi lớp, kể cả dạy thay). Vắng từ{' '}
          {stats.frequentAbsences} buổi trong tháng được đánh dấu "vắng nhiều".
        </Typography.Text>
      )}
      {stats && stats.students.length === 0 ? (
        <Empty description="Không có học sinh" />
      ) : (
        <Table
          rowKey="studentId"
          size="small"
          loading={loading}
          pagination={false}
          scroll={{ x: true }}
          dataSource={stats?.students}
          columns={[
            { title: 'Học sinh', key: 'name', fixed: 'left', render: (_, r) => r.fullName },
            {
              title: 'Vắng trong tháng',
              key: 'absences',
              sorter: (a, b) => a.absences - b.absences,
              render: (_, r) => (r.absentOften ? <Tag color="red">{r.absences} · vắng nhiều</Tag> : r.absences),
            },
            ...(stats?.tests ?? []).map((t, i) => ({
              title: (
                <span title={t.name}>
                  {dayjs(t.date).format('DD/MM')}
                  {!t.published && ' (nháp)'}
                </span>
              ),
              key: t.id,
              render: (_: unknown, r: ClassStats['students'][number]) => {
                const s = r.scores[i];
                if (s == null) return '—';
                const prev = r.scores.slice(0, i).filter((x): x is number => x != null).at(-1);
                const prevMax = prev == null ? undefined : stats!.tests[r.scores.lastIndexOf(prev, i - 1)].maxScore;
                const trend = prev == null || prevMax == null ? '' : s / t.maxScore > prev / prevMax ? ' ↑' : s / t.maxScore < prev / prevMax ? ' ↓' : '';
                return (
                  <span style={{ color: s < t.maxScore / 2 ? '#cf1322' : undefined }}>
                    {formatScore(s)}
                    {trend}
                  </span>
                );
              },
            })),
          ]}
        />
      )}
    </Space>
  );
}
