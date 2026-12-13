import { App, Button, Card, Descriptions, Space, Switch, Table, Tag, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { classesApi } from '../../api/endpoints';
import type { Enrollment, EnrollmentStatus } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { CLASS_STATUS, ENROLLMENT_STATUS, formatDate, formatSchedule } from '../labels';
import { ClassModal } from './ClassModal';
import { ClassEnrollModal } from './ClassEnrollModal';
import { EnrollmentActions } from './EnrollmentActions';
import { MakeupSessionModal } from './MakeupSessionModal';
import { FeePlansCard } from './FeePlansCard';
import { ClassLearningCard } from '../learning/AdminLearning';

/** AD-05 / AD-08: a class, its students, enrolling, closing. */
export function ClassDetailPage() {
  const { classId = '' } = useParams();
  const { modal } = App.useApp();
  const run = useRunner();
  const [history, setHistory] = useState(false);
  const { data: clazz, reload: reloadClass } = useAsync(() => classesApi.get(classId), [classId]);
  const { data: students, loading, reload: reloadStudents } = useAsync(
    () => classesApi.students(classId, history),
    [classId, history],
  );
  const [editing, setEditing] = useState(false);
  const [enrolling, setEnrolling] = useState(false);
  const [addingMakeup, setAddingMakeup] = useState(false);
  const reload = async () => {
    await Promise.all([reloadClass(), reloadStudents()]);
  };

  if (!clazz) return <Card loading />;
  const closed = clazz.status === 'CLOSED';

  const columns: ColumnsType<Enrollment> = [
    {
      title: 'Học sinh',
      key: 'student',
      render: (_, e) => (
        <Link to={`/admin/students/${e.studentId}`}>
          {e.studentCode} · {e.studentName}
        </Link>
      ),
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      render: (s: EnrollmentStatus) => <Tag color={ENROLLMENT_STATUS[s].color}>{ENROLLMENT_STATUS[s].label}</Tag>,
    },
    {
      title: 'Vào – nghỉ',
      key: 'dates',
      responsive: ['md'],
      render: (_, e) => `${formatDate(e.joinedAt)}${e.leftAt ? ` – ${formatDate(e.leftAt)}` : ''}`,
    },
    { title: 'Giảm phí', dataIndex: 'discountPercent', responsive: ['md'], render: (d: number) => (d ? `${d}%` : '—') },
    { title: '', key: 'actions', render: (_, e) => <EnrollmentActions enrollment={e} onChanged={reload} /> },
  ];

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card
        title={
          <Space wrap>
            {clazz.name}
            <Tag color={CLASS_STATUS[clazz.status].color}>{CLASS_STATUS[clazz.status].label}</Tag>
          </Space>
        }
        extra={
          !closed && (
            <Space wrap>
              <Button onClick={() => setEditing(true)}>Sửa</Button>
              <Button onClick={() => setAddingMakeup(true)}>Thêm buổi bù</Button>
              <Button
                danger
                onClick={() =>
                  modal.confirm({
                    title: `Đóng lớp ${clazz.name}?`,
                    content: 'Các học sinh còn trong lớp sẽ được ghi nghỉ từ hôm nay. Lớp đã đóng không mở lại được.',
                    okText: 'Đóng lớp',
                    okButtonProps: { danger: true },
                    cancelText: 'Hủy',
                    onOk: () => run(() => classesApi.close(clazz.id), 'Đã đóng lớp.', reload),
                  })
                }
              >
                Đóng lớp
              </Button>
            </Space>
          )
        }
      >
        <Descriptions column={{ xs: 1, md: 2 }} size="small">
          <Descriptions.Item label="Môn">{clazz.subject.name}</Descriptions.Item>
          <Descriptions.Item label="Cấp độ">{clazz.level.name}</Descriptions.Item>
          <Descriptions.Item label="Giáo viên">{clazz.teacher.fullName}</Descriptions.Item>
          <Descriptions.Item label="Phòng">{clazz.room.name}</Descriptions.Item>
          <Descriptions.Item label="Lịch">{formatSchedule(clazz.schedules)}</Descriptions.Item>
          <Descriptions.Item label="Thời gian">
            {formatDate(clazz.startDate)} – {formatDate(clazz.endDate)}
          </Descriptions.Item>
          <Descriptions.Item label="Sĩ số">
            {clazz.enrolledCount}/{clazz.maxStudents}
          </Descriptions.Item>
        </Descriptions>
      </Card>
      <Card
        title="Học sinh trong lớp"
        extra={
          <Space wrap>
            <Space size={4}>
              <Switch size="small" checked={history} onChange={setHistory} />
              <Typography.Text>Cả học sinh đã nghỉ</Typography.Text>
            </Space>
            {!closed && (
              <Button type="primary" onClick={() => setEnrolling(true)}>
                Ghi danh
              </Button>
            )}
          </Space>
        }
      >
        <Table rowKey="id" size="middle" loading={loading} columns={columns} dataSource={students} pagination={false} scroll={{ x: true }} />
      </Card>
      <ClassModal
        clazz={editing ? clazz : undefined}
        onClose={() => setEditing(false)}
        onSaved={async () => {
          setEditing(false);
          await reload();
        }}
      />
      <ClassEnrollModal
        open={enrolling}
        clazz={clazz}
        onClose={() => setEnrolling(false)}
        onDone={async () => {
          setEnrolling(false);
          await reload();
        }}
      />
      <FeePlansCard classId={clazz.id} editable={!closed} />
      <ClassLearningCard classId={clazz.id} />
      {addingMakeup && <MakeupSessionModal clazz={clazz} onClose={() => setAddingMakeup(false)} />}
    </Space>
  );
}
