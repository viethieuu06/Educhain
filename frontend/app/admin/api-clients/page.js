'use client';
import { useState } from 'react';
import { api } from '@/lib/api';
import { date } from '@/lib/format';
import { ErrorNote, useLoad } from '@/components/ui';

/** UC04: cap khoa API cho to chuc tuyen dung xac minh hang loat. */
export default function ApiClients() {
  const [list, error, reload] = useLoad(() => api('/api/admin/api-clients'));
  const [created, setCreated] = useState(null);
  const [formError, setFormError] = useState(null);
  async function submit(e) {
    e.preventDefault();
    const f = new FormData(e.target);
    try {
      setCreated(await api('/api/admin/api-clients', { json: { name: f.get('name'), contactEmail: f.get('email'), dailyLimit: Number(f.get('limit')) } }));
      e.target.reset();
      reload();
    } catch (err) { setFormError(err); }
  }
  return (
    <>
      <div className="page-head"><div><h1>Khách hàng API</h1><p>Đối tác gọi <code>POST /api/v1/verify/bulk</code> với header <code>X-API-Key</code>, tối đa 100 mã mỗi lần.</p></div></div>
      <div className="grid-2" style={{ alignItems: 'start' }}>
        <form className="panel" onSubmit={submit}>
          <h2>Cấp khóa mới</h2>
          <label className="field"><span>Tên tổ chức</span><input name="name" required /></label>
          <label className="field"><span>Email kỹ thuật</span><input type="email" name="email" /></label>
          <label className="field"><span>Hạn mức mỗi ngày</span><input type="number" name="limit" min="1" defaultValue="1000" /></label>
          <ErrorNote error={formError} />
          <button className="btn">Cấp khóa</button>
        </form>
        {created && (
          <div className="panel">
            <h2>Khóa của {created.name}</h2>
            <p>Sao chép và gửi cho đối tác qua kênh an toàn. Hệ thống chỉ lưu giá trị băm nên sẽ không hiển thị lại khóa này.</p>
            <p><code style={{ fontSize: '1rem' }}>{created.apiKey}</code></p>
            <pre style={{ background: '#f1f3f6', padding: '.75rem', overflowX: 'auto', fontSize: 12.5 }}>{`curl -X POST ${typeof window !== 'undefined' ? window.location.origin : ''}/api/v1/verify/bulk \\
  -H "X-API-Key: ${created.apiKey}" -H "Content-Type: application/json" \\
  -d '{"items":[{"code":"K7M2Q9HX4TRB"}]}'`}</pre>
          </div>
        )}
      </div>
      <section className="section">
        <ErrorNote error={error} />
        <div className="table-wrap">
          <table>
            <thead><tr><th>Tổ chức</th><th>Khóa</th><th className="num">Hôm nay</th><th>Cấp ngày</th><th></th></tr></thead>
            <tbody>
              {(list || []).map((c) => (
                <tr key={c.id}>
                  <td>{c.name}<div className="muted">{c.contactEmail}</div></td>
                  <td><code>{c.keyPrefix}…</code></td>
                  <td className="num">{c.usedToday}/{c.dailyLimit}</td>
                  <td>{date(c.createdAt)}</td>
                  <td><button className="btn small quiet" onClick={async () => { await api(`/api/admin/api-clients/${c.id}`, { method: 'PATCH', json: { active: !c.active } }); reload(); }}>
                    {c.active ? 'Vô hiệu hóa' : 'Kích hoạt lại'}</button></td>
                </tr>
              ))}
            </tbody>
          </table>
          {list && list.length === 0 && <div className="empty">Chưa cấp khóa API nào.</div>}
        </div>
      </section>
    </>
  );
}
