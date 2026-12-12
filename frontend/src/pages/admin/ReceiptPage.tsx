import { Button, Card, Descriptions, Space, Typography } from 'antd';
import dayjs from 'dayjs';
import { Link, useParams } from 'react-router-dom';
import { feesApi } from '../../api/endpoints';
import { useAsync } from '../../hooks/useAsync';
import { PAYMENT_METHOD, formatMoney, formatPeriod } from '../labels';

/** AD-10: a printable receipt (biên lai) for one payment. */
export function ReceiptPage() {
  const { paymentId = '' } = useParams();
  const { data: p } = useAsync(() => feesApi.receipt(paymentId), [paymentId]);
  if (!p) return <Card loading />;
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%', maxWidth: 640 }}>
      <Space className="no-print">
        <Link to={`/admin/invoices/${p.invoiceId}`}>‹ Về phiếu {p.invoiceCode}</Link>
        <Button type="primary" onClick={() => window.print()}>
          In biên lai
        </Button>
      </Space>
      <Card className="print-area">
        <Typography.Title level={4} style={{ textAlign: 'center', marginTop: 0 }}>
          BIÊN LAI THU HỌC PHÍ
        </Typography.Title>
        <Typography.Paragraph style={{ textAlign: 'center' }}>Số: {p.code}</Typography.Paragraph>
        <Descriptions column={1} size="small" bordered>
          <Descriptions.Item label="Học sinh">
            {p.studentCode} · {p.studentName}
          </Descriptions.Item>
          <Descriptions.Item label="Phiếu thu">
            {p.invoiceCode} (tháng {formatPeriod(p.period)})
          </Descriptions.Item>
          <Descriptions.Item label="Số tiền">
            <b>{formatMoney(p.amount)}</b>
          </Descriptions.Item>
          <Descriptions.Item label="Hình thức">{PAYMENT_METHOD[p.method]}</Descriptions.Item>
          <Descriptions.Item label="Thời điểm">{dayjs(p.paidAt).format('HH:mm DD/MM/YYYY')}</Descriptions.Item>
          <Descriptions.Item label="Người thu">{p.receivedByName}</Descriptions.Item>
          {p.note && <Descriptions.Item label="Ghi chú">{p.note}</Descriptions.Item>}
        </Descriptions>
        <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 32, textAlign: 'center' }}>
          <div>
            Người nộp
            <div style={{ height: 64 }} />
          </div>
          <div>
            Người thu
            <div style={{ height: 64 }} />
            {p.receivedByName}
          </div>
        </div>
      </Card>
    </Space>
  );
}
