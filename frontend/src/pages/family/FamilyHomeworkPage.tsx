import { Card, List, Space, Tag, Typography } from 'antd';
import { familyLearningApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { HOMEWORK_STATUS, formatDate, formatScore } from '../labels';
import { useChild } from './useChild';

/** PH-07: homework and whether the teacher marked it done; overdue ones stand out. */
export function FamilyHomeworkPage() {
  const { studentId, picker, empty } = useChild();
  const { data, loading } = useAsync(async () => (studentId ? familyLearningApi.homework(studentId) : []), [studentId]);
  if (empty) return empty;
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {picker}
      <Card size="small" title="Bài tập">
        <List
          loading={loading}
          dataSource={data ?? []}
          locale={{ emptyText: 'Chưa có bài tập' }}
          renderItem={(x) => (
            <List.Item
              extra={
                x.status ? (
                  <Tag color={HOMEWORK_STATUS[x.status].color}>{HOMEWORK_STATUS[x.status].label}</Tag>
                ) : x.overdue ? (
                  <Tag color="red">Quá hạn</Tag>
                ) : (
                  <Tag>Chưa chấm</Tag>
                )
              }
            >
              <List.Item.Meta
                title={
                  <span>
                    {x.homework.title} <Typography.Text type="secondary">· {x.homework.className}</Typography.Text>
                  </span>
                }
                description={
                  <>
                    <div>
                      Hạn nộp {formatDate(x.homework.dueDate)}
                      {x.score != null && ` · điểm ${formatScore(x.score)}/10`}
                    </div>
                    {x.homework.description && <div style={{ whiteSpace: 'pre-wrap' }}>{x.homework.description}</div>}
                    {x.homework.attachment && (
                      <a href={x.homework.attachment} target="_blank" rel="noreferrer noopener">
                        Tài liệu
                      </a>
                    )}
                    {x.comment && <div>Giáo viên: {x.comment}</div>}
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
