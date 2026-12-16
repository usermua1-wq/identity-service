import { Button, Card, DatePicker, Input, Space, Table, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { catalogApi, studentsApi, type StudentFilter } from '../../api/endpoints';
import type { Student, StudentStatus } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { STUDENT_STATUS, formatDate, options } from '../labels';
import { StudentModal } from './StudentModal';

/** AD-07: students, searchable by name, code or parent phone. */
export function StudentsPage() {
  const navigate = useNavigate();
  const [filter, setFilter] = useState<StudentFilter>({ page: 0, size: 20 });
  const { data, loading } = useAsync(() => studentsApi.list(filter), [filter]);
  const { data: levels } = useAsync(() => catalogApi.levels(), []);
  const { data: schools } = useAsync(() => catalogApi.schools(), []);
  const [creating, setCreating] = useState(false);

  const columns: ColumnsType<Student> = [
    { title: 'Mã', dataIndex: 'code', width: 100 },
    {
      title: 'Họ tên',
      key: 'name',
      render: (_, s) => (
        <div>
          <Typography.Text strong>{s.fullName}</Typography.Text>
          <div>
            <Typography.Text type="secondary">
              {s.school}
              {s.schoolGrade ? ` · ${s.schoolGrade}` : ''}
            </Typography.Text>
          </div>
        </div>
      ),
    },
    { title: 'Cấp độ', key: 'level', responsive: ['md'], render: (_, s) => s.level?.name ?? '—' },
    { title: 'Ngày sinh', dataIndex: 'dob', responsive: ['lg'], render: formatDate },
    {
      title: 'Phụ huynh',
      key: 'parent',
      responsive: ['md'],
      render: (_, s) => (
        <div>
          {s.parentName && <div>{s.parentName}</div>}
          {s.parentPhone && <Typography.Text type="secondary">{s.parentPhone}</Typography.Text>}
        </div>
      ),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      render: (s: StudentStatus) => <Tag color={STUDENT_STATUS[s].color}>{STUDENT_STATUS[s].label}</Tag>,
    },
    {
      key: 'actions',
      width: 100,
      align: 'right',
      render: (_, s) => <Button onClick={() => navigate(`/admin/students/${s.id}`)}>Chi tiết</Button>,
    },
  ];

  return (
    <Card>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }} wrap>
        <Typography.Title level={4} style={{ margin: 0 }}>
          Học sinh
        </Typography.Title>
        <Button type="primary" onClick={() => setCreating(true)}>
          Thêm học sinh
        </Button>
      </Space>
      <Space wrap style={{ marginBottom: 16 }}>
        <Input.Search
          enterButton="Tìm kiếm"
          allowClear
          placeholder="Tìm theo tên, mã HS, SĐT phụ huynh"
          onSearch={(q) => setFilter((f) => ({ ...f, q: q || undefined, page: 0 }))}
          style={{ width: 370, maxWidth: '100%' }}
        />
        <Select
          allowClear
          placeholder="Trạng thái"
          options={options(STUDENT_STATUS)}
          style={{ width: 150 }}
          onChange={(status?: StudentStatus) => setFilter((f) => ({ ...f, status, page: 0 }))}
        />
        <Select
          allowClear
          placeholder="Cấp độ"
          options={levels?.map((l) => ({ value: l.id, label: l.name }))}
          style={{ width: 180 }}
          onChange={(levelId?: string) => setFilter((f) => ({ ...f, levelId, page: 0 }))}
        />
        <Select
          allowClear
          showSearch={{ optionFilterProp: 'label' }}
          placeholder="Trường"
          options={schools?.map((s) => ({ value: s.id, label: s.name }))}
          style={{ width: 200 }}
          onChange={(schoolId?: string) => setFilter((f) => ({ ...f, schoolId, page: 0 }))}
        />
        <DatePicker
          picker="year"
          placeholder="Năm sinh"
          style={{ width: 120 }}
          onChange={(d) => setFilter((f) => ({ ...f, birthYear: d ? d.year() : undefined, page: 0 }))}
        />
      </Space>
      <Table
        rowKey="id"
        size="middle"
        loading={loading}
        columns={columns}
        dataSource={data?.items}
        scroll={{ x: true }}
        pagination={{
          current: (data?.page ?? 0) + 1,
          pageSize: data?.size ?? 20,
          total: data?.totalElements ?? 0,
          showSizeChanger: false,
          onChange: (page) => setFilter((f) => ({ ...f, page: page - 1 })),
        }}
      />
      <StudentModal
        student={creating ? 'new' : undefined}
        onClose={() => setCreating(false)}
        onSaved={(saved) => {
          setCreating(false);
          navigate(`/admin/students/${saved.id}`);
        }}
      />
    </Card>
  );
}
