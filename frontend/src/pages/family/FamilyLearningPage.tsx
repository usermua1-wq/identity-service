import { Card, DatePicker, Empty, List, Space, Table, Tabs, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { familyLearningApi } from '../../api/endpoints';
import type { StudentScore } from '../../api/types';
import { ScoreChart } from '../../components/ScoreChart';
import { useAsync } from '../../hooks/useAsync';
import { ATTENDANCE_STATUS, formatDate, formatPeriod, formatScoreOf, formatSessionTime } from '../labels';
import { progressSeries } from '../learning/progress';
import { useChild } from './useChild';

/** PH-07: session log, teachers' comments, published test scores and the progress chart per class. */
export function FamilyLearningPage() {
  const { studentId, picker, empty } = useChild();
  const [params, setParams] = useSearchParams();
  if (empty) return empty;
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {picker}
      <Card size="small">
        <Tabs
          activeKey={params.get('tab') ?? 'scores'}
          onChange={(tab) => setParams({ tab }, { replace: true })}
          destroyOnHidden
          items={
            studentId
              ? [
                  { key: 'scores', label: 'Điểm & tiến bộ', children: <ScoresTab studentId={studentId} /> },
                  { key: 'comments', label: 'Nhận xét', children: <CommentsTab studentId={studentId} /> },
                  { key: 'journal', label: 'Nhật ký buổi học', children: <JournalTab studentId={studentId} /> },
                ]
              : []
          }
        />
      </Card>
    </Space>
  );
}

function ScoresTab({ studentId }: { studentId: string }) {
  const { data, loading } = useAsync(() => familyLearningApi.scores(studentId), [studentId]);
  if (loading && !data) return <Card loading />;
  const series = progressSeries(data ?? []);
  if (series.length === 0) return <Empty description="Chưa có điểm kiểm tra được công bố" />;
  return (
    <Space orientation="vertical" size={24} style={{ width: '100%' }}>
      {series.map((s) => (
        <Space key={s.classId} orientation="vertical" style={{ width: '100%' }}>
          <ScoreChart series={s} />
          <Table<StudentScore>
            rowKey="testId"
            size="small"
            pagination={false}
            dataSource={[...(data ?? [])].filter((x) => x.classId === s.classId).reverse()}
            columns={[
              { title: 'Ngày', dataIndex: 'date', render: formatDate },
              { title: 'Bài kiểm tra', dataIndex: 'testName' },
              {
                title: 'Điểm',
                key: 'score',
                align: 'right',
                render: (_, x) => (
                  <span style={{ color: x.score < x.maxScore / 2 ? '#cf1322' : undefined }}>{formatScoreOf(x.score, x.maxScore)}</span>
                ),
              },
            ]}
          />
        </Space>
      ))}
    </Space>
  );
}

function CommentsTab({ studentId }: { studentId: string }) {
  const { data, loading } = useAsync(() => familyLearningApi.comments(studentId), [studentId]);
  return (
    <List
      loading={loading}
      dataSource={data ?? []}
      locale={{ emptyText: 'Chưa có nhận xét' }}
      renderItem={(c) => (
        <List.Item>
          <List.Item.Meta
            title={
              <Space wrap size={4}>
                <Tag color={c.type === 'MONTHLY' ? 'purple' : 'blue'}>
                  {c.type === 'MONTHLY' ? `Tháng ${formatPeriod(c.period!)}` : `Buổi ${formatDate(c.sessionDate)}`}
                </Tag>
                <span>{c.className}</span>
                <Typography.Text type="secondary">· {c.teacherName}</Typography.Text>
              </Space>
            }
            description={<Typography.Text style={{ whiteSpace: 'pre-wrap' }}>{c.content}</Typography.Text>}
          />
        </List.Item>
      )}
    />
  );
}

function JournalTab({ studentId }: { studentId: string }) {
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const { data, loading } = useAsync(() => familyLearningApi.journal(studentId, month.format('YYYY-MM')), [studentId, month.valueOf()]);
  return (
    <Space orientation="vertical" style={{ width: '100%' }}>
      <DatePicker picker="month" format="MM/YYYY" allowClear={false} value={month} onChange={(m) => m && setMonth(m.startOf('month'))} />
      <List
        loading={loading}
        dataSource={data ?? []}
        locale={{ emptyText: 'Chưa có buổi học nào trong tháng' }}
        renderItem={(e) => (
          <List.Item>
            <List.Item.Meta
              title={
                <Space wrap size={4}>
                  <span>{formatSessionTime(e.session)}</span>
                  <span>· {e.session.className}</span>
                  {e.attendance && <Tag color={ATTENDANCE_STATUS[e.attendance].color}>{ATTENDANCE_STATUS[e.attendance].label}</Tag>}
                </Space>
              }
              description={
                <>
                  <div>Nội dung: {e.session.content ?? <Typography.Text type="secondary">chưa ghi</Typography.Text>}</div>
                  {e.comment && <div>Nhận xét: {e.comment}</div>}
                </>
              }
            />
          </List.Item>
        )}
      />
    </Space>
  );
}
