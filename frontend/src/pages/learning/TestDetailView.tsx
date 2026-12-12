import { Alert, App, Button, Card, Descriptions, InputNumber, Space, Table, Tag } from 'antd';
import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { adminLearningApi, learningApi } from '../../api/endpoints';
import type { TestDetail } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { formatDate, formatScore, formatScoreOf } from '../labels';

/**
 * GV-08: enter the whole class's scores on one screen, save as a draft, then publish. Families see nothing before
 * publishing (BR-09); after it, every change is logged and the family is told. The Admin only reads.
 */
export function TestDetailView({ mode }: { mode: 'teacher' | 'admin' }) {
  const { testId = '' } = useParams();
  const { modal } = App.useApp();
  const navigate = useNavigate();
  const run = useRunner();
  const load = mode === 'teacher' ? learningApi.test : adminLearningApi.test;
  const { data } = useAsync(() => load(testId), [testId, mode]);
  const [detail, setDetail] = useState<TestDetail>();
  const [drafts, setDrafts] = useState<Record<string, number | null>>({});
  useEffect(() => setDetail(data), [data]);
  useEffect(() => {
    setDrafts(Object.fromEntries((detail?.items ?? []).map((r) => [r.studentId, r.score ?? null])));
  }, [detail]);

  if (!detail) return <Card loading />;
  const t = detail.test;
  const changed = detail.items.filter((r) => (drafts[r.studentId] ?? null) !== (r.score ?? null));
  const saveScores = () =>
    run(
      async () => setDetail(await learningApi.saveScores(testId, changed.map((r) => ({ studentId: r.studentId, score: drafts[r.studentId] ?? null })))),
      t.published ? 'Đã lưu; gia đình được thông báo về điểm đã sửa' : 'Đã lưu nháp',
    );

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card
        title={t.name}
        extra={
          detail.canEdit && (
            <Space wrap>
              <Button type={t.published ? 'primary' : 'default'} disabled={changed.length === 0} onClick={saveScores}>
                {t.published ? 'Lưu điểm đã sửa' : 'Lưu nháp'}
                {changed.length > 0 ? ` (${changed.length})` : ''}
              </Button>
              {!t.published && (
                <Button
                  type="primary"
                  onClick={() =>
                    modal.confirm({
                      title: 'Công bố điểm cho gia đình?',
                      content:
                        changed.length > 0
                          ? 'Có điểm chưa lưu; hãy lưu trước khi công bố.'
                          : 'Gia đình sẽ thấy điểm và nhận thông báo. Sau khi công bố, mỗi lần sửa điểm đều được ghi lại và báo cho gia đình.',
                      okText: 'Công bố',
                      cancelText: 'Không',
                      okButtonProps: { disabled: changed.length > 0 },
                      onOk: () => run(async () => setDetail(await learningApi.publish(testId)), 'Đã công bố điểm'),
                    })
                  }
                >
                  Công bố
                </Button>
              )}
              {!t.published && (
                <Button
                  danger
                  onClick={() =>
                    modal.confirm({
                      title: 'Xóa bài kiểm tra nháp này?',
                      okText: 'Xóa',
                      cancelText: 'Không',
                      onOk: () => run(() => learningApi.deleteTest(testId), 'Đã xóa', () => navigate(-1)),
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
        <Descriptions size="small" column={{ xs: 1, md: 4 }}>
          <Descriptions.Item label="Lớp">{t.className}</Descriptions.Item>
          <Descriptions.Item label="Ngày">{formatDate(t.date)}</Descriptions.Item>
          <Descriptions.Item label="Thang điểm">{formatScore(t.maxScore)}</Descriptions.Item>
          <Descriptions.Item label="Trạng thái">
            {t.published ? <Tag color="green">Đã công bố</Tag> : <Tag>Nháp (gia đình chưa thấy)</Tag>}
          </Descriptions.Item>
        </Descriptions>
        {!detail.canEdit && mode === 'admin' && <Alert type="info" title="Admin chỉ xem; giáo viên của lớp nhập và công bố điểm." />}
      </Card>
      <Card size="small" title={`Điểm (${detail.items.filter((r) => r.score != null).length}/${detail.items.length})`}>
        <Table
          rowKey="studentId"
          size="small"
          pagination={false}
          dataSource={detail.items}
          columns={[
            { title: '#', key: 'i', width: 40, render: (_, __, i) => i + 1 },
            { title: 'Học sinh', key: 'name', render: (_, r) => `${r.fullName} (${r.code})` },
            {
              title: 'Điểm',
              key: 'score',
              width: 140,
              render: (_, r) =>
                detail.canEdit ? (
                  <InputNumber<number>
                    min={0}
                    max={t.maxScore}
                    step={0.5}
                    precision={1}
                    decimalSeparator=","
                    style={{ width: 110 }}
                    value={drafts[r.studentId] ?? null}
                    onChange={(v) => setDrafts((d) => ({ ...d, [r.studentId]: v ?? null }))}
                    status={drafts[r.studentId] != null && drafts[r.studentId]! < t.maxScore / 2 ? 'warning' : undefined}
                  />
                ) : (
                  formatScoreOf(r.score, t.maxScore)
                ),
            },
          ]}
        />
      </Card>
    </Space>
  );
}
