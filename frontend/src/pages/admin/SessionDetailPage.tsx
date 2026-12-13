import { App, Button, Card, DatePicker, Descriptions, Form, Input, Modal, Space, TimePicker, Typography } from 'antd';
import { Select } from '../../components/Select';
import dayjs from 'dayjs';
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { catalogApi, sessionsApi, teachersApi } from '../../api/endpoints';
import type { SessionDetail } from '../../api/types';
import { AttendanceSheet, CloseSessionForm } from '../../components/AttendanceSheet';
import { SessionCommentsCard } from '../learning/AdminLearning';
import { SessionTags } from '../../components/SessionTags';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { ISO_DATE, formatSessionTime } from '../labels';

/** AD-06: one session: move, substitute, cancel; attendance at any time after it started. */
export function SessionDetailPage() {
  const { sessionId = '' } = useParams();
  const { modal } = App.useApp();
  const run = useRunner();
  const { data, reload } = useAsync(() => sessionsApi.get(sessionId), [sessionId]);
  const [detail, setDetail] = useState<SessionDetail>();
  useEffect(() => setDetail(data), [data]);
  const [action, setAction] = useState<'move' | 'substitute'>();
  const [form] = Form.useForm();
  const { data: rooms } = useAsync(catalogApi.rooms, []);
  const { data: teachers } = useAsync(() => teachersApi.list({ status: 'ACTIVE', size: 200 }), []);

  if (!detail) return <Card loading />;
  const s = detail.session;
  const upcoming = s.status === 'SCHEDULED' && dayjs().isBefore(dayjs(`${s.date}T${s.startTime}`));

  const cancel = () => {
    let reason = '';
    modal.confirm({
      title: `Hủy buổi ${formatSessionTime(s)}?`,
      content: <Input placeholder="Lý do (nghỉ lễ, giáo viên bận...)" onChange={(e) => (reason = e.target.value)} />,
      okText: 'Hủy buổi',
      okButtonProps: { danger: true },
      cancelText: 'Không',
      onOk: () => run(() => sessionsApi.cancel(sessionId, reason.trim() || undefined), 'Đã hủy buổi', reload),
    });
  };

  const submit = async () => {
    const v = await form.validateFields();
    const ok =
      action === 'move'
        ? await run(
            () =>
              sessionsApi.reschedule(sessionId, {
                date: (v.date as dayjs.Dayjs).format(ISO_DATE),
                startTime: (v.time[0] as dayjs.Dayjs).format('HH:mm'),
                endTime: (v.time[1] as dayjs.Dayjs).format('HH:mm'),
                roomId: v.roomId,
                reason: v.reason?.trim() || undefined,
              }),
            'Đã dời buổi',
            reload,
          )
        : await run(() => sessionsApi.substitute(sessionId, v.teacherId), 'Đã đổi giáo viên dạy buổi này', reload);
    if (ok) setAction(undefined);
  };

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card
        title={
          <Space wrap>
            <Link to={`/admin/classes/${s.classId}`}>{s.className}</Link>
            <SessionTags session={s} />
          </Space>
        }
        extra={
          upcoming && (
            <Space wrap>
              <Button
                onClick={() => {
                  form.setFieldsValue({
                    date: dayjs(s.date),
                    time: [dayjs(`${s.date}T${s.startTime}`), dayjs(`${s.date}T${s.endTime}`)],
                    roomId: s.roomId,
                  });
                  setAction('move');
                }}
              >
                Dời buổi
              </Button>
              <Button
                onClick={() => {
                  form.setFieldsValue({ teacherId: undefined });
                  setAction('substitute');
                }}
              >
                Dạy thay
              </Button>
              <Button danger onClick={cancel}>
                Hủy buổi
              </Button>
            </Space>
          )
        }
      >
        <Descriptions column={{ xs: 1, md: 2 }} size="small">
          <Descriptions.Item label="Thời gian">{formatSessionTime(s)}</Descriptions.Item>
          <Descriptions.Item label="Phòng">
            {s.roomName} ({detail.roster.length}/{detail.seats} chỗ)
          </Descriptions.Item>
          <Descriptions.Item label="Giáo viên dạy">{s.teacherName}</Descriptions.Item>
          <Descriptions.Item label="Giáo viên lớp">{s.classTeacherName}</Descriptions.Item>
          {s.note && <Descriptions.Item label="Ghi chú">{s.note}</Descriptions.Item>}
        </Descriptions>
      </Card>
      <Card title="Điểm danh" size="small">
        <AttendanceSheet
          detail={detail}
          save={(items) => sessionsApi.mark(sessionId, items)}
          onSaved={setDetail}
          lockedReason={s.status === 'CANCELLED' ? 'Buổi học đã hủy.' : 'Điểm danh mở khi buổi học bắt đầu.'}
        />
      </Card>
      <CloseSessionForm detail={detail} close={(content) => sessionsApi.close(sessionId, content)} onClosed={reload} />
      <SessionCommentsCard sessionId={sessionId} />
      <Modal
        open={!!action}
        title={action === 'move' ? 'Dời buổi học' : 'Giáo viên dạy thay'}
        okText="Lưu"
        cancelText="Đóng"
        onOk={submit}
        onCancel={() => setAction(undefined)}
      >
        <Form form={form} layout="vertical">
          {action === 'move' ? (
            <>
              <Form.Item name="date" label="Ngày mới" rules={[{ required: true, message: 'Chọn ngày' }]}>
                <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
              </Form.Item>
              <Form.Item name="time" label="Giờ" rules={[{ required: true, message: 'Chọn giờ' }]}>
                <TimePicker.RangePicker format="HH:mm" minuteStep={5} style={{ width: '100%' }} />
              </Form.Item>
              <Form.Item name="roomId" label="Phòng">
                <Select options={(rooms ?? []).map((r) => ({ value: r.id, label: `${r.name} (${r.capacity} chỗ)` }))} />
              </Form.Item>
              <Form.Item name="reason" label="Lý do">
                <Input maxLength={500} />
              </Form.Item>
            </>
          ) : (
            <Form.Item name="teacherId" label="Giáo viên" rules={[{ required: true, message: 'Chọn giáo viên' }]}>
              <Select
                showSearch={{ optionFilterProp: 'label' }}
                options={(teachers?.items ?? [])
                  .filter((t) => t.id !== s.teacherId)
                  .map((t) => ({ value: t.id, label: t.fullName || t.username }))}
              />
            </Form.Item>
          )}
          <Typography.Text type="secondary">Hệ thống kiểm tra trùng lịch giáo viên và phòng.</Typography.Text>
        </Form>
      </Modal>
    </Space>
  );
}
