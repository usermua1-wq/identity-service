import { App, Button, Card, DatePicker, Space, Statistic, Table, Tag } from 'antd';
import { Select } from '../../components/Select';
import dayjs from 'dayjs';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { classesApi, feesApi } from '../../api/endpoints';
import type { Invoice } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { INVOICE_STATUS, formatDate, formatMoney, formatPeriod } from '../labels';

/** AD-10: who still owes (by their newest invoice), the total, and reminders to the families. */
export function DebtsPage() {
  const { modal } = App.useApp();
  const run = useRunner();
  const [month, setMonth] = useState<dayjs.Dayjs | null>(null);
  const [classId, setClassId] = useState<string>();
  const [selected, setSelected] = useState<string[]>([]);
  const { data: classes } = useAsync(() => classesApi.list({ size: 200 }), []);
  const { data, loading, reload } = useAsync(
    () => feesApi.debts({ period: month?.format('YYYY-MM'), classId }),
    [month?.valueOf(), classId],
  );

  const remind = (ids?: string[]) =>
    modal.confirm({
      title: ids ? `Gửi nhắc cho ${ids.length} phiếu đã chọn?` : `Gửi nhắc cho cả ${data?.count ?? 0} phiếu còn nợ?`,
      content: 'Gia đình nhận thông báo trong ứng dụng.',
      okText: 'Gửi nhắc',
      cancelText: 'Không',
      onOk: () =>
        run(() => feesApi.remind(ids), 'Đã gửi nhắc', async () => {
          setSelected([]);
          await reload();
        }),
    });

  return (
    <Card
      title="Công nợ"
      extra={
        <Space wrap>
          <Button disabled={selected.length === 0} onClick={() => remind(selected)}>
            Nhắc phiếu đã chọn
          </Button>
          <Button type="primary" disabled={!data?.count} onClick={() => remind(month || classId ? data!.items.map((i) => i.id) : undefined)}>
            Nhắc tất cả
          </Button>
        </Space>
      }
    >
      <Space wrap style={{ marginBottom: 16 }}>
        <DatePicker picker="month" format="MM/YYYY" placeholder="Mọi tháng" value={month} onChange={setMonth} />
        <Select
          allowClear
          showSearch={{ optionFilterProp: 'label' }}
          placeholder="Mọi lớp"
          style={{ width: 200 }}
          options={(classes?.items ?? []).map((c) => ({ value: c.id, label: c.name }))}
          value={classId}
          onChange={setClassId}
        />
      </Space>
      <Space size={32} style={{ marginBottom: 16 }}>
        <Statistic title="Tổng còn nợ" value={formatMoney(data?.total ?? 0)} />
        <Statistic title="Số học sinh còn nợ" value={data?.count ?? 0} />
      </Space>
      <Table<Invoice>
        rowKey="id"
        size="small"
        loading={loading}
        dataSource={data?.items}
        rowSelection={{ selectedRowKeys: selected, onChange: (keys) => setSelected(keys as string[]) }}
        pagination={{ pageSize: 50, showSizeChanger: false }}
        columns={[
          { title: 'Học sinh', key: 'student', render: (_, i) => `${i.studentCode} · ${i.studentName}` },
          { title: 'Phiếu', key: 'code', render: (_, i) => <Link to={`/admin/invoices/${i.id}`}>{i.code}</Link> },
          { title: 'Kỳ', dataIndex: 'period', render: formatPeriod, responsive: ['md'] },
          { title: 'Hạn', dataIndex: 'dueDate', render: formatDate, responsive: ['md'] },
          { title: 'Còn nợ', dataIndex: 'remaining', align: 'right', render: formatMoney },
          {
            title: 'Trạng thái',
            dataIndex: 'status',
            render: (s: Invoice['status']) => <Tag color={INVOICE_STATUS[s].color}>{INVOICE_STATUS[s].label}</Tag>,
          },
        ]}
      />
    </Card>
  );
}
