import { App, Button, Card, Checkbox, Input, List, Modal, Space, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { familySessionsApi } from '../../api/endpoints';
import type { StudentSession } from '../../api/types';
import { SessionTags } from '../../components/SessionTags';
import { WeekNav } from '../../components/WeekNav';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { ATTENDANCE_STATUS, ISO_DATE, formatSessionTime, weekStart } from '../labels';
import { useChild } from './useChild';

/** PH-04 / PH-06: the child's week, and reporting absences for upcoming sessions. */
export function FamilySchedulePage() {
  const { modal } = App.useApp();
  const run = useRunner();
  const { studentId, student, picker, empty } = useChild();
  const [monday, setMonday] = useState(() => weekStart(dayjs()));
  const [selected, setSelected] = useState<string[]>([]);
  const [reporting, setReporting] = useState(false);
  const [reason, setReason] = useState('');
  const { data: sessions, loading, reload } = useAsync(
    async () =>
      studentId
        ? familySessionsApi.sessions(studentId, monday.format(ISO_DATE), monday.add(6, 'day').format(ISO_DATE))
        : [],
    [studentId, monday.valueOf()],
  );

  if (empty) return empty;
  const canReport = (e: StudentSession) =>
    e.session.status === 'SCHEDULED' && !e.absenceId && dayjs().isBefore(dayjs(`${e.session.date}T${e.session.startTime}`));
  const canWithdraw = (e: StudentSession) =>
    !!e.absenceId && dayjs().isBefore(dayjs(`${e.session.date}T${e.session.startTime}`));

  const submit = async () => {
    if (!studentId) return;
    const ok = await run(
      () => familySessionsApi.report(studentId, selected, reason.trim() || undefined),
      `Đã báo nghỉ ${selected.length} buổi`,
      reload,
    );
    if (ok) {
      setSelected([]);
      setReason('');
      setReporting(false);
    }
  };

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {picker}
      <Card size="small" title={`Lịch học của ${student?.fullName ?? ''}`}>
        <WeekNav
          monday={monday}
          onChange={(m) => {
            setMonday(m);
            setSelected([]);
          }}
        />
        <List
          style={{ marginTop: 12 }}
          loading={loading}
          locale={{ emptyText: 'Tuần này không có buổi học' }}
          dataSource={sessions ?? []}
          renderItem={(e) => (
            <List.Item style={{ display: 'block' }}>
              <div style={{ display: 'flex', gap: 8, alignItems: 'flex-start' }}>
                {canReport(e) && (
                  <Checkbox
                    checked={selected.includes(e.session.id)}
                    onChange={(ev) =>
                      setSelected(ev.target.checked ? [...selected, e.session.id] : selected.filter((id) => id !== e.session.id))
                    }
                    aria-label="Chọn để báo nghỉ"
                  />
                )}
                <div style={{ flex: 1, minWidth: 0 }}>
                  <Typography.Text
                    strong
                    style={{ textDecoration: e.session.status === 'CANCELLED' ? 'line-through' : undefined }}
                  >
                    {formatSessionTime(e.session)}
                  </Typography.Text>{' '}
                  · {e.session.className}
                  <div>
                    <Typography.Text type="secondary">
                      Phòng {e.session.roomName} · GV {e.session.teacherName}
                    </Typography.Text>
                  </div>
                  <SessionTags session={e.session} hideScheduled />
                  {e.makeupGuest && <Tag color="purple">Học bù</Tag>}
                  {e.absenceId && <Tag color="blue">Đã báo nghỉ</Tag>}
                  {e.attendance && (
                    <Tag color={ATTENDANCE_STATUS[e.attendance].color}>{ATTENDANCE_STATUS[e.attendance].label}</Tag>
                  )}
                  {e.session.note && (
                    <div>
                      <Typography.Text type="secondary">Ghi chú: {e.session.note}</Typography.Text>
                    </div>
                  )}
                </div>
                {canWithdraw(e) && (
                  <Button
                    size="small"
                    onClick={() =>
                      modal.confirm({
                        title: 'Hủy báo nghỉ buổi này?',
                        okText: 'Hủy báo nghỉ',
                        cancelText: 'Không',
                        onOk: () => run(() => familySessionsApi.cancel(e.absenceId!), 'Đã hủy báo nghỉ', reload),
                      })
                    }
                  >
                    Hủy báo nghỉ
                  </Button>
                )}
              </div>
            </List.Item>
          )}
        />
        <Button
          type="primary"
          block
          disabled={selected.length === 0}
          onClick={() => setReporting(true)}
          style={{ marginTop: 12 }}
        >
          Báo nghỉ {selected.length > 0 ? `${selected.length} buổi đã chọn` : '(chọn buổi ở trên)'}
        </Button>
      </Card>
      <Modal
        open={reporting}
        title={`Báo nghỉ ${selected.length} buổi`}
        okText="Gửi báo nghỉ"
        cancelText="Đóng"
        onOk={submit}
        onCancel={() => setReporting(false)}
      >
        <Input.TextArea
          rows={3}
          maxLength={500}
          placeholder="Lý do (không bắt buộc)"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
        />
        <Typography.Paragraph type="secondary" style={{ marginTop: 8, marginBottom: 0 }}>
          Trung tâm có thể xếp buổi học bù cho các buổi đã báo nghỉ.
        </Typography.Paragraph>
      </Modal>
    </Space>
  );
}
