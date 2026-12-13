import { DatePicker, Form, Modal, Switch, TimePicker, Typography } from 'antd';
import { Select } from '../../components/Select';
import dayjs from 'dayjs';
import { catalogApi, sessionsApi, teachersApi } from '../../api/endpoints';
import type { ClassInfo } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { ISO_DATE } from '../labels';

/** AD-06: an extra (makeup) session for a class, for everyone or only for students assigned to it later. */
export function MakeupSessionModal({ clazz, onClose }: { clazz: ClassInfo; onClose: () => void }) {
  const run = useRunner();
  const [form] = Form.useForm();
  const { data: rooms } = useAsync(catalogApi.rooms, []);
  const { data: teachers } = useAsync(() => teachersApi.list({ status: 'ACTIVE', size: 200 }), []);
  return (
    <Modal
      open
      title={`Thêm buổi bù cho ${clazz.name}`}
      okText="Tạo buổi"
      cancelText="Đóng"
      onCancel={onClose}
      onOk={async () => {
        const v = await form.validateFields();
        await run(
          () =>
            sessionsApi.createMakeup(clazz.id, {
              date: (v.date as dayjs.Dayjs).format(ISO_DATE),
              startTime: (v.time[0] as dayjs.Dayjs).format('HH:mm'),
              endTime: (v.time[1] as dayjs.Dayjs).format('HH:mm'),
              roomId: v.roomId,
              teacherId: v.teacherId,
              wholeClass: v.wholeClass,
            }),
          'Đã tạo buổi bù',
          onClose,
        );
      }}
    >
      <Form form={form} layout="vertical" initialValues={{ roomId: clazz.room.id, teacherId: clazz.teacher.id, wholeClass: true }}>
        <Form.Item name="date" label="Ngày" rules={[{ required: true, message: 'Chọn ngày' }]}>
          <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="time" label="Giờ" rules={[{ required: true, message: 'Chọn giờ' }]}>
          <TimePicker.RangePicker format="HH:mm" minuteStep={5} style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="roomId" label="Phòng">
          <Select options={(rooms ?? []).map((r) => ({ value: r.id, label: `${r.name} (${r.capacity} chỗ)` }))} />
        </Form.Item>
        <Form.Item name="teacherId" label="Giáo viên">
          <Select
            showSearch={{ optionFilterProp: 'label' }}
            options={(teachers?.items ?? []).map((t) => ({ value: t.id, label: t.fullName || t.username }))}
          />
        </Form.Item>
        <Form.Item name="wholeClass" label="Cả lớp học buổi này" valuePropName="checked">
          <Switch />
        </Form.Item>
        <Typography.Text type="secondary">
          Tắt "cả lớp" nếu buổi chỉ dành cho học sinh được xếp bù (ở trang Báo nghỉ & học bù).
        </Typography.Text>
      </Form>
    </Modal>
  );
}
