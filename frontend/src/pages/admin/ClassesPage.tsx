import { Button, Card, Input, Space, Table, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { catalogApi, classesApi, type ClassFilter } from '../../api/endpoints';
import type { ClassInfo, ClassStatus } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { CLASS_STATUS, formatDate, formatSchedule, options, subjectLabel } from '../labels';
import { ClassModal } from './ClassModal';

/** AD-05: list and open classes. */
export function ClassesPage() {
  const navigate = useNavigate();
  const [filter, setFilter] = useState<ClassFilter>({ page: 0, size: 20 });
  const { data, loading, reload } = useAsync(() => classesApi.list(filter), [filter]);
  const { data: subjects } = useAsync(catalogApi.subjects, []);
  const [creating, setCreating] = useState(false);

  const columns: ColumnsType<ClassInfo> = [
    {
      title: 'Lớp',
      key: 'name',
      render: (_, c) => (
        <div>
          <Typography.Text strong>{c.name}</Typography.Text>
          <div>
            <Typography.Text type="secondary">
              {c.subject.name} · {c.level.name}
            </Typography.Text>
          </div>
        </div>
      ),
    },
    { title: 'Lịch', key: 'schedule', render: (_, c) => formatSchedule(c.schedules) },
    { title: 'Giáo viên', key: 'teacher', responsive: ['md'], render: (_, c) => c.teacher.fullName },
    { title: 'Phòng', key: 'room', responsive: ['md'], render: (_, c) => c.room.name },
    {
      title: 'Thời gian',
      key: 'dates',
      responsive: ['lg'],
      render: (_, c) => `${formatDate(c.startDate)} – ${formatDate(c.endDate)}`,
    },
    { title: 'Sĩ số', key: 'count', render: (_, c) => `${c.enrolledCount}/${c.maxStudents}` },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      render: (s: ClassStatus) => <Tag color={CLASS_STATUS[s].color}>{CLASS_STATUS[s].label}</Tag>,
    },
    {
      key: 'actions',
      width: 100,
      align: 'right',
      render: (_, c) => <Button onClick={() => navigate(`/admin/classes/${c.id}`)}>Chi tiết</Button>,
    },
  ];

  return (
    <Card>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }} wrap>
        <Typography.Title level={4} style={{ margin: 0 }}>
          Lớp học
        </Typography.Title>
        <Button type="primary" onClick={() => setCreating(true)}>
          Mở lớp
        </Button>
      </Space>
      <Space wrap style={{ marginBottom: 16 }}>
        <Input.Search
          enterButton="Tìm kiếm"
          allowClear
          placeholder="Tìm theo tên lớp"
          onSearch={(q) => setFilter((f) => ({ ...f, q: q || undefined, page: 0 }))}
          style={{ width: 320, maxWidth: '100%' }}
        />
        <Select
          allowClear
          placeholder="Môn"
          options={(subjects ?? []).map((s) => ({ value: s.id, label: subjectLabel(s) }))}
          style={{ width: 150 }}
          onChange={(subjectId?: string) => setFilter((f) => ({ ...f, subjectId, page: 0 }))}
        />
        <Select
          allowClear
          placeholder="Trạng thái"
          options={options(CLASS_STATUS)}
          style={{ width: 150 }}
          onChange={(status?: ClassStatus) => setFilter((f) => ({ ...f, status, page: 0 }))}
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
      <ClassModal
        clazz={creating ? 'new' : undefined}
        onClose={() => setCreating(false)}
        onSaved={async (saved) => {
          setCreating(false);
          await reload();
          navigate(`/admin/classes/${saved.id}`);
        }}
      />
    </Card>
  );
}
