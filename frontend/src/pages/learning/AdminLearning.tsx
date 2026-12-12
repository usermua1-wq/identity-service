import { Card, Empty, List, Space, Tabs, Tag, Typography } from 'antd';
import { adminLearningApi } from '../../api/endpoints';
import { CommentSheetEditor } from '../../components/CommentSheetEditor';
import { ScoreChart } from '../../components/ScoreChart';
import { useAsync } from '../../hooks/useAsync';
import { formatDate, formatPeriod, formatScoreOf } from '../labels';
import { HomeworkTab, MonthlyCommentsTab, TestsTab } from './ClassLearningTabs';
import { progressSeries } from './progress';

/** Phase 5 Admin oversight on a class: homework, tests (drafts included) and monthly comments, read only. */
export function ClassLearningCard({ classId }: { classId: string }) {
  return (
    <Card size="small" title="Học tập (chỉ xem)">
      <Tabs
        destroyOnHidden
        items={[
          { key: 'homework', label: 'Bài tập', children: <HomeworkTab classId={classId} mode="admin" /> },
          { key: 'tests', label: 'Kiểm tra', children: <TestsTab classId={classId} mode="admin" /> },
          { key: 'monthly', label: 'Nhận xét tháng', children: <MonthlyCommentsTab classId={classId} mode="admin" /> },
        ]}
      />
    </Card>
  );
}

/** Phase 5 Admin oversight on a student: every comment and score, drafts marked. */
export function StudentLearningCard({ studentId }: { studentId: string }) {
  const { data: scores } = useAsync(() => adminLearningApi.studentScores(studentId), [studentId]);
  const { data: comments, loading } = useAsync(() => adminLearningApi.studentComments(studentId), [studentId]);
  const published = progressSeries((scores ?? []).filter((s) => s.published));
  return (
    <Card size="small" title="Học tập (chỉ xem)">
      <Tabs
        items={[
          {
            key: 'scores',
            label: 'Điểm',
            children:
              (scores ?? []).length === 0 ? (
                <Empty description="Chưa có điểm" />
              ) : (
                <Space orientation="vertical" style={{ width: '100%' }} size={16}>
                  {published.map((s) => (
                    <ScoreChart key={s.classId} series={s} />
                  ))}
                  <List
                    size="small"
                    dataSource={[...(scores ?? [])].reverse()}
                    renderItem={(s) => (
                      <List.Item extra={!s.published && <Tag>Nháp</Tag>}>
                        {formatDate(s.date)} · {s.className} · {s.testName}: <b>{formatScoreOf(s.score, s.maxScore)}</b>
                      </List.Item>
                    )}
                  />
                </Space>
              ),
          },
          {
            key: 'comments',
            label: 'Nhận xét',
            children: (
              <List
                loading={loading}
                dataSource={comments ?? []}
                locale={{ emptyText: 'Chưa có nhận xét' }}
                renderItem={(c) => (
                  <List.Item>
                    <List.Item.Meta
                      title={
                        <Space wrap size={4}>
                          <Tag>{c.type === 'MONTHLY' ? `Tháng ${formatPeriod(c.period!)}` : `Buổi ${formatDate(c.sessionDate)}`}</Tag>
                          {c.className}
                          <Typography.Text type="secondary">· {c.teacherName}</Typography.Text>
                        </Space>
                      }
                      description={c.content}
                    />
                  </List.Item>
                )}
              />
            ),
          },
        ]}
      />
    </Card>
  );
}

/** The comments written after one session, read only. */
export function SessionCommentsCard({ sessionId }: { sessionId: string }) {
  const { data } = useAsync(() => adminLearningApi.sessionComments(sessionId), [sessionId]);
  return <CommentSheetEditor title="Nhận xét sau buổi (chỉ xem)" sheet={data} />;
}
