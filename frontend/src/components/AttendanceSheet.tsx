import { Alert, Button, Card, Empty, Input, List, Segmented, Space, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import type { AttendanceItem, AttendanceStatus, SessionDetail } from '../api/types';
import { useRunner } from '../hooks/useAsync';
import { ATTENDANCE_ORDER, ATTENDANCE_STATUS } from '../pages/labels';

interface Props {
  detail: SessionDetail;
  /** Saves the marks; returns the session with the saved list. */
  save: (items: AttendanceItem[]) => Promise<SessionDetail>;
  onSaved: (detail: SessionDetail) => void;
  /** Why marking isn't possible, when canMark is false. */
  lockedReason?: string;
}

/**
 * GV-04: one row per student, everyone starts as "Có mặt" (or as notified absent when the family reported it),
 * one tap changes a student, one Save sends the whole class.
 */
export function AttendanceSheet({ detail, save, onSaved, lockedReason }: Props) {
  const run = useRunner();
  const initial = useMemo(() => {
    const marks: Record<string, AttendanceStatus> = {};
    const notes: Record<string, string> = {};
    for (const r of detail.roster) {
      marks[r.studentId] = r.status ?? 'PRESENT';
      notes[r.studentId] = r.note ?? '';
    }
    return { marks, notes };
  }, [detail]);
  const [marks, setMarks] = useState(initial.marks);
  const [notes, setNotes] = useState(initial.notes);
  const [noteOpen, setNoteOpen] = useState<string>();
  const [saving, setSaving] = useState(false);
  useEffect(() => {
    setMarks(initial.marks);
    setNotes(initial.notes);
  }, [initial]);

  const unsaved = detail.roster.some((r) => !r.status || r.prefilled);
  const counts = ATTENDANCE_ORDER.map((s) => ({ s, n: Object.values(marks).filter((m) => m === s).length }));
  const editable = detail.canMark;

  const submit = async () => {
    setSaving(true);
    const items = detail.roster.map((r) => ({
      studentId: r.studentId,
      status: marks[r.studentId],
      note: notes[r.studentId] || undefined,
    }));
    await run(async () => onSaved(await save(items)), 'Đã lưu điểm danh');
    setSaving(false);
  };

  if (detail.roster.length === 0) {
    return (
      <Card size="small">
        <Empty description="Buổi này chưa có học sinh" />
      </Card>
    );
  }

  return (
    <Space orientation="vertical" size={12} style={{ width: '100%' }}>
      {!editable && lockedReason && <Alert type="info" title={lockedReason} />}
      {editable && unsaved && <Alert type="warning" title="Chưa lưu điểm danh cho buổi này." />}
      {detail.editableUntil && editable && (
        <Typography.Text type="secondary">
          Bạn được sửa điểm danh đến {dayjs(detail.editableUntil).format('HH:mm DD/MM/YYYY')}.
        </Typography.Text>
      )}
      <Space wrap>
        {counts.map(({ s, n }) => (
          <Tag key={s} color={ATTENDANCE_STATUS[s].color}>
            {ATTENDANCE_STATUS[s].label}: {n}
          </Tag>
        ))}
      </Space>
      <List
        bordered
        dataSource={detail.roster}
        renderItem={(r, index) => (
          <List.Item style={{ display: 'block' }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8, alignItems: 'baseline' }}>
              <div style={{ minWidth: 0 }}>
                <Typography.Text strong>
                  {index + 1}. {r.fullName}
                </Typography.Text>{' '}
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  {r.code}
                </Typography.Text>
                {r.guest && <Tag color="purple" style={{ marginLeft: 6 }}>Học bù</Tag>}
              </div>
              {editable && (
                <Button size="small" type="link" onClick={() => setNoteOpen(noteOpen === r.studentId ? undefined : r.studentId)}>
                  Ghi chú
                </Button>
              )}
            </div>
            {r.absenceReason && (
              <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                Gia đình báo nghỉ: {r.absenceReason}
              </Typography.Text>
            )}
            <Segmented
              block
              disabled={!editable}
              value={marks[r.studentId]}
              onChange={(value) => setMarks({ ...marks, [r.studentId]: value as AttendanceStatus })}
              options={ATTENDANCE_ORDER.map((s) => ({ value: s, label: ATTENDANCE_STATUS[s].short }))}
              style={{ marginTop: 6 }}
            />
            {(noteOpen === r.studentId || (!editable && notes[r.studentId])) && (
              <Input
                disabled={!editable}
                placeholder="Ghi chú cho học sinh này"
                maxLength={500}
                value={notes[r.studentId]}
                onChange={(e) => setNotes({ ...notes, [r.studentId]: e.target.value })}
                style={{ marginTop: 6 }}
              />
            )}
          </List.Item>
        )}
      />
      {editable && (
        <div style={{ position: 'sticky', bottom: 0, background: '#fff', padding: '8px 0' }}>
          <Button type="primary" size="large" block loading={saving} onClick={submit}>
            Lưu điểm danh ({detail.roster.length} học sinh)
          </Button>
        </div>
      )}
    </Space>
  );
}

/** GV-05: what was taught; once saved the session is DONE. */
export function CloseSessionForm({ detail, close, onClosed }: {
  detail: SessionDetail;
  close: (content: string) => Promise<unknown>;
  onClosed: () => void;
}) {
  const run = useRunner();
  const [content, setContent] = useState(detail.session.content ?? '');
  const session = detail.session;
  if (session.status === 'DONE') {
    return (
      <Card size="small" title="Nội dung đã dạy">
        <Typography.Paragraph style={{ whiteSpace: 'pre-wrap', margin: 0 }}>{session.content}</Typography.Paragraph>
      </Card>
    );
  }
  if (session.status !== 'SCHEDULED' || !detail.canMark) return null;
  return (
    <Card size="small" title="Kết thúc buổi">
      <Input.TextArea
        rows={3}
        maxLength={2000}
        placeholder="Nội dung đã dạy hôm nay"
        value={content}
        onChange={(e) => setContent(e.target.value)}
      />
      <Button
        style={{ marginTop: 8 }}
        disabled={!content.trim()}
        onClick={() => run(() => close(content.trim()), 'Đã ghi nhận buổi học', onClosed)}
      >
        Lưu nội dung & kết thúc buổi
      </Button>
    </Card>
  );
}
