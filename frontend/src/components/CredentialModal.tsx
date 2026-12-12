import { Alert, Button, Modal, Typography } from 'antd';

/** Shows a new temporary password once (AD-01, AD-02, AD-04). */
export function CredentialModal({
  credential,
  onClose,
}: {
  credential?: { username: string; temporaryPassword: string };
  onClose: () => void;
}) {
  return (
    <Modal
      open={!!credential}
      title="Mật khẩu tạm"
      onCancel={onClose}
      footer={<Button onClick={onClose}>Đã ghi lại</Button>}
    >
      {credential && (
        <>
          <Alert
            type="warning"
            showIcon
            style={{ marginBottom: 16 }}
            title="Mật khẩu này chỉ hiển thị một lần. Hãy gửi cho người dùng; họ sẽ phải đổi mật khẩu khi đăng nhập."
          />
          <p>
            Tên đăng nhập: <Typography.Text strong>{credential.username}</Typography.Text>
          </p>
          <p>
            Mật khẩu tạm:{' '}
            <Typography.Text strong code copyable>
              {credential.temporaryPassword}
            </Typography.Text>
          </p>
        </>
      )}
    </Modal>
  );
}
