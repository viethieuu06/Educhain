'use client';
import { useState } from 'react';
import { api, getSession, hasRole, openPdf } from '@/lib/api';
import { CRED_STATUS, REVOKE_REASONS, date } from '@/lib/format';
import { ErrorNote, ReasonDialog, Tag } from '@/components/ui';

/** Tra cuu van bang da phat hanh; can bo de nghi thu hoi tu day (QT04 buoc 1). */
export default function Credentials() {
  const s = getSession();
  const [q, setQ] = useState('');
  const [list, setList] = useState(null);
  const [error, setError] = useState(null);
  const [target, setTarget] = useState(null);
  const [reason, setReason] = useState('ERROR');
  const [info, setInfo] = useState(null);

  async function search(e) {
    e?.preventDefault();
    setError(null);
    try { setList(await api(`/api/credentials?q=${encodeURIComponent(q)}`)); } catch (err) { setError(err); }
  }

  return (
    <>
      <div className="page-head"><div><h1>Tra cứu văn bằng</h1><p>Tìm theo họ tên, mã sinh viên, số hiệu hoặc mã xác minh.</p></div></div>
      <form className="row" onSubmit={search} style={{ marginBottom: '1.25rem', maxWidth: 560 }}>
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder="Nguyễn Văn An, AT170101, KS-2025-000101…" style={{ flex: 1 }} minLength={2} required />
        <button className="btn">Tìm</button>
      </form>
      <ErrorNote error={error} />
      {info && <div className="note ok">{info}</div>}
      {list && (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Họ và tên</th><th>Mã SV</th><th>Số hiệu</th><th>Mã xác minh</th><th>Phát hành</th><th>Trạng thái</th><th></th></tr></thead>
            <tbody>
              {list.map((c) => (
                <tr key={c.id}>
                  <td>{c.fullName}<div className="muted">{c.major}</div></td>
                  <td>{c.studentCode}</td>
                  <td>{c.serialNo}</td>
                  <td><a href={`/verify?code=${c.verifyCode}`} target="_blank" rel="noreferrer">{c.verifyCode}</a></td>
                  <td>{date(c.issuedAt)}</td>
                  <td><Tag value={c.status} labels={CRED_STATUS} /></td>
                  <td><div className="row" style={{ gap: '.35rem', justifyContent: 'flex-end' }}>
                    <button className="btn small quiet" onClick={() => openPdf(`/api/credentials/${c.id}/file`)}>Mở tệp</button>
                    {hasRole(s, 'OFFICER') && c.status === 'ISSUED' && <button className="btn small quiet" onClick={() => setTarget(c)}>Đề nghị thu hồi</button>}
                  </div></td>
                </tr>
              ))}
            </tbody>
          </table>
          {list.length === 0 && <div className="empty">Không có văn bằng đã phát hành khớp với “{q}”.</div>}
        </div>
      )}
      <ReasonDialog open={!!target} title="Đề nghị thu hồi văn bằng" label="Mô tả căn cứ thu hồi" confirmLabel="Gửi đề nghị" danger
        onClose={() => setTarget(null)}
        onConfirm={async (text, form) => {
          await api('/api/revocations', { json: { credentialId: target.id, reasonCode: reason, reasonText: text, decisionNo: form.decisionNo.value } });
          setInfo(`Đã gửi đề nghị thu hồi văn bằng của ${target.fullName}. Lãnh đạo cần xác nhận bằng OTP.`);
          setTarget(null);
        }}>
        {target && <p className="muted">{target.fullName}, số hiệu {target.serialNo}</p>}
        <label className="field"><span>Lý do</span>
          <select value={reason} onChange={(e) => setReason(e.target.value)}>
            {Object.entries(REVOKE_REASONS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select></label>
        <label className="field"><span>Số quyết định thu hồi</span><input name="decisionNo" placeholder="15/QĐ-HVM" required /></label>
      </ReasonDialog>
    </>
  );
}
