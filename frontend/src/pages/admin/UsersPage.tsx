import { Alert, App, Button, Card, Form, Input, Modal, Space, Table, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useCallback, useEffect, useState } from 'react';
import { errorMessage } from '../../api/errors';
import { usersApi, type UserFilter } from '../../api/endpoints';
import type { ContactInfo, Page, Role, User, UserCredential, UserStatus } from '../../api/types';
import { useAuth } from '../../auth/AuthContext';
import { ROLE_LABELS } from '../../auth/roles';
import { contactRules } from '../contactRules';

const ROLE_OPTIONS = (Object.keys(ROLE_LABELS) as Role[]).map((role) => ({ value: role, label: ROLE_LABELS[role] }));
const STATUS_OPTIONS: { value: UserStatus; label: string }[] = [
  { value: 'ACTIVE', label: 'Đang hoạt động' },
  { value: 'LOCKED', label: 'Đã khóa' },
];

function formatTime(value?: string | null) {
  return value ? dayjs(value).format('HH:mm DD/MM/YYYY') : '—';
}

function statusTag(user: User) {
  if (user.status === 'LOCKED') return <Tag color="red">Đã khóa</Tag>;
  if (user.lockedUntil && dayjs(user.lockedUntil).isAfter(dayjs())) {
    return <Tag color="orange">Khóa tạm đến {formatTime(user.lockedUntil)}</Tag>;
  }
  return <Tag color="green">Hoạt động</Tag>;
}

/** AD-01: create accounts, edit contact details, lock / unlock, reset password. Accounts are never deleted. */
export function UsersPage() {
  const { user: me } = useAuth();
  const { message, modal } = App.useApp();
  const [filter, setFilter] = useState<UserFilter>({ page: 0, size: 20 });
  const [data, setData] = useState<Page<User>>();
  const [loading, setLoading] = useState(false);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<User>();
  const [credential, setCredential] = useState<UserCredential>();

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setData(await usersApi.list(filter));
    } catch (e) {
      message.error(errorMessage(e));
    } finally {
      setLoading(false);
    }
  }, [filter, message]);

  useEffect(() => {
    void load();
  }, [load]);

  const run = async (action: () => Promise<unknown>, success: string) => {
    try {
      await action();
      message.success(success);
      await load();
    } catch (e) {
      message.error(errorMessage(e));
    }
  };

  const confirmResetPassword = (user: User) =>
    modal.confirm({
      title: `Đặt lại mật khẩu cho ${user.username}?`,
      content: 'Hệ thống sẽ tạo mật khẩu tạm. Người dùng phải đổi mật khẩu ở lần đăng nhập tiếp theo.',
      okText: 'Đặt lại',
      cancelText: 'Hủy',
      onOk: async () => {
        try {
          setCredential(await usersApi.resetPassword(user.id));
          await load();
        } catch (e) {
          message.error(errorMessage(e));
        }
      },
    });

  const confirmLock = (user: User) =>
    modal.confirm({
      title: `Khóa tài khoản ${user.username}?`,
      content: 'Người dùng sẽ bị đăng xuất và không thể đăng nhập cho đến khi được mở khóa.',
      okText: 'Khóa',
      okButtonProps: { danger: true },
      cancelText: 'Hủy',
      onOk: () => run(() => usersApi.lock(user.id), 'Đã khóa tài khoản.'),
    });

  const columns: ColumnsType<User> = [
    {
      title: 'Tài khoản',
      key: 'account',
      render: (_, user) => (
        <div>
          <Typography.Text strong>{user.username}</Typography.Text>
          {user.fullName && <div>{user.fullName}</div>}
        </div>
      ),
    },
    { title: 'Vai trò', dataIndex: 'role', render: (role: Role) => ROLE_LABELS[role] },
    {
      title: 'Liên hệ',
      key: 'contact',
      responsive: ['md'],
      render: (_, user) => (
        <div>
          {user.phone && <div>{user.phone}</div>}
          {user.email && <div>{user.email}</div>}
        </div>
      ),
    },
    {
      title: 'Trạng thái',
      key: 'status',
      render: (_, user) => (
        <Space orientation="vertical" size={2}>
          {statusTag(user)}
          {user.mustChangePassword && <Tag>Chưa đổi mật khẩu</Tag>}
        </Space>
      ),
    },
    { title: 'Đăng nhập gần nhất', dataIndex: 'lastLogin', responsive: ['lg'], render: formatTime },
    {
      title: '',
      key: 'actions',
      render: (_, user) => {
        const temporarilyLocked = user.lockedUntil && dayjs(user.lockedUntil).isAfter(dayjs());
        return (
          <Space wrap size={4}>
            <Button size="small" onClick={() => setEditing(user)}>
              Sửa
            </Button>
            {user.status === 'LOCKED' || temporarilyLocked ? (
              <Button size="small" onClick={() => run(() => usersApi.unlock(user.id), 'Đã mở khóa.')}>
                Mở khóa
              </Button>
            ) : (
              user.id !== me?.id && (
                <Button size="small" danger onClick={() => confirmLock(user)}>
                  Khóa
                </Button>
              )
            )}
            <Button size="small" onClick={() => confirmResetPassword(user)}>
              Đặt lại mật khẩu
            </Button>
          </Space>
        );
      },
    },
  ];

  return (
    <Card>
      <Space style={{ width: '100%', justifyContent: 'space-between', marginBottom: 16 }} wrap>
        <Typography.Title level={4} style={{ margin: 0 }}>
          Tài khoản
        </Typography.Title>
        <Button type="primary" onClick={() => setCreating(true)}>
          Tạo tài khoản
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
          placeholder="Vai trò"
          options={ROLE_OPTIONS}
          style={{ width: 180 }}
          onChange={(role?: Role) => setFilter((f) => ({ ...f, role, page: 0 }))}
        />
        <Select
          allowClear
          placeholder="Trạng thái"
          options={STATUS_OPTIONS}
          style={{ width: 160 }}
          onChange={(status?: UserStatus) => setFilter((f) => ({ ...f, status, page: 0 }))}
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

      <CreateUserModal
        open={creating}
        onClose={() => setCreating(false)}
        onCreated={async (created) => {
          setCreating(false);
          setCredential(created);
          await load();
        }}
      />
      <EditUserModal
        user={editing}
        onClose={() => setEditing(undefined)}
        onSaved={async () => {
          setEditing(undefined);
          message.success('Đã lưu.');
          await load();
        }}
      />
      <Modal
        open={!!credential}
        title="Mật khẩu tạm"
        onCancel={() => setCredential(undefined)}
        footer={<Button onClick={() => setCredential(undefined)}>Đã ghi lại</Button>}
      >
        {credential && (
          <>
            <Alert
              type="warning"
              showIcon
              style={{ marginBottom: 16 }}
              title="Mật khẩu này chỉ hiển thị một lần. Hãy gửi cho người dùng; họ sẽ phải đổi mật khẩu khi đăng nhập."
            />
            <p>
              Tên đăng nhập: <Typography.Text strong>{credential.user.username}</Typography.Text>
            </p>
            <p>
              Mật khẩu tạm:{' '}
              <Typography.Text strong code copyable>
                {credential.temporaryPassword}
              </Typography.Text>
            </p>
          </>
        )}
      </Modal>
    </Card>
  );
}

function CreateUserModal({
  open,
  onClose,
  onCreated,
}: {
  open: boolean;
  onClose: () => void;
  onCreated: (credential: UserCredential) => void;
}) {
  const [form] = Form.useForm<ContactInfo & { username: string; role: Role }>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const role = Form.useWatch('role', form);

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      onCreated(await usersApi.create(values));
      form.resetFields();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={open}
      title="Tạo tài khoản"
      okText="Tạo"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={() => {
        setError(undefined);
        onClose();
      }}
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name="createUser" layout="vertical" initialValues={{ role: 'TEACHER' }}>
        <Form.Item label="Vai trò" name="role" rules={[{ required: true, message: 'Vui lòng chọn vai trò' }]}>
          <Select options={ROLE_OPTIONS} />
        </Form.Item>
        <Form.Item
          label="Tên đăng nhập"
          name="username"
          extra={role === 'ADMIN' ? undefined : 'Số điện thoại hoặc email.'}
          rules={[{ required: true, message: 'Vui lòng nhập tên đăng nhập' }]}
        >
          <Input />
        </Form.Item>
        <Form.Item label="Họ và tên" name="fullName">
          <Input />
        </Form.Item>
        <Form.Item label="Số điện thoại" name="phone" rules={contactRules.phone}>
          <Input inputMode="tel" />
        </Form.Item>
        <Form.Item label="Email" name="email" rules={contactRules.email}>
          <Input inputMode="email" />
        </Form.Item>
      </Form>
    </Modal>
  );
}

function EditUserModal({ user, onClose, onSaved }: { user?: User; onClose: () => void; onSaved: () => void }) {
  const [form] = Form.useForm<ContactInfo>();
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (user) {
      form.setFieldsValue({ fullName: user.fullName ?? '', phone: user.phone ?? '', email: user.email ?? '' });
      setError(undefined);
    }
  }, [user, form]);

  const submit = async () => {
    if (!user) return;
    const values = await form.validateFields();
    setSaving(true);
    setError(undefined);
    try {
      await usersApi.update(user.id, values);
      onSaved();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal
      open={!!user}
      title={`Sửa tài khoản ${user?.username ?? ''}`}
      okText="Lưu"
      cancelText="Hủy"
      confirmLoading={saving}
      onOk={submit}
      onCancel={onClose}
      forceRender
    >
      {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
      <Form form={form} name="editUser" layout="vertical">
        <Form.Item label="Họ và tên" name="fullName">
          <Input />
        </Form.Item>
        <Form.Item label="Số điện thoại" name="phone" rules={contactRules.phone}>
          <Input inputMode="tel" />
        </Form.Item>
        <Form.Item label="Email" name="email" rules={contactRules.email}>
          <Input inputMode="email" />
        </Form.Item>
      </Form>
    </Modal>
  );
}
