import { Alert, Button, Card, Space, Table, Typography } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { systemApi } from '../../api/endpoints';
import { useAsync, useRunner } from '../../hooks/useAsync';

const size = (bytes: number) =>
  bytes >= 1024 * 1024 ? `${(bytes / 1024 / 1024).toFixed(1)} MB` : `${Math.max(1, Math.round(bytes / 1024))} KB`;

/** AD-13: backups of the whole database (mysqldump), made now or nightly, downloadable. */
export function BackupsPage() {
  const run = useRunner();
  const [working, setWorking] = useState(false);
  const { data, loading, reload } = useAsync(() => systemApi.backups(), []);

  return (
    <Card
      title="Sao lưu dữ liệu"
      extra={
        <Button
          type="primary"
          loading={working}
          onClick={async () => {
            setWorking(true);
            await run(() => systemApi.backup(), 'Đã sao lưu xong', reload);
            setWorking(false);
          }}
        >
          Sao lưu ngay
        </Button>
      }
    >
      <Space orientation="vertical" size={16} style={{ width: '100%' }}>
        <Alert
          type="info"
          showIcon
          title="Server tự sao lưu mỗi đêm và giữ các bản gần nhất. Hãy tải bản sao lưu về và cất ở nơi khác (ổ cứng ngoài, Google Drive)."
          description={
            <Typography.Text>
              Khôi phục (làm tay, sẽ ghi đè dữ liệu hiện có):{' '}
              <Typography.Text code copyable>
                mysql -u root -p identity_service &lt; backup-....sql
              </Typography.Text>
            </Typography.Text>
          }
        />
        <Table
          rowKey="name"
          size="small"
          loading={loading}
          dataSource={data}
          pagination={false}
          columns={[
            { title: 'Tệp', dataIndex: 'name' },
            {
              title: 'Thời điểm',
              dataIndex: 'createdAt',
              render: (v?: string | null) => (v ? dayjs(v).format('HH:mm DD/MM/YYYY') : '—'),
            },
            { title: 'Dung lượng', dataIndex: 'size', render: size, responsive: ['sm'] },
            {
              title: '',
              key: 'download',
              render: (_, b) => (
                <Button size="small" onClick={() => run(() => systemApi.downloadBackup(b.name), 'Đang tải xuống')}>
                  Tải về
                </Button>
              ),
            },
          ]}
        />
      </Space>
    </Card>
  );
}
