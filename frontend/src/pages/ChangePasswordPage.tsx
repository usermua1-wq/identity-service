import { Alert, App, Button, Card, Form, Input, Typography } from 'antd';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { errorMessage } from '../api/errors';
import { profileApi } from '../api/endpoints';
import { useAuth } from '../auth/AuthContext';
import { homePathForRole } from '../auth/roles';

interface Values {
  currentPassword: string;
  newPassword: string;
  confirm: string;
}

export function ChangePasswordPage() {
  const { user, reloadUser, logout } = useAuth();
  const { message } = App.useApp();
  const navigate = useNavigate();
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);
  const [form] = Form.useForm<Values>();

  const onFinish = async (values: Values) => {
    setSubmitting(true);
    setError(undefined);
    try {
      await profileApi.changePassword(values.currentPassword, values.newPassword);
      message.success('Đã đổi mật khẩu.');
      form.resetFields();
      const me = await reloadUser();
      if (me) navigate(homePathForRole(me.role), { replace: true });
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setSubmitting(false);
    }
  };

  const forced = user?.mustChangePassword;

  return (
    <div style={{ display: 'grid', placeItems: 'center', padding: forced ? 16 : 0, minHeight: forced ? '100vh' : undefined }}>
      <Card style={{ width: '100%', maxWidth: 420 }}>
        <Typography.Title level={4}>Đổi mật khẩu</Typography.Title>
        {forced && (
          <Alert
            type="warning"
            showIcon
            style={{ marginBottom: 16 }}
            title="Đây là lần đăng nhập đầu hoặc mật khẩu vừa được đặt lại. Vui lòng đặt mật khẩu mới để tiếp tục."
          />
        )}
        {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}
        <Form form={form} layout="vertical" onFinish={onFinish} requiredMark={false}>
          <Form.Item
            label="Mật khẩu hiện tại"
            name="currentPassword"
            rules={[{ required: true, message: 'Vui lòng nhập mật khẩu hiện tại' }]}
          >
            <Input.Password autoComplete="current-password" />
          </Form.Item>
          <Form.Item
            label="Mật khẩu mới"
            name="newPassword"
            extra="Tối thiểu 8 ký tự."
            rules={[{ required: true, message: 'Vui lòng nhập mật khẩu mới' }]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Form.Item
            label="Nhập lại mật khẩu mới"
            name="confirm"
            dependencies={['newPassword']}
            rules={[
              { required: true, message: 'Vui lòng nhập lại mật khẩu mới' },
              ({ getFieldValue }) => ({
                validator: (_, value) =>
                  !value || value === getFieldValue('newPassword')
                    ? Promise.resolve()
                    : Promise.reject(new Error('Mật khẩu nhập lại không khớp')),
              }),
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Button type="primary" htmlType="submit" block loading={submitting}>
            Đổi mật khẩu
          </Button>
          {forced && (
            <Button
              block
              type="link"
              style={{ marginTop: 8 }}
              onClick={async () => {
                await logout();
                navigate('/login', { replace: true });
              }}
            >
              Đăng xuất
            </Button>
          )}
        </Form>
      </Card>
    </div>
  );
}
