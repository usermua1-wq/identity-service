import { Button, Card, Empty, List, Pagination, Space, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { notificationsApi } from '../api/endpoints';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { useAsync, useRunner } from '../hooks/useAsync';
import { NOTIFICATION_TYPE } from './labels';

/** PH-11: the user's own alerts, newest first. Opening the page doesn't mark them read; tapping one does. */
export function NotificationsPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const run = useRunner();
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useAsync(() => notificationsApi.list(page, 20), [page]);

  return (
    <Card
      title="Thông báo"
      extra={
        <Button size="small" onClick={() => run(notificationsApi.markAllRead, 'Đã đánh dấu tất cả là đã đọc', reload)}>
          Đánh dấu đã đọc hết
        </Button>
      }
    >
      {!loading && (data?.items ?? []).length === 0 ? (
        <Empty description="Chưa có thông báo" />
      ) : (
        <List
          loading={loading}
          dataSource={data?.items ?? []}
          renderItem={(n) => (
            <List.Item
              onClick={async () => {
                if (!n.readAt) {
                  await notificationsApi.markRead(n.id).catch(() => undefined);
                  await reload();
                }
                if (n.invoiceId && user?.role === 'FAMILY') navigate('/family/fees');
              }}
              style={{ cursor: n.readAt && !n.invoiceId ? 'default' : 'pointer', background: n.readAt ? undefined : '#e6f4ff', padding: 12 }}
            >
              <Space orientation="vertical" size={2} style={{ width: '100%' }}>
                <Space wrap>
                  <Tag color={NOTIFICATION_TYPE[n.type].color}>{NOTIFICATION_TYPE[n.type].label}</Tag>
                  <Typography.Text strong={!n.readAt}>{n.title}</Typography.Text>
                </Space>
                <Typography.Text>{n.message}</Typography.Text>
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  {dayjs(n.createdAt).format('HH:mm DD/MM/YYYY')}
                  {!n.readAt && ' · Chưa đọc'}
                </Typography.Text>
              </Space>
            </List.Item>
          )}
        />
      )}
      {(data?.totalPages ?? 0) > 1 && (
        <Pagination
          style={{ marginTop: 16 }}
          current={page + 1}
          pageSize={20}
          total={data?.totalElements}
          onChange={(p) => setPage(p - 1)}
          showSizeChanger={false}
        />
      )}
    </Card>
  );
}
