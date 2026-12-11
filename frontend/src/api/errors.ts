import { AxiosError } from 'axios';
import type { ApiResponse } from './types';

/** Backend ErrorCode values the UI reacts to. */
export const ErrorCodes = {
  WRONG_PASSWORD: 1005,
  UNAUTHORIZED: 1006,
  UNAUTHENTICATED: 1007,
  ACCOUNT_LOCKED: 1010,
  ACCOUNT_TEMPORARILY_LOCKED: 1011,
  PASSWORD_CHANGE_REQUIRED: 1012,
} as const;

const MESSAGES: Record<number, string> = {
  1001: 'Tên đăng nhập đã tồn tại.',
  1002: 'Tên đăng nhập quá ngắn.',
  1003: 'Mật khẩu quá ngắn.',
  1004: 'Không tìm thấy tài khoản.',
  1005: 'Tên đăng nhập hoặc mật khẩu không đúng.',
  1006: 'Bạn không có quyền thực hiện thao tác này.',
  1007: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
  1010: 'Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên.',
  1011: 'Bạn nhập sai mật khẩu quá nhiều lần. Tài khoản bị khóa tạm thời, vui lòng thử lại sau.',
  1012: 'Bạn cần đổi mật khẩu trước khi tiếp tục.',
  1013: 'Mật khẩu hiện tại không đúng.',
  1014: 'Mật khẩu mới phải khác mật khẩu hiện tại.',
  1015: 'Tên đăng nhập của giáo viên và gia đình phải là số điện thoại hoặc email.',
  1016: 'Email không hợp lệ.',
  1017: 'Số điện thoại không hợp lệ.',
  1018: 'Vui lòng chọn vai trò.',
  1019: 'Bạn không thể tự khóa tài khoản của mình.',
  1020: 'Vui lòng nhập đủ thông tin bắt buộc.',
};

export function errorCode(error: unknown): number | undefined {
  if (error instanceof AxiosError) {
    return (error.response?.data as ApiResponse<unknown> | undefined)?.code;
  }
  return undefined;
}

/** A Vietnamese message for an API error; falls back to the server's message. */
export function errorMessage(error: unknown): string {
  const code = errorCode(error);
  if (code !== undefined && MESSAGES[code]) {
    // The password length is configurable, so keep the server's number in that message.
    if (code === 1003 && error instanceof AxiosError) {
      const min = /(\d+)/.exec((error.response?.data as ApiResponse<unknown>)?.message ?? '')?.[1];
      if (min) return `Mật khẩu phải có ít nhất ${min} ký tự.`;
    }
    return MESSAGES[code];
  }
  if (error instanceof AxiosError) {
    const message = (error.response?.data as ApiResponse<unknown> | undefined)?.message;
    if (message) return message;
    if (!error.response) return 'Không kết nối được máy chủ.';
  }
  return 'Đã có lỗi xảy ra.';
}
