import { Alert, Button, Col, DatePicker, Form, Input, InputNumber, Modal, Row, Space, TimePicker } from 'antd';
import { Select } from '../../components/Select';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect, useState } from 'react';
import { catalogApi, classesApi, teachersApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { ClassInfo, ClassInput } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { WEEKDAYS, weekdayName, subjectLabel } from '../labels';

interface FormValues {
  name: string;
  subjectId: string;
  levelId: string;
  teacherId: string;
  roomId: string;
  period: [Dayjs, Dayjs];
  maxStudents: number;
  slots: { weekday: number; time: [Dayjs, Dayjs] }[];
}

const DAY_OPTIONS = WEEKDAYS.map((d) => ({ value: d, label: weekdayName(d) }));

function toInput(values: FormValues): ClassInput {
  return {
    name: values.name,
    subjectId: values.subjectId,
    levelId: values.levelId,
    teacherId: values.teacherId,
    roomId: values.roomId,
    startDate: values.period[0].format('YYYY-MM-DD'),
    endDate: values.period[1].format('YYYY-MM-DD'),
    maxStudents: values.maxStudents,
    schedules: values.slots.map((s) => ({
      weekday: s.weekday,
      startTime: s.time[0].format('HH:mm'),
      endTime: s.time[1].format('HH:mm'),
    })),
  };
}

/** AD-05: open or edit a class with its fixed weekly schedule. The server checks BR-04. */
export function ClassModal({
  clazz,
  onClose,
  onSaved,
}: {
  clazz?: ClassInfo | 'new';
  onClose: () => void;
  onSaved: (saved: ClassInfo) => void;
}) {
  const [form] = Form.useForm<FormValues>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const open = !!clazz;
  const { data: lists } = useAsync(
    async () =>
      open
        ? Promise.all([
            catalogApi.subjects(),
            catalogApi.levels(),
            catalogApi.rooms(),
            teachersApi.list({ status: 'ACTIVE', size: 100 }),
          ])
        : undefined,
    [open],
  );
  const [subjects, levels, rooms, teachers] = lists ?? [[], [], [], { items: [] }];
  const subjectId = Form.useWatch('subjectId', form);
  const levelId = Form.useWatch('levelId', form);
  const level = levels.find((l) => l.id === levelId);
  // A level with a school stage (THCS/THPT) only offers subjects of that stage, or subjects without one.
  const subjectsForLevel = subjects.filter(
    (s) =>
      !level?.grade ||
      !s.grade ||
      s.grade === level.grade ||
      // Keep an existing class's subject showing when editing, even if it no longer fits.
      (clazz && clazz !== 'new' && s.id === clazz.subject.id),
  );
  const stageSubjectIds = new Set(subjectsForLevel.map((s) => s.id));

  useEffect(() => {
    if (!clazz) return;
    setError(undefined);
    if (clazz === 'new') {
      form.resetFields();
      form.setFieldsValue({
        maxStudents: 20,
        slots: [2, 4, 6].map((weekday) => ({
          weekday,
          time: [dayjs('18:00', 'HH:mm'), dayjs('19:30', 'HH:mm')] as [Dayjs, Dayjs],
        })),
      });
    } else {
      form.setFieldsValue({
        name: clazz.name,
        subjectId: clazz.subject.id,
        levelId: clazz.level.id,
        teacherId: clazz.teacher.id,
        roomId: clazz.room.id,
        period: [dayjs(clazz.startDate), dayjs(clazz.endDate)],
        maxStudents: clazz.maxStudents,
        slots: clazz.schedules.map((s) => ({
          weekday: s.weekday,
          time: [dayjs(s.startTime, 'HH:mm'), dayjs(s.endTime, 'HH:mm')] as [Dayjs, Dayjs],
        })),
      });
    }
  }, [clazz, form]);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      const body = toInput(values);
      onSaved(clazz === 'new' ? await classesApi.create(body) : await classesApi.update((clazz as ClassInfo).id, body));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  // Teachers who teach the chosen subject; before a subject is chosen, those teaching any subject of the level.
  const teacherOptions = teachers.items
    .filter((t) => t.subjects.some((s) => (subjectId ? s.id === subjectId : stageSubjectIds.has(s.id))))
    .map((t) => ({ value: t.id, label: t.fullName || t.username }));
  // Keep the current teacher selectable when editing, even if no longer in the filtered list.
  if (clazz && clazz !== 'new' && !teacherOptions.some((o) => o.value === clazz.teacher.id)) {
    teacherOptions.push({ value: clazz.teacher.id, label: clazz.teacher.fullName });
  }

  /** Changing the level drops a subject of the other stage; changing the subject drops a teacher who can't teach it. */
  const onValuesChange = (changed: Partial<FormValues>) => {
    if ('levelId' in changed) {
      const next = levels.find((l) => l.id === changed.levelId);
      const subject = subjects.find((s) => s.id === form.getFieldValue('subjectId'));
      if (subject && (!next || (next.grade && subject.grade && subject.grade !== next.grade))) {
        form.setFieldsValue({ subjectId: undefined, teacherId: undefined });
      }
      if (!next) form.setFieldsValue({ teacherId: undefined });
    }
    if ('subjectId' in changed && changed.subjectId) {
      const teacher = teachers.items.find((t) => t.id === form.getFieldValue('teacherId'));
      if (teacher && !teacher.subjects.some((s) => s.id === changed.subjectId)) {
        form.setFieldsValue({ teacherId: undefined });
      }
    }
  };

  return (
    <Modal
      open={open}
      title={clazz === 'new' ? 'Mở lớp' : 'Sửa lớp'}
      okText="Lưu"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      width={640}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name="class" layout="vertical" onValuesChange={onValuesChange}>
        <Form.Item label="Tên lớp" name="name" rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên lớp' }]}>
          <Input placeholder="VD: Toán 9 – Ca tối A" />
        </Form.Item>
        <Row gutter={16} align="top">
          <Col xs={24} sm={12}>
            <Form.Item label="Cấp độ" name="levelId" rules={[{ required: true, message: 'Chọn cấp độ' }]}>
              <Select
                placeholder="Chọn cấp độ trước"
                options={levels.map((l) => ({ value: l.id, label: l.grade ? `${l.name} (${l.grade})` : l.name }))}
              />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item
              label="Môn"
              name="subjectId"
              rules={[{ required: true, message: 'Chọn môn' }]}
              extra={level?.grade ? `Môn ${level.grade}.` : undefined}
            >
              <Select
                disabled={!levelId}
                placeholder={levelId ? 'Chọn môn' : 'Chọn cấp độ trước'}
                options={subjectsForLevel.map((s) => ({ value: s.id, label: subjectLabel(s) }))}
              />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item
              label="Giáo viên"
              name="teacherId"
              extra="Chỉ giáo viên đang cộng tác và dạy được môn này."
              rules={[{ required: true, message: 'Chọn giáo viên' }]}
            >
              <Select
                disabled={!levelId}
                placeholder={levelId ? 'Chọn giáo viên' : 'Chọn cấp độ trước'}
                options={teacherOptions}
              />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item label="Phòng" name="roomId" rules={[{ required: true, message: 'Chọn phòng' }]}>
              <Select options={rooms.map((r) => ({ value: r.id, label: `${r.name} (${r.capacity} chỗ)` }))} />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item label="Ngày bắt đầu – kết thúc" name="period" rules={[{ required: true, message: 'Chọn ngày' }]}>
              <DatePicker.RangePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item label="Sĩ số tối đa" name="maxStudents" rules={[{ required: true, message: 'Nhập sĩ số' }]}>
              <InputNumber min={1} style={{ width: '100%' }} />
            </Form.Item>
          </Col>
        </Row>
        <Form.List
          name="slots"
          rules={[
            {
              validator: async (_, slots) => {
                if (!slots || slots.length === 0) throw new Error('Cần ít nhất một buổi trong tuần');
              },
            },
          ]}
        >
          {(fields, { add, remove }, { errors }) => (
            <>
              <div style={{ marginBottom: 8 }}>Lịch cố định trong tuần</div>
              {fields.map((field) => (
                <Space key={field.key} align="start" wrap style={{ display: 'flex' }}>
                  <Form.Item name={[field.name, 'weekday']} rules={[{ required: true, message: 'Chọn thứ' }]}>
                    <Select options={DAY_OPTIONS} style={{ width: 120 }} placeholder="Thứ" />
                  </Form.Item>
                  <Form.Item name={[field.name, 'time']} rules={[{ required: true, message: 'Chọn giờ' }]}>
                    <TimePicker.RangePicker format="HH:mm" minuteStep={5} />
                  </Form.Item>
                  <Button onClick={() => remove(field.name)}>Xóa</Button>
                </Space>
              ))}
              <Form.ErrorList errors={errors} />
              <Button type="dashed" onClick={() => add({ weekday: undefined })}>
                Thêm buổi
              </Button>
            </>
          )}
        </Form.List>
      </Form>
    </Modal>
  );
}
