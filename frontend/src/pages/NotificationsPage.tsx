import type { AppNotification, ReceivedAnnouncement } from '../api/types';
import { Badge, Button, Card, Empty, List, Pagination, Space, Tabs, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { myAnnouncementsApi, notificationsApi } from '../api/endpoints';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { useAsync, useRunner } from '../hooks/useAsync';
import { NOTIFICATION_TYPE } from './labels';

/**
 * PH-09 / PH-11, the notification center: every alert (absences, scores, homework, fees) under "Cảnh báo", and the
 * announcements from the center and teachers under "Thông báo chung", where one that asks for it is confirmed.
 */
export function NotificationsPage() {
  const [params, setParams] = useSearchParams();
  const tab = params.get('tab') === 'announcements' ? 'announcements' : 'alerts';
  return (
    <Card title="Trung tâm thông báo">
      <Tabs
        activeKey={tab}
        onChange={(key) => setParams(key === 'announcements' ? { tab: key } : {}, { replace: true })}
        destroyOnHidden
        items={[
          { key: 'alerts', label: 'Cảnh báo & nhắc nhở', children: <AlertList /> },
          { key: 'announcements', label: 'Thông báo chung', children: <AnnouncementInbox /> },
        ]}
      />
    </Card>
  );
}

/** Opening the list doesn't mark alerts read; tapping one does. */
function AlertList() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const run = useRunner();
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useAsync(() => notificationsApi.list(page, 20), [page]);

  return (
    <Space orientation="vertical" style={{ width: '100%' }}>
      <div style={{ textAlign: 'right' }}>
        <Button size="small" onClick={() => run(notificationsApi.markAllRead, 'Đã đánh dấu tất cả là đã đọc', reload)}>
          Đánh dấu đã đọc hết
        </Button>
      </div>
      {!loading && (data?.items ?? []).length === 0 ? (
        <Empty description="Chưa có thông báo" />
      ) : (
        <List
          loading={loading}
          dataSource={data?.items ?? []}
          renderItem={(n) => {
            const target = targetOf(n, user?.role);
            return (
              <List.Item
                onClick={async () => {
                  if (!n.readAt) {
                    await notificationsApi.markRead(n.id).catch(() => undefined);
                    await reload();
                  }
                  if (target) navigate(target);
                }}
                style={{ cursor: n.readAt && !target ? 'default' : 'pointer', background: n.readAt ? undefined : '#e6f4ff', padding: 12 }}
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
            );
          }}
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
    </Space>
  );
}

/** Each announcement opens in place; opening marks it read, and "Xác nhận đã đọc" confirms it when asked. */
function AnnouncementInbox() {
  const run = useRunner();
  const [page, setPage] = useState(0);
  const [open, setOpen] = useState<string>();
  const { data, loading, reload } = useAsync(() => myAnnouncementsApi.list(page, 20), [page]);

  const expand = async (a: ReceivedAnnouncement) => {
    setOpen(open === a.id ? undefined : a.id);
    if (!a.readAt) {
      await myAnnouncementsApi.read(a.id).catch(() => undefined);
      await reload();
    }
  };

  if (!loading && (data?.items ?? []).length === 0) return <Empty description="Chưa có thông báo nào" />;
  return (
    <>
      <List
        loading={loading}
        dataSource={data?.items ?? []}
        renderItem={(a) => (
          <List.Item style={{ background: a.readAt ? undefined : '#e6f4ff', padding: 12, display: 'block' }}>
            <div onClick={() => expand(a)} style={{ cursor: 'pointer' }}>
              <Space wrap>
                {!a.readAt && <Badge status="processing" />}
                <Typography.Text strong={!a.readAt}>{a.title}</Typography.Text>
                {a.requireAck && (a.ackAt ? <Tag color="green">Đã xác nhận</Tag> : <Tag color="orange">Cần xác nhận</Tag>)}
              </Space>
              <div>
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  {a.senderName} · {a.scopeName} · {dayjs(a.sentAt).format('HH:mm DD/MM/YYYY')}
                </Typography.Text>
              </div>
            </div>
            {open === a.id && (
              <div style={{ marginTop: 8 }}>
                <Typography.Paragraph style={{ whiteSpace: 'pre-wrap', marginBottom: 8 }}>{a.content}</Typography.Paragraph>
                {a.attachment && (
                  <Typography.Paragraph>
                    <a href={a.attachment} target="_blank" rel="noreferrer">
                      Mở tệp đính kèm
                    </a>
                  </Typography.Paragraph>
                )}
                {a.requireAck && !a.ackAt && (
                  <Button type="primary" onClick={() => run(() => myAnnouncementsApi.ack(a.id), 'Đã xác nhận', reload)}>
                    Xác nhận đã đọc
                  </Button>
                )}
              </div>
            )}
          </List.Item>
        )}
      />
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
    </>
  );
}

/** Where tapping a notification leads. */
function targetOf(n: AppNotification, role?: string): string | undefined {
  if (n.type === 'ANNOUNCEMENT') return '/notifications?tab=announcements';
  if (role !== 'FAMILY') return undefined;
  if (n.invoiceId) return '/family/fees';
  if (n.type === 'TEST_PUBLISHED' || n.type === 'SCORE_CHANGED' || n.type === 'LOW_SCORE') return '/family/learning?tab=scores';
  if (n.type === 'HOMEWORK_MISSED') return '/family/homework';
  return undefined;
}
