import type { Rule } from 'antd/es/form';

/** Same checks as the server (ContactPatterns), so most mistakes show before sending. */
export const PHONE_PATTERN = /^(0|\+84)\d{9,10}$/;

export const contactRules: Record<'phone' | 'email', Rule[]> = {
  phone: [{ pattern: PHONE_PATTERN, message: 'Số điện thoại không hợp lệ' }],
  email: [{ type: 'email', message: 'Email không hợp lệ' }],
};
