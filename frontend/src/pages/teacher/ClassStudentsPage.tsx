import { Card, Descriptions, List, Space, Tag, Typography } from 'antd';
import { useParams } from 'react-router-dom';
import { teacherPortalApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { ENROLLMENT_STATUS, formatDate, formatSchedule } from '../labels';

/** GV-03: students in one of the teacher's classes. No fees. The server refuses other teachers' classes (403). */
export function ClassStudentsPage() {
  const { classId = '' } = useParams();
  const { data: clazz } = useAsync(() => teacherPortalApi.getClass(classId), [classId]);
  const { data: students, loading } = useAsync(() => teacherPortalApi.students(classId), [classId]);

  if (!clazz) return <Card loading={loading} />;
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card title={clazz.name}>
        <Descriptions column={{ xs: 1, md: 2 }} size="small">
          <Descriptions.Item label="Lịch">{formatSchedule(clazz.schedules)}</Descriptions.Item>
          <Descriptions.Item label="Phòng">{clazz.room.name}</Descriptions.Item>
          <Descriptions.Item label="Thời gian">
            {formatDate(clazz.startDate)} – {formatDate(clazz.endDate)}
          </Descriptions.Item>
          <Descriptions.Item label="Sĩ số">
            {clazz.enrolledCount}/{clazz.maxStudents}
          </Descriptions.Item>
        </Descriptions>
      </Card>
      <Card title={`Học sinh (${students?.length ?? 0})`}>
        <List
          loading={loading}
          dataSource={students ?? []}
          locale={{ emptyText: 'Lớp chưa có học sinh' }}
          renderItem={(s, index) => (
            <List.Item extra={<Tag color={ENROLLMENT_STATUS[s.status].color}>{ENROLLMENT_STATUS[s.status].label}</Tag>}>
              <List.Item.Meta
                title={
                  <span>
                    {index + 1}. {s.fullName} <Typography.Text type="secondary">({s.code})</Typography.Text>
                  </span>
                }
                description={
                  <>
                    <div>
                      {[s.school, s.schoolGrade, s.dob ? `sinh ${formatDate(s.dob)}` : undefined].filter(Boolean).join(' · ')}
                    </div>
                    {(s.parentName || s.parentPhone) && (
                      <div>
                        Phụ huynh: {s.parentName ?? ''} {s.parentPhone && <a href={`tel:${s.parentPhone}`}>{s.parentPhone}</a>}
                      </div>
                    )}
                  </>
                }
              />
            </List.Item>
          )}
        />
      </Card>
    </Space>
  );
}
