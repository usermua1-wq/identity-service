import { Button, Card, Input, Select, Space, Table, Tag, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { studentsApi, type StudentFilter } from '../../api/endpoints';
import type { Student, StudentStatus } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { STUDENT_STATUS, formatDate, options } from '../labels';
import { StudentModal } from './StudentModal';

/** AD-07: students, searchable by name, code or parent phone. */
export function StudentsPage() {
  const navigate = useNavigate();
  const [filter, setFilter] = useState<StudentFilter>({ page: 0, size: 20 });
  const { data, loading } = useAsync(() => studentsApi.list(filter), [filter]);
  const [creating, setCreating] = useState(false);

  const columns: ColumnsType<Student> = [
    { title: 'Mã', dataIndex: 'code', width: 100 },
    {
      title: 'Họ tên',
      key: 'name',
      render: (_, s) => (
        <div>
          <Link to={`/admin/students/${s.id}`}>
            <Typography.Text strong>{s.fullName}</Typography.Text>
          </Link>
          <div>
            <Typography.Text type="secondary">
              {s.school}
              {s.schoolGrade ? ` · ${s.schoolGrade}` : ''}
            </Typography.Text>
          </div>
        </div>
      ),
    },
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
          allowClear
          placeholder="Tìm theo tên, mã HS, SĐT phụ huynh"
          onSearch={(q) => setFilter((f) => ({ ...f, q: q || undefined, page: 0 }))}
          style={{ width: 280 }}
        />
        <Select
          allowClear
          placeholder="Trạng thái"
          options={options(STUDENT_STATUS)}
          style={{ width: 150 }}
          onChange={(status?: StudentStatus) => setFilter((f) => ({ ...f, status, page: 0 }))}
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
