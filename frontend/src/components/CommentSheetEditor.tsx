import { Alert, App, Button, Card, Input, List, Space, Tag, Typography } from 'antd';
import { useEffect, useState } from 'react';
import { errorMessage } from '../api/errors';
import type { CommentSheet } from '../api/types';

/**
 * GV-06: one comment box per student; a tap on a ready-made phrase adds it to the box. Read only when the sheet
 * says so (the Admin, the class's teacher on a substituted session).
 */
export function CommentSheetEditor({
  title,
  sheet,
  save,
  onSaved,
  readOnlyReason,
}: {
  title: string;
  sheet?: CommentSheet;
  save?: (items: { studentId: string; content: string }[]) => Promise<CommentSheet>;
  onSaved?: (sheet: CommentSheet) => void;
  readOnlyReason?: string;
}) {
  const { message } = App.useApp();
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  useEffect(() => {
    setDrafts(Object.fromEntries((sheet?.items ?? []).map((r) => [r.studentId, r.content ?? ''])));
  }, [sheet]);

  if (!sheet) return <Card size="small" title={title} loading />;
  const editable = sheet.canEdit && !!save;
  const changed = sheet.items.filter((r) => (drafts[r.studentId] ?? '') !== (r.content ?? ''));
  const add = (studentId: string, phrase: string) =>
    setDrafts((d) => {
      const now = (d[studentId] ?? '').trim();
      return { ...d, [studentId]: now ? `${now}. ${phrase}` : phrase };
    });

  return (
    <Card
      size="small"
      title={title}
      extra={
        editable && (
          <Button
            type="primary"
            loading={saving}
            disabled={changed.length === 0}
            onClick={async () => {
              setSaving(true);
              try {
                const saved = await save!(changed.map((r) => ({ studentId: r.studentId, content: drafts[r.studentId] ?? '' })));
                message.success('Đã lưu nhận xét');
                onSaved?.(saved);
              } catch (e) {
                message.error(errorMessage(e));
              } finally {
                setSaving(false);
              }
            }}
          >
            Lưu nhận xét{changed.length > 0 ? ` (${changed.length})` : ''}
          </Button>
        )
      }
    >
      {!editable && readOnlyReason && <Alert type="info" title={readOnlyReason} style={{ marginBottom: 12 }} />}
      <List
        dataSource={sheet.items}
        locale={{ emptyText: 'Không có học sinh' }}
        renderItem={(r) => (
          <List.Item>
            <Space orientation="vertical" style={{ width: '100%' }} size={4}>
              <span>
                <b>{r.fullName}</b> <Typography.Text type="secondary">({r.code})</Typography.Text>
                {r.teacherName && !editable && <Typography.Text type="secondary"> · {r.teacherName}</Typography.Text>}
              </span>
              {editable ? (
                <>
                  <Space wrap size={4}>
                    {sheet.templates.map((t) => (
                      <Tag key={t} style={{ cursor: 'pointer' }} onClick={() => add(r.studentId, t)}>
                        + {t}
                      </Tag>
                    ))}
                  </Space>
                  <Input.TextArea
                    autoSize={{ minRows: 1, maxRows: 4 }}
                    maxLength={2000}
                    value={drafts[r.studentId] ?? ''}
                    placeholder="Chọn câu mẫu hoặc ghi thêm"
                    onChange={(e) => setDrafts((d) => ({ ...d, [r.studentId]: e.target.value }))}
                  />
                </>
              ) : (
                <Typography.Text type={r.content ? undefined : 'secondary'}>{r.content ?? 'Chưa có nhận xét'}</Typography.Text>
              )}
            </Space>
          </List.Item>
        )}
      />
    </Card>
  );
}
