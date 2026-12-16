import { Alert, App, Button, Card, Form, Input, Modal, Space, Table, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import { useEffect, useState } from 'react';
import { catalogApi, classesApi, teachersApi, type TeacherFilter } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { ClassInfo, Teacher, TeacherInput, TeacherStatus } from '../../api/types';
import { CredentialModal } from '../../components/CredentialModal';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { contactRules } from '../contactRules';
import { TEACHER_STATUS, TEACHER_TYPE, formatSchedule, options, subjectLabel } from '../labels';

/** AD-04: teacher profiles. Creating one also creates the TEACHER account. */
export function TeachersPage() {
  const run = useRunner();
  const [filter, setFilter] = useState<TeacherFilter>({ page: 0, size: 20 });
  const { data, loading, reload } = useAsync(() => teachersApi.list(filter), [filter]);
  const { data: subjects } = useAsync(catalogApi.subjects, []);
  const [editing, setEditing] = useState<Teacher | 'new'>();
  const [stopping, setStopping] = useState<Teacher>();
  const [credential, setCredential] = useState<{ username: string; temporaryPassword: string }>();
  const subjectOptions = (subjects ?? []).map((s) => ({ value: s.id, label: subjectLabel(s) }));

  const columns: ColumnsType<Teacher> = [
    {
      title: 'Giáo viên',
      key: 'name',
      render: (_, t) => (
        <div>
          <Typography.Text strong>{t.fullName || t.username}</Typography.Text>
          <div>
            <Typography.Text type="secondary">{[t.phone, t.email].filter(Boolean).join(' · ')}</Typography.Text>
          </div>
        </div>
      ),
    },
    {
      title: 'Môn dạy',
      key: 'subjects',
      render: (_, t) => t.subjects.map((s) => <Tag key={s.id}>{subjectLabel(s)}</Tag>),
    },
    { title: 'Hình thức', dataIndex: 'type', responsive: ['md'], render: (type: Teacher['type']) => TEACHER_TYPE[type] },
    {
      title: 'Trạng thái',
      key: 'status',
      render: (_, t) => (
        <Space orientation="vertical" size={2}>
          <Tag color={TEACHER_STATUS[t.status].color}>{TEACHER_STATUS[t.status].label}</Tag>
          {t.accountStatus === 'LOCKED' && <Tag color="red">Tài khoản bị khóa</Tag>}
        </Space>
      ),
    },
    {
      title: '',
      key: 'actions',
      render: (_, t) => (
        <Space wrap size={4}>
          <Button size="small" onClick={() => setEditing(t)}>
            Sửa
          </Button>
          {t.status === 'ACTIVE' ? (
            <Button size="small" danger onClick={() => setStopping(t)}>
              Ngừng cộng tác
            </Button>
          ) : (
            <Button size="small" onClick={() => run(() => teachersApi.activate(t.id), 'Đã cho cộng tác lại.', reload)}>
              Cộng tác lại
            </Button>
          )}
        </Space>
      ),
    },
  ];

  return (
    <Card>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }} wrap>
        <Typography.Title level={4} style={{ margin: 0 }}>
          Giáo viên
        </Typography.Title>
        <Button type="primary" onClick={() => setEditing('new')}>
          Thêm giáo viên
        </Button>
      </Space>
      <Space wrap style={{ marginBottom: 16 }}>
        <Input.Search
          enterButton="Tìm kiếm"
          allowClear
          placeholder="Tìm theo tên, SĐT, email"
          onSearch={(q) => setFilter((f) => ({ ...f, q: q || undefined, page: 0 }))}
          style={{ width: 340, maxWidth: '100%' }}
        />
        <Select
          allowClear
          placeholder="Môn dạy"
          options={subjectOptions}
          style={{ width: 160 }}
          onChange={(subjectId?: string) => setFilter((f) => ({ ...f, subjectId, page: 0 }))}
        />
        <Select
          allowClear
          placeholder="Trạng thái"
          options={options(TEACHER_STATUS)}
          style={{ width: 170 }}
          onChange={(status?: TeacherStatus) => setFilter((f) => ({ ...f, status, page: 0 }))}
        />
      </Space>
      <Table
        rowKey="id"
        size="middle"
        loading={loading}
        columns={columns}
        dataSource={data?.items}
        scroll={{ x: true }}
        pagination={{
          current: (data?.page ?? 0) + 1,
          pageSize: data?.size ?? 20,
          total: data?.totalElements ?? 0,
          showSizeChanger: false,
          onChange: (page) => setFilter((f) => ({ ...f, page: page - 1 })),
        }}
      />
      <TeacherModal
        teacher={editing}
        subjectOptions={subjectOptions}
        onClose={() => setEditing(undefined)}
        onSaved={async (created) => {
          setEditing(undefined);
          if (created) setCredential(created);
          await reload();
        }}
      />
      <StopTeacherModal
        teacher={stopping}
        onClose={() => setStopping(undefined)}
        onDone={async () => {
          setStopping(undefined);
          await reload();
        }}
      />
      <CredentialModal credential={credential} onClose={() => setCredential(undefined)} />
    </Card>
  );
}

function TeacherModal({
  teacher,
  subjectOptions,
  onClose,
  onSaved,
}: {
  teacher?: Teacher | 'new';
  subjectOptions: { value: string; label: string }[];
  onClose: () => void;
  onSaved: (created?: { username: string; temporaryPassword: string }) => void;
}) {
  const [form] = Form.useForm<TeacherInput>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const isNew = teacher === 'new';

  useEffect(() => {
    if (!teacher) return;
    setError(undefined);
    form.setFieldsValue(
      teacher === 'new'
        ? { fullName: '', phone: '', email: '', type: 'PART_TIME', subjectIds: [] }
        : {
            fullName: teacher.fullName ?? '',
            phone: teacher.phone ?? '',
            email: teacher.email ?? '',
            type: teacher.type,
            subjectIds: teacher.subjects.map((s) => s.id),
          },
    );
  }, [teacher, form]);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      if (teacher === 'new') {
        const created = await teachersApi.create(values);
        onSaved({ username: created.teacher.username, temporaryPassword: created.temporaryPassword });
      } else if (teacher) {
        await teachersApi.update(teacher.id, values);
        onSaved();
      }
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={!!teacher}
      title={isNew ? 'Thêm giáo viên' : 'Sửa hồ sơ giáo viên'}
      okText="Lưu"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      {isNew && (
        <Alert
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
          title="Hệ thống tạo luôn tài khoản đăng nhập cho giáo viên: tên đăng nhập là số điện thoại (hoặc email nếu không có SĐT)."
        />
      )}
      {!isNew && teacher && (
        <p>
          Tên đăng nhập: <Typography.Text strong>{teacher.username}</Typography.Text> (không đổi được)
        </p>
      )}
      <Form form={form} name="teacher" layout="vertical">
        <Form.Item label="Họ và tên" name="fullName" rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập họ tên' }]}>
          <Input />
        </Form.Item>
        <Form.Item label="Số điện thoại" name="phone" rules={contactRules.phone}>
          <Input inputMode="tel" />
        </Form.Item>
        <Form.Item label="Email" name="email" rules={contactRules.email}>
          <Input inputMode="email" />
        </Form.Item>
        <Form.Item label="Hình thức" name="type" rules={[{ required: true }]}>
          <Select options={options(TEACHER_TYPE)} />
        </Form.Item>
        <Form.Item label="Môn dạy được" name="subjectIds">
          <Select mode="multiple" options={subjectOptions} placeholder="Chọn môn" />
        </Form.Item>
      </Form>
    </Modal>
  );
}

/**
 * Stopping a teacher: every class they still teach must get a replacement in the same step
 * (decision 2026-12-12). The account is locked; the data stays.
 */
function StopTeacherModal({ teacher, onClose, onDone }: { teacher?: Teacher; onClose: () => void; onDone: () => void }) {
  const { message } = App.useApp();
  const [classes, setClasses] = useState<ClassInfo[]>([]);
  const [candidates, setCandidates] = useState<Teacher[]>([]);
  const [replacements, setReplacements] = useState<Record<string, string>>({});
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!teacher) return;
    setError(undefined);
    setReplacements({});
    void (async () => {
      try {
        const [upcoming, active, others] = await Promise.all([
          classesApi.list({ teacherId: teacher.id, status: 'UPCOMING', size: 100 }),
          classesApi.list({ teacherId: teacher.id, status: 'ACTIVE', size: 100 }),
          teachersApi.list({ status: 'ACTIVE', size: 100 }),
        ]);
        setClasses([...active.items, ...upcoming.items]);
        setCandidates(others.items.filter((t) => t.id !== teacher.id));
      } catch (e) {
        setError(errorMessage(e));
      }
    })();
  }, [teacher]);

  const submit = async () => {
    if (!teacher) return;
    setSaving(true);
    setError(undefined);
    try {
      await teachersApi.deactivate(teacher.id, replacements);
      message.success('Đã ngừng cộng tác và khóa tài khoản.');
      onDone();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={!!teacher}
      title={`Ngừng cộng tác: ${teacher?.fullName ?? ''}`}
      okText="Ngừng cộng tác"
      okButtonProps={{ danger: true, disabled: classes.some((c) => !replacements[c.id]) }}
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <p>Tài khoản của giáo viên sẽ bị khóa; hồ sơ và dữ liệu cũ vẫn được giữ.</p>
      {classes.length === 0 ? (
        <Typography.Text type="secondary">Giáo viên không còn lớp nào chưa đóng.</Typography.Text>
      ) : (
        <>
          <p>Chọn giáo viên thay thế cho từng lớp chưa đóng:</p>
          {classes.map((c) => (
            <div key={c.id} style={{ marginBottom: 12 }}>
              <Typography.Text strong>{c.name}</Typography.Text>
              <div>
                <Typography.Text type="secondary">
                  {c.subject.name} · {formatSchedule(c.schedules)}
                </Typography.Text>
              </div>
              <Select
                style={{ width: '100%', marginTop: 4 }}
                placeholder="Giáo viên thay thế"
                value={replacements[c.id]}
                onChange={(id: string) => setReplacements((r) => ({ ...r, [c.id]: id }))}
                options={candidates
                  .filter((t) => t.subjects.some((s) => s.id === c.subject.id))
                  .map((t) => ({ value: t.id, label: t.fullName || t.username }))}
              />
            </div>
          ))}
        </>
      )}
    </Modal>
  );
}
