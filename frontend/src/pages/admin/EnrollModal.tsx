import { Alert, Checkbox, DatePicker, Form, InputNumber, Modal, Select } from 'antd';
import type { Dayjs } from 'dayjs';
import { useEffect, useState } from 'react';
import { classesApi, enrollmentsApi, studentsApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { DiscountReason } from '../../api/types';
import { DISCOUNT_REASON, formatSchedule, options } from '../labels';

interface Values {
  studentId: string;
  classId: string;
  trial: boolean;
  joinedAt?: Dayjs;
  discountPercent?: number;
  discountReason?: DiscountReason;
}

/**
 * AD-08: enroll a student in a class. Opened from a class (pick the student) or from a student (pick the class).
 * BR-03 (full class, time clash) is checked by the server, which explains the clash.
 */
export function EnrollModal({
  open,
  classId,
  studentId,
  onClose,
  onDone,
}: {
  open: boolean;
  classId?: string;
  studentId?: string;
  onClose: () => void;
  onDone: () => void;
}) {
  const [form] = Form.useForm<Values>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const [studentOptions, setStudentOptions] = useState<{ value: string; label: string }[]>([]);
  const [classOptions, setClassOptions] = useState<{ value: string; label: string }[]>([]);

  const searchStudents = async (q?: string) => {
    const page = await studentsApi.list({ q, status: 'ACTIVE', size: 20 });
    setStudentOptions(page.items.map((s) => ({ value: s.id, label: `${s.code} · ${s.fullName}` })));
  };

  useEffect(() => {
    if (!open) return;
    setError(undefined);
    form.resetFields();
    form.setFieldsValue({ classId, studentId, trial: false });
    void (async () => {
      try {
        if (!studentId) await searchStudents();
        if (!classId) {
          const [active, upcoming] = await Promise.all([
            classesApi.list({ status: 'ACTIVE', size: 100 }),
            classesApi.list({ status: 'UPCOMING', size: 100 }),
          ]);
          setClassOptions(
            [...active.items, ...upcoming.items].map((c) => ({
              value: c.id,
              label: `${c.name} · ${formatSchedule(c.schedules)} (${c.enrolledCount}/${c.maxStudents})`,
            })),
          );
        }
      } catch (e) {
        setError(errorMessage(e));
      }
    })();
  }, [open, classId, studentId, form]);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      await enrollmentsApi.enroll({
        studentId: values.studentId,
        classId: values.classId,
        trial: values.trial,
        joinedAt: values.joinedAt?.format('YYYY-MM-DD'),
        discountPercent: values.discountPercent ?? 0,
        discountReason: values.discountReason,
      });
      onDone();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={open}
      title="Ghi danh"
      okText="Ghi danh"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name="enroll" layout="vertical">
        <Form.Item name="studentId" label="Học sinh" hidden={!!studentId} rules={[{ required: true, message: 'Chọn học sinh' }]}>
          <Select
            showSearch={{ filterOption: false, onSearch: (q) => void searchStudents(q || undefined) }}
            options={studentOptions}
            placeholder="Tìm theo tên, mã, SĐT phụ huynh"
          />
        </Form.Item>
        <Form.Item name="classId" label="Lớp" hidden={!!classId} rules={[{ required: true, message: 'Chọn lớp' }]}>
          <Select showSearch={{ optionFilterProp: 'label' }} options={classOptions} />
        </Form.Item>
        <Form.Item name="trial" valuePropName="checked">
          <Checkbox>Học thử</Checkbox>
        </Form.Item>
        <Form.Item name="joinedAt" label="Ngày vào lớp" extra="Bỏ trống: hôm nay.">
          <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="discountPercent" label="Giảm học phí (%)">
          <InputNumber min={0} max={100} style={{ width: '100%' }} placeholder="0" />
        </Form.Item>
        <Form.Item name="discountReason" label="Lý do giảm">
          <Select allowClear options={options(DISCOUNT_REASON)} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
