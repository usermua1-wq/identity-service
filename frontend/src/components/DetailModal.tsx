import { Modal } from 'antd';
import { createContext, type ReactNode } from 'react';

/** Goes up each time a detail popup closes, so the screen behind it reloads its data (see useAsync). */
export const DetailClosedContext = createContext(0);

/** A wide popup holding a detail screen exactly as its page shows it. */
export function DetailModal({ children, onClose }: { children: ReactNode; onClose: () => void }) {
  return (
    <Modal
      open
      title="Chi tiết"
      onCancel={onClose}
      footer={null}
      width="min(1400px, 94vw)"
      centered
      destroyOnHidden
      styles={{ body: { maxHeight: 'calc(100vh - 120px)', overflowY: 'auto', paddingTop: 8 } }}
    >
      {children}
    </Modal>
  );
}
