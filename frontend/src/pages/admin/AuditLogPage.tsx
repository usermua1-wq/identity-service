import { App, Card, DatePicker, Select, Space, Table, Tag, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import dayjs, { type Dayjs } from 'dayjs';
import { useCallback, useEffect, useState } from 'react';
import { errorMessage } from '../../api/errors';
import { auditApi, usersApi, type AuditFilter } from '../../api/endpoints';
import type { AuditLog, Page } from '../../api/types';

const ACTION_LABELS: Record<string, string> = {
  CREATE: 'Tạo',
  UPDATE: 'Sửa',
  DELETE: 'Xóa',
  LOCK: 'Khóa',
  UNLOCK: 'Mở khóa',
  RESET_PASSWORD: 'Đặt lại mật khẩu',
  CHANGE_PASSWORD: 'Đổi mật khẩu',
  AUTO_LOCK: 'Khóa tạm (đăng nhập sai)',
};

function parse(value?: string | null): Record<string, unknown> {
  if (!value) return {};
  try {
    return JSON.parse(value) as Record<string, unknown>;
  } catch {
    return { value };
  }
}

/** Old / new values side by side, with changed fields highlighted. */
function Diff({ log }: { log: AuditLog }) {
  const before = parse(log.oldValue);
  const after = parse(log.newValue);
  const keys = Array.from(new Set([...Object.keys(before), ...Object.keys(after)]));
  const show = (value: unknown) => (value === null || value === undefined ? '—' : String(value));
  return (
    <Table
      size="small"
      pagination={false}
      rowKey="key"
      dataSource={keys.map((key) => ({ key, before: before[key], after: after[key] }))}
      rowClassName={(row) => (show(row.before) !== show(row.after) ? 'audit-changed' : '')}
      columns={[
        { title: 'Trường', dataIndex: 'key' },
        { title: 'Giá trị cũ', dataIndex: 'before', render: show },
        { title: 'Giá trị mới', dataIndex: 'after', render: show },
      ]}
    />
  );
}

/** AD-13: the audit log, filtered by user, date range and table. */
export function AuditLogPage() {
  const { message } = App.useApp();
  const [filter, setFilter] = useState<AuditFilter>({ page: 0, size: 20 });
  const [data, setData] = useState<Page<AuditLog>>();
  const [loading, setLoading] = useState(false);
  const [tables, setTables] = useState<string[]>([]);
  const [userOptions, setUserOptions] = useState<{ value: string; label: string }[]>([]);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setData(await auditApi.list(filter));
    } catch (e) {
      message.error(errorMessage(e));
    } finally {
      setLoading(false);
    }
  }, [filter, message]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    auditApi.tables().then(setTables).catch(() => setTables([]));
  }, []);

  const searchUsers = async (q: string) => {
    try {
      const page = await usersApi.list({ q: q || undefined, size: 20 });
      setUserOptions(page.items.map((u) => ({ value: u.id, label: u.fullName ? `${u.username} (${u.fullName})` : u.username })));
    } catch {
      setUserOptions([]);
    }
  };

  const columns: ColumnsType<AuditLog> = [
    { title: 'Thời điểm', dataIndex: 'createdAt', render: (v: string) => dayjs(v).format('HH:mm:ss DD/MM/YYYY') },
    {
      title: 'Người thực hiện',
      key: 'actor',
      render: (_, log) => log.username ?? (log.userId ? log.userId : <Tag>Hệ thống</Tag>),
    },
    { title: 'Hành động', dataIndex: 'action', render: (a: string) => ACTION_LABELS[a] ?? a },
    { title: 'Bảng', dataIndex: 'tableName', responsive: ['md'] },
    { title: 'Bản ghi', dataIndex: 'recordId', responsive: ['lg'], ellipsis: true },
    { title: 'IP', dataIndex: 'ip', responsive: ['lg'] },
  ];

  return (
    <Card>
      <style>{'.audit-changed td { background: #fffbe6; }'}</style>
      <Typography.Title level={4}>Nhật ký hệ thống</Typography.Title>
      <Space wrap style={{ marginBottom: 16 }}>
        <Select
          allowClear
          showSearch={{ filterOption: false, onSearch: searchUsers }}
          placeholder="Người thực hiện"
          options={userOptions}
          onFocus={() => userOptions.length === 0 && searchUsers('')}
          style={{ width: 240 }}
          onChange={(userId?: string) => setFilter((f) => ({ ...f, userId, page: 0 }))}
        />
        <DatePicker.RangePicker
          format="DD/MM/YYYY"
          onChange={(range) => {
            const [from, to] = (range ?? []) as (Dayjs | null)[];
            setFilter((f) => ({
              ...f,
              from: from ? from.format('YYYY-MM-DD') : undefined,
              to: to ? to.format('YYYY-MM-DD') : undefined,
              page: 0,
            }));
          }}
        />
        <Select
          allowClear
          placeholder="Bảng"
          options={tables.map((t) => ({ value: t, label: t }))}
          style={{ width: 160 }}
          onChange={(table?: string) => setFilter((f) => ({ ...f, table, page: 0 }))}
        />
      </Space>
      <Table
        rowKey="id"
        size="middle"
        loading={loading}
        columns={columns}
        dataSource={data?.items}
        scroll={{ x: true }}
        expandable={{ expandedRowRender: (log) => <Diff log={log} /> }}
        pagination={{
          current: (data?.page ?? 0) + 1,
          pageSize: data?.size ?? 20,
          total: data?.totalElements ?? 0,
          showSizeChanger: false,
          onChange: (page) => setFilter((f) => ({ ...f, page: page - 1 })),
        }}
      />
    </Card>
  );
}
