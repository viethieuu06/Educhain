'use client';
import { useEffect, useState } from 'react';
import { api, getSession, hasRole, openPdf } from '@/lib/api';
import { BATCH_STATUS, CRED_STATUS, date, dateTime, short } from '@/lib/format';
import { ErrorNote, OtpDialog, ReasonDialog, Tag, useLoad } from '@/components/ui';

function EditRow({ c, onSaved, onCancel }) {
  const [f, setF] = useState({ fullName: c.fullName, dateOfBirth: c.dateOfBirth, major: c.major, classification: c.classification, serialNo: c.serialNo, registryNo: c.registryNo, email: c.email || '' });
  const [error, setError] = useState(null);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  async function save() {
    try { await api(`/api/credentials/${c.id}`, { method: 'PUT', json: f }); onSaved(); } catch (e) { setError(e); }
  }
  return (
    <tr>
      <td colSpan={7}>
        <div className="grid-2" style={{ gap: '0 1rem' }}>
          <label className="field"><span>Họ và tên</span><input value={f.fullName} onChange={set('fullName')} /></label>
          <label className="field"><span>Ngày sinh</span><input type="date" value={f.dateOfBirth} onChange={set('dateOfBirth')} /></label>
          <label className="field"><span>Ngành</span><input value={f.major} onChange={set('major')} /></label>
          <label className="field"><span>Xếp loại</span>
            <select value={f.classification} onChange={set('classification')}>
              {['Xuất sắc', 'Giỏi', 'Khá', 'Trung bình khá', 'Trung bình'].map((x) => <option key={x}>{x}</option>)}
            </select></label>
          <label className="field"><span>Số hiệu</span><input value={f.serialNo} onChange={set('serialNo')} /></label>
          <label className="field"><span>Số vào sổ</span><input value={f.registryNo} onChange={set('registryNo')} /></label>
          <label className="field"><span>Email người học</span><input type="email" value={f.email} onChange={set('email')} /></label>
        </div>
        <ErrorNote error={error} />
        <div className="row"><button className="btn small" onClick={save}>Lưu thay đổi</button><button className="btn small quiet" onClick={onCancel}>Hủy</button></div>
      </td>
    </tr>
  );
}

/** UC06-UC08: chi tiet dot cap, xem truoc, trinh duyet, phe duyet, phat hanh. */
export default function BatchDetail({ params }) {
  const s = getSession();
  const [b, error, reload] = useLoad(() => api(`/api/batches/${params.id}`), [params.id]);
  const [editing, setEditing] = useState(null);
  const [dialog, setDialog] = useState(null);
  const [actionError, setActionError] = useState(null);
  const [info, setInfo] = useState(null);

  // Theo doi tien do trong khi dang ky so va ghi so cai
  useEffect(() => {
    if (b?.status !== 'ISSUING') return undefined;
    const t = setInterval(reload, 2000);
    return () => clearInterval(t);
  }, [b?.status, reload]);

  async function act(fn, message) {
    setActionError(null); setInfo(null);
    try { await fn(); if (message) setInfo(message); reload(); } catch (e) { setActionError(e); }
  }

  if (error) return <ErrorNote error={error} />;
  if (!b) return <p className="muted">Đang tải…</p>;
  const officer = hasRole(s, 'OFFICER');
  const signer = hasRole(s, 'SIGNER');
  const editable = officer && (b.status === 'DRAFT' || b.status === 'REJECTED');
  const pct = b.total ? Math.round((b.signedCount / b.total) * 100) : 0;

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Đợt cấp theo quyết định {b.decisionNo}</h1>
          <p>{b.template.name}, quyết định ngày {date(b.decisionDate)}, {b.total} văn bằng. Lập bởi {b.createdBy}.</p>
        </div>
        <Tag value={b.status} labels={BATCH_STATUS} />
      </div>

      {b.replacesCredentialId && <div className="note">Đợt cấp này phát hành văn bằng đính chính, thay thế một văn bằng đã cấp trước đó.</div>}
      {b.status === 'REJECTED' && <div className="note error">Lãnh đạo đã trả lại đợt cấp: {b.rejectReason}</div>}
      {b.status === 'FAILED' && <div className="note error">{b.failureReason}</div>}
      {b.status === 'ISSUED' && b.failureReason && <div className="note warn">{b.failureReason}</div>}
      {b.status === 'ISSUING' && (
        <div className="panel" style={{ marginBottom: '1.25rem' }}>
          <p style={{ marginBottom: '.5rem' }}>Đã ký số {b.signedCount}/{b.total} văn bằng. {b.signedCount === b.total ? 'Đang chờ sổ cái xác nhận giao dịch…' : ''}</p>
          <div className="progress" role="progressbar" aria-valuenow={pct} aria-valuemin={0} aria-valuemax={100}><i style={{ width: `${pct}%` }} /></div>
        </div>
      )}
      {b.status === 'ISSUED' && (
        <div className="note ok">
          Đã phát hành ngày {dateTime(b.issuedAt)}. Merkle root <span className="hash">{short(b.merkleRoot, 16)}</span>, ghi ở khối {b.blockNo} qua {b.txIds.length} giao dịch.
        </div>
      )}
      <ErrorNote error={actionError} />
      {info && <div className="note ok">{info}</div>}

      <div className="row" style={{ marginBottom: '1.25rem' }}>
        {editable && <button className="btn" onClick={() => act(() => api(`/api/batches/${b.id}/submit`, { method: 'POST' }), 'Đã trình lãnh đạo phê duyệt.')}>Trình phê duyệt</button>}
        {signer && b.status === 'PENDING_APPROVAL' && (
          <>
            <button className="btn" onClick={() => act(() => api(`/api/batches/${b.id}/decision`, { json: { approve: true } }), 'Đã phê duyệt. Bạn có thể ký số và phát hành.')}>Phê duyệt</button>
            <button className="btn quiet" onClick={() => setDialog('reject')}>Trả lại</button>
          </>
        )}
        {signer && b.status === 'APPROVED' && <button className="btn" onClick={() => setDialog('issue')}>Ký số và phát hành</button>}
        {signer && b.status === 'FAILED' && <button className="btn" onClick={() => act(() => api(`/api/batches/${b.id}/retry`, { method: 'POST' }), 'Đang thử lại.')}>Thử lại</button>}
      </div>

      <div className="table-wrap">
        <table>
          <thead><tr><th>Họ và tên</th><th>Mã SV</th><th>Ngày sinh</th><th>Ngành, xếp loại</th><th>Số hiệu</th><th>Trạng thái</th><th></th></tr></thead>
          <tbody>
            {b.credentials.map((c) => editing === c.id ? (
              <EditRow key={c.id} c={c} onCancel={() => setEditing(null)} onSaved={() => { setEditing(null); reload(); }} />
            ) : (
              <tr key={c.id}>
                <td>{c.fullName}</td>
                <td>{c.studentCode}</td>
                <td>{date(c.dateOfBirth)}</td>
                <td>{c.major}<div className="muted">{c.classification}</div></td>
                <td>{c.serialNo}{c.status === 'ISSUED' && <div className="muted">Mã xác minh {c.verifyCode}</div>}</td>
                <td><Tag value={c.status} labels={CRED_STATUS} /></td>
                <td>
                  <div className="row" style={{ gap: '.35rem', justifyContent: 'flex-end' }}>
                    {c.sha256Hash
                      ? <button className="btn small quiet" onClick={() => openPdf(`/api/credentials/${c.id}/file`)}>Mở bản đã ký</button>
                      : <button className="btn small quiet" onClick={() => openPdf(`/api/credentials/${c.id}/preview`)}>Xem trước</button>}
                    {editable && <button className="btn small quiet" onClick={() => setEditing(c.id)}>Sửa</button>}
                    {editable && <button className="btn small quiet" onClick={() => confirm(`Xóa văn bằng của ${c.fullName} khỏi đợt cấp?`) && act(() => api(`/api/credentials/${c.id}`, { method: 'DELETE' }))}>Xóa</button>}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <OtpDialog open={dialog === 'issue'} title="Ký số và phát hành"
        description={`Hệ thống sẽ ký số ${b.total} văn bằng bằng khóa của cơ sở đào tạo và ghi giá trị băm lên sổ cái. Thao tác này không hoàn tác được.`}
        confirmLabel="Ký và phát hành" onClose={() => setDialog(null)}
        onConfirm={async (otp) => { await api(`/api/batches/${b.id}/issue`, { json: { otp } }); setDialog(null); reload(); }} />
      <ReasonDialog open={dialog === 'reject'} title="Trả lại đợt cấp" label="Lý do trả lại" confirmLabel="Trả lại cho cán bộ"
        onClose={() => setDialog(null)}
        onConfirm={async (reason) => { await api(`/api/batches/${b.id}/decision`, { json: { approve: false, reason } }); setDialog(null); reload(); }} />
    </>
  );
}
