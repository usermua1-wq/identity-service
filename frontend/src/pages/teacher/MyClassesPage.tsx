import { Card, Col, Empty, Row, Space, Tag, Typography } from 'antd';
import { Link } from 'react-router-dom';
import { teacherPortalApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { CLASS_STATUS, formatDate, formatSchedule } from '../labels';

/** GV-02: the teacher's own classes (not closed). Cards, so it reads well on a phone. */
export function MyClassesPage() {
  const { data: classes, loading } = useAsync(teacherPortalApi.classes, []);

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Typography.Title level={4} style={{ margin: 0 }}>
        Lớp của tôi
      </Typography.Title>
      {loading && <Card loading />}
      {!loading && (classes ?? []).length === 0 && (
        <Card>
          <Empty description="Bạn chưa được phân công lớp nào" />
        </Card>
      )}
      <Row gutter={[16, 16]}>
        {(classes ?? []).map((c) => (
          <Col key={c.id} xs={24} md={12} xl={8}>
            <Link to={`/teacher/classes/${c.id}`}>
              <Card hoverable size="small" title={c.name} extra={<Tag color={CLASS_STATUS[c.status].color}>{CLASS_STATUS[c.status].label}</Tag>}>
                <div>{formatSchedule(c.schedules)}</div>
                <Typography.Text type="secondary">
                  {c.subject.name} · {c.level.name} · Phòng {c.room.name}
                </Typography.Text>
                <div>
                  <Typography.Text type="secondary">
                    {formatDate(c.startDate)} – {formatDate(c.endDate)} · {c.enrolledCount}/{c.maxStudents} học sinh
                  </Typography.Text>
                </div>
              </Card>
            </Link>
          </Col>
        ))}
      </Row>
    </Space>
  );
}
