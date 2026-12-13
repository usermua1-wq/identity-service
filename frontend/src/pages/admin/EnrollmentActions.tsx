import { Alert, App, Button, DatePicker, Form, InputNumber, Modal, Space } from 'antd';
import { Select } from '../../components/Select';
import type { Dayjs } from 'dayjs';
import { useEffect, useState } from 'react';
import { classesApi, enrollmentsApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { DiscountReason, Enrollment } from '../../api/types';
import { useRunner } from '../../hooks/useAsync';
import { DISCOUNT_REASON, formatSchedule, options } from '../labels';

/** AD-08 buttons for one enrollment: trial → active, hold, resume, transfer, leave, discount. */
export function EnrollmentActions({ enrollment, onChanged }: { enrollment: Enrollment; onChanged: () => void }) {
  const { modal } = App.useApp();
  const run = useRunner();
  const [dialog, setDialog] = useState<'transfer' | 'leave' | 'discount'>();
  if (enrollment.status === 'LEFT') return null;

  return (
    <Space wrap size={4}>
      {enrollment.status === 'TRIAL' && (
        <Button size="small" onClick={() => run(() => enrollmentsApi.activate(enrollment.id), 'Đã chuyển sang học chính thức.', onChanged)}>
          Học chính thức
        </Button>
      )}
      {(enrollment.status === 'TRIAL' || enrollment.status === 'ACTIVE') && (
        <Button
          size="small"
          onClick={() =>
            modal.confirm({
              title: `Bảo lưu cho ${enrollment.studentName}?`,
              content: 'Học sinh tạm nghỉ và nhả chỗ trong lớp. Khi quay lại học, lớp phải còn chỗ.',
              okText: 'Bảo lưu',
              cancelText: 'Hủy',
              onOk: () => run(() => enrollmentsApi.hold(enrollment.id), 'Đã bảo lưu.', onChanged),
            })
          }
        >
          Bảo lưu
        </Button>
      )}
      {enrollment.status === 'ON_HOLD' && (
        <Button size="small" onClick={() => run(() => enrollmentsApi.resume(enrollment.id), 'Đã cho học lại.', onChanged)}>
          Học lại
        </Button>
      )}
      <Button size="small" onClick={() => setDialog('transfer')}>
        Chuyển lớp
      </Button>
      <Button size="small" onClick={() => setDialog('discount')}>
        Giảm phí
      </Button>
      <Button size="small" danger onClick={() => setDialog('leave')}>
        Cho nghỉ
      </Button>
      <EnrollmentDialog
        kind={dialog}
        enrollment={enrollment}
        onClose={() => setDialog(undefined)}
        onDone={() => {
          setDialog(undefined);
          onChanged();
        }}
      />
    </Space>
  );
}

function EnrollmentDialog({
  kind,
  enrollment,
  onClose,
  onDone,
}: {
  kind?: 'transfer' | 'leave' | 'discount';
  enrollment: Enrollment;
  onClose: () => void;
  onDone: () => void;
}) {
  const { message } = App.useApp();
  const [form] = Form.useForm<{ toClassId?: string; date?: Dayjs; discountPercent?: number; discountReason?: DiscountReason }>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const [classOptions, setClassOptions] = useState<{ value: string; label: string }[]>([]);

  useEffect(() => {
    if (!kind) return;
    setError(undefined);
    form.resetFields();
    form.setFieldsValue({ discountPercent: enrollment.discountPercent, discountReason: enrollment.discountReason ?? undefined });
    if (kind === 'transfer') {
      void Promise.all([classesApi.list({ status: 'ACTIVE', size: 100 }), classesApi.list({ status: 'UPCOMING', size: 100 })])
        .then(([a, b]) =>
          setClassOptions(
            [...a.items, ...b.items]
              .filter((c) => c.id !== enrollment.classId)
              .map((c) => ({ value: c.id, label: `${c.name} · ${formatSchedule(c.schedules)} (${c.enrolledCount}/${c.maxStudents})` })),
          ),
        )
        .catch((e) => setError(errorMessage(e)));
    }
  }, [kind, enrollment, form]);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      const date = values.date?.format('YYYY-MM-DD');
      if (kind === 'transfer') await enrollmentsApi.transfer(enrollment.id, values.toClassId!, date);
      if (kind === 'leave') await enrollmentsApi.leave(enrollment.id, date);
      if (kind === 'discount') await enrollmentsApi.discount(enrollment.id, values.discountPercent ?? 0, values.discountReason);
      message.success('Đã lưu.');
      onDone();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  const titles = { transfer: 'Chuyển lớp', leave: 'Cho nghỉ học', discount: 'Giảm học phí' };
  return (
    <Modal
      open={!!kind}
      title={kind ? `${titles[kind]}: ${enrollment.studentName} – ${enrollment.className}` : ''}
      okText="Lưu"
      okButtonProps={{ danger: kind === 'leave' }}
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      {kind === 'transfer' && (
        <Alert
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
          title="Ghi danh ở lớp cũ được kết thúc (giữ lại trong lịch sử) và học sinh vào lớp mới từ ngày chuyển."
        />
      )}
      <Form form={form} name="enrollmentAction" layout="vertical">
        {kind === 'transfer' && (
          <Form.Item name="toClassId" label="Lớp mới" rules={[{ required: true, message: 'Chọn lớp' }]}>
            <Select showSearch={{ optionFilterProp: 'label' }} options={classOptions} />
          </Form.Item>
        )}
        {(kind === 'transfer' || kind === 'leave') && (
          <Form.Item name="date" label={kind === 'transfer' ? 'Ngày chuyển' : 'Ngày nghỉ'} extra="Bỏ trống: hôm nay.">
            <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
          </Form.Item>
        )}
        {kind === 'discount' && (
          <>
            <Form.Item name="discountPercent" label="Giảm học phí (%)" rules={[{ required: true, message: 'Nhập mức giảm' }]}>
            <InputNumber min={0} max={100} style={{ width: '100%' }} />
          </Form.Item>
            <Form.Item name="discountReason" label="Lý do giảm">
              <Select allowClear options={options(DISCOUNT_REASON)} />
            </Form.Item>
          </>
        )}
      </Form>
    </Modal>
  );
}
