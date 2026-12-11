'use client';
import { useState } from 'react';
import { api } from '@/lib/api';
import { ErrorNote, PublicTop } from '@/components/ui';

/** QT01 buoc 1: co so dao tao gui ho so tham gia mang. */
export default function Register() {
  const [f, setF] = useState({ code: '', name: '', representative: '', contactEmail: '', establishmentDecision: '' });
  const [done, setDone] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: k === 'code' ? e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, '') : e.target.value });
  async function submit(e) {
    e.preventDefault();
    setBusy(true); setError(null);
    try { setDone(await api('/api/institutions/register', { json: f, anonymous: true })); } catch (err) { setError(err); } finally { setBusy(false); }
  }
  return (
    <>
      <PublicTop />
      <main className="public" style={{ maxWidth: 560 }}>
        <h1>Đăng ký tham gia mạng EduChain</h1>
        <p className="lead">Cơ sở đào tạo gửi hồ sơ để được cấp danh tính trên mạng blockchain và chứng thư ký số. Quản trị hệ thống sẽ thẩm định và phản hồi qua email liên hệ.</p>
        {done ? (
          <div className="note ok">Đã gửi hồ sơ của {done.name}. Trạng thái hiện tại: chờ duyệt hồ sơ.</div>
        ) : (
          <form onSubmit={submit}>
            <label className="field"><span>Mã cơ sở đào tạo</span><input value={f.code} onChange={set('code')} maxLength={20} required /><small>Chữ in hoa và số, theo mã tuyển sinh của Bộ, ví dụ KMA.</small></label>
            <label className="field"><span>Tên cơ sở đào tạo</span><input value={f.name} onChange={set('name')} required /></label>
            <label className="field"><span>Người đại diện</span><input value={f.representative} onChange={set('representative')} required /></label>
            <label className="field"><span>Email liên hệ</span><input type="email" value={f.contactEmail} onChange={set('contactEmail')} required /></label>
            <label className="field"><span>Quyết định thành lập</span><input value={f.establishmentDecision} onChange={set('establishmentDecision')} required /></label>
            <ErrorNote error={error} />
            <button className="btn" disabled={busy}>Gửi hồ sơ</button>
          </form>
        )}
      </main>
    </>
  );
}
