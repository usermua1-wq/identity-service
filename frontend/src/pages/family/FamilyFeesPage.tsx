import { Alert, Card, Collapse, Descriptions, Empty, Space, Tag, Typography } from 'antd';
import { useState } from 'react';
import { familyFeesApi } from '../../api/endpoints';
import { InvoiceLines, PaymentsTable } from '../../components/InvoiceView';
import { useAsync } from '../../hooks/useAsync';
import { INVOICE_STATUS, formatDate, formatMoney, formatPeriod } from '../labels';
import { useChild } from './useChild';

/** PH-08: invoices by month (sessions, discounts), paid or still owed, payment history, transfer details. */
export function FamilyFeesPage() {
  const { studentId, picker, empty } = useChild();
  const [openId, setOpenId] = useState<string>();
  const { data: invoices, loading } = useAsync(
    async () => (studentId ? familyFeesApi.invoices(studentId) : []),
    [studentId],
  );
  const { data: payments } = useAsync(async () => (studentId ? familyFeesApi.payments(studentId) : []), [studentId]);
  const { data: detail, loading: loadingDetail } = useAsync(
    async () => (openId ? familyFeesApi.invoice(openId) : undefined),
    [openId],
  );

  if (empty) return empty;
  const owing = (invoices ?? []).find((i) => !i.locked && i.remaining > 0 && i.status !== 'VOID');

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      {picker}
      {owing && (
        <Alert
          type={owing.status === 'OVERDUE' ? 'error' : 'warning'}
          title={`Còn phải đóng ${formatMoney(owing.remaining)} (phiếu ${owing.code}, hạn ${formatDate(owing.dueDate)})`}
        />
      )}
      <Card size="small" title="Phiếu thu" loading={loading}>
        {(invoices ?? []).length === 0 ? (
          <Empty description="Chưa có phiếu thu" />
        ) : (
          <Collapse
            accordion
            activeKey={openId}
            onChange={(keys) => setOpenId((Array.isArray(keys) ? keys[0] : keys) as string | undefined)}
            items={(invoices ?? []).map((i) => ({
              key: i.id,
              label: (
                <Space wrap>
                  <b>Tháng {formatPeriod(i.period)}</b>
                  <span>{formatMoney(i.amountDue)}</span>
                  <Tag color={INVOICE_STATUS[i.status].color}>{INVOICE_STATUS[i.status].label}</Tag>
                  {i.locked && i.remaining > 0 && <Tag>Chuyển sang tháng sau</Tag>}
                </Space>
              ),
              children:
                loadingDetail || !detail || detail.invoice.id !== i.id ? (
                  <Card loading size="small" />
                ) : (
                  <Space orientation="vertical" style={{ width: '100%' }}>
                    <Typography.Text type="secondary">
                      Phiếu {i.code}
                      {i.dueDate && ` · hạn đóng ${formatDate(i.dueDate)}`}
                    </Typography.Text>
                    <InvoiceLines detail={detail} />
                    {detail.transfer && (
                      <Card size="small" title="Chuyển khoản">
                        <Descriptions column={1} size="small">
                          <Descriptions.Item label="Ngân hàng">{detail.transfer.bankName}</Descriptions.Item>
                          <Descriptions.Item label="Số tài khoản">
                            <Typography.Text copyable>{detail.transfer.bankAccount}</Typography.Text>
                          </Descriptions.Item>
                          <Descriptions.Item label="Chủ tài khoản">{detail.transfer.bankHolder}</Descriptions.Item>
                          <Descriptions.Item label="Số tiền">{formatMoney(detail.invoice.remaining)}</Descriptions.Item>
                          <Descriptions.Item label="Nội dung">
                            <Typography.Text copyable>{detail.transfer.note}</Typography.Text>
                          </Descriptions.Item>
                        </Descriptions>
                      </Card>
                    )}
                  </Space>
                ),
            }))}
          />
        )}
      </Card>
      <Card size="small" title="Lịch sử đóng tiền">
        <PaymentsTable payments={payments ?? []} />
      </Card>
    </Space>
  );
}
