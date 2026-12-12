import { Card, Col, Empty, Row, Segmented, Space, Tag, Typography } from 'antd';
import { useEffect, useState } from 'react';
import { familyApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { ENROLLMENT_STATUS, formatDate, formatSchedule } from '../labels';

/** PH-01 / PH-03: pick a child (when there are several), see the classes they're in. */
export function FamilyHomePage() {
  const { data: students, loading } = useAsync(familyApi.students, []);
  const [studentId, setStudentId] = useState<string>();
  useEffect(() => {
    if (!studentId && students && students.length > 0) setStudentId(students[0].id);
  }, [students, studentId]);
  const { data: classes, loading: loadingClasses } = useAsync(
    async () => (studentId ? familyApi.classes(studentId) : []),
    [studentId],
  );
  const student = students?.find((s) => s.id === studentId);

  if (loading) return <Card loading />;
  if (!students || students.length === 0) {
    return (
      <Card>
        <Empty description="Tài khoản chưa được gắn với học sinh nào. Vui lòng liên hệ trung tâm." />
      </Card>
    );
  }

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {students.length > 1 && (
        <Segmented
          block
          value={studentId}
          onChange={(value) => setStudentId(value as string)}
          options={students.map((s) => ({ value: s.id, label: s.fullName }))}
        />
      )}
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
