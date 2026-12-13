import { App, Button, Card, DatePicker, Form, Input, InputNumber, Modal, Space, Typography } from 'antd';
import { Select } from '../../components/Select';
import dayjs from 'dayjs';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { feesApi } from '../../api/endpoints';
import type { PaymentMethod } from '../../api/types';
import { InvoiceHeader, InvoiceLines, PaymentsTable } from '../../components/InvoiceView';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { PAYMENT_METHOD, formatMoney, options } from '../labels';

const moneyInput = {
  style: { width: '100%' },
  formatter: (v?: string | number) => `${v ?? ''}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.'),
  parser: (v?: string) => Number((v ?? '').replace(/\./g, '')),
};

/** AD-10: one invoice: check, adjust (BR-13), issue, take payments, print receipts. */
export function InvoiceDetailPage() {
  const { invoiceId = '' } = useParams();
  const navigate = useNavigate();
  const { modal } = App.useApp();
  const run = useRunner();
  const { data: detail, reload } = useAsync(() => feesApi.invoice(invoiceId), [invoiceId]);
  const [dialog, setDialog] = useState<'pay' | 'line' | 'void'>();
  const [form] = Form.useForm();

  if (!detail) return <Card loading />;
  const i = detail.invoice;
  const payable = ['ISSUED', 'PARTIAL', 'OVERDUE'].includes(i.status) && !i.locked && i.remaining > 0;
  const adjustable = i.status !== 'VOID' && !i.locked;
  const voidable = i.status !== 'VOID' && !i.locked && detail.payments.length === 0;

  const open = (kind: 'pay' | 'line' | 'void') => {
    form.resetFields();
    if (kind === 'pay') form.setFieldsValue({ amount: i.remaining, method: 'CASH' as PaymentMethod });
    setDialog(kind);
  };

  const submit = async () => {
    const v = await form.validateFields();
    if (dialog === 'pay') {
      let receiptId = '';
      const ok = await run(
        async () => {
          receiptId = (
            await feesApi.pay(invoiceId, {
              amount: v.amount,
              method: v.method,
              paidAt: v.paidAt ? (v.paidAt as dayjs.Dayjs).toISOString() : undefined,
              note: v.note?.trim() || undefined,
            })
          ).id;
        },
        'Đã ghi nhận thanh toán',
        reload,
      );
      if (ok) {
        setDialog(undefined);
        modal.confirm({
          title: 'In biên lai?',
          okText: 'Mở biên lai',
          cancelText: 'Để sau',
          onOk: () => navigate(`/admin/receipts/${receiptId}`),
        });
      }
    } else if (dialog === 'line') {
      const sign = v.direction === 'minus' ? -1 : 1;
      const ok = await run(
        () => feesApi.addLine(invoiceId, { description: v.description.trim(), amount: sign * v.amount, reason: v.reason.trim() }),
        'Đã thêm dòng điều chỉnh',
        reload,
      );
      if (ok) setDialog(undefined);
    } else if (dialog === 'void') {
      const ok = await run(() => feesApi.voidInvoice(invoiceId, v.reason.trim()), 'Đã hủy phiếu', reload);
      if (ok) setDialog(undefined);
    }
  };

  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card
        title={`Phiếu thu ${i.code}`}
        extra={
          <Space wrap>
            {i.status === 'DRAFT' && (
              <Button
                type="primary"
                onClick={() =>
                  modal.confirm({
                    title: 'Phát hành phiếu này?',
                    content: 'Gia đình sẽ nhận thông báo. Sau khi phát hành chỉ điều chỉnh được bằng dòng có lý do.',
                    okText: 'Phát hành',
                    cancelText: 'Không',
                    onOk: () => run(() => feesApi.issue(invoiceId), 'Đã phát hành phiếu', reload),
                  })
                }
              >
                Phát hành
              </Button>
            )}
            {payable && (
              <Button type="primary" onClick={() => open('pay')}>
                Thu tiền
              </Button>
            )}
            {adjustable && <Button onClick={() => open('line')}>Thêm điều chỉnh</Button>}
            {voidable && (
              <Button danger onClick={() => open('void')}>
                Hủy phiếu
              </Button>
            )}
          </Space>
        }
      >
        <InvoiceHeader detail={detail} />
        {i.locked && (
          <Typography.Paragraph type="secondary">
            Số còn nợ của phiếu này đã chuyển sang phiếu tháng sau; thu tiền ở phiếu mới nhất của học sinh.
          </Typography.Paragraph>
        )}
        <InvoiceLines
          detail={detail}
          extraColumn={(l) =>
            i.status === 'DRAFT' &&
            l.kind === 'MANUAL' && (
              <Button
                size="small"
                type="link"
                danger
                onClick={() => run(() => feesApi.removeLine(invoiceId, l.id), 'Đã xóa dòng', reload)}
              >
                Xóa
              </Button>
            )
          }
        />
      </Card>
      <Card size="small" title="Các lần đóng">
        <PaymentsTable
          payments={detail.payments}
          receiptLink={(p) => <Link to={`/admin/receipts/${p.id}`}>{p.code}</Link>}
        />
      </Card>
      <Modal
        open={!!dialog}
        title={dialog === 'pay' ? 'Thu tiền' : dialog === 'line' ? 'Thêm dòng điều chỉnh' : 'Hủy phiếu'}
        okText={dialog === 'void' ? 'Hủy phiếu' : 'Lưu'}
        okButtonProps={{ danger: dialog === 'void' }}
        cancelText="Đóng"
        onOk={submit}
        onCancel={() => setDialog(undefined)}
      >
        <Form form={form} layout="vertical">
          {dialog === 'pay' && (
            <>
              <Form.Item
                name="amount"
                label={`Số tiền (còn ${formatMoney(i.remaining)})`}
                rules={[{ required: true, message: 'Nhập số tiền' }]}
              >
                <InputNumber min={1} max={i.remaining} step={100000} {...moneyInput} />
              </Form.Item>
              <Form.Item name="method" label="Hình thức" rules={[{ required: true }]}>
                <Select options={options(PAYMENT_METHOD)} />
              </Form.Item>
              <Form.Item name="paidAt" label="Thời điểm nhận" extra="Bỏ trống: bây giờ.">
                <DatePicker showTime format="HH:mm DD/MM/YYYY" style={{ width: '100%' }} />
              </Form.Item>
              <Form.Item name="note" label="Ghi chú">
                <Input maxLength={500} />
              </Form.Item>
            </>
          )}
          {dialog === 'line' && (
            <>
              <Form.Item name="direction" label="Loại" initialValue="minus">
                <Select
                  options={[
                    { value: 'minus', label: 'Giảm / hoàn tiền (trừ vào phiếu)' },
                    { value: 'plus', label: 'Thu thêm (cộng vào phiếu)' },
                  ]}
                />
              </Form.Item>
              <Form.Item name="description" label="Nội dung" rules={[{ required: true, message: 'Nhập nội dung' }]}>
                <Input maxLength={300} />
              </Form.Item>
              <Form.Item name="amount" label="Số tiền" rules={[{ required: true, message: 'Nhập số tiền' }]}>
                <InputNumber min={1} step={10000} {...moneyInput} />
              </Form.Item>
              <Form.Item name="reason" label="Lý do (lưu vào nhật ký)" rules={[{ required: true, message: 'Nhập lý do' }]}>
                <Input.TextArea rows={2} maxLength={500} />
              </Form.Item>
            </>
          )}
          {dialog === 'void' && (
            <Form.Item name="reason" label="Lý do hủy" rules={[{ required: true, message: 'Nhập lý do' }]}>
              <Input.TextArea rows={2} maxLength={500} />
            </Form.Item>
          )}
        </Form>
      </Modal>
    </Space>
  );
}
