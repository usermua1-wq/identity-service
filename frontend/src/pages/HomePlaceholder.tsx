import { Card, Empty, Typography } from 'antd';

/** Phase 1 home pages are empty; later phases fill them in. */
export function HomePlaceholder({ title }: { title: string }) {
  return (
    <Card>
      <Typography.Title level={4}>{title}</Typography.Title>
      <Empty description="Chưa có nội dung" />
    </Card>
  );
}
