import { App, Button, Card, Descriptions, Form, Input, Typography } from 'antd';
import { useEffect, useRef, useState } from 'react';
import { errorMessage } from '../api/errors';
import { profileApi } from '../api/endpoints';
import type { ContactInfo } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ROLE_LABELS } from '../auth/roles';
import { contactRules } from './contactRules';

export function ProfilePage() {
  const { user, reloadUser } = useAuth();
  const { message } = App.useApp();
  const [form] = Form.useForm<ContactInfo>();
  const [saving, setSaving] = useState(false);

  // Effects run again when the tab is shown; only a changed user refills the form, so typed text stays.
  const filledFrom = useRef<typeof user>(undefined);
  useEffect(() => {
    if (user && filledFrom.current !== user) {
      filledFrom.current = user;
      form.setFieldsValue({ fullName: user.fullName ?? '', phone: user.phone ?? '', email: user.email ?? '' });
    }
  }, [user, form]);

  if (!user) return null;

  const onFinish = async (values: ContactInfo) => {
    setSaving(true);
    try {
      await profileApi.update(values);
      await reloadUser();
      message.success('Đã lưu hồ sơ.');
    } catch (e) {
      message.error(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Card style={{ maxWidth: 560 }}>
      <Typography.Title level={4}>Hồ sơ cá nhân</Typography.Title>
      <Descriptions column={1} size="small" style={{ marginBottom: 16 }}>
        <Descriptions.Item label="Tên đăng nhập">{user.username}</Descriptions.Item>
        <Descriptions.Item label="Vai trò">{ROLE_LABELS[user.role]}</Descriptions.Item>
      </Descriptions>
      <Form form={form} layout="vertical" onFinish={onFinish}>
        <Form.Item label="Họ và tên" name="fullName">
          <Input />
        </Form.Item>
        <Form.Item label="Số điện thoại" name="phone" rules={contactRules.phone}>
          <Input inputMode="tel" />
        </Form.Item>
        <Form.Item label="Email" name="email" rules={contactRules.email}>
          <Input inputMode="email" />
        </Form.Item>
        <Button type="primary" htmlType="submit" loading={saving}>
          Lưu
        </Button>
      </Form>
    </Card>
  );
}
