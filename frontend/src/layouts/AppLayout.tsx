import { Button, Drawer, Grid, Layout, Menu, Typography } from 'antd';
import { useState } from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import type { Role } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ROLE_LABELS } from '../auth/roles';
import { NotificationBell } from '../components/NotificationBell';

const MENUS: Record<Role, { key: string; label: string }[]> = {
  ADMIN: [
    { key: '/admin', label: 'Tổng quan' },
    { key: '/admin/classes', label: 'Lớp học' },
    { key: '/admin/students', label: 'Học sinh' },
    { key: '/admin/teachers', label: 'Giáo viên' },
    { key: '/admin/sessions', label: 'Buổi học' },
    { key: '/admin/absences', label: 'Báo nghỉ & học bù' },
    { key: '/admin/invoices', label: 'Phiếu thu' },
    { key: '/admin/debts', label: 'Công nợ' },
    { key: '/admin/timetable', label: 'Lịch tổng' },
    { key: '/admin/announcements', label: 'Gửi thông báo' },
    { key: '/admin/reports', label: 'Báo cáo' },
    { key: '/admin/catalog', label: 'Danh mục' },
    { key: '/admin/users', label: 'Tài khoản' },
    { key: '/admin/audit-logs', label: 'Nhật ký hệ thống' },
    { key: '/admin/settings', label: 'Cấu hình' },
    { key: '/admin/backups', label: 'Sao lưu' },
  ],
  TEACHER: [
    { key: '/teacher', label: 'Lịch dạy' },
    { key: '/teacher/classes', label: 'Lớp của tôi' },
    { key: '/teacher/announcements', label: 'Thông báo lớp' },
  ],
  FAMILY: [
    { key: '/family/schedule', label: 'Lịch học & báo nghỉ' },
    { key: '/family/attendance', label: 'Điểm danh' },
    { key: '/family/learning', label: 'Kết quả học tập' },
    { key: '/family/homework', label: 'Bài tập' },
    { key: '/family/fees', label: 'Học phí' },
    { key: '/family', label: 'Lớp đang học' },
  ],
};

const COMMON = [
  { key: '/notifications', label: 'Trung tâm thông báo' },
  { key: '/messages', label: 'Tin nhắn' },
  { key: '/profile', label: 'Hồ sơ cá nhân' },
  { key: '/change-password', label: 'Đổi mật khẩu' },
];

/** Shell for every logged-in page. On small screens the menu moves into a drawer. */
export function AppLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const screens = Grid.useBreakpoint();
  const [drawerOpen, setDrawerOpen] = useState(false);

  if (!user) return null;
  // A forced password change gets the page on its own, without menus to pages it can't open yet.
  if (user.mustChangePassword) return <Outlet />;
  const isMobile = !screens.lg;
  const items = [...MENUS[user.role], ...COMMON];
  const selected = items
    .map((item) => item.key)
    .filter((key) => location.pathname === key || location.pathname.startsWith(key + '/'))
    .sort((a, b) => b.length - a.length)[0];

  const menu = (
    <Menu
      mode="inline"
      selectedKeys={selected ? [selected] : []}
      items={items}
      onClick={({ key }) => {
        setDrawerOpen(false);
        navigate(key);
      }}
    />
  );

  return (
    <Layout style={{ minHeight: '100vh' }}>
      {!isMobile && (
        <Layout.Sider theme="light" width={220} style={{ borderRight: '1px solid #f0f0f0' }}>
          <div style={{ padding: 16, fontWeight: 600 }}>Trung tâm học thêm</div>
          {menu}
        </Layout.Sider>
      )}
      <Layout>
        <Layout.Header
          style={{
            background: '#fff',
            padding: '0 16px',
            display: 'flex',
            alignItems: 'center',
            gap: 12,
            borderBottom: '1px solid #f0f0f0',
          }}
        >
          {isMobile && (
            <Button onClick={() => setDrawerOpen(true)} aria-label="Mở menu">
              ☰
            </Button>
          )}
          <div
            style={{ flex: 1, minWidth: 0, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis', lineHeight: 1.4 }}
          >
            <Typography.Text strong>{user.fullName || user.username}</Typography.Text>
            <Typography.Text type="secondary"> · {ROLE_LABELS[user.role]}</Typography.Text>
          </div>
          <NotificationBell />
          <Button
            onClick={async () => {
              await logout();
              navigate('/login', { replace: true });
            }}
          >
            Đăng xuất
          </Button>
        </Layout.Header>
        <Layout.Content style={{ padding: isMobile ? 12 : 24 }}>
          <Outlet />
        </Layout.Content>
      </Layout>
      {isMobile && (
        <Drawer placement="left" open={drawerOpen} onClose={() => setDrawerOpen(false)} title="Menu" size={260}>
          {menu}
        </Drawer>
      )}
    </Layout>
  );
}
