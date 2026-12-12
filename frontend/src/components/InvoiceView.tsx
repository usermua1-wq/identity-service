import { Descriptions, Table, Tag, Typography } from 'antd';
import type { InvoiceDetail, InvoiceLine, Payment } from '../api/types';
import { INVOICE_STATUS, LINE_KIND, PAYMENT_METHOD, formatDate, formatMoney, formatPeriod } from '../pages/labels';
import dayjs from 'dayjs';

/** An invoice's lines and totals, as both the Admin and the family see them. */
export function InvoiceLines({ detail, extraColumn }: {
  detail: InvoiceDetail;
  extraColumn?: (line: InvoiceLine) => React.ReactNode;
}) {
  const i = detail.invoice;
  return (
    <>
      <Table<InvoiceLine>
        rowKey="id"
        size="small"
        pagination={false}
        dataSource={detail.lines}
        scroll={{ x: true }}
        columns={[
          {
            title: 'Nội dung',
            key: 'description',
            render: (_, l) => (
              <>
                {l.kind !== 'CHARGE' && <Tag>{LINE_KIND[l.kind]}</Tag>}
                {l.description}
                {l.reason && (
                  <div>
                    <Typography.Text type="secondary">Lý do: {l.reason}</Typography.Text>
                  </div>
                )}
              </>
            ),
          },
          {
            title: 'Số buổi',
            key: 'sessions',
            align: 'right',
            render: (_, l) =>
              l.kind === 'MANUAL' ? '' : l.feeType === 'MONTHLY' ? `${l.billableSessions}/${l.plannedSessions}` : l.billableSessions,
          },
          { title: 'Thành tiền', dataIndex: 'amount', align: 'right', render: formatMoney },
          {
            title: 'Giảm',
            key: 'discount',
            align: 'right',
            render: (_, l) => (l.discount ? `${formatMoney(l.discount)} (${l.discountPercent}%)` : ''),
          },
          { title: 'Còn', dataIndex: 'net', align: 'right', render: formatMoney },
          ...(extraColumn ? [{ title: '', key: 'extra', render: (_: unknown, l: InvoiceLine) => extraColumn(l) }] : []),
        ]}
      />
      <Descriptions column={1} size="small" style={{ marginTop: 12, maxWidth: 420, marginLeft: 'auto' }}>
        <Descriptions.Item label="Tổng học phí">{formatMoney(i.total)}</Descriptions.Item>
        <Descriptions.Item label="Giảm giá">{formatMoney(-i.discount)}</Descriptions.Item>
        <Descriptions.Item label={i.previousDebt < 0 ? 'Tiền thừa kỳ trước' : 'Nợ kỳ trước'}>
          {formatMoney(i.previousDebt)}
        </Descriptions.Item>
        <Descriptions.Item label={<b>Phải thu</b>}>
          <b>{formatMoney(i.amountDue)}</b>
        </Descriptions.Item>
        <Descriptions.Item label="Đã đóng">{formatMoney(i.paidAmount)}</Descriptions.Item>
        <Descriptions.Item label={<b>Còn lại</b>}>
          <b>{formatMoney(i.remaining)}</b>
        </Descriptions.Item>
      </Descriptions>
    </>
  );
}

export function InvoiceHeader({ detail }: { detail: InvoiceDetail }) {
  const i = detail.invoice;
  return (
    <Descriptions size="small" column={{ xs: 1, md: 3 }}>
      <Descriptions.Item label="Học sinh">
        {i.studentCode} · {i.studentName}
      </Descriptions.Item>
      <Descriptions.Item label="Kỳ">{formatPeriod(i.period)}</Descriptions.Item>
      <Descriptions.Item label="Trạng thái">
        <Tag color={INVOICE_STATUS[i.status].color}>{INVOICE_STATUS[i.status].label}</Tag>
        {i.locked && <Tag>Số còn nợ đã chuyển sang phiếu mới hơn</Tag>}
      </Descriptions.Item>
      {i.issuedAt && <Descriptions.Item label="Phát hành">{dayjs(i.issuedAt).format('DD/MM/YYYY')}</Descriptions.Item>}
      {i.dueDate && <Descriptions.Item label="Hạn đóng">{formatDate(i.dueDate)}</Descriptions.Item>}
      {i.voidReason && <Descriptions.Item label="Lý do hủy">{i.voidReason}</Descriptions.Item>}
    </Descriptions>
  );
}

export function PaymentsTable({ payments, receiptLink }: {
  payments: Payment[];
  receiptLink?: (p: Payment) => React.ReactNode;
}) {
  return (
    <Table<Payment>
      rowKey="id"
      size="small"
      pagination={false}
      dataSource={payments}
      locale={{ emptyText: 'Chưa có lần đóng nào' }}
      columns={[
        { title: 'Ngày', dataIndex: 'paidAt', render: (t: string) => dayjs(t).format('HH:mm DD/MM/YYYY') },
        { title: 'Số tiền', dataIndex: 'amount', align: 'right', render: formatMoney },
        { title: 'Hình thức', dataIndex: 'method', render: (m: Payment['method']) => PAYMENT_METHOD[m] },
        { title: 'Biên lai', key: 'code', render: (_, p) => (receiptLink ? receiptLink(p) : p.code) },
        ...(payments.some((p) => p.receivedByName)
          ? [{ title: 'Người thu', dataIndex: 'receivedByName', responsive: ['md' as const] }]
          : []),
        { title: 'Ghi chú', dataIndex: 'note', responsive: ['md'] },
      ]}
    />
  );
}
