// Nhan tieng Viet cho trang thai va ma (khop voi muc 3.4.3 cua bao cao).

export const BATCH_STATUS = {
  DRAFT: 'Nháp',
  PENDING_APPROVAL: 'Chờ phê duyệt',
  APPROVED: 'Đã phê duyệt',
  REJECTED: 'Bị trả lại',
  ISSUING: 'Đang ký và ghi sổ cái',
  ISSUED: 'Đã phát hành',
  FAILED: 'Lỗi',
};

export const CRED_STATUS = {
  DRAFT: 'Nháp',
  PENDING_APPROVAL: 'Chờ phê duyệt',
  APPROVED: 'Đã phê duyệt',
  PENDING_CHAIN: 'Chờ ghi sổ cái',
  ISSUED: 'Có hiệu lực',
  REVOKED: 'Đã thu hồi',
  REPLACED: 'Đã được thay thế',
};

export const REQUEST_STATUS = { REQUESTED: 'Chờ xử lý', APPROVED: 'Đã duyệt', ACCEPTED: 'Đã chấp nhận', REJECTED: 'Đã từ chối' };

export const REVOKE_REASONS = {
  FRAUD: 'Gian lận hồ sơ',
  ERROR: 'Cấp sai thông tin',
  DISCIPLINE: 'Kỷ luật theo quyết định',
  OTHER: 'Lý do khác',
};

export const INST_STATUS = { PENDING: 'Chờ duyệt hồ sơ', NEED_MORE_INFO: 'Cần bổ sung', ACTIVE: 'Đang hoạt động', SUSPENDED: 'Tạm ngừng' };

export const ROLES = { ADMIN: 'Quản trị hệ thống', OFFICER: 'Cán bộ đào tạo', SIGNER: 'Lãnh đạo ký duyệt', HOLDER: 'Người học' };

export const CORRECTION_FIELDS = { fullName: 'Họ và tên', dateOfBirth: 'Ngày sinh', major: 'Ngành đào tạo', classification: 'Xếp loại' };

export const RESULT = {
  VALID: { title: 'Văn bằng hợp lệ', tone: 'ok', ring: 'ĐÃ XÁC MINH TRÊN SỔ CÁI', mark: 'HỢP LỆ' },
  REVOKED: { title: 'Văn bằng đã bị thu hồi', tone: 'bad', ring: 'SỔ CÁI GHI NHẬN THU HỒI', mark: 'THU HỒI' },
  REPLACED: { title: 'Văn bằng đã được thay thế', tone: 'warn', ring: 'ĐÃ CÓ BẢN ĐÍNH CHÍNH', mark: 'THAY THẾ' },
  TAMPERED: { title: 'Tệp đã bị chỉnh sửa', tone: 'bad', ring: 'KHÔNG KHỚP BẢN GỐC', mark: 'BỊ SỬA' },
  NOT_FOUND: { title: 'Không tìm thấy văn bằng', tone: 'none', ring: 'KHÔNG CÓ TRÊN SỔ CÁI', mark: 'KHÔNG RÕ' },
};

export function date(v) {
  if (!v) return '';
  const d = new Date(v);
  if (Number.isNaN(d.getTime())) return String(v);
  return d.toLocaleDateString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' });
}

export function dateTime(v) {
  if (!v) return '';
  return new Date(v).toLocaleString('vi-VN', { dateStyle: 'short', timeStyle: 'short' });
}

export function short(hash, n = 10) {
  return hash ? `${hash.slice(0, n)}…${hash.slice(-6)}` : '';
}
