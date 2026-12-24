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
  1021: 'Không tìm thấy môn học.',
  1022: 'Không tìm thấy cấp độ.',
  1095: 'Không tìm thấy trường học.',
  1096: 'Môn này không thuộc cấp học (THCS/THPT) của cấp độ đã chọn.',
  1098: 'Không tìm thấy đăng ký giờ dạy.',
  1099: 'Đăng ký này đã được dùng để mở lớp, không sửa hay xóa được nữa.',
  1100: 'Chỉ được đăng ký giờ dạy trước tối đa 3 tháng.',
  1101: 'Ngày bắt đầu không được trước hôm nay.',
  1102: 'Giáo viên đã đăng ký một khung giờ trùng.',
  1103: 'Đăng ký này đã hết hạn, không mở lớp được.',
  1105: 'Máy chủ học phí không phản hồi nên chưa gửi được cho gia đình còn nợ. Chưa có gì được lưu, vui lòng thử lại sau ít phút.',
  1104: 'Người khác vừa thay đổi dữ liệu này cùng lúc, nên thao tác của bạn chưa được lưu. Tải lại rồi thử lại.',
  1097: 'Học sinh đã có tài khoản gia đình. Bỏ gắn tài khoản hiện tại trước khi gắn tài khoản khác.',
  1023: 'Không tìm thấy phòng học.',
  1024: 'Không tìm thấy giáo viên.',
  1025: 'Không tìm thấy học sinh.',
  1026: 'Không tìm thấy lớp học.',
  1027: 'Không tìm thấy ghi danh.',
  1028: 'Tên này đã được dùng.',
  1029: 'Không xóa được vì đang có lớp học hoặc giáo viên dùng mục này.',
  1030: 'Giáo viên đã có lớp khác vào giờ này.',
  1031: 'Phòng đã có lớp khác vào giờ này.',
  1032: 'Lớp đã đủ sĩ số.',
  1033: 'Học sinh đã có lớp khác trùng giờ.',
  1034: 'Học sinh đã ở trong lớp này.',
  1035: 'Lớp đã đóng.',
  1036: 'Ngày kết thúc không được trước ngày bắt đầu.',
  1037: 'Lịch học không hợp lệ: mỗi buổi phải kết thúc sau khi bắt đầu và các buổi của lớp không được chồng nhau.',
  1038: 'Sĩ số tối đa lớn hơn sức chứa của phòng.',
  1039: 'Sĩ số tối đa nhỏ hơn số học sinh đang học trong lớp.',
  1040: 'Giáo viên đã ngừng cộng tác.',
  1041: 'Giáo viên này không dạy môn của lớp.',
  1042: 'Học sinh đã ngừng học.',
  1043: 'Không thể thực hiện thao tác này ở trạng thái ghi danh hiện tại.',
  1044: 'Cần chọn giáo viên thay thế cho mọi lớp chưa đóng.',
  1045: 'Học sinh vẫn đang học một lớp. Hãy cho nghỉ học ở các lớp trước.',
  1046: 'Chỉ gắn được tài khoản gia đình với học sinh.',
  1047: 'Tài khoản đã được gắn với học sinh này.',
  1048: 'Sức chứa mới nhỏ hơn sĩ số tối đa của một lớp đang mở trong phòng.',
  1049: 'Cần nhập số điện thoại hoặc email.',
  1050: 'Giá trị nằm ngoài khoảng cho phép.',
  1051: 'Không tìm thấy buổi học.',
  1052: 'Không thể thao tác ở trạng thái hiện tại của buổi học.',
  1053: 'Buổi học chưa bắt đầu.',
  1054: 'Đã quá thời hạn sửa điểm danh. Vui lòng liên hệ Admin.',
  1055: 'Học sinh không thuộc buổi học này.',
  1056: 'Chỉ báo nghỉ (hoặc hủy báo nghỉ) được trước giờ bắt đầu buổi.',
  1057: 'Buổi này đã được báo nghỉ.',
  1058: 'Không tìm thấy báo nghỉ.',
  1059: 'Học sinh đã dùng hết số buổi bù của lớp trong tháng.',
  1060: 'Buổi học đã hết chỗ.',
  1061: 'Không thể xếp bù vào buổi này.',
  1062: 'Không tìm thấy thông báo.',
  1063: 'Giờ kết thúc phải sau giờ bắt đầu.',
  1064: 'Thời gian mới phải ở sau thời điểm hiện tại.',
  1065: 'Không tìm thấy mức phí.',
  1066: 'Lớp đã có mức phí áp dụng từ ngày này.',
  1067: 'Mức phí đã có hiệu lực thì không xóa được; hãy thêm mức phí mới.',
  1068: 'Không tìm thấy phiếu thu.',
  1069: 'Không thể thao tác ở trạng thái hiện tại của phiếu thu.',
  1070: 'Phiếu đã có thanh toán nên không hủy được; hãy thêm dòng điều chỉnh.',
  1071: 'Số còn nợ của phiếu này đã chuyển sang phiếu mới hơn; hãy thao tác trên phiếu mới nhất.',
  1072: 'Số tiền đóng lớn hơn số còn phải thu.',
  1073: 'Không tìm thấy khoản thanh toán.',
  1074: 'Tháng không hợp lệ.',
  1075: 'Số tiền không hợp lệ.',
  1076: 'Không tìm thấy bài tập.',
  1077: 'Không tìm thấy bài kiểm tra.',
  1078: 'Điểm phải từ 0 đến điểm tối đa, nhiều nhất 1 chữ số thập phân.',
  1079: 'Thang điểm phải lớn hơn 0, tối đa 1000, nhiều nhất 1 chữ số thập phân.',
  1080: 'Học sinh không thuộc lớp này.',
  1081: 'Bài kiểm tra đã công bố thì không xóa được.',
  1082: 'Bài tập đã đánh dấu cho học sinh thì không xóa được.',
  1083: 'Không tìm thấy nhận xét.',
  1084: 'Thang điểm thấp hơn điểm đã nhập.',
  1085: 'Đường link phải bắt đầu bằng http:// hoặc https://.',
  1086: 'Giá trị cấu hình nằm ngoài khoảng cho phép.',
  1087: 'Không tìm thấy thông báo.',
  1088: 'Chưa chọn đủ người nhận cho thông báo.',
  1089: 'Chỉ hủy được thông báo đang hẹn giờ.',
  1090: 'Bạn không nhắn tin được với tài khoản này.',
  1091: 'Không tìm thấy cuộc trò chuyện.',
  1092: 'Không có báo cáo này.',
  1093: 'Không sao lưu được dữ liệu.',
  1094: 'Không tìm thấy bản sao lưu.',
  // API gateway (api-gateway/, GatewayError)
  2001: 'Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.',
  2002: 'Máy chủ đang tạm ngừng. Vui lòng thử lại sau.',
  2003: 'Máy chủ phản hồi quá lâu. Vui lòng thử lại.',
  2004: 'Không tìm thấy chức năng này trên máy chủ.',
  2005: 'Máy chủ đang quá tải. Vui lòng thử lại sau ít giây.',
  2006: 'Dữ liệu gửi lên quá lớn.',
  // Report service (report-service/, ErrorCode)
  5001: 'Máy chủ không phản hồi nên thao tác chưa được thực hiện, chưa có gì thay đổi. Vui lòng thử lại.',
  4001: 'Chưa lấy được số liệu báo cáo (một máy chủ không phản hồi). Vui lòng thử lại.',
  // Log service (log-service/, ErrorCode)
  3001: 'Khóa gửi nhật ký không đúng.',
  3002: 'Không kiểm tra được quyền (máy chủ tài khoản không phản hồi). Vui lòng thử lại.',
  3003: 'Không tìm thấy câu lệnh này trong nhật ký (có thể đã bị xóa do quá hạn lưu).',
  3004: 'Gửi quá nhiều câu lệnh trong một lần.',
};

/** BR-03 / BR-04 clashes, a full class, a missing replacement teacher. */
const DETAILED_CODES = new Set([1030, 1031, 1032, 1033, 1044, 1059, 1060, 1093, 1100, 1102]);

export function errorCode(error: unknown): number | undefined {
  if (error instanceof AxiosError) {
    return (error.response?.data as ApiResponse<unknown> | undefined)?.code;
  }
  return undefined;
}

/** A Vietnamese message for an API error; falls back to the server's message. */
export function errorMessage(error: unknown): string {
  const code = errorCode(error);
  // The server writes these in Vietnamese with the details (which class, which day and time): show them as they are.
  if (code !== undefined && DETAILED_CODES.has(code) && error instanceof AxiosError) {
    const message = (error.response?.data as ApiResponse<unknown> | undefined)?.message;
    if (message) return message;
  }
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
