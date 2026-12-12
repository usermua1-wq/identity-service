import { Button, Space, Typography } from 'antd';
import dayjs from 'dayjs';
import { weekStart } from '../pages/labels';

/** ‹ Tuần trước · Tuần này · Tuần sau › with the dates of the shown week. monday: the shown week's Monday. */
export function WeekNav({ monday, onChange }: { monday: dayjs.Dayjs; onChange: (monday: dayjs.Dayjs) => void }) {
  const sunday = monday.add(6, 'day');
  return (
    <Space wrap>
      <Button onClick={() => onChange(monday.subtract(7, 'day'))} aria-label="Tuần trước">
        ‹
      </Button>
      <Button onClick={() => onChange(weekStart(dayjs()))}>Tuần này</Button>
      <Button onClick={() => onChange(monday.add(7, 'day'))} aria-label="Tuần sau">
        ›
      </Button>
      <Typography.Text strong>
        {monday.format('DD/MM')} – {sunday.format('DD/MM/YYYY')}
      </Typography.Text>
    </Space>
  );
}
