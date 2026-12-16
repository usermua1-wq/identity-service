import { Alert, App, Button, Card, DatePicker, Input, Space, Table, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { classesApi, feesApi } from '../../api/endpoints';
import { errorMessage } from '../../api/errors';
import type { Invoice, InvoiceStatus } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { INVOICE_STATUS, formatMoney, formatPeriod, options } from '../labels';

/** AD-10: the month's invoices: make the drafts, check them, issue them. */
export function InvoicesPage() {
  const { modal, message } = App.useApp();
  const run = useRunner();
  const [month, setMonth] = useState(() => dayjs().startOf('month'));
  const [status, setStatus] = useState<InvoiceStatus>();
  const [classId, setClassId] = useState<string>();
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const period = month.format('YYYY-MM');
  const { data: classes } = useAsync(() => classesApi.list({ size: 200 }), []);
  const { data, loading, reload } = useAsync(
    () => feesApi.invoices({ period, status, classId, q: q || undefined, page, size: 20 }),
    [period, status, classId, q, page],
  );

  const generate = () =>
    modal.confirm({
      title: `Lập phiếu thu tháng ${formatPeriod(period)}?`,
      content:
        'Tạo phiếu nháp cho mọi học sinh đang học, gộp các lớp. Phiếu nháp đã có sẽ được tính lại; phiếu đã phát hành giữ nguyên.',
      okText: 'Lập phiếu',
      cancelText: 'Không',
      onOk: async () => {
        const result = await feesApi.generate(period).catch((e) => {
          message.error(errorMessage(e));
          return undefined;
        });
        if (!result) return;
        await reload();
        modal.info({
          title: 'Đã lập phiếu nháp',
          content: (
            <Space orientation="vertical">
              <span>
                Mới: {result.created} · Tính lại: {result.updated} · Đã phát hành (bỏ qua): {result.skipped}
                {result.voided > 0 && ` · Hủy nháp không còn khoản thu: ${result.voided}`}
              </span>
              {result.classesWithoutPlan.length > 0 && (
                <Alert
                  type="warning"
                  title={`Các lớp chưa có mức phí nên chưa được tính: ${result.classesWithoutPlan.join(', ')}`}
                />
              )}
            </Space>
          ),
        });
      },
    });

  const columns: ColumnsType<Invoice> = [
    { title: 'Mã phiếu', dataIndex: 'code', render: (c: string, i) => <Link to={`/admin/invoices/${i.id}`}>{c}</Link> },
    { title: 'Học sinh', key: 'student', render: (_, i) => `${i.studentCode} · ${i.studentName}` },
    { title: 'Kỳ', dataIndex: 'period', responsive: ['md'], render: formatPeriod },
    { title: 'Phải thu', dataIndex: 'amountDue', align: 'right', render: formatMoney },
    { title: 'Đã đóng', dataIndex: 'paidAmount', align: 'right', responsive: ['md'], render: formatMoney },
    {
      title: 'Còn lại',
      dataIndex: 'remaining',
      align: 'right',
      render: (r: number, i) => (i.status === 'VOID' ? '—' : formatMoney(r)),
    },
    {
      title: 'Trạng thái',
      key: 'status',
      render: (_, i) => (
        <>
          <Tag color={INVOICE_STATUS[i.status].color}>{INVOICE_STATUS[i.status].label}</Tag>
          {i.locked && <Tag>Đã chuyển nợ</Tag>}
        </>
      ),
    },
  ];

  return (
    <Card
      title="Phiếu thu"
      extra={
        <Space wrap>
          <Button onClick={generate}>Lập phiếu tháng {formatPeriod(period)}</Button>
          <Button
            type="primary"
            onClick={() =>
              modal.confirm({
                title: `Phát hành mọi phiếu nháp tháng ${formatPeriod(period)}?`,
                content: 'Gia đình sẽ nhận thông báo. Phiếu đã phát hành chỉ điều chỉnh được bằng dòng điều chỉnh có lý do.',
                okText: 'Phát hành',
                cancelText: 'Không',
                onOk: () => run(() => feesApi.issueAll(period), 'Đã phát hành các phiếu nháp', reload),
              })
            }
          >
            Phát hành tất cả nháp
          </Button>
        </Space>
      }
    >
      <Space wrap style={{ marginBottom: 16 }}>
        <DatePicker
          picker="month"
          format="MM/YYYY"
          allowClear={false}
          value={month}
          onChange={(m) => {
            if (m) setMonth(m.startOf('month'));
            setPage(0);
          }}
        />
        <Select
          allowClear
          placeholder="Mọi trạng thái"
          style={{ width: 160 }}
          options={options(INVOICE_STATUS)}
          value={status}
          onChange={(s) => {
            setStatus(s);
            setPage(0);
          }}
        />
        <Select
          allowClear
          showSearch={{ optionFilterProp: 'label' }}
          placeholder="Mọi lớp"
          style={{ width: 200 }}
          options={(classes?.items ?? []).map((c) => ({ value: c.id, label: c.name }))}
          value={classId}
          onChange={(c) => {
            setClassId(c);
            setPage(0);
          }}
        />
        <Input.Search
          enterButton="Tìm kiếm"
          allowClear
          placeholder="Tên, mã học sinh, mã phiếu"
          onSearch={(v) => {
            setQ(v.trim());
            setPage(0);
          }}
          style={{ width: 340, maxWidth: '100%' }}
        />
      </Space>
      <Typography.Paragraph type="secondary">
        Thu trước: phiếu tháng này tính theo lịch học của tháng; buổi bị hủy, vào lớp, bảo lưu hay nghỉ học trong tháng
        được tính lại ở phiếu tháng sau.
      </Typography.Paragraph>
      <Table
        rowKey="id"
        size="small"
        loading={loading}
        columns={columns}
        dataSource={data?.items}
        pagination={{
          current: page + 1,
          pageSize: 20,
          total: data?.totalElements,
          onChange: (p) => setPage(p - 1),
          showSizeChanger: false,
        }}
      />
    </Card>
  );
}
