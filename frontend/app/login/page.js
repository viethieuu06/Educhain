'use client';
import { useState } from 'react';
import { useRouter } from 'next/navigation';
import { api, setSession } from '@/lib/api';
import { ErrorNote, PublicTop } from '@/components/ui';

/** UC01: dang nhap; lanh dao ky duyet nhap them OTP. */
export default function Login() {
  const router = useRouter();
  const [form, setForm] = useState({ username: '', password: '', otp: '' });
  const [needOtp, setNeedOtp] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function submit(e) {
    e.preventDefault();
    setBusy(true); setError(null);
    try {
      const body = { username: form.username.trim(), password: form.password };
      if (needOtp) body.otp = form.otp;
      const t = await api('/api/auth/login', { json: body, anonymous: true });
      setSession(t);
      router.push(t.user.roles.includes('HOLDER') ? '/wallet' : '/admin');
    } catch (err) {
      if (err.code === 'OTP_REQUIRED') { setNeedOtp(true); setError(null); } else setError(err);
    } finally { setBusy(false); }
  }

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  return (
    <>
      <PublicTop />
      <main className="public" style={{ maxWidth: 420 }}>
        <h1>Đăng nhập</h1>
        <p className="muted">Dành cho cán bộ cơ sở đào tạo, lãnh đạo ký duyệt và người học. Người học dùng mã sinh viên và mật khẩu được gửi qua email.</p>
        <form onSubmit={submit}>
          <label className="field"><span>Tên đăng nhập</span>
            <input value={form.username} onChange={set('username')} autoComplete="username" required autoFocus /></label>
          <label className="field"><span>Mật khẩu</span>
            <input type="password" value={form.password} onChange={set('password')} autoComplete="current-password" required /></label>
          {needOtp && (
            <label className="field"><span>Mã OTP</span>
              <input className="code-input" inputMode="numeric" maxLength={6} value={form.otp} autoFocus
                onChange={(e) => setForm({ ...form, otp: e.target.value.replace(/\D/g, '') })} required />
              <small>Tài khoản ký duyệt cần mã 6 số từ ứng dụng xác thực.</small></label>
          )}
          <ErrorNote error={error} />
          <button className="btn" disabled={busy}>{busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
        </form>
      </main>
    </>
  );
}
