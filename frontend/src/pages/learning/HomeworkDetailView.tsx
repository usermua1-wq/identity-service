import { Alert, App, Button, Card, Descriptions, Input, InputNumber, Radio, Space, Table, Typography } from 'antd';
import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { adminLearningApi, learningApi } from '../../api/endpoints';
import type { HomeworkDetail, HomeworkStatus } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { HOMEWORK_STATUS, formatDate, formatScore } from '../labels';

type Mark = { status?: HomeworkStatus | null; score?: number | null; comment?: string | null };

/** GV-07: mark the whole class (done / not done / late), with an optional score out of 10 and a comment. */
export function HomeworkDetailView({ mode }: { mode: 'teacher' | 'admin' }) {
  const { homeworkId = '' } = useParams();
  const { modal } = App.useApp();
  const navigate = useNavigate();
  const run = useRunner();
  const load = mode === 'teacher' ? learningApi.homeworkDetail : adminLearningApi.homeworkDetail;
  const { data } = useAsync(() => load(homeworkId), [homeworkId, mode]);
  const [detail, setDetail] = useState<HomeworkDetail>();
  const [marks, setMarks] = useState<Record<string, Mark>>({});
  useEffect(() => setDetail(data), [data]);
  useEffect(() => {
    setMarks(Object.fromEntries((detail?.items ?? []).map((r) => [r.studentId, { status: r.status, score: r.score, comment: r.comment }])));
  }, [detail]);

  if (!detail) return <Card loading />;
  const h = detail.homework;
  const changed = detail.items.filter((r) => {
    const m = marks[r.studentId] ?? {};
    return m.status && (m.status !== r.status || (m.score ?? null) !== (r.score ?? null) || (m.comment ?? '') !== (r.comment ?? ''));
  });
  const set = (studentId: string, patch: Mark) => setMarks((all) => ({ ...all, [studentId]: { ...all[studentId], ...patch } }));

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card
        title={h.title}
        extra={
          detail.canEdit && (
            <Space wrap>
              <Button
                onClick={() =>
                  setMarks((all) =>
                    Object.fromEntries(Object.entries(all).map(([id, m]) => [id, m.status ? m : { ...m, status: 'DONE' as HomeworkStatus }])),
                  )
                }
              >
                Chưa chấm → Đã làm
              </Button>
              <Button
                type="primary"
                disabled={changed.length === 0}
                onClick={() =>
                  run(
                    async () =>
                      setDetail(
                        await learningApi.markHomework(
                          homeworkId,
                          changed.map((r) => ({ studentId: r.studentId, status: marks[r.studentId].status!, score: marks[r.studentId].score ?? null, comment: marks[r.studentId].comment ?? null })),
                        ),
                      ),
                    'Đã lưu',
                  )
                }
              >
                Lưu{changed.length > 0 ? ` (${changed.length})` : ''}
              </Button>
              {h.markedCount === 0 && (
                <Button
                  danger
                  onClick={() =>
                    modal.confirm({
                      title: 'Xóa bài tập này?',
                      okText: 'Xóa',
                      cancelText: 'Không',
                      onOk: () => run(() => learningApi.deleteHomework(homeworkId), 'Đã xóa', () => navigate(-1)),
                    })
                  }
                >
                  Xóa
                </Button>
              )}
            </Space>
          )
        }
      >
        <Descriptions size="small" column={{ xs: 1, md: 3 }}>
          <Descriptions.Item label="Lớp">{h.className}</Descriptions.Item>
          <Descriptions.Item label="Giao ngày">{formatDate(h.assignedOn)}</Descriptions.Item>
          <Descriptions.Item label="Hạn nộp">{formatDate(h.dueDate)}</Descriptions.Item>
          {h.attachment && (
            <Descriptions.Item label="Tài liệu">
              <a href={h.attachment} target="_blank" rel="noreferrer noopener">
                Mở link
              </a>
            </Descriptions.Item>
          )}
        </Descriptions>
        {h.description && <Typography.Paragraph style={{ whiteSpace: 'pre-wrap' }}>{h.description}</Typography.Paragraph>}
        {detail.canEdit && (
          <Typography.Text type="secondary">
            Đánh dấu "Chưa làm" từ ngày hết hạn thì gia đình nhận cảnh báo (mỗi bài một lần).
          </Typography.Text>
        )}
        {!detail.canEdit && mode === 'admin' && <Alert type="info" title="Admin chỉ xem." />}
      </Card>
      <Card size="small" title={`Học sinh (${h.markedCount}/${detail.items.length} đã chấm)`}>
        <Table
          rowKey="studentId"
          size="small"
          pagination={false}
          scroll={{ x: true }}
          dataSource={detail.items}
          columns={[
            { title: 'Học sinh', key: 'name', render: (_, r) => `${r.fullName} (${r.code})` },
            {
              title: 'Trạng thái',
              key: 'status',
              render: (_, r) =>
                detail.canEdit ? (
                  <Radio.Group
                    size="small"
                    optionType="button"
                    buttonStyle="solid"
                    value={marks[r.studentId]?.status ?? null}
                    onChange={(e) => set(r.studentId, { status: e.target.value as HomeworkStatus })}
                    options={(['DONE', 'LATE', 'NOT_DONE'] as HomeworkStatus[]).map((s) => ({ value: s, label: HOMEWORK_STATUS[s].label }))}
                  />
                ) : r.status ? (
                  HOMEWORK_STATUS[r.status].label
                ) : (
                  <Typography.Text type="secondary">Chưa chấm</Typography.Text>
                ),
            },
            {
              title: 'Điểm (/10)',
              key: 'score',
              render: (_, r) =>
                detail.canEdit ? (
                  <InputNumber<number>
                    size="small"
                    min={0}
                    max={10}
                    step={0.5}
                    precision={1}
                    decimalSeparator=","
                    style={{ width: 80 }}
                    value={marks[r.studentId]?.score ?? null}
                    onChange={(v) => set(r.studentId, { score: v ?? null })}
                  />
                ) : (
                  formatScore(r.score)
                ),
            },
            {
              title: 'Nhận xét',
              key: 'comment',
              render: (_, r) =>
                detail.canEdit ? (
                  <Input
                    size="small"
                    maxLength={1000}
                    value={marks[r.studentId]?.comment ?? ''}
                    onChange={(e) => set(r.studentId, { comment: e.target.value })}
                  />
                ) : (
                  r.comment
                ),
            },
          ]}
        />
      </Card>
    </Space>
  );
}
