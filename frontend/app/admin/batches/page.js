'use client';
import { Suspense, useState } from 'react';
import Link from 'next/link';
import { useRouter, useSearchParams } from 'next/navigation';
import { api, getSession, hasRole } from '@/lib/api';
import { BATCH_STATUS, date } from '@/lib/format';
import { ErrorNote, Tag, useLoad } from '@/components/ui';
import { downloadCsv } from '@/lib/csv';

function ImportForm({ onCancel }) {
  const router = useRouter();
  const [templates] = useLoad(() => api('/api/templates'));
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault();
    setBusy(true); setError(null);
    try {
      const b = await api('/api/batches/import', { form: new FormData(e.target) });
      router.push(`/admin/batches/${b.id}`);
    } catch (err) { setError(err); setBusy(false); }
  }
  return (
    <form className="panel" onSubmit={submit} style={{ maxWidth: 640, marginBottom: '2rem' }}>
      <h2>Nhập danh sách tốt nghiệp</h2>
      <p className="muted">Tệp .xlsx hoặc .csv, tối đa 5000 dòng. Dòng đầu là tiêu đề cột: Mã SV, Họ tên, Ngày sinh, Email, Ngành, Xếp loại, Năm tốt nghiệp, Số hiệu, Số vào sổ.{' '}
        <a href="/mau-danh-sach.csv" download>Tải tệp mẫu</a></p>
      <label className="field"><span>Mẫu văn bằng</span>
        <select name="templateCode" required>
          {(templates || []).map((t) => <option key={t.id} value={t.code}>{t.name}</option>)}
        </select></label>
      <div className="grid-2" style={{ gap: '0 1rem' }}>
        <label className="field"><span>Số quyết định công nhận tốt nghiệp</span><input name="decisionNo" placeholder="125/QĐ-HVM" required /></label>
        <label className="field"><span>Ngày quyết định</span><input type="date" name="decisionDate" required /></label>
      </div>
      <label className="field"><span>Tệp danh sách</span><input type="file" name="file" accept=".xlsx,.csv" required /></label>
      <ErrorNote error={error} />
      {error?.body?.errors?.length > 0 && (
        <p><button type="button" className="btn small quiet"
          onClick={() => downloadCsv('danh-sach-dong-loi.csv', ['Dòng', 'Cột', 'Lỗi'], error.body.errors.map((x) => [x.line, x.column, x.message]))}>
          Tải danh sách dòng lỗi</button></p>
      )}
      <div className="row">
        <button className="btn" disabled={busy}>{busy ? 'Đang kiểm tra tệp…' : 'Tạo đợt cấp'}</button>
        <button type="button" className="btn quiet" onClick={onCancel}>Đóng</button>
      </div>
    </form>
  );
}

function Batches() {
  const params = useSearchParams();
  const s = getSession();
  const [showImport, setShowImport] = useState(params.get('new') === '1');
  const [list, error] = useLoad(() => api('/api/batches'));
  return (
    <>
      <div className="page-head">
        <div><h1>Đợt cấp văn bằng</h1><p>Mỗi đợt ứng với một quyết định công nhận tốt nghiệp.</p></div>
        {hasRole(s, 'OFFICER') && !showImport && <button className="btn" onClick={() => setShowImport(true)}>Nhập danh sách tốt nghiệp</button>}
      </div>
      {showImport && <ImportForm onCancel={() => setShowImport(false)} />}
      <ErrorNote error={error} />
      <div className="table-wrap">
        <table>
          <thead><tr><th>Quyết định</th><th>Mẫu văn bằng</th><th className="num">Số văn bằng</th><th>Trạng thái</th><th>Người lập</th><th>Ngày lập</th></tr></thead>
          <tbody>
            {(list || []).map((b) => (
              <tr key={b.id}>
                <td><Link href={`/admin/batches/${b.id}`}>{b.decisionNo}</Link>{b.replacesCredentialId && <div className="muted" style={{ fontSize: 13 }}>Đính chính</div>}</td>
                <td>{b.template.name}</td>
                <td className="num">{b.total}</td>
                <td><Tag value={b.status} labels={BATCH_STATUS} /></td>
                <td>{b.createdBy}</td>
                <td>{date(b.createdAt)}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {list && list.length === 0 && <div className="empty">Chưa có đợt cấp nào.</div>}
      </div>
    </>
  );
}

export default function Page() {
  return <Suspense><Batches /></Suspense>;
}
