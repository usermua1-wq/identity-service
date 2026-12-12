import { Card, Space, Typography } from 'antd';
import dayjs from 'dayjs';
import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { teacherPortalApi } from '../../api/endpoints';
import type { SessionDetail } from '../../api/types';
import { AttendanceSheet, CloseSessionForm } from '../../components/AttendanceSheet';
import { SessionTags } from '../../components/SessionTags';
import { useAsync } from '../../hooks/useAsync';
import { formatSessionTime } from '../labels';
import { learningApi } from '../../api/endpoints';
import { CommentSheetEditor } from '../../components/CommentSheetEditor';

/** GV-04 / GV-05: attendance for one session, made for a phone. */
export function TeacherSessionPage() {
  const { sessionId = '' } = useParams();
  const { data, reload } = useAsync(() => teacherPortalApi.session(sessionId), [sessionId]);
  const [detail, setDetail] = useState<SessionDetail>();
  useEffect(() => setDetail(data), [data]);

  if (!detail) return <Card loading />;
  const s = detail.session;
  const started = !dayjs().isBefore(dayjs(`${s.date}T${s.startTime}`));
  const lockedReason =
    s.status === 'CANCELLED'
      ? 'Buổi học đã hủy.'
      : !started
        ? 'Điểm danh mở khi buổi học bắt đầu.'
        : s.substitute && detail.editableUntil && !detail.canMark && dayjs().isBefore(dayjs(detail.editableUntil))
          ? `Buổi này do ${s.teacherName} dạy thay; chỉ giáo viên dạy buổi được điểm danh.`
          : 'Đã quá thời hạn sửa điểm danh. Liên hệ Admin nếu cần sửa.';

  return (
    <Space orientation="vertical" size={12} style={{ width: '100%' }}>
      <Card size="small">
        <Typography.Title level={5} style={{ margin: 0 }}>
          {s.className}
        </Typography.Title>
        <div>
          {formatSessionTime(s)} · Phòng {s.roomName}
        </div>
        <SessionTags session={s} />
        {s.note && <div><Typography.Text type="secondary">Ghi chú: {s.note}</Typography.Text></div>}
      </Card>
      <AttendanceSheet
        detail={detail}
        save={(items) => teacherPortalApi.mark(sessionId, items)}
        onSaved={setDetail}
        lockedReason={lockedReason}
      />
      <CloseSessionForm detail={detail} close={(content) => teacherPortalApi.close(sessionId, content)} onClosed={reload} />
      <SessionComments sessionId={sessionId} />
    </Space>
  );
}

/** GV-06: quick comments after the session, by whoever taught it. */
function SessionComments({ sessionId }: { sessionId: string }) {
  const { data, reload } = useAsync(() => learningApi.sessionComments(sessionId), [sessionId]);
  return (
    <CommentSheetEditor
      title="Nhận xét sau buổi"
      sheet={data}
      save={(items) => learningApi.saveSessionComments(sessionId, items)}
      onSaved={() => void reload()}
      readOnlyReason="Nhận xét mở khi buổi học bắt đầu, và chỉ giáo viên dạy buổi này (kể cả dạy thay) được viết."
    />
  );
}
