import { App, Button, Card, DatePicker, Form, InputNumber, Modal, Table, Tag, Typography } from 'antd';
import { Select } from '../../components/Select';
import dayjs from 'dayjs';
import { useState } from 'react';
import { feesApi } from '../../api/endpoints';
import type { FeePlan, FeeType } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { FEE_TYPE, ISO_DATE, formatDate, formatMoney, options } from '../labels';

/** AD-10: the class's fee plans. A new price is added from a date; plans in effect are kept as history. */
export function FeePlansCard({ classId, editable }: { classId: string; editable: boolean }) {
  const { modal } = App.useApp();
  const run = useRunner();
  const [adding, setAdding] = useState(false);
  const [form] = Form.useForm<{ type: FeeType; unitPrice: number; effectiveFrom: dayjs.Dayjs }>();
  const { data: plans, loading, reload } = useAsync(() => feesApi.plans(classId), [classId]);
  const today = dayjs().format(ISO_DATE);
  const current = (plans ?? []).find((p) => p.effectiveFrom <= today);

  return (
    <Card
      size="small"
      title="Mức học phí"
      extra={
        editable && (
          <Button
            size="small"
            onClick={() => {
              form.setFieldsValue({ type: current?.type ?? 'MONTHLY', unitPrice: current?.unitPrice, effectiveFrom: dayjs() });
              setAdding(true);
            }}
          >
            Thêm mức phí
          </Button>
        )
      }
    >
      <Table<FeePlan>
        rowKey="id"
        size="small"
        loading={loading}
        pagination={false}
        dataSource={plans}
        locale={{ emptyText: 'Chưa có mức phí: lớp này sẽ không được lập phiếu thu.' }}
        columns={[
          {
            title: 'Từ ngày',
            dataIndex: 'effectiveFrom',
            render: (d: string, p) => (
              <>
                {formatDate(d)} {p.id === current?.id && <Tag color="green">Đang áp dụng</Tag>}
              </>
            ),
          },
          { title: 'Hình thức', dataIndex: 'type', render: (t: FeeType) => FEE_TYPE[t] },
          {
            title: 'Đơn giá',
            key: 'price',
            render: (_, p) => `${formatMoney(p.unitPrice)}${p.type === 'MONTHLY' ? ' / tháng' : ' / buổi'}`,
          },
          {
            title: '',
            key: 'actions',
            render: (_, p) =>
              editable &&
              p.effectiveFrom > today && (
                <Button
                  size="small"
                  danger
                  onClick={() =>
                    modal.confirm({
                      title: 'Xóa mức phí chưa áp dụng này?',
                      okText: 'Xóa',
                      cancelText: 'Không',
                      onOk: () => run(() => feesApi.deletePlan(classId, p.id), 'Đã xóa mức phí', reload),
                    })
                  }
                >
                  Xóa
                </Button>
              ),
          },
        ]}
      />
      <Modal
        open={adding}
        title="Thêm mức học phí"
        okText="Lưu"
        cancelText="Đóng"
        onCancel={() => setAdding(false)}
        onOk={async () => {
          const v = await form.validateFields();
          const ok = await run(
            () => feesApi.createPlan(classId, { type: v.type, unitPrice: v.unitPrice, effectiveFrom: v.effectiveFrom.format(ISO_DATE) }),
            'Đã thêm mức phí',
            reload,
          );
          if (ok) setAdding(false);
        }}
      >
        <Form form={form} layout="vertical">
          <Form.Item name="type" label="Hình thức" rules={[{ required: true }]}>
            <Select options={options(FEE_TYPE)} />
          </Form.Item>
          <Form.Item name="unitPrice" label="Đơn giá (đồng)" rules={[{ required: true, message: 'Nhập đơn giá' }]}>
            <InputNumber<number>
              min={0}
              step={10000}
              style={{ width: '100%' }}
              formatter={(v) => `${v ?? ''}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.')}
              parser={(v) => Number((v ?? '').replace(/\./g, ''))}
            />
          </Form.Item>
          <Form.Item name="effectiveFrom" label="Áp dụng từ ngày" rules={[{ required: true, message: 'Chọn ngày' }]}>
            <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
          </Form.Item>
          <Typography.Text type="secondary">
            Theo tháng: vào lớp giữa tháng hoặc trung tâm hủy buổi không bù thì tính theo tỉ lệ số buổi. Học thử không
            tính phí.
          </Typography.Text>
        </Form>
      </Modal>
    </Card>
  );
}
