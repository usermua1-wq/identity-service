import { App, Button, Card, Empty, Modal, Radio, Segmented, Space, Table, Tag, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { absencesApi } from '../../api/endpoints';
import type { Absence } from '../../api/types';
import { useAsync, useRunner } from '../../hooks/useAsync';
import { formatSessionTime } from '../labels';

type View = 'waiting' | 'done' | 'all';

/** AD-09: absences families reported, and giving them a makeup session (BR-07). */
export function AbsencesPage() {
  const { modal } = App.useApp();
  const run = useRunner();
  const [view, setView] = useState<View>('waiting');
  const [page, setPage] = useState(0);
  const [assigning, setAssigning] = useState<Absence>();
  const { data, loading, reload } = useAsync(
    () =>
      absencesApi.search({
        status: view === 'all' ? undefined : 'ACTIVE',
        hasMakeup: view === 'waiting' ? false : view === 'done' ? true : undefined,
        page,
        size: 20,
      }),
    [view, page],
  );

  const columns: ColumnsType<Absence> = [
    {
      title: 'Học sinh',
      key: 'student',
      render: (_, a) => (
        <Link to={`/admin/students/${a.studentId}`}>
          {a.studentCode} · {a.studentName}
        </Link>
      ),
    },
    {
      title: 'Buổi nghỉ',
      key: 'session',
      render: (_, a) => (
        <>
          <Link to={`/admin/sessions/${a.session.id}`}>{formatSessionTime(a.session)}</Link>
          <div>
            <Typography.Text type="secondary">{a.session.className}</Typography.Text>
          </div>
        </>
      ),
    },
    { title: 'Lý do', dataIndex: 'reason', responsive: ['md'], render: (r?: string) => r || '—' },
    {
      title: 'Báo lúc',
      dataIndex: 'createdAt',
      responsive: ['lg'],
      render: (t: string) => dayjs(t).format('HH:mm DD/MM'),
    },
    {
      title: 'Học bù',
      key: 'makeup',
      render: (_, a) =>
        a.status === 'CANCELLED' ? (
          <Tag>Gia đình đã hủy báo nghỉ</Tag>
        ) : a.makeupSession ? (
          <>
            <Link to={`/admin/sessions/${a.makeupSession.id}`}>{formatSessionTime(a.makeupSession)}</Link>
            <div>
              <Typography.Text type="secondary">{a.makeupSession.className}</Typography.Text>
            </div>
          </>
        ) : (
          <Tag color="orange">Chưa xếp</Tag>
        ),
    },
    {
      title: '',
      key: 'actions',
      render: (_, a) =>
        a.status === 'ACTIVE' && (
          <Space wrap>
            <Button size="small" onClick={() => setAssigning(a)}>
              {a.makeupSession ? 'Đổi buổi bù' : 'Xếp bù'}
            </Button>
            {a.makeupSession && (
              <Button
                size="small"
                danger
                onClick={() =>
                  modal.confirm({
                    title: 'Bỏ buổi bù này?',
                    content: 'Gia đình sẽ nhận được thông báo.',
                    okText: 'Bỏ buổi bù',
                    cancelText: 'Không',
                    onOk: () => run(() => absencesApi.removeMakeup(a.id), 'Đã bỏ buổi bù', reload),
                  })
                }
              >
                Bỏ bù
              </Button>
            )}
          </Space>
        ),
    },
  ];

  return (
    <Card title="Báo nghỉ & học bù">
      <Segmented
        style={{ marginBottom: 16 }}
        value={view}
        onChange={(v) => {
          setView(v as View);
          setPage(0);
        }}
        options={[
          { value: 'waiting', label: 'Chờ xếp bù' },
          { value: 'done', label: 'Đã xếp bù' },
          { value: 'all', label: 'Tất cả' },
        ]}
      />
      <Table
        rowKey="id"
        size="small"
        loading={loading}
        columns={columns}
        dataSource={data?.items}
        locale={{ emptyText: <Empty description="Không có báo nghỉ nào" /> }}
        pagination={{
          current: page + 1,
          pageSize: 20,
          total: data?.totalElements,
          onChange: (p) => setPage(p - 1),
          showSizeChanger: false,
        }}
      />
      {assigning && (
        <MakeupModal
          absence={assigning}
          onClose={() => setAssigning(undefined)}
          onDone={async () => {
            setAssigning(undefined);
            await reload();
          }}
        />
      )}
    </Card>
  );
}

function MakeupModal({ absence, onClose, onDone }: { absence: Absence; onClose: () => void; onDone: () => void }) {
  const run = useRunner();
  const [choice, setChoice] = useState<string>();
  const { data: options, loading } = useAsync(() => absencesApi.makeupOptions(absence.id), [absence.id]);
  return (
    <Modal
      open
      title={`Xếp bù cho ${absence.studentName}`}
      okText="Xếp bù"
      cancelText="Đóng"
      okButtonProps={{ disabled: !choice }}
      onCancel={onClose}
      onOk={() => run(() => absencesApi.assignMakeup(absence.id, choice!), 'Đã xếp bù và báo cho gia đình', onDone)}
    >
      <Typography.Paragraph type="secondary">
        Buổi nghỉ: {formatSessionTime(absence.session)} · {absence.session.className}. Các buổi dưới đây cùng môn, chưa
        diễn ra và còn chỗ.
      </Typography.Paragraph>
      {loading ? (
        <Card loading size="small" />
      ) : (options ?? []).length === 0 ? (
        <Empty description="Không có buổi phù hợp trong 8 tuần tới" />
      ) : (
        <Radio.Group value={choice} onChange={(e) => setChoice(e.target.value)} style={{ width: '100%' }}>
          <Space orientation="vertical" style={{ width: '100%', maxHeight: 360, overflowY: 'auto' }}>
            {options!.map((s) => (
              <Radio key={s.id} value={s.id}>
                {formatSessionTime(s)} · {s.className} · phòng {s.roomName} · GV {s.teacherName}
                {s.type === 'MAKEUP' && <Tag color="purple" style={{ marginLeft: 6 }}>Buổi bù</Tag>}
              </Radio>
            ))}
          </Space>
        </Radio.Group>
      )}
    </Modal>
  );
}
