import { Button, Card, Checkbox, DatePicker, Descriptions, Drawer, Form, Input, Modal, Progress, Radio, Space, Table, Tag, Typography } from 'antd';
import { Select } from '../components/Select';
import type { Dayjs } from 'dayjs';
import dayjs from 'dayjs';
import { useState } from 'react';
import { announcementsApi, catalogApi, classesApi, teacherPortalApi } from '../api/endpoints';
import type { Announcement, AnnouncementInput, AnnouncementScope, AnnouncementStatus } from '../api/types';
import { useAsync, useRunner } from '../hooks/useAsync';
import { subjectLabel } from './labels';

const STATUS: Record<AnnouncementStatus, { label: string; color: string }> = {
  SCHEDULED: { label: 'Hẹn giờ', color: 'gold' },
  SENT: { label: 'Đã gửi', color: 'green' },
  CANCELLED: { label: 'Đã hủy', color: 'default' },
};

const SCOPES: { value: AnnouncementScope; label: string }[] = [
  { value: 'ALL', label: 'Toàn trung tâm' },
  { value: 'CLASS', label: 'Theo lớp' },
  { value: 'SUBJECT', label: 'Theo môn' },
  { value: 'DEBTORS', label: 'Gia đình còn nợ học phí' },
];

const time = (v?: string | null) => (v ? dayjs(v).format('HH:mm DD/MM/YYYY') : '—');

function ReadRate({ a }: { a: Announcement }) {
  if (a.status !== 'SENT') return <>—</>;
  const percent = a.recipients === 0 ? 0 : Math.round((a.read * 100) / a.recipients);
  return (
    <Space orientation="vertical" size={0} style={{ minWidth: 120 }}>
      <Progress percent={percent} size="small" />
      <Typography.Text type="secondary" style={{ fontSize: 12 }}>
        {a.read}/{a.recipients} đã đọc{a.requireAck ? ` · ${a.acknowledged} xác nhận` : ''}
      </Typography.Text>
    </Space>
  );
}

/**
 * AD-11 (mode admin: every audience) and GV-09 (mode teacher: one of the teacher's classes). Sent announcements show
 * how many recipients read and confirmed them; the detail lists each recipient.
 */
export function AnnouncementsPage({ mode }: { mode: 'admin' | 'teacher' }) {
  const apiFor = announcementsApi(mode === 'admin' ? '/admin' : '/teacher');
  const run = useRunner();
  const [page, setPage] = useState(0);
  const [composing, setComposing] = useState(false);
  const [openId, setOpenId] = useState<string>();
  const { data, loading, reload } = useAsync(() => apiFor.list(page, 20), [page, mode]);

  return (
    <Card
      title={mode === 'admin' ? 'Thông báo' : 'Thông báo lớp'}
      extra={
        <Button type="primary" onClick={() => setComposing(true)}>
          Soạn thông báo
        </Button>
      }
    >
      <Table<Announcement>
        rowKey="id"
        size="small"
        loading={loading}
        dataSource={data?.items}
        onRow={(a) => ({ onClick: () => setOpenId(a.id), style: { cursor: 'pointer' } })}
        pagination={{
          current: page + 1,
          pageSize: 20,
          total: data?.totalElements,
          showSizeChanger: false,
          onChange: (p) => setPage(p - 1),
        }}
        columns={[
          {
            title: 'Tiêu đề',
            key: 'title',
            render: (_, a) => (
              <Space orientation="vertical" size={0}>
                <Typography.Text strong>{a.title}</Typography.Text>
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  {a.scopeName}
                  {mode === 'admin' ? ` · ${a.senderName}` : ''}
                </Typography.Text>
              </Space>
            ),
          },
          {
            title: 'Trạng thái',
            key: 'status',
            render: (_, a) => (
              <Space orientation="vertical" size={0}>
                <Tag color={STATUS[a.status].color}>{STATUS[a.status].label}</Tag>
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  {a.status === 'SCHEDULED' ? time(a.scheduledAt) : time(a.sentAt ?? a.createdAt)}
                </Typography.Text>
              </Space>
            ),
          },
          { title: 'Đã đọc', key: 'read', render: (_, a) => <ReadRate a={a} />, responsive: ['sm'] },
        ]}
      />
      <ComposeModal
        mode={mode}
        open={composing}
        onClose={() => setComposing(false)}
        onSubmit={async (body) => {
          const ok = await run(
            () => apiFor.create(body),
            body.scheduledAt ? 'Đã hẹn giờ gửi thông báo' : 'Đã gửi thông báo',
            reload,
          );
          if (ok) setComposing(false);
        }}
      />
      <DetailDrawer
        id={openId}
        mode={mode}
        onClose={() => setOpenId(undefined)}
        onCancelled={reload}
      />
    </Card>
  );
}

interface ComposeValues {
  title: string;
  content: string;
  attachment?: string;
  scope: AnnouncementScope;
  classId?: string;
  subjectId?: string;
  audience?: 'FAMILIES' | 'TEACHERS' | 'BOTH';
  requireAck?: boolean;
  scheduledAt?: Dayjs;
}

function ComposeModal({
  mode,
  open,
  onClose,
  onSubmit,
}: {
  mode: 'admin' | 'teacher';
  open: boolean;
  onClose: () => void;
  onSubmit: (body: AnnouncementInput) => Promise<void>;
}) {
  const [form] = Form.useForm<ComposeValues>();
  const scope = Form.useWatch('scope', form);
  const { data: classes } = useAsync(
    async () =>
      !open
        ? []
        : mode === 'admin'
          ? (await classesApi.list({ size: 200 })).items.filter((c) => c.status !== 'CLOSED')
          : (await teacherPortalApi.classes()).filter((c) => c.status !== 'CLOSED'),
    [open, mode],
  );
  const { data: subjects } = useAsync(async () => (open && mode === 'admin' ? catalogApi.subjects() : []), [open, mode]);

  return (
    <Modal
      title="Soạn thông báo"
      open={open}
      onCancel={onClose}
      okText="Gửi"
      destroyOnHidden
      onOk={() => form.submit()}
    >
      <Form<ComposeValues>
        form={form}
        layout="vertical"
        preserve={false}
        initialValues={{ scope: mode === 'admin' ? 'ALL' : 'CLASS', audience: 'FAMILIES', requireAck: false }}
        onFinish={(v) =>
          onSubmit({
            title: v.title,
            content: v.content,
            attachment: v.attachment || null,
            scope: v.scope,
            scopeRef: v.scope === 'CLASS' ? v.classId : v.scope === 'SUBJECT' ? v.subjectId : null,
            audience: v.scope === 'ALL' ? v.audience : null,
            requireAck: !!v.requireAck,
            scheduledAt: v.scheduledAt ? v.scheduledAt.toISOString() : null,
          })
        }
      >
        {mode === 'admin' && (
          <Form.Item name="scope" label="Gửi đến">
            <Select options={SCOPES} />
          </Form.Item>
        )}
        {scope === 'ALL' && (
          <Form.Item name="audience" label="Người nhận">
            <Radio.Group
              optionType="button"
              options={[
                { value: 'FAMILIES', label: 'Gia đình' },
                { value: 'TEACHERS', label: 'Giáo viên' },
                { value: 'BOTH', label: 'Cả hai' },
              ]}
            />
          </Form.Item>
        )}
        {scope === 'CLASS' && (
          <Form.Item name="classId" label="Lớp" rules={[{ required: true, message: 'Chọn lớp' }]}>
            <Select
              showSearch={{ optionFilterProp: 'label' }}
              placeholder="Chọn lớp"
              options={(classes ?? []).map((c) => ({ value: c.id, label: c.name }))}
            />
          </Form.Item>
        )}
        {scope === 'SUBJECT' && (
          <Form.Item name="subjectId" label="Môn" rules={[{ required: true, message: 'Chọn môn' }]}>
            <Select placeholder="Chọn môn" options={(subjects ?? []).map((s) => ({ value: s.id, label: subjectLabel(s) }))} />
          </Form.Item>
        )}
        {(scope === 'CLASS' || scope === 'SUBJECT') && (
          <Typography.Paragraph type="secondary" style={{ marginTop: -8 }}>
            Gửi cho gia đình của học sinh đang học (kể cả học thử, bảo lưu); học sinh đã nghỉ không nhận.
          </Typography.Paragraph>
        )}
        {scope === 'DEBTORS' && (
          <Typography.Paragraph type="secondary">
            Gửi cho gia đình có phiếu thu mới nhất còn nợ, kể cả học sinh đã nghỉ.
          </Typography.Paragraph>
        )}
        <Form.Item name="title" label="Tiêu đề" rules={[{ required: true, whitespace: true, message: 'Nhập tiêu đề' }]}>
          <Input maxLength={200} />
        </Form.Item>
        <Form.Item name="content" label="Nội dung" rules={[{ required: true, whitespace: true, message: 'Nhập nội dung' }]}>
          <Input.TextArea rows={5} maxLength={5000} showCount />
        </Form.Item>
        <Form.Item
          name="attachment"
          label="Link đính kèm (không bắt buộc)"
          rules={[{ pattern: /^\s*https?:\/\/\S+\s*$/, message: 'Link phải bắt đầu bằng http:// hoặc https://' }]}
        >
          <Input placeholder="https://drive.google.com/..." />
        </Form.Item>
        <Form.Item name="requireAck" valuePropName="checked">
          <Checkbox>Yêu cầu người nhận bấm "Xác nhận đã đọc"</Checkbox>
        </Form.Item>
        <Form.Item name="scheduledAt" label="Hẹn giờ gửi (để trống: gửi ngay)">
          <DatePicker
            showTime={{ format: 'HH:mm' }}
            format="HH:mm DD/MM/YYYY"
            disabledDate={(d) => d.isBefore(dayjs().startOf('day'))}
            style={{ width: '100%' }}
          />
        </Form.Item>
      </Form>
    </Modal>
  );
}

function DetailDrawer({
  id,
  mode,
  onClose,
  onCancelled,
}: {
  id?: string;
  mode: 'admin' | 'teacher';
  onClose: () => void;
  onCancelled: () => unknown;
}) {
  const apiFor = announcementsApi(mode === 'admin' ? '/admin' : '/teacher');
  const run = useRunner();
  const { data, loading, reload } = useAsync(async () => (id ? apiFor.get(id) : undefined), [id, mode]);
  const a = data?.announcement;
  return (
    <Drawer open={!!id} onClose={onClose} title={a?.title ?? 'Thông báo'} size="large" loading={loading}>
      {a && (
        <Space orientation="vertical" size={16} style={{ width: '100%' }}>
          <Descriptions column={1} size="small" bordered>
            <Descriptions.Item label="Gửi đến">{a.scopeName}</Descriptions.Item>
            <Descriptions.Item label="Người gửi">{a.senderName}</Descriptions.Item>
            <Descriptions.Item label="Trạng thái">
              <Tag color={STATUS[a.status].color}>{STATUS[a.status].label}</Tag>
              {a.status === 'SCHEDULED' ? `lúc ${time(a.scheduledAt)}` : a.sentAt ? time(a.sentAt) : ''}
            </Descriptions.Item>
            {a.status === 'SENT' && (
              <Descriptions.Item label="Đã đọc">
                <ReadRate a={a} />
              </Descriptions.Item>
            )}
            {a.attachment && (
              <Descriptions.Item label="Đính kèm">
                <a href={a.attachment} target="_blank" rel="noreferrer">
                  {a.attachment}
                </a>
              </Descriptions.Item>
            )}
          </Descriptions>
          <Typography.Paragraph style={{ whiteSpace: 'pre-wrap' }}>{a.content}</Typography.Paragraph>
          {a.status === 'SCHEDULED' && (
            <Button
              danger
              onClick={() =>
                run(() => apiFor.cancel(a.id), 'Đã hủy thông báo hẹn giờ', async () => {
                  await reload();
                  await onCancelled();
                })
              }
            >
              Hủy gửi
            </Button>
          )}
          {a.status === 'SENT' && (
            <Table
              rowKey="userId"
              size="small"
              pagination={{ pageSize: 20, showSizeChanger: false }}
              dataSource={data?.recipients}
              columns={[
                {
                  title: 'Người nhận',
                  key: 'name',
                  render: (_, r) => (
                    <Space orientation="vertical" size={0}>
                      <span>{r.fullName ?? r.username}</span>
                      <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                        {r.username} · {r.role === 'FAMILY' ? 'Gia đình' : r.role === 'TEACHER' ? 'Giáo viên' : 'Admin'}
                      </Typography.Text>
                    </Space>
                  ),
                },
                {
                  title: 'Đã đọc',
                  key: 'read',
                  render: (_, r) => (r.readAt ? time(r.readAt) : <Tag>Chưa đọc</Tag>),
                  filters: [
                    { text: 'Đã đọc', value: true },
                    { text: 'Chưa đọc', value: false },
                  ],
                  onFilter: (v, r) => !!r.readAt === v,
                },
                ...(a.requireAck
                  ? [{ title: 'Xác nhận', key: 'ack', render: (_: unknown, r: { ackAt?: string | null }) => (r.ackAt ? time(r.ackAt) : '—') }]
                  : []),
              ]}
            />
          )}
        </Space>
      )}
    </Drawer>
  );
}
