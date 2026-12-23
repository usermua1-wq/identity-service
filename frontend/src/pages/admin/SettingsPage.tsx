import { Button, Card, Form, InputNumber, Space, Table, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useEffect } from 'react';
import { systemApi } from '../../api/endpoints';
import type { Setting, SettingKey } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';

/** What each parameter means, and its unit. */
export const SETTING_LABELS: Record<SettingKey, { label: string; unit: string; help: string }> = {
  ABSENCE_NOTICE_LEAD_MINUTES: {
    label: 'Hạn báo nghỉ',
    unit: 'phút trước giờ học',
    help: 'Gia đình phải báo nghỉ trước giờ bắt đầu buổi ít nhất bấy nhiêu phút (0: đến sát giờ học).',
  },
  MAX_MAKEUPS_PER_MONTH: {
    label: 'Số buổi học bù tối đa',
    unit: 'buổi / học sinh / lớp / tháng',
    help: 'BR-07, tính theo tháng của buổi nghỉ.',
  },
  ATTENDANCE_EDIT_HOURS: {
    label: 'Thời hạn sửa điểm danh',
    unit: 'giờ sau khi buổi kết thúc',
    help: 'BR-05: quá hạn thì giáo viên không sửa được, Admin vẫn sửa được.',
  },
  INVOICE_DAY: {
    label: 'Ngày lập phiếu thu hằng tháng',
    unit: 'ngày trong tháng',
    help: 'Job lập phiếu nháp chạy 2h sáng mỗi ngày và chỉ lập vào ngày này (1–28).',
  },
  INVOICE_DUE_DAYS: {
    label: 'Hạn đóng học phí',
    unit: 'ngày sau khi phát hành phiếu',
    help: 'Áp dụng cho phiếu phát hành từ nay.',
  },
  FEE_REMINDER_DAYS: {
    label: 'Nhắc trước hạn đóng',
    unit: 'ngày',
    help: 'Gia đình được nhắc một lần khi còn bấy nhiêu ngày đến hạn (0: tắt).',
  },
  LOW_SCORE_PERCENT: {
    label: 'Ngưỡng điểm thấp',
    unit: '% thang điểm',
    help: 'Điểm đã công bố dưới ngưỡng này thì cảnh báo gia đình.',
  },
  FREQUENT_ABSENCES: {
    label: 'Ngưỡng "vắng nhiều"',
    unit: 'buổi vắng / tháng',
    help: 'Từ số buổi này học sinh vào danh sách vắng nhiều ở thống kê của giáo viên.',
  },
};

/** AD-13: business parameters; a change takes effect at once, without changing code or restarting. */
export function SettingsPage() {
  const run = useRunner();
  const [form] = Form.useForm<Record<SettingKey, number>>();
  const { data, loading, reload } = useAsync(() => systemApi.settings(), []);

  // The data reloads when the tab is shown again; values typed but not saved stay.
  useEffect(() => {
    const untouched = (data ?? []).filter((s) => !form.isFieldTouched(s.key));
    form.setFieldsValue(Object.fromEntries(untouched.map((s) => [s.key, s.value])) as Record<SettingKey, number>);
  }, [data, form]);
  const reloadSaved = (keys: SettingKey[]) => {
    form.setFields(keys.map((name) => ({ name, touched: false })));
    return reload();
  };

  const save = async () => {
    const values = await form.validateFields();
    const changed = Object.fromEntries(
      (data ?? []).filter((s) => values[s.key] !== s.value).map((s) => [s.key, values[s.key]]),
    );
    if (Object.keys(changed).length === 0) return;
    await run(() => systemApi.saveSettings(changed), 'Đã lưu cấu hình, có hiệu lực ngay', () =>
      reloadSaved(Object.keys(changed) as SettingKey[]),
    );
  };

  return (
    <Card
      title="Cấu hình"
      extra={
        <Button type="primary" onClick={save}>
          Lưu thay đổi
        </Button>
      }
    >
      <Typography.Paragraph type="secondary">
        Giá trị mặc định lấy từ file cấu hình của server. Thay đổi ở đây có hiệu lực ngay và được ghi vào nhật ký hệ thống.
      </Typography.Paragraph>
      <Form form={form} component={false}>
        <Table<Setting>
          rowKey="key"
          size="small"
          loading={loading}
          pagination={false}
          dataSource={data}
          columns={[
            {
              title: 'Tham số',
              key: 'label',
              render: (_, s) => (
                <Space orientation="vertical" size={0}>
                  <Typography.Text strong>{SETTING_LABELS[s.key].label}</Typography.Text>
                  <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                    {SETTING_LABELS[s.key].help}
                  </Typography.Text>
                </Space>
              ),
            },
            {
              title: 'Giá trị',
              key: 'value',
              width: 260,
              render: (_, s) => (
                <Space orientation="vertical" size={0}>
                  <Space>
                    <Form.Item
                      name={s.key}
                      noStyle
                      rules={[{ required: true, type: 'number', min: s.min, max: s.max, message: `Từ ${s.min} đến ${s.max}` }]}
                    >
                      <InputNumber<number> min={s.min} max={s.max} precision={0} style={{ width: 100 }} />
                    </Form.Item>
                    <Typography.Text type="secondary">{SETTING_LABELS[s.key].unit}</Typography.Text>
                  </Space>
                  <Space size={4} wrap>
                    <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                      Mặc định {s.defaultValue}
                    </Typography.Text>
                    {s.changed && (
                      <>
                        <Tag color="blue">Đã đổi</Tag>
                        <Button
                          size="small"
                          type="link"
                          onClick={() => run(() => systemApi.saveSettings({ [s.key]: null }), 'Đã về mặc định', () => reloadSaved([s.key]))}
                        >
                          Về mặc định
                        </Button>
                      </>
                    )}
                  </Space>
                  {s.updatedAt && (
                    <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                      Sửa lúc {dayjs(s.updatedAt).format('HH:mm DD/MM/YYYY')} bởi {s.updatedBy}
                    </Typography.Text>
                  )}
                </Space>
              ),
            },
          ]}
        />
      </Form>
    </Card>
  );
}
