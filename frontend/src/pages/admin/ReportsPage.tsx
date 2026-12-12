import { Card, DatePicker, Select, Space, Table, Tabs, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useState } from 'react';
import { classesApi, reportsApi } from '../../api/endpoints';
import type { AttendanceReportRow } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { ISO_DATE } from '../labels';

const rate = (r?: number | null) => (r == null ? '—' : `${r}%`);

/** AD-12: attendance rate by class and by student; sessions taught per teacher per month. */
export function ReportsPage() {
  return (
    <Card title="Báo cáo">
      <Tabs
        items={[
          { key: 'attendance', label: 'Chuyên cần', children: <AttendanceReportTab /> },
          { key: 'teaching', label: 'Số buổi dạy', children: <TeachingReportTab /> },
        ]}
      />
    </Card>
  );
}

function AttendanceReportTab() {
  const [range, setRange] = useState<[dayjs.Dayjs, dayjs.Dayjs]>(() => [
    dayjs().startOf('month'),
    dayjs().endOf('month'),
  ]);
  const [classId, setClassId] = useState<string>();
  const { data: classes } = useAsync(() => classesApi.list({ size: 200 }), []);
  const { data, loading } = useAsync(
    () => reportsApi.attendance(range[0].format(ISO_DATE), range[1].format(ISO_DATE), classId),
    [range[0].valueOf(), range[1].valueOf(), classId],
  );
  const columns = (title: string, withCode: boolean): ColumnsType<AttendanceReportRow> => [
    { title, key: 'name', render: (_, r) => (withCode ? `${r.detail} · ${r.name}` : r.name) },
    { title: 'Có mặt', key: 'p', render: (_, r) => r.counts.present, responsive: ['md'] },
    { title: 'Muộn', key: 'l', render: (_, r) => r.counts.late, responsive: ['md'] },
    { title: 'Vắng có báo', key: 'an', render: (_, r) => r.counts.absentNotified, responsive: ['md'] },
    { title: 'Vắng không báo', key: 'au', render: (_, r) => r.counts.absentUnnotified },
    {
      title: 'Tỉ lệ đi học',
      key: 'rate',
      render: (_, r) => rate(r.counts.rate),
      sorter: (a, b) => (a.counts.rate ?? 0) - (b.counts.rate ?? 0),
    },
  ];
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Space wrap>
        <DatePicker.RangePicker
          format="DD/MM/YYYY"
          allowClear={false}
          value={range}
          onChange={(v) => v && v[0] && v[1] && setRange([v[0], v[1]])}
        />
        <Select
          allowClear
          showSearch={{ optionFilterProp: 'label' }}
          placeholder="Tất cả lớp"
          style={{ width: 220 }}
          value={classId}
          onChange={setClassId}
          options={(classes?.items ?? []).map((c) => ({ value: c.id, label: c.name }))}
        />
      </Space>
      <Typography.Text type="secondary">Tỉ lệ đi học = (có mặt + đi muộn) / số lượt đã điểm danh.</Typography.Text>
      <Table rowKey="id" size="small" loading={loading} columns={columns('Lớp', false)} dataSource={data?.classes} pagination={false} />
      <Table
        rowKey="id"
        size="small"
        loading={loading}
        columns={columns('Học sinh', true)}
        dataSource={data?.students}
        pagination={{ pageSize: 20, showSizeChanger: false }}
      />
    </Space>
  );
}

function TeachingReportTab() {
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const { data, loading } = useAsync(() => reportsApi.teaching(month.format('YYYY-MM')), [month.valueOf()]);
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <DatePicker
        picker="month"
        format="MM/YYYY"
        allowClear={false}
        value={month}
        onChange={(m) => m && setMonth(m.startOf('month'))}
      />
      <Typography.Text type="secondary">
        Đếm các buổi đã dạy (đã ghi nội dung) trong tháng; buổi dạy thay tính cho giáo viên dạy thay.
      </Typography.Text>
      <Table
        rowKey="teacherId"
        size="small"
        loading={loading}
        pagination={false}
        dataSource={data?.teachers}
        columns={[
          { title: 'Giáo viên', dataIndex: 'fullName' },
          { title: 'Số buổi đã dạy', dataIndex: 'doneSessions', sorter: (a, b) => a.doneSessions - b.doneSessions },
        ]}
      />
    </Space>
  );
}
