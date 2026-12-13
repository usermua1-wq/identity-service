import { App, Badge, Button, Card, Empty, Grid, Input, List, Modal, Space, Tag, Typography } from 'antd';
import { Select } from '../components/Select';
import dayjs from 'dayjs';
import { useCallback, useEffect, useRef, useState } from 'react';
import { messagesApi } from '../api/endpoints';
import { errorMessage } from '../api/errors';
import type { ChatMessage, Conversation, Role } from '../api/types';
import { useAsync } from '../hooks/useAsync';

const ROLE_TAG: Record<Role, { label: string; color: string }> = {
  ADMIN: { label: 'Trung tâm', color: 'purple' },
  TEACHER: { label: 'Giáo viên', color: 'blue' },
  FAMILY: { label: 'Gia đình', color: 'green' },
};

const POLL_MS = 5000;

const when = (v?: string | null) => {
  if (!v) return '';
  const d = dayjs(v);
  return d.isSame(dayjs(), 'day') ? d.format('HH:mm') : d.format('HH:mm DD/MM');
};

/**
 * GV-10 / PH-10: conversations between a family and a teacher of their child, or the center (BR-15, enforced by the
 * server). New messages show up by polling every few seconds; there is no live connection.
 */
export function MessagesPage() {
  const screens = Grid.useBreakpoint();
  const isMobile = !screens.md;
  const [current, setCurrent] = useState<Conversation>();
  const [picking, setPicking] = useState(false);
  const { data: conversations, loading, reload } = useAsync(() => messagesApi.conversations(), []);

  useEffect(() => {
    const timer = window.setInterval(() => void reload(), 15000);
    return () => window.clearInterval(timer);
  }, [reload]);

  const list = (
    <List
      loading={loading}
      dataSource={conversations ?? []}
      locale={{ emptyText: <Empty description="Chưa có cuộc trò chuyện" /> }}
      renderItem={(c) => (
        <List.Item
          onClick={() => setCurrent(c)}
          style={{ cursor: 'pointer', padding: '10px 12px', background: current?.id === c.id ? '#f0f5ff' : undefined }}
        >
          <Space orientation="vertical" size={0} style={{ width: '100%', minWidth: 0 }}>
            <Space style={{ justifyContent: 'space-between', width: '100%' }}>
              <Space size={4}>
                <Typography.Text strong={c.unread > 0}>{c.otherName}</Typography.Text>
                <Tag color={ROLE_TAG[c.otherRole].color}>{ROLE_TAG[c.otherRole].label}</Tag>
              </Space>
              <Space size={4}>
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  {when(c.lastMessageAt)}
                </Typography.Text>
                <Badge count={c.unread} />
              </Space>
            </Space>
            {c.otherDetail && (
              <Typography.Text type="secondary" style={{ fontSize: 12 }} ellipsis>
                {c.otherDetail}
              </Typography.Text>
            )}
            <Typography.Text type={c.unread > 0 ? undefined : 'secondary'} ellipsis style={{ maxWidth: '100%' }}>
              {c.lastMessage ?? 'Chưa có tin nhắn'}
            </Typography.Text>
          </Space>
        </List.Item>
      )}
    />
  );

  const chat = current ? (
    <ChatPane
      key={current.id}
      conversation={current}
      onBack={isMobile ? () => setCurrent(undefined) : undefined}
      onChanged={reload}
    />
  ) : (
    <Empty description="Chọn một cuộc trò chuyện" style={{ marginTop: 48 }} />
  );

  return (
    <Card
      title="Tin nhắn"
      extra={
        <Button type="primary" onClick={() => setPicking(true)}>
          Nhắn tin mới
        </Button>
      }
      styles={{ body: { padding: isMobile ? 8 : 16 } }}
    >
      {isMobile ? (
        current ? chat : list
      ) : (
        <div style={{ display: 'flex', gap: 16, minHeight: 480 }}>
          <div style={{ width: 320, borderRight: '1px solid #f0f0f0', overflowY: 'auto', maxHeight: '70vh' }}>{list}</div>
          <div style={{ flex: 1, minWidth: 0 }}>{chat}</div>
        </div>
      )}
      <ContactPicker
        open={picking}
        onClose={() => setPicking(false)}
        onOpened={async (c) => {
          setPicking(false);
          setCurrent(c);
          await reload();
        }}
      />
    </Card>
  );
}

function ContactPicker({
  open,
  onClose,
  onOpened,
}: {
  open: boolean;
  onClose: () => void;
  onOpened: (c: Conversation) => void;
}) {
  const { message } = App.useApp();
  const [userId, setUserId] = useState<string>();
  const { data: contacts, loading } = useAsync(async () => (open ? messagesApi.contacts() : []), [open]);
  return (
    <Modal
      title="Nhắn tin mới"
      open={open}
      onCancel={onClose}
      okText="Mở trò chuyện"
      okButtonProps={{ disabled: !userId }}
      onOk={async () => {
        if (!userId) return;
        try {
          onOpened(await messagesApi.open(userId));
          setUserId(undefined);
        } catch (e) {
          message.error(errorMessage(e));
        }
      }}
    >
      <Typography.Paragraph type="secondary">
        Gia đình nhắn được với trung tâm và giáo viên đang dạy con mình; giáo viên nhắn được với gia đình học sinh lớp mình.
      </Typography.Paragraph>
      <Select
        showSearch={{ optionFilterProp: 'label' }}
        loading={loading}
        placeholder="Chọn người nhận"
        style={{ width: '100%' }}
        value={userId}
        onChange={setUserId}
        options={(contacts ?? []).map((c) => ({
          value: c.userId,
          label: `${c.name}${c.detail ? ` – ${c.detail}` : ''}`,
        }))}
      />
    </Modal>
  );
}

function ChatPane({
  conversation,
  onBack,
  onChanged,
}: {
  conversation: Conversation;
  onBack?: () => void;
  onChanged: () => unknown;
}) {
  const { message } = App.useApp();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const bottom = useRef<HTMLDivElement>(null);
  const lastId = useRef<number>(0);

  const load = useCallback(async () => {
    const page = await messagesApi.messages(conversation.id, 0, 100);
    const items = [...page.items].reverse();
    setMessages(items);
    const newest = items.length ? items[items.length - 1].id : 0;
    if (newest !== lastId.current) {
      lastId.current = newest;
      window.setTimeout(() => bottom.current?.scrollIntoView({ block: 'end' }), 0);
    }
  }, [conversation.id]);

  useEffect(() => {
    let first = true;
    const tick = () =>
      load()
        .then(() => {
          if (first) {
            first = false;
            void onChanged(); // the list's unread count drops once opened
          }
        })
        .catch((e) => message.error(errorMessage(e)));
    void tick();
    const timer = window.setInterval(() => void load().catch(() => undefined), POLL_MS);
    return () => window.clearInterval(timer);
  }, [load]);

  const send = async () => {
    const content = text.trim();
    if (!content) return;
    setSending(true);
    try {
      await messagesApi.send(conversation.id, content);
      setText('');
      await load();
      await onChanged();
    } catch (e) {
      message.error(errorMessage(e));
    } finally {
      setSending(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '70vh' }}>
      <Space style={{ marginBottom: 8 }}>
        {onBack && <Button onClick={onBack}>‹ Quay lại</Button>}
        <Typography.Text strong>{conversation.otherName}</Typography.Text>
        <Tag color={ROLE_TAG[conversation.otherRole].color}>{ROLE_TAG[conversation.otherRole].label}</Tag>
      </Space>
      <div style={{ flex: 1, overflowY: 'auto', background: '#fafafa', padding: 12, borderRadius: 8 }}>
        {messages.length === 0 && <Empty description="Chưa có tin nhắn" />}
        {messages.map((m) => (
          <div key={m.id} style={{ display: 'flex', justifyContent: m.mine ? 'flex-end' : 'flex-start', marginBottom: 8 }}>
            <div
              style={{
                maxWidth: '80%',
                background: m.mine ? '#1677ff' : '#fff',
                color: m.mine ? '#fff' : undefined,
                border: m.mine ? undefined : '1px solid #f0f0f0',
                borderRadius: 12,
                padding: '6px 12px',
                whiteSpace: 'pre-wrap',
                wordBreak: 'break-word',
              }}
            >
              {m.content}
              <div style={{ fontSize: 11, opacity: 0.75, textAlign: 'right' }}>
                {when(m.createdAt)}
                {m.mine && (m.readAt ? ' · Đã xem' : ' · Đã gửi')}
              </div>
            </div>
          </div>
        ))}
        <div ref={bottom} />
      </div>
      {conversation.canSend ? (
        <Space.Compact style={{ marginTop: 8, width: '100%' }}>
          <Input.TextArea
            value={text}
            onChange={(e) => setText(e.target.value)}
            autoSize={{ minRows: 1, maxRows: 4 }}
            maxLength={2000}
            placeholder="Nhập tin nhắn (Enter để gửi, Shift+Enter xuống dòng)"
            onPressEnter={(e) => {
              if (!e.shiftKey) {
                e.preventDefault();
                void send();
              }
            }}
          />
          <Button type="primary" loading={sending} onClick={send}>
            Gửi
          </Button>
        </Space.Compact>
      ) : (
        <Typography.Text type="secondary" style={{ marginTop: 8 }}>
          Giáo viên không còn dạy học sinh của gia đình này, nên không gửi thêm tin nhắn được. Lịch sử vẫn xem được.
        </Typography.Text>
      )}
    </div>
  );
}
