import { Card, Descriptions, List, Space, Tabs, Tag, Typography } from 'antd';
import { useParams, useSearchParams } from 'react-router-dom';
import { teacherPortalApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { ENROLLMENT_STATUS, formatDate, formatSchedule } from '../labels';
import { HomeworkTab, MonthlyCommentsTab, StatsTab, TestsTab } from '../learning/ClassLearningTabs';

/**
 * GV-03: one of the teacher's classes: its students, and (phase 5) homework, tests, monthly comments and
 * statistics. No fees. The server refuses other teachers' classes (403).
 */
export function ClassStudentsPage() {
  const { classId = '' } = useParams();
  const [params, setParams] = useSearchParams();
  const { data: clazz } = useAsync(() => teacherPortalApi.getClass(classId), [classId]);
  const { data: students, loading } = useAsync(() => teacherPortalApi.students(classId), [classId]);

  if (!clazz) return <Card loading={loading} />;
  const studentList = (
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
  );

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
      <Card size="small">
        <Tabs
          activeKey={params.get('tab') ?? 'students'}
          onChange={(tab) => setParams({ tab }, { replace: true })}
          destroyOnHidden
          items={[
            { key: 'students', label: `Học sinh (${students?.length ?? 0})`, children: studentList },
            { key: 'homework', label: 'Bài tập', children: <HomeworkTab classId={classId} mode="teacher" /> },
            { key: 'tests', label: 'Kiểm tra', children: <TestsTab classId={classId} mode="teacher" /> },
            { key: 'monthly', label: 'Nhận xét tháng', children: <MonthlyCommentsTab classId={classId} mode="teacher" /> },
            { key: 'stats', label: 'Thống kê', children: <StatsTab classId={classId} /> },
          ]}
        />
      </Card>
    </Space>
  );
}
