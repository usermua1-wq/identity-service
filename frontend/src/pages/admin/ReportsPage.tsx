import { Button, Card, DatePicker, Space, Statistic, Table, Tabs, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useState } from 'react';
import { classesApi, feesApi, reportsApi } from '../../api/endpoints';
import type { AttendanceReportRow, StudentFlowRow } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { ISO_DATE, formatMoney } from '../labels';
import { useRunner } from '../../hooks/useAsync';

const rate = (r?: number | null) => (r == null ? '—' : `${r}%`);

/** AD-12: seats per class, new and leaving students, attendance, sessions taught, revenue and debts; each exports to Excel. */
export function ReportsPage() {
  return (
    <Card title="Báo cáo">
      <Tabs
        items={[
          { key: 'classes', label: 'Sĩ số lớp', children: <ClassesReportTab /> },
          { key: 'students', label: 'Học sinh mới / nghỉ', children: <StudentFlowTab /> },
          { key: 'attendance', label: 'Chuyên cần', children: <AttendanceReportTab /> },
          { key: 'teaching', label: 'Số buổi dạy', children: <TeachingReportTab /> },
          { key: 'revenue', label: 'Doanh thu', children: <RevenueReportTab /> },
          { key: 'debts', label: 'Công nợ', children: <DebtsReportTab /> },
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
        <ExportButton type="attendance" params={{ from: range[0].format(ISO_DATE), to: range[1].format(ISO_DATE), classId }} />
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
      <MonthBar month={month} onChange={setMonth} type="teaching" />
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

function RevenueReportTab() {
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const { data, loading } = useAsync(() => reportsApi.revenue(month.format('YYYY-MM')), [month.valueOf()]);
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <MonthBar month={month} onChange={setMonth} type="revenue" />
      <Space wrap size={32}>
        <Statistic title="Học phí của tháng (đã phát hành)" value={formatMoney(data?.billed ?? 0)} loading={loading} />
        <Statistic title="Tiền thu trong tháng" value={formatMoney(data?.collected ?? 0)} loading={loading} />
        <Statistic title="Tổng công nợ hiện tại" value={formatMoney(data?.outstanding ?? 0)} loading={loading} />
      </Space>
      <Typography.Text type="secondary">
        Học phí của tháng tính sau giảm giá, gồm cả phần điều chỉnh của tháng đó ở phiếu tháng sau.
      </Typography.Text>
      <Table
        rowKey="classId"
        size="small"
        loading={loading}
        pagination={false}
        dataSource={data?.classes}
        columns={[
          { title: 'Lớp', dataIndex: 'className' },
          {
            title: 'Học phí',
            dataIndex: 'billed',
            align: 'right',
            render: formatMoney,
            sorter: (a, b) => a.billed - b.billed,
          },
        ]}
      />
    </Space>
  );
}

/** AD-12: downloads the report as an Excel file with the same filters as the screen. */
function ExportButton({ type, params }: { type: string; params: Record<string, string | undefined> }) {
  const run = useRunner();
  const [busy, setBusy] = useState(false);
  return (
    <Button
      loading={busy}
      onClick={async () => {
        setBusy(true);
        await run(() => reportsApi.exportExcel(type, params), 'Đã xuất file Excel');
        setBusy(false);
      }}
    >
      Xuất Excel
    </Button>
  );
}

function MonthBar({
  month,
  onChange,
  type,
  extra,
}: {
  month: dayjs.Dayjs;
  onChange: (m: dayjs.Dayjs) => void;
  type: string;
  extra?: Record<string, string | undefined>;
}) {
  return (
    <Space wrap>
      <DatePicker
        picker="month"
        format="MM/YYYY"
        allowClear={false}
        value={month}
        onChange={(m) => m && onChange(m.startOf('month'))}
      />
      <ExportButton type={type} params={{ month: month.format('YYYY-MM'), ...extra }} />
    </Space>
  );
}

const CLASS_STATUS_TAG = { UPCOMING: ['Sắp mở', 'gold'], ACTIVE: ['Đang học', 'green'], CLOSED: ['Đã đóng', 'default'] } as const;

function ClassesReportTab() {
  const { data, loading } = useAsync(() => reportsApi.classes(), []);
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Space wrap size={32}>
        <Statistic title="Đang chiếm chỗ" value={data?.seated ?? 0} suffix={`/ ${data?.capacity ?? 0}`} loading={loading} />
        <Statistic title="Còn trống" value={Math.max(0, (data?.capacity ?? 0) - (data?.seated ?? 0))} loading={loading} />
        <ExportButton type="classes" params={{}} />
      </Space>
      <Typography.Text type="secondary">
        Các lớp chưa đóng. Học thử và đang học chiếm chỗ; bảo lưu nhả chỗ.
      </Typography.Text>
      <Table
        rowKey="classId"
        size="small"
        loading={loading}
        pagination={false}
        dataSource={data?.classes}
        columns={[
          { title: 'Lớp', dataIndex: 'className' },
          { title: 'Môn', dataIndex: 'subjectName', responsive: ['md'] },
          { title: 'Giáo viên', dataIndex: 'teacherName', responsive: ['lg'] },
          {
            title: 'Trạng thái',
            dataIndex: 'status',
            responsive: ['md'],
            render: (s: keyof typeof CLASS_STATUS_TAG) => <Tag color={CLASS_STATUS_TAG[s][1]}>{CLASS_STATUS_TAG[s][0]}</Tag>,
          },
          { title: 'Học thử', dataIndex: 'trial', responsive: ['md'] },
          { title: 'Đang học', dataIndex: 'active', responsive: ['md'] },
          { title: 'Bảo lưu', dataIndex: 'onHold', responsive: ['md'] },
          { title: 'Sĩ số', key: 'seats', render: (_, r) => `${r.seated}/${r.maxStudents}` },
          { title: 'Còn trống', dataIndex: 'free', sorter: (a, b) => a.free - b.free },
        ]}
      />
    </Space>
  );
}

function StudentFlowTab() {
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const { data, loading } = useAsync(() => reportsApi.students(month.format('YYYY-MM')), [month.valueOf()]);
  const columns = (dateTitle: string) => [
    { title: 'Mã HS', dataIndex: 'studentCode', width: 100 },
    { title: 'Họ tên', dataIndex: 'studentName' },
    { title: dateTitle, dataIndex: 'date', render: (d: string) => dayjs(d).format('DD/MM/YYYY') },
    { title: 'Lớp', dataIndex: 'classes', responsive: ['md' as const] },
  ];
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <MonthBar month={month} onChange={setMonth} type="students" />
      <Typography.Text type="secondary">
        Học sinh mới: lần đầu vào học ở trung tâm trong tháng. Nghỉ: lớp cuối cùng kết thúc trong tháng và không còn
        lớp nào (chuyển lớp không tính là nghỉ).
      </Typography.Text>
      <Typography.Title level={5} style={{ margin: 0 }}>
        Học sinh mới ({data?.newStudents.length ?? 0})
      </Typography.Title>
      <Table<StudentFlowRow> rowKey="studentId" size="small" loading={loading} pagination={false} dataSource={data?.newStudents} columns={columns('Ngày vào')} />
      <Typography.Title level={5} style={{ margin: 0 }}>
        Học sinh nghỉ ({data?.leftStudents.length ?? 0})
      </Typography.Title>
      <Table<StudentFlowRow> rowKey="studentId" size="small" loading={loading} pagination={false} dataSource={data?.leftStudents} columns={columns('Ngày nghỉ')} />
    </Space>
  );
}

/** The same numbers as the Debts screen (phase 4), with the export. */
function DebtsReportTab() {
  const [month, setMonth] = useState<dayjs.Dayjs | null>(null);
  const period = month ? month.format('YYYY-MM') : undefined;
  const { data, loading } = useAsync(() => feesApi.debts({ period }), [period]);
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Space wrap>
        <DatePicker picker="month" format="MM/YYYY" placeholder="Mọi tháng" value={month} onChange={(m) => setMonth(m ? m.startOf('month') : null)} />
        <ExportButton type="debts" params={{ month: period }} />
      </Space>
      <Statistic title={`Tổng còn nợ (${data?.count ?? 0} phiếu)`} value={formatMoney(data?.total ?? 0)} loading={loading} />
      <Table
        rowKey="id"
        size="small"
        loading={loading}
        dataSource={data?.items}
        pagination={{ pageSize: 20, showSizeChanger: false }}
        columns={[
          { title: 'Phiếu', dataIndex: 'code', responsive: ['md'] },
          { title: 'Học sinh', key: 'student', render: (_, i) => `${i.studentCode} · ${i.studentName}` },
          { title: 'Tháng', dataIndex: 'period', responsive: ['md'] },
          { title: 'Còn nợ', dataIndex: 'remaining', align: 'right', render: formatMoney },
        ]}
      />
    </Space>
  );
}
