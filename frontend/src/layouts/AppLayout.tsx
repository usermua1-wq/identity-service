import { Button, Drawer, Grid, Layout, Menu, Typography } from 'antd';
import { useEffect, useState } from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import type { Role } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ROLE_LABELS } from '../auth/roles';
import { NotificationBell } from '../components/NotificationBell';

type Leaf = { key: string; label: string };
/** A top-level entry: a page, or a group of pages. Group keys start with "g:" so they never match a route. */
type Entry = Leaf | { key: string; label: string; children: Leaf[] };

const MESSAGES: Leaf[] = [
  { key: '/notifications', label: 'Trung tâm thông báo' },
  { key: '/messages', label: 'Tin nhắn' },
];

const PERSONAL: Entry = {
  key: 'g:personal',
  label: 'Cá nhân',
  children: [
    { key: '/profile', label: 'Hồ sơ cá nhân' },
    { key: '/change-password', label: 'Đổi mật khẩu' },
  ],
};

const MENUS: Record<Role, Entry[]> = {
  ADMIN: [
    { key: '/admin', label: 'Tổng quan' },
    {
      key: 'g:training',
      label: 'Đào tạo',
      children: [
        { key: '/admin/classes', label: 'Lớp học' },
        { key: '/admin/students', label: 'Học sinh' },
        { key: '/admin/teachers', label: 'Giáo viên' },
        { key: '/admin/catalog', label: 'Danh mục' },
      ],
    },
    {
      key: 'g:schedule',
      label: 'Lịch & buổi học',
      children: [
        { key: '/admin/timetable', label: 'Lịch tổng' },
        { key: '/admin/registrations', label: 'Đăng ký giờ dạy' },
        { key: '/admin/sessions', label: 'Buổi học' },
        { key: '/admin/absences', label: 'Báo nghỉ & học bù' },
      ],
    },
    {
      key: 'g:finance',
      label: 'Tài chính',
      children: [
        { key: '/admin/invoices', label: 'Phiếu thu' },
        { key: '/admin/debts', label: 'Công nợ' },
      ],
    },
    {
      key: 'g:messages',
      label: 'Liên lạc',
      children: [{ key: '/admin/announcements', label: 'Gửi thông báo' }, ...MESSAGES],
    },
    { key: '/admin/reports', label: 'Báo cáo' },
    {
      key: 'g:system',
      label: 'Hệ thống',
      children: [
        { key: '/admin/users', label: 'Tài khoản' },
        { key: '/admin/audit-logs', label: 'Nhật ký hệ thống' },
        { key: '/admin/query-logs', label: 'Nhật ký truy vấn' },
        { key: '/admin/settings', label: 'Cấu hình' },
        { key: '/admin/backups', label: 'Sao lưu' },
      ],
    },
    PERSONAL,
  ],
  TEACHER: [
    { key: '/teacher', label: 'Lịch dạy' },
    { key: '/teacher/classes', label: 'Lớp của tôi' },
    { key: '/teacher/registrations', label: 'Đăng ký giờ dạy' },
    {
      key: 'g:messages',
      label: 'Liên lạc',
      children: [{ key: '/teacher/announcements', label: 'Thông báo lớp' }, ...MESSAGES],
    },
    PERSONAL,
  ],
  FAMILY: [
    { key: '/family', label: 'Lớp đang học' },
    {
      key: 'g:study',
      label: 'Học tập',
      children: [
        { key: '/family/schedule', label: 'Lịch học & báo nghỉ' },
        { key: '/family/attendance', label: 'Điểm danh' },
        { key: '/family/learning', label: 'Kết quả học tập' },
        { key: '/family/homework', label: 'Bài tập' },
      ],
    },
    { key: '/family/fees', label: 'Học phí' },
    { key: 'g:messages', label: 'Liên lạc', children: MESSAGES },
    PERSONAL,
  ],
};

/** The page key that best matches the path, and the group it sits in (if any). */
function findSelected(entries: Entry[], pathname: string) {
  const leaves = entries.flatMap<{ key: string; group?: string }>((e) =>
    'children' in e ? e.children.map((c) => ({ key: c.key, group: e.key })) : [{ key: e.key, group: undefined }],
  );
  return leaves
    .filter(({ key }) => pathname === key || pathname.startsWith(key + '/'))
    .sort((a, b) => b.key.length - a.key.length)[0];
}

/** Shell for every logged-in page. On small screens the menu moves into a drawer. */
export function AppLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const screens = Grid.useBreakpoint();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [openKeys, setOpenKeys] = useState<string[]>([]);

  const entries = user ? MENUS[user.role] : [];
  const selected = findSelected(entries, location.pathname);
  const selectedGroup = selected?.group;

  // Keep the group of the current page open, also when the page was reached by a link elsewhere.
  useEffect(() => {
    if (selectedGroup) setOpenKeys((keys) => (keys.includes(selectedGroup) ? keys : [...keys, selectedGroup]));
  }, [selectedGroup]);

  if (!user) return null;
  // A forced password change gets the page on its own, without menus to pages it can't open yet.
  if (user.mustChangePassword) return <Outlet />;
  const isMobile = !screens.lg;

  const menu = (
    <Menu
      mode="inline"
      selectedKeys={selected ? [selected.key] : []}
      openKeys={openKeys}
      onOpenChange={setOpenKeys}
      items={entries}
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
