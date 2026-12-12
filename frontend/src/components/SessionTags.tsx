import { Tag } from 'antd';
import type { Session } from '../api/types';
import { SESSION_STATUS, formatDate, shortTime } from '../pages/labels';

/** Status, plus "Buổi bù", "Dạy thay", "Đổi lịch" when they apply. */
export function SessionTags({ session, hideScheduled }: { session: Session; hideScheduled?: boolean }) {
  return (
    <>
      {!(hideScheduled && session.status === 'SCHEDULED') && (
        <Tag color={SESSION_STATUS[session.status].color}>{SESSION_STATUS[session.status].label}</Tag>
      )}
      {session.type === 'MAKEUP' && <Tag color="purple">{session.wholeClass ? 'Buổi bù cả lớp' : 'Buổi bù'}</Tag>}
      {session.substitute && <Tag color="orange">Dạy thay</Tag>}
      {session.moved && session.originDate && (
        <Tag color="cyan">
          Dời từ {formatDate(session.originDate)} {session.originStartTime ? shortTime(session.originStartTime) : ''}
        </Tag>
      )}
    </>
  );
}
