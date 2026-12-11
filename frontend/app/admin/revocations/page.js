'use client';
import { useState } from 'react';
import { api, getSession, hasRole } from '@/lib/api';
import { REQUEST_STATUS, REVOKE_REASONS, dateTime } from '@/lib/format';
import { ErrorNote, OtpDialog, ReasonDialog, Tag, useLoad } from '@/components/ui';

/** UC11: lanh dao xet duyet de nghi thu hoi; ghi so cai dong bo. */
export default function Revocations() {
  const s = getSession();
  const [list, error, reload] = useLoad(() => api('/api/revocations'));
  const [approve, setApprove] = useState(null);
  const [reject, setReject] = useState(null);
  return (
    <>
      <div className="page-head"><div><h1>Thu hồi văn bằng</h1>
        <p>Cán bộ đề nghị từ trang Tra cứu văn bằng. Lãnh đạo duyệt bằng OTP; việc thu hồi được ghi lên sổ cái và không hoàn tác được.</p></div></div>
      <ErrorNote error={error} />
      <div className="table-wrap">
        <table>
          <thead><tr><th>Văn bằng</th><th>Lý do</th><th>Đề nghị bởi</th><th>Trạng thái</th><th></th></tr></thead>
          <tbody>
            {(list || []).map((r) => (
              <tr key={r.id}>
                <td>{r.credential.fullName}<div className="muted">Số hiệu {r.credential.serialNo}</div></td>
                <td>{REVOKE_REASONS[r.reasonCode]}, quyết định {r.decisionNo}<div className="muted">{r.reasonText}</div>{r.rejectReason && <div className="muted">Từ chối: {r.rejectReason}</div>}</td>
                <td>{r.requestedBy}<div className="muted">{dateTime(r.createdAt)}</div></td>
                <td><Tag value={r.status} labels={REQUEST_STATUS} />{r.txId && <div className="hash muted">tx {r.txId.slice(0, 12)}…</div>}</td>
                <td>{hasRole(s, 'SIGNER') && r.status === 'REQUESTED' && (
                  <div className="row" style={{ gap: '.35rem', justifyContent: 'flex-end' }}>
                    <button className="btn small danger" onClick={() => setApprove(r)}>Duyệt thu hồi</button>
                    <button className="btn small quiet" onClick={() => setReject(r)}>Từ chối</button>
                  </div>)}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {list && list.length === 0 && <div className="empty">Chưa có đề nghị thu hồi nào.</div>}
      </div>
      <OtpDialog open={!!approve} danger title="Duyệt thu hồi văn bằng" confirmLabel="Thu hồi trên sổ cái"
        description={approve ? `Văn bằng của ${approve.credential.fullName} (số hiệu ${approve.credential.serialNo}) sẽ bị thu hồi vĩnh viễn.` : ''}
        onClose={() => setApprove(null)}
        onConfirm={async (otp) => { await api(`/api/revocations/${approve.id}/decision`, { json: { approve: true, otp } }); setApprove(null); reload(); }} />
      <ReasonDialog open={!!reject} title="Từ chối đề nghị thu hồi" label="Lý do từ chối" confirmLabel="Từ chối đề nghị"
        onClose={() => setReject(null)}
        onConfirm={async (reason) => { await api(`/api/revocations/${reject.id}/decision`, { json: { approve: false, reason } }); setReject(null); reload(); }} />
    </>
  );
}
