import { Alert, Checkbox, DatePicker, Form, InputNumber, Modal } from 'antd';
import { Select } from '../../components/Select';
import type { Dayjs } from 'dayjs';
import { useEffect, useState } from 'react';
import { classesApi, enrollmentsApi, studentsApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { DiscountReason } from '../../api/types';
import { DISCOUNT_REASON, formatSchedule, options } from '../labels';

interface Values {
  studentIds: string[];
  classId: string;
  trial: boolean;
  joinedAt?: Dayjs;
  discountPercent?: number;
  discountReason?: DiscountReason;
}

type Option = { value: string; label: string };

/**
 * AD-08: enroll students in a class. Opened from a class (pick one or more students) or from a student (pick the class).
 * Several students are enrolled one by one, so BR-03 (full class, time clash) is checked by the server for each;
 * those that fail are listed with the server's reason and stay selected, the rest are enrolled.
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
  const [failures, setFailures] = useState<{ label: string; message: string }[]>([]);
  const [enrolledCount, setEnrolledCount] = useState(0);
  const [saving, setSaving] = useState(false);
  const [studentOptions, setStudentOptions] = useState<Option[]>([]);
  // Labels of every student seen, so chosen ones keep their name when a new search replaces the options.
  const [studentLabels, setStudentLabels] = useState<Record<string, string>>({});
  const [classOptions, setClassOptions] = useState<Option[]>([]);
  const selectedIds = Form.useWatch('studentIds', form) ?? [];

  const searchStudents = async (q?: string) => {
    const page = await studentsApi.list({ q, status: 'ACTIVE', size: 20 });
    const found = page.items.map((s) => ({ value: s.id, label: `${s.code} · ${s.fullName}` }));
    setStudentOptions(found);
    setStudentLabels((labels) => ({ ...labels, ...Object.fromEntries(found.map((o) => [o.value, o.label])) }));
  };

  useEffect(() => {
    if (!open) return;
    setError(undefined);
    setFailures([]);
    setEnrolledCount(0);
    form.resetFields();
    form.setFieldsValue({ classId, studentIds: studentId ? [studentId] : [], trial: false });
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

  // Chosen students missing from the current search still need an option, or the tag would show a raw id.
  const shownOptions = [
    ...studentOptions,
    ...selectedIds
      .filter((id) => !studentOptions.some((o) => o.value === id))
      .map((id) => ({ value: id, label: studentLabels[id] ?? id })),
  ];

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    const failed: { id: string; label: string; message: string }[] = [];
    let enrolled = 0;
    for (const id of values.studentIds) {
      try {
        await enrollmentsApi.enroll({
          studentId: id,
          classId: values.classId,
          trial: values.trial,
          joinedAt: values.joinedAt?.format('YYYY-MM-DD'),
          discountPercent: values.discountPercent ?? 0,
          discountReason: values.discountReason,
        });
        enrolled++;
      } catch (e) {
        failed.push({ id, label: studentLabels[id] ?? '', message: errorMessage(e) });
      }
    }
    setSaving(false);
    const total = enrolledCount + enrolled;
    setEnrolledCount(total);
    if (failed.length === 0) {
      onDone();
      return;
    }
    if (studentId) {
      // Opened from a student: a single enrollment, shown as before.
      setError(failed[0].message);
      return;
    }
    setFailures(failed);
    form.setFieldValue(
      'studentIds',
      failed.map((f) => f.id),
    );
  };

  return (
    <Modal
      open={open}
      title="Ghi danh"
      okText="Ghi danh"
      cancelText={enrolledCount > 0 ? 'Đóng' : 'Hủy'}
      confirmLoading={saving}
      onOk={submit}
      // Some students may already be enrolled after a partly failed attempt: the page must reload then.
      onCancel={enrolledCount > 0 ? onDone : onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      {failures.length > 0 && (
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
          title={`Đã ghi danh ${enrolledCount} học sinh. ${failures.length} học sinh chưa ghi danh được:`}
          description={
            <ul style={{ margin: 0, paddingLeft: 20 }}>
              {failures.map((f) => (
                <li key={f.label + f.message}>
                  <b>{f.label}</b>: {f.message}
                </li>
              ))}
            </ul>
          }
        />
      )}
      <Form form={form} name="enroll" layout="vertical">
        <Form.Item
          name="studentIds"
          label="Học sinh"
          hidden={!!studentId}
          extra={!studentId && 'Chọn được nhiều học sinh.'}
          rules={[{ required: true, type: 'array', min: 1, message: 'Chọn học sinh' }]}
        >
          <Select
            mode="multiple"
            showSearch={{ filterOption: false, onSearch: (q) => void searchStudents(q || undefined) }}
            options={shownOptions}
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
        <Form.Item name="discountPercent" label="Giảm học phí (%)" extra={!studentId && 'Áp dụng cho mọi học sinh đã chọn.'}>
          <InputNumber min={0} max={100} style={{ width: '100%' }} placeholder="0" />
        </Form.Item>
        <Form.Item name="discountReason" label="Lý do giảm">
          <Select allowClear options={options(DISCOUNT_REASON)} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
