import { Alert, Col, Descriptions, Form, Input, InputNumber, Modal, Row } from 'antd';
import { useEffect, useState } from 'react';
import { catalogApi, classesApi, registrationsApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { ClassInfo, TeachingRegistration } from '../../api/types';
import { Select } from '../../components/Select';
import { useAsync } from '../../hooks/useAsync';
import { formatDate, formatRegistrationTime, formatSchedule, subjectLabel } from '../labels';

interface FormValues {
  registrationId: string;
  name: string;
  roomId: string;
  maxStudents: number;
}

/**
 * AD-05: open or edit a class. Since 2026-12-18 a class is opened from a teacher's teaching registration, which gives
 * its teacher, subject, level, dates and weekly schedule; the Admin adds the name, the room and the size. Editing
 * changes only those three. The server checks the room and teacher are free (BR-04).
 */
export function ClassModal({
  clazz,
  registrationId,
  onClose,
  onSaved,
}: {
  clazz?: ClassInfo | 'new';
  /** Opening from a chosen registration (the registrations screen). */
  registrationId?: string;
  onClose: () => void;
  onSaved: (saved: ClassInfo) => void;
}) {
  const [form] = Form.useForm<FormValues>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const open = !!clazz;
  const creating = clazz === 'new';
  const { data: lists } = useAsync(
    async () =>
      open
        ? Promise.all([catalogApi.rooms(), creating ? registrationsApi('admin').list({ status: 'OPEN' }) : []])
        : undefined,
    [open, creating],
  );
  const rooms = lists?.[0] ?? [];
  const registrations: TeachingRegistration[] = lists?.[1] ?? [];
  const chosenId = Form.useWatch('registrationId', form);
  const chosen = registrations.find((r) => r.id === chosenId);

  useEffect(() => {
    if (!clazz) return;
    setError(undefined);
    form.resetFields();
    if (clazz === 'new') {
      form.setFieldsValue({ maxStudents: 20, registrationId });
    } else {
      form.setFieldsValue({ name: clazz.name, roomId: clazz.room.id, maxStudents: clazz.maxStudents });
    }
  }, [clazz, registrationId, form]);

  // Suggest a name from the registration, e.g. "Toán · Lớp 9 · T2, T4 17:30–19:00", while the name is untouched.
  useEffect(() => {
    if (chosen && !form.isFieldTouched('name')) {
      form.setFieldsValue({ name: `${chosen.subject.name} · ${chosen.level.name} · ${formatRegistrationTime(chosen)}` });
    }
  }, [chosen, form]);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      onSaved(
        creating
          ? await classesApi.create({
              name: values.name,
              registrationId: values.registrationId,
              roomId: values.roomId,
              maxStudents: values.maxStudents,
            })
          : await classesApi.update((clazz as ClassInfo).id, {
              name: values.name,
              roomId: values.roomId,
              maxStudents: values.maxStudents,
            }),
      );
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  const registrationLabel = (r: TeachingRegistration) =>
    `${r.teacherName} · ${subjectLabel(r.subject)} · ${r.level.name} · ${formatRegistrationTime(r)} · ${formatDate(r.startDate)}–${formatDate(r.endDate)}`;

  return (
    <Modal
      open={open}
      title={creating ? 'Mở lớp' : 'Sửa lớp'}
      okText="Lưu"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      width={720}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name="class" layout="vertical">
        {creating && (
          <Form.Item
            label="Đăng ký giờ dạy"
            name="registrationId"
            rules={[{ required: true, message: 'Chọn một đăng ký giờ dạy' }]}
            extra={
              registrations.length === 0
                ? 'Chưa có đăng ký nào chưa mở lớp. Giáo viên đăng ký ở mục "Đăng ký giờ dạy".'
                : 'Giáo viên, môn, cấp độ, giờ học và ngày học lấy từ đăng ký này.'
            }
          >
            <Select
              placeholder="Chọn đăng ký của giáo viên"
              options={registrations.map((r) => ({ value: r.id, label: registrationLabel(r) }))}
            />
          </Form.Item>
        )}
        {creating && chosen && <RegistrationInfo registration={chosen} />}
        {!creating && clazz && (
          <Descriptions size="small" column={{ xs: 1, sm: 2 }} style={{ marginBottom: 16 }}>
            <Descriptions.Item label="Giáo viên">{clazz.teacher.fullName}</Descriptions.Item>
            <Descriptions.Item label="Môn">{subjectLabel(clazz.subject)}</Descriptions.Item>
            <Descriptions.Item label="Cấp độ">{clazz.level.name}</Descriptions.Item>
            <Descriptions.Item label="Lịch học">{formatSchedule(clazz.schedules)}</Descriptions.Item>
            <Descriptions.Item label="Từ – đến">
              {formatDate(clazz.startDate)} – {formatDate(clazz.endDate)}
            </Descriptions.Item>
          </Descriptions>
        )}
        <Form.Item label="Tên lớp" name="name" rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên lớp' }]}>
          <Input placeholder="VD: Toán 9 – Ca tối A" />
        </Form.Item>
        <Row gutter={16} align="top">
          <Col xs={24} sm={12}>
            <Form.Item label="Phòng" name="roomId" rules={[{ required: true, message: 'Chọn phòng' }]}>
              <Select options={rooms.map((r) => ({ value: r.id, label: `${r.name} (${r.capacity} chỗ)` }))} />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item label="Sĩ số tối đa" name="maxStudents" rules={[{ required: true, message: 'Nhập sĩ số' }]}>
              <InputNumber min={1} style={{ width: '100%' }} />
            </Form.Item>
          </Col>
        </Row>
      </Form>
    </Modal>
  );
}

function RegistrationInfo({ registration: r }: { registration: TeachingRegistration }) {
  return (
    <Descriptions size="small" column={{ xs: 1, sm: 2 }} style={{ marginBottom: 16 }}>
      <Descriptions.Item label="Giáo viên">{r.teacherName}</Descriptions.Item>
      <Descriptions.Item label="Môn">{subjectLabel(r.subject)}</Descriptions.Item>
      <Descriptions.Item label="Cấp độ">{r.level.name}</Descriptions.Item>
      <Descriptions.Item label="Giờ học">
        {formatRegistrationTime(r)} ({r.weekdays.length} buổi/tuần)
      </Descriptions.Item>
      <Descriptions.Item label="Từ – đến">
        {formatDate(r.startDate)} – {formatDate(r.endDate)}
      </Descriptions.Item>
    </Descriptions>
  );
}
