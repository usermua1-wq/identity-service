import { Button, Drawer, Grid, Layout, Menu, Tabs, Typography } from 'antd';
import { Activity, startTransition, useEffect, useLayoutEffect, useRef, useState, type ReactNode } from 'react';
import { Navigate, Route, Routes, matchPath, useLocation, useNavigate } from 'react-router-dom';
import type { Role } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ROLE_LABELS, redirectFor } from '../auth/roles';
import { NotificationBell } from '../components/NotificationBell';
import { neighbourOf, openTab, type PageTab } from './tabs';

/** A screen of the app. Its tab is named by the menu entry with the same path, else by title. */
export interface Page {
  path: string;
  title?: string;
  /** Who may open it; everyone logged in when left out. */
  roles?: Role[];
  element: ReactNode;
}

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

const labelOf = (entries: Entry[], pathname: string) =>
  entries.flatMap((e) => ('children' in e ? e.children : [e])).find((leaf) => leaf.key === pathname)?.label;

/**
 * Shell for every logged-in page. On small screens the menu moves into a drawer.
 *
 * Each screen opened becomes a tab. Tabs in the back stay mounted inside a hidden Activity: they keep their state
 * (filters, page, typed text) while their effects stop, so they don't poll, and run again when shown, so their data
 * is fresh. Tabs last until logout or a browser reload.
 */
export function AppLayout({ pages, fallback }: { pages: Page[]; fallback: ReactNode }) {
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

  const page = pages.find((p) => matchPath(p.path, location.pathname));
  const redirect = user && page ? redirectFor(user, page.roles, location.pathname) : null;
  const activeKey = location.pathname;

  // Open or update the tab of the current location, once per navigation, so a tab being closed isn't added back.
  const [tabs, setTabs] = useState<PageTab[]>([]);
  const [synced, setSynced] = useState<string>();
  const visit = `${location.key}|${location.pathname}|${location.search}`;
  if (user && !user.mustChangePassword && page && !redirect && synced !== visit) {
    setSynced(visit);
    setTabs(openTab(tabs, { key: activeKey, label: labelOf(entries, activeKey) ?? page.title ?? activeKey, location }));
  }

  // The window scrolls for all tabs, so remember where each one was.
  const scrollOf = useRef(new Map<string, number>());
  useLayoutEffect(() => {
    const positions = scrollOf.current;
    window.scrollTo(0, positions.get(activeKey) ?? 0);
    const remember = () => positions.set(activeKey, window.scrollY);
    window.addEventListener('scroll', remember, { passive: true });
    return () => window.removeEventListener('scroll', remember);
  }, [activeKey]);

  if (!user) return null;
  if (!page) return fallback;
  if (redirect) return <Navigate to={redirect} replace />;
  // A forced password change gets the page on its own, without menus to pages it can't open yet.
  if (user.mustChangePassword) return page.element;

  const showTab = (tab: PageTab) => navigate(tab.location, { state: { ...tab.location.state, asPage: true } });
  /** The menu goes to the top of the page: of its open tab if there is one, else of a new tab. */
  const openFromMenu = (key: string) => {
    scrollOf.current.delete(key);
    if (key === activeKey) {
      window.scrollTo(0, 0);
      return;
    }
    const open = tabs.find((t) => t.key === key);
    if (open) showTab(open);
    else navigate(key);
  };
  const closeTab = (key: string) => {
    const next = key === activeKey ? neighbourOf(tabs, key) : undefined;
    if (key === activeKey && !next) return;
    scrollOf.current.delete(key);
    // The router navigates in a transition; the same one here keeps both changes in a single render.
    startTransition(() => {
      if (next) showTab(next);
      setTabs((all) => all.filter((t) => t.key !== key));
    });
  };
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
        openFromMenu(key);
      }}
    />
  );

  return (
    <Layout style={{ minHeight: '100vh' }}>
      {!isMobile && (
        <Layout.Sider
          theme="light"
          width={220}
          // Stays in view while the page scrolls; a menu taller than the window scrolls by itself.
          style={{ borderRight: '1px solid #f0f0f0', position: 'sticky', top: 0, height: '100vh', overflowY: 'auto', scrollbarWidth: 'thin' }}
        >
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
        <Tabs
          className="no-print page-tabs"
          type="editable-card"
          hideAdd
          activeKey={activeKey}
          items={tabs.map((t) => ({ key: t.key, label: t.label, closable: tabs.length > 1 }))}
          onChange={(key) => {
            const tab = tabs.find((t) => t.key === key);
            if (tab) showTab(tab);
          }}
          onEdit={(key, action) => {
            if (action === 'remove') closeTab(key as string);
          }}
          tabBarStyle={{ margin: 0, padding: isMobile ? '8px 12px 0' : '8px 24px 0' }}
        />
        <Layout.Content style={{ padding: isMobile ? 12 : 24 }}>
          {tabs.map((t) => (
            <Activity key={t.key} mode={t.key === activeKey ? 'visible' : 'hidden'}>
              <Routes location={t.location}>
                {pages.map((p) => (
                  <Route key={p.path} path={p.path} element={p.element} />
                ))}
              </Routes>
            </Activity>
          ))}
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
