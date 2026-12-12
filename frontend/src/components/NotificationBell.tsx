import { Badge, Button } from 'antd';
import { useCallback, useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { notificationsApi } from '../api/endpoints';

const POLL_MS = 60_000;

/** The unread count in the header; refreshed every minute and on every page change. */
export function NotificationBell() {
  const navigate = useNavigate();
  const location = useLocation();
  const [unread, setUnread] = useState(0);
  const refresh = useCallback(async () => {
    try {
      setUnread((await notificationsApi.unreadCount()).unread);
    } catch {
      // A failed count isn't worth a toast; the next poll tries again.
    }
  }, []);
  useEffect(() => {
    void refresh();
  }, [refresh, location.pathname]);
  useEffect(() => {
    const timer = window.setInterval(refresh, POLL_MS);
    return () => window.clearInterval(timer);
  }, [refresh]);

  return (
    <Badge count={unread} size="small">
      <Button onClick={() => navigate('/notifications')} aria-label={`Thông báo, ${unread} chưa đọc`}>
        🔔
      </Button>
    </Badge>
  );
}
