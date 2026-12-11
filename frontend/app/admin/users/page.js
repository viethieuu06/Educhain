'use client';
import { useEffect, useState } from 'react';
import QRCode from 'qrcode';
import { api } from '@/lib/api';
import { ROLES } from '@/lib/format';
import { ErrorNote, useLoad } from '@/components/ui';

function TotpQr({ uri }) {
  const [src, setSrc] = useState(null);
  useEffect(() => { QRCode.toDataURL(uri, { margin: 1, width: 180 }).then(setSrc); }, [uri]);
  return src ? <img src={src} alt="Mã QR cài đặt ứng dụng xác thực" width={180} height={180} /> : null;
}

/** UC02: quan ly tai khoan can bo va lanh dao. */
export default function Users() {
  const [list, error, reload] = useLoad(() => api('/api/users'));
  const [created, setCreated] = useState(null);
  const [formError, setFormError] = useState(null);
  async function submit(e) {
    e.preventDefault();
    setFormError(null);
    const f = new FormData(e.target);
    try {
      const r = await api('/api/users', { json: {
        username: f.get('username'), fullName: f.get('fullName'), email: f.get('email') || null,
        institutionCode: f.get('institutionCode') || null, roles: [f.get('role')],
      } });
      setCreated(r);
      e.target.reset();
      reload();
    } catch (err) { setFormError(err); }
  }
  async function toggle(u) {
    await api(`/api/users/${u.id}/status`, { method: 'PATCH', json: { locked: u.status !== 'LOCKED' } });
    reload();
  }
  return (
    <>
      <div className="page-head"><div><h1>Tài khoản</h1><p>Tài khoản người học được tạo tự động khi văn bằng đầu tiên của họ được phát hành.</p></div></div>
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <form className="panel" onSubmit={submit}>
          <h2>Tạo tài khoản cán bộ</h2>
          <label className="field"><span>Tên đăng nhập</span><input name="username" pattern="[a-z0-9._]{3,50}" required /><small>Chữ thường, số, dấu chấm.</small></label>
          <label className="field"><span>Họ và tên</span><input name="fullName" required /></label>
          <label className="field"><span>Email</span><input type="email" name="email" /></label>
          <label className="field"><span>Vai trò</span><select name="role">{['OFFICER', 'SIGNER', 'ADMIN'].map((r) => <option key={r} value={r}>{ROLES[r]}</option>)}</select></label>
          <label className="field"><span>Mã cơ sở đào tạo</span><input name="institutionCode" placeholder="HVM" /><small>Bỏ trống với quản trị hệ thống.</small></label>
          <ErrorNote error={formError} />
          <button className="btn">Tạo tài khoản</button>
        </form>
        {created && (
          <div className="panel">
            <h2>Đã tạo {created.user.username}</h2>
            <p>Mật khẩu ban đầu: <code>{created.initialPassword}</code>. Gửi riêng cho người dùng; họ sẽ phải đổi khi đăng nhập lần đầu.</p>
            {created.otpauthUri && (
              <>
                <p>Tài khoản ký duyệt cần cài mã OTP: quét mã dưới bằng Google Authenticator hoặc ứng dụng tương tự.</p>
                <TotpQr uri={created.otpauthUri} />
                <p className="muted" style={{ marginTop: '.5rem' }}>Khóa bí mật: <code>{created.totpSecret}</code>. Thông tin này chỉ hiện một lần.</p>
              </>
            )}
          </div>
        )}
      </div>
      <section className="section">
        <ErrorNote error={error} />
        <div className="table-wrap">
          <table>
            <thead><tr><th>Tên đăng nhập</th><th>Họ và tên</th><th>Vai trò</th><th>Cơ sở</th><th>OTP</th><th>Trạng thái</th><th></th></tr></thead>
            <tbody>
              {(list || []).map((u) => (
                <tr key={u.id}>
                  <td>{u.username}</td><td>{u.fullName}</td>
                  <td>{u.roles.map((r) => ROLES[r]).join(', ')}</td>
                  <td>{u.institutionCode}</td>
                  <td>{u.otpEnabled ? 'Đã bật' : ''}</td>
                  <td>{u.status === 'LOCKED' ? <span className="tag bad">Đã khóa</span> : <span className="tag ok">Hoạt động</span>}</td>
                  <td><button className="btn small quiet" onClick={() => toggle(u)}>{u.status === 'LOCKED' ? 'Mở khóa' : 'Khóa'}</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
