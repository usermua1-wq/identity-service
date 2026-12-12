import { Card, Col, Empty, Row, Space, Tag, Typography } from 'antd';
import { familyApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { ENROLLMENT_STATUS, formatDate, formatSchedule } from '../labels';
import { useChild } from './useChild';

/** PH-01 / PH-03: pick a child (when there are several), see the classes they're in. */
export function FamilyHomePage() {
  const { studentId, student, picker, empty } = useChild();
  const { data: classes, loading: loadingClasses } = useAsync(
    async () => (studentId ? familyApi.classes(studentId) : []),
    [studentId],
  );

  if (empty) return empty;

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {picker}
      {student && (
        <Card size="small">
          <Typography.Title level={5} style={{ margin: 0 }}>
            {student.fullName} <Typography.Text type="secondary">({student.code})</Typography.Text>
          </Typography.Title>
          <Typography.Text type="secondary">
            {[student.school, student.schoolGrade, student.dob ? `sinh ${formatDate(student.dob)}` : undefined]
              .filter(Boolean)
              .join(' · ')}
          </Typography.Text>
        </Card>
      )}
      <Typography.Title level={5} style={{ margin: 0 }}>
        Lớp đang học
      </Typography.Title>
      {loadingClasses && <Card loading />}
      {!loadingClasses && (classes ?? []).length === 0 && (
        <Card>
          <Empty description="Chưa có lớp nào" />
        </Card>
      )}
      <Row gutter={[16, 16]}>
        {(classes ?? []).map((c) => (
          <Col key={c.enrollmentId} xs={24} md={12} xl={8}>
            <Card
              size="small"
              title={c.className}
              extra={<Tag color={ENROLLMENT_STATUS[c.status].color}>{ENROLLMENT_STATUS[c.status].label}</Tag>}
            >
              <div>{formatSchedule(c.schedules)}</div>
              <Typography.Text type="secondary">
                {c.subjectName} · {c.levelName}
              </Typography.Text>
              <div>Giáo viên: {c.teacherName}</div>
              <div>Phòng: {c.roomName}</div>
              <Typography.Text type="secondary">
                {formatDate(c.startDate)} – {formatDate(c.endDate)}
              </Typography.Text>
            </Card>
          </Col>
        ))}
      </Row>
    </Space>
  );
}
