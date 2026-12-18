import { Alert, App, Button, Card, Checkbox, Col, DatePicker, Form, Modal, Row, Space, Table, Tag, TimePicker, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { catalogApi, registrationsApi, teacherPortalApi, teachersApi } from '../api/endpoints';
import { errorMessage } from '../api/errors';
import type { Level, RegistrationStatus, Subject, TeachingRegistration } from '../api/types';
import { Select } from '../components/Select';
import { useAsync, useRunner } from '../hooks/useAsync';
import { ClassModal } from './admin/ClassModal';
import {
  REGISTRATION_STATUS,
  WEEKDAYS,
  formatDate,
  formatRegistrationTime,
  options,
  subjectLabel,
  weekdayName,
} from './labels';

/**
 * How far ahead the date picker lets a teacher register. Only a convenience: the server decides
 * (app.sessions.registration-months-ahead) and refuses a later end date.
 */
const MONTHS_AHEAD = 3;

type Mode = 'admin' | 'teacher';

/**
 * Teaching registrations (beyond the spec, 2026-12-18). A teacher registers when they can teach: level, subject, hours,
 * weekdays (one session a week each) and dates, up to 3 months ahead. The Admin sees everyone's, can register for a
 * teacher, and opens a class from a registration.
 */
export function RegistrationsPage({ mode }: { mode: Mode }) {
  const api = useMemo(() => registrationsApi(mode), [mode]);
  const { modal } = App.useApp();
  const run = useRunner();
  const [teacherId, setTeacherId] = useState<string>();
  const [status, setStatus] = useState<RegistrationStatus>();
  const { data, loading, reload } = useAsync(() => api.list({ teacherId, status }), [api, teacherId, status]);
  const { data: teachers } = useAsync(
    async () => (mode === 'admin' ? (await teachersApi.list({ status: 'ACTIVE', size: 100 })).items : []),
    [mode],
  );
  const [editing, setEditing] = useState<TeachingRegistration | 'new'>();
  const [opening, setOpening] = useState<TeachingRegistration>();

  const columns: ColumnsType<TeachingRegistration> = [
    ...(mode === 'admin' ? [{ title: 'Giáo viên', dataIndex: 'teacherName', key: 'teacher' }] : []),
    { title: 'Cấp độ', key: 'level', render: (_, r) => r.level.name },
    { title: 'Môn', key: 'subject', render: (_, r) => subjectLabel(r.subject) },
    {
      title: 'Giờ dạy',
      key: 'time',
      render: (_, r) => (
        <>
          {formatRegistrationTime(r)}
          <div>
            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
              {r.weekdays.length} buổi/tuần
            </Typography.Text>
          </div>
        </>
      ),
    },
    { title: 'Từ – đến', key: 'dates', render: (_, r) => `${formatDate(r.startDate)} – ${formatDate(r.endDate)}` },
    {
      title: 'Trạng thái',
      key: 'status',
      render: (_, r) => (
        <Space orientation="vertical" size={0}>
          <Tag color={REGISTRATION_STATUS[r.status].color}>{REGISTRATION_STATUS[r.status].label}</Tag>
          {r.classId &&
            (mode === 'admin' ? (
              <Link to={`/admin/classes/${r.classId}`}>{r.className}</Link>
            ) : (
              <Link to={`/teacher/classes/${r.classId}`}>{r.className}</Link>
            ))}
        </Space>
      ),
    },
    {
      title: '',
      key: 'actions',
      render: (_, r) =>
        r.status !== 'USED' && (
          <Space size={4} wrap>
            {mode === 'admin' && r.status === 'OPEN' && (
              <Button size="small" type="primary" onClick={() => setOpening(r)}>
                Mở lớp
              </Button>
            )}
            <Button size="small" onClick={() => setEditing(r)}>
              Sửa
            </Button>
            <Button
              size="small"
              danger
              onClick={() =>
                modal.confirm({
                  title: 'Xóa đăng ký này?',
                  content: `${r.subject.name} · ${r.level.name} · ${formatRegistrationTime(r)}`,
                  okText: 'Xóa',
                  okButtonProps: { danger: true },
                  cancelText: 'Hủy',
                  onOk: () => run(() => api.remove(r.id), 'Đã xóa đăng ký.', reload),
                })
              }
            >
              Xóa
            </Button>
          </Space>
        ),
    },
  ];

  return (
    <Card
      title="Đăng ký giờ dạy"
      extra={
        <Button type="primary" onClick={() => setEditing('new')}>
          Đăng ký giờ dạy
        </Button>
      }
    >
      <Typography.Paragraph type="secondary">
        Chọn cấp độ, môn, giờ dạy và các thứ trong tuần (mỗi thứ là một buổi mỗi tuần), đăng ký trước tối đa{' '}
        {MONTHS_AHEAD} tháng. {mode === 'admin' ? 'Admin mở lớp từ một đăng ký chưa mở lớp.' : 'Admin sẽ mở lớp từ đăng ký của bạn.'}{' '}
        Đăng ký đã mở lớp thì không sửa hay xóa được.
      </Typography.Paragraph>
      <Space wrap style={{ marginBottom: 16 }}>
        {mode === 'admin' && (
          <Select
            allowClear
            placeholder="Tất cả giáo viên"
            style={{ width: 240 }}
            value={teacherId}
            onChange={setTeacherId}
            options={(teachers ?? []).map((t) => ({ value: t.id, label: t.fullName || t.username }))}
          />
        )}
        <Select
          allowClear
          placeholder="Mọi trạng thái"
          style={{ width: 180 }}
          value={status}
          onChange={setStatus}
          options={options(REGISTRATION_STATUS)}
        />
      </Space>
      <Table rowKey="id" size="middle" loading={loading} columns={columns} dataSource={data} pagination={false} scroll={{ x: true }} />
      <RegistrationModal
        mode={mode}
        registration={editing}
        onClose={() => setEditing(undefined)}
        onSaved={async () => {
          setEditing(undefined);
          await reload();
        }}
      />
      {mode === 'admin' && (
        <ClassModal
          clazz={opening ? 'new' : undefined}
          registrationId={opening?.id}
          onClose={() => setOpening(undefined)}
          onSaved={async () => {
            setOpening(undefined);
            await reload();
          }}
        />
      )}
    </Card>
  );
}

interface Values {
  teacherId?: string;
  levelId: string;
  subjectId: string;
  time: [Dayjs, Dayjs];
  weekdays: number[];
  period: [Dayjs, Dayjs];
}

function RegistrationModal({
  mode,
  registration,
  onClose,
  onSaved,
}: {
  mode: Mode;
  registration?: TeachingRegistration | 'new';
  onClose: () => void;
  onSaved: () => void;
}) {
  const [form] = Form.useForm<Values>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const open = !!registration;
  const api = useMemo(() => registrationsApi(mode), [mode]);

  // Levels, and the subjects each teacher can teach (a teacher: only their own).
  const { data: lists } = useAsync(async () => {
    if (!open) return undefined;
    if (mode === 'teacher') {
      const [levels, me] = await Promise.all([teacherPortalApi.levels(), teacherPortalApi.profile()]);
      return { levels, teachers: [{ id: me.id, name: me.fullName || me.username, subjects: me.subjects }] };
    }
    const [levels, page] = await Promise.all([catalogApi.levels(), teachersApi.list({ status: 'ACTIVE', size: 100 })]);
    return { levels, teachers: page.items.map((t) => ({ id: t.id, name: t.fullName || t.username, subjects: t.subjects })) };
  }, [open, mode]);
  const levels: Level[] = lists?.levels ?? [];
  const teachers = lists?.teachers ?? [];

  const teacherId = Form.useWatch('teacherId', form);
  const levelId = Form.useWatch('levelId', form);
  const weekdays = Form.useWatch('weekdays', form) ?? [];
  const teacher = mode === 'teacher' ? teachers[0] : teachers.find((t) => t.id === teacherId);
  const level = levels.find((l) => l.id === levelId);
  // Subjects the teacher teaches, of the level's school stage (or without one).
  const subjects: Subject[] = (teacher?.subjects ?? []).filter(
    (s) => !level?.grade || !s.grade || s.grade === level.grade,
  );

  useEffect(() => {
    if (!registration) return;
    setError(undefined);
    form.resetFields();
    if (registration !== 'new') {
      form.setFieldsValue({
        teacherId: registration.teacherId,
        levelId: registration.level.id,
        subjectId: registration.subject.id,
        time: [dayjs(registration.startTime, 'HH:mm'), dayjs(registration.endTime, 'HH:mm')],
        weekdays: registration.weekdays,
        period: [dayjs(registration.startDate), dayjs(registration.endDate)],
      });
    }
  }, [registration, form]);

  const onValuesChange = (changed: Partial<Values>) => {
    // A subject that no longer fits the teacher or the level is cleared.
    if ('teacherId' in changed || 'levelId' in changed) {
      const subjectId = form.getFieldValue('subjectId');
      if (subjectId && !subjects.some((s) => s.id === subjectId)) form.setFieldsValue({ subjectId: undefined });
    }
  };

  const today = dayjs().startOf('day');
  const latest = today.add(MONTHS_AHEAD, 'month');

  const submit = async () => {
    const v = await form.validateFields();
    setSaving(true);
    setError(undefined);
    const body = {
      teacherId: mode === 'admin' ? v.teacherId : undefined,
      levelId: v.levelId,
      subjectId: v.subjectId,
      startTime: v.time[0].format('HH:mm'),
      endTime: v.time[1].format('HH:mm'),
      weekdays: v.weekdays,
      startDate: v.period[0].format('YYYY-MM-DD'),
      endDate: v.period[1].format('YYYY-MM-DD'),
    };
    try {
      if (registration === 'new') await api.create(body);
      else if (registration) await api.update(registration.id, body);
      onSaved();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  const ready = mode === 'teacher' || !!teacherId;
  return (
    <Modal
      open={open}
      title={registration === 'new' ? 'Đăng ký giờ dạy' : 'Sửa đăng ký giờ dạy'}
      okText="Lưu"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      width={680}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name="registration" layout="vertical" onValuesChange={onValuesChange}>
        <Row gutter={16} align="top">
          {mode === 'admin' && (
            <Col xs={24}>
              <Form.Item label="Giáo viên" name="teacherId" rules={[{ required: true, message: 'Chọn giáo viên' }]}>
                <Select placeholder="Chọn giáo viên" options={teachers.map((t) => ({ value: t.id, label: t.name }))} />
              </Form.Item>
            </Col>
          )}
          <Col xs={24} sm={12}>
            <Form.Item label="Cấp độ lớp dạy" name="levelId" rules={[{ required: true, message: 'Chọn cấp độ' }]}>
              <Select
                disabled={!ready}
                placeholder={ready ? 'Chọn cấp độ' : 'Chọn giáo viên trước'}
                options={levels.map((l) => ({ value: l.id, label: l.grade ? `${l.name} (${l.grade})` : l.name }))}
              />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item
              label="Môn"
              name="subjectId"
              rules={[{ required: true, message: 'Chọn môn' }]}
              extra="Chỉ các môn giáo viên dạy được, cùng cấp học với cấp độ."
            >
              <Select
                disabled={!levelId}
                placeholder={levelId ? 'Chọn môn' : 'Chọn cấp độ trước'}
                options={subjects.map((s) => ({ value: s.id, label: subjectLabel(s) }))}
              />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item label="Giờ dạy" name="time" rules={[{ required: true, message: 'Chọn giờ bắt đầu – kết thúc' }]}>
              <TimePicker.RangePicker format="HH:mm" minuteStep={5} style={{ width: '100%' }} />
            </Form.Item>
          </Col>
          <Col xs={24} sm={12}>
            <Form.Item
              label="Từ ngày – đến ngày"
              name="period"
              rules={[{ required: true, message: 'Chọn khoảng ngày' }]}
              extra={`Đăng ký trước tối đa ${MONTHS_AHEAD} tháng (đến ${latest.format('DD/MM/YYYY')}).`}
            >
              <DatePicker.RangePicker
                format="DD/MM/YYYY"
                style={{ width: '100%' }}
                disabledDate={(d) => d.isBefore(today) || d.isAfter(latest)}
              />
            </Form.Item>
          </Col>
          <Col xs={24}>
            <Form.Item
              label="Các ngày trong tuần"
              name="weekdays"
              rules={[{ required: true, message: 'Chọn ít nhất một ngày' }]}
              extra={weekdays.length > 0 ? `${weekdays.length} buổi mỗi tuần.` : 'Mỗi ngày được chọn là một buổi học mỗi tuần.'}
            >
              <Checkbox.Group options={WEEKDAYS.map((d) => ({ value: d, label: weekdayName(d) }))} />
            </Form.Item>
          </Col>
        </Row>
      </Form>
    </Modal>
  );
}
