import { Alert, App, Button, Card, Descriptions, Form, Input, List, Modal, Space, Table, Tag } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { studentsApi, usersApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { Enrollment, EnrollmentStatus, Student, User } from '../../api/types';
import { CredentialModal } from '../../components/CredentialModal';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { ENROLLMENT_STATUS, STUDENT_STATUS, formatDate } from '../labels';
import { EnrollModal } from './EnrollModal';
import { EnrollmentActions } from './EnrollmentActions';
import { StudentModal } from './StudentModal';
import { StudentLearningCard } from '../learning/AdminLearning';

/** AD-07 / AD-08 / AD-02: a student's profile, enrollments (with history) and family accounts. */
export function StudentDetailPage() {
  const { studentId = '' } = useParams();
  const { data: student, reload: reloadStudent } = useAsync(() => studentsApi.get(studentId), [studentId]);
  const { data: enrollments, loading, reload: reloadEnrollments } = useAsync(
    () => studentsApi.enrollments(studentId),
    [studentId],
  );
  const [editing, setEditing] = useState(false);
  const [enrolling, setEnrolling] = useState(false);

  if (!student) return <Card loading />;

  const columns: ColumnsType<Enrollment> = [
    { title: 'Lớp', key: 'class', render: (_, e) => <Link to={`/admin/classes/${e.classId}`}>{e.className}</Link> },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      render: (s: EnrollmentStatus) => <Tag color={ENROLLMENT_STATUS[s].color}>{ENROLLMENT_STATUS[s].label}</Tag>,
    },
    {
      title: 'Vào – nghỉ',
      key: 'dates',
      render: (_, e) => `${formatDate(e.joinedAt)}${e.leftAt ? ` – ${formatDate(e.leftAt)}` : ''}`,
    },
    { title: 'Giảm phí', dataIndex: 'discountPercent', responsive: ['md'], render: (d: number) => (d ? `${d}%` : '—') },
    { title: '', key: 'actions', render: (_, e) => <EnrollmentActions enrollment={e} onChanged={reloadEnrollments} /> },
  ];

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card
        title={
          <Space wrap>
            {student.code} · {student.fullName}
            <Tag color={STUDENT_STATUS[student.status].color}>{STUDENT_STATUS[student.status].label}</Tag>
          </Space>
        }
        extra={<Button onClick={() => setEditing(true)}>Sửa</Button>}
      >
        <Descriptions column={{ xs: 1, md: 2 }} size="small">
          <Descriptions.Item label="Ngày sinh">{formatDate(student.dob)}</Descriptions.Item>
          <Descriptions.Item label="Trường">
            {student.school}
            {student.schoolGrade ? ` · ${student.schoolGrade}` : ''}
          </Descriptions.Item>
          <Descriptions.Item label="Cấp độ">{student.level?.name ?? '—'}</Descriptions.Item>
          <Descriptions.Item label="Phụ huynh">{student.parentName || '—'}</Descriptions.Item>
          <Descriptions.Item label="SĐT phụ huynh">{student.parentPhone || '—'}</Descriptions.Item>
          <Descriptions.Item label="Ghi chú">{student.note || '—'}</Descriptions.Item>
        </Descriptions>
      </Card>
      <Card
        title="Ghi danh"
        extra={
          student.status === 'ACTIVE' && (
            <Button type="primary" onClick={() => setEnrolling(true)}>
              Ghi danh vào lớp
            </Button>
          )
        }
      >
        <Table rowKey="id" size="middle" loading={loading} columns={columns} dataSource={enrollments} pagination={false} scroll={{ x: true }} />
      </Card>
      <FamilyAccounts student={student} />
      <StudentLearningCard studentId={student.id} />
      <StudentModal
        student={editing ? student : undefined}
        onClose={() => setEditing(false)}
        onSaved={async () => {
          setEditing(false);
          await reloadStudent();
        }}
      />
      <EnrollModal
        open={enrolling}
        studentId={student.id}
        onClose={() => setEnrolling(false)}
        onDone={async () => {
          setEnrolling(false);
          await reloadEnrollments();
        }}
      />
    </Space>
  );
}

/** AD-02: link 1..n students to one FAMILY account; suggest the account that already uses the parent phone. */
function FamilyAccounts({ student }: { student: Student }) {
  const { modal } = App.useApp();
  const run = useRunner();
  const { data: accounts, reload } = useAsync(() => studentsApi.accounts(student.id), [student.id]);
  const { data: suggestions, reload: reloadSuggestions } = useAsync(
    () => studentsApi.accountSuggestions(student.id),
    [student.id, student.parentPhone],
  );
  const [linking, setLinking] = useState(false);
  const [creating, setCreating] = useState(false);
  const [credential, setCredential] = useState<{ username: string; temporaryPassword: string }>();
  const refresh = async () => {
    await Promise.all([reload(), reloadSuggestions()]);
  };

  return (
    <Card
      title="Tài khoản gia đình"
      extra={
        <Space wrap>
          <Button onClick={() => setLinking(true)}>Gắn tài khoản có sẵn</Button>
          <Button onClick={() => setCreating(true)}>Tạo tài khoản mới</Button>
        </Space>
      }
    >
      {(suggestions ?? []).length > 0 && (
        <Alert
          type="info"
          showIcon
          style={{ marginBottom: 16 }}
          title="Đã có tài khoản gia đình dùng SĐT phụ huynh này (có thể của anh chị em). Nên gắn tài khoản đó thay vì tạo mới:"
          description={
            <Space wrap>
              {suggestions!.map((u) => (
                <Button
                  key={u.id}
                  size="small"
                  type="primary"
                  onClick={() => run(() => studentsApi.linkAccount(student.id, u.id), 'Đã gắn tài khoản.', refresh)}
                >
                  Gắn {u.username}
                  {u.fullName ? ` (${u.fullName})` : ''}
                </Button>
              ))}
            </Space>
          }
        />
      )}
      <List
        dataSource={accounts ?? []}
        locale={{ emptyText: 'Chưa gắn tài khoản nào' }}
        renderItem={(u: User) => (
          <List.Item
            actions={[
              <Button
                key="unlink"
                size="small"
                danger
                onClick={() =>
                  modal.confirm({
                    title: `Bỏ gắn ${u.username}?`,
                    content: 'Tài khoản này sẽ không xem được học sinh nữa. Tài khoản vẫn được giữ.',
                    okText: 'Bỏ gắn',
                    okButtonProps: { danger: true },
                    cancelText: 'Hủy',
                    onOk: () => run(() => studentsApi.unlinkAccount(student.id, u.id), 'Đã bỏ gắn.', refresh),
                  })
                }
              >
                Bỏ gắn
              </Button>,
            ]}
          >
            <List.Item.Meta
              title={u.username}
              description={[u.fullName, u.status === 'LOCKED' ? 'Đã khóa' : undefined].filter(Boolean).join(' · ')}
            />
          </List.Item>
        )}
      />
      <LinkAccountModal
        open={linking}
        studentId={student.id}
        onClose={() => setLinking(false)}
        onDone={async () => {
          setLinking(false);
          await refresh();
        }}
      />
      <NewAccountModal
        open={creating}
        student={student}
        onClose={() => setCreating(false)}
        onDone={async (created) => {
          setCreating(false);
          setCredential(created);
          await refresh();
        }}
      />
      <CredentialModal credential={credential} onClose={() => setCredential(undefined)} />
    </Card>
  );
}

function LinkAccountModal({
  open,
  studentId,
  onClose,
  onDone,
}: {
  open: boolean;
  studentId: string;
  onClose: () => void;
  onDone: () => void;
}) {
  const [userId, setUserId] = useState<string>();
  const [choices, setChoices] = useState<{ value: string; label: string }[]>([]);
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);

  const search = async (q?: string) => {
    try {
      const page = await usersApi.list({ role: 'FAMILY', q, size: 20 });
      setChoices(page.items.map((u) => ({ value: u.id, label: `${u.username}${u.fullName ? ` · ${u.fullName}` : ''}` })));
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  useEffect(() => {
    if (open) {
      setUserId(undefined);
      setError(undefined);
      void search();
    }
  }, [open]);

  const submit = async () => {
    if (!userId) return;
    setSaving(true);
    setError(undefined);
    try {
      await studentsApi.linkAccount(studentId, userId);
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
      title="Gắn tài khoản gia đình có sẵn"
      okText="Gắn"
      okButtonProps={{ disabled: !userId }}
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Select
        style={{ width: '100%' }}
        value={userId}
        onChange={setUserId}
        options={choices}
        placeholder="Tìm theo SĐT, email, tên"
        showSearch={{ filterOption: false, onSearch: (q) => void search(q || undefined) }}
      />
    </Modal>
  );
}

function NewAccountModal({
  open,
  student,
  onClose,
  onDone,
}: {
  open: boolean;
  student: Student;
  onClose: () => void;
  onDone: (created: { username: string; temporaryPassword: string }) => void;
}) {
  const [form] = Form.useForm<{ username?: string; fullName?: string }>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (open) {
      setError(undefined);
      form.setFieldsValue({ username: student.parentPhone ?? '', fullName: student.parentName ?? '' });
    }
  }, [open, student, form]);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      const created = await studentsApi.createAccount(student.id, values);
      onDone({ username: created.user.username, temporaryPassword: created.temporaryPassword });
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={open}
      title="Tạo tài khoản gia đình"
      okText="Tạo và gắn"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name="familyAccount" layout="vertical">
        <Form.Item
          label="Tên đăng nhập"
          name="username"
          extra="Số điện thoại hoặc email; mặc định là SĐT phụ huynh."
          rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên đăng nhập' }]}
        >
          <Input />
        </Form.Item>
        <Form.Item label="Họ tên" name="fullName">
          <Input />
        </Form.Item>
      </Form>
    </Modal>
  );
}
