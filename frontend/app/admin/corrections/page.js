'use client';
import { useState } from 'react';
import Link from 'next/link';
import { api, getSession, hasRole } from '@/lib/api';
import { CORRECTION_FIELDS, REQUEST_STATUS, dateTime } from '@/lib/format';
import { ErrorNote, ReasonDialog, Tag, useLoad } from '@/components/ui';

/** UC12: can bo xu ly yeu cau chinh sua, cap lai tu vi van bang. */
export default function Corrections() {
  const s = getSession();
  const [list, error, reload] = useLoad(() => api('/api/corrections'));
  const [accept, setAccept] = useState(null);
  const [reject, setReject] = useState(null);
  return (
    <>
      <div className="page-head"><div><h1>Yêu cầu đính chính</h1>
        <p>Chấp nhận một yêu cầu sẽ tạo đợt cấp mới chứa văn bằng thay thế; đợt đó đi qua phê duyệt và ký số như bình thường.</p></div></div>
      <ErrorNote error={error} />
      <div className="table-wrap">
        <table>
          <thead><tr><th>Người học</th><th>Nội dung đính chính</th><th>Giải trình</th><th>Trạng thái</th><th></th></tr></thead>
          <tbody>
            {(list || []).map((r) => (
              <tr key={r.id}>
                <td>{r.credential.fullName}<div className="muted">{r.requestedBy}, {dateTime(r.createdAt)}</div></td>
                <td>{CORRECTION_FIELDS[r.fieldName]}: <s className="muted">{r.currentValue}</s> thành <b>{r.requestedValue}</b></td>
                <td>{r.explanation}{r.note && <div className="muted">Phản hồi: {r.note}</div>}</td>
                <td><Tag value={r.status} labels={REQUEST_STATUS} />
                  {r.newBatchId && <div><Link href={`/admin/batches/${r.newBatchId}`}>Đợt cấp thay thế</Link></div>}</td>
                <td>{hasRole(s, 'OFFICER') && r.status === 'REQUESTED' && (
                  <div className="row" style={{ gap: '.35rem', justifyContent: 'flex-end' }}>
                    <button className="btn small" onClick={() => setAccept(r)}>Chấp nhận</button>
                    <button className="btn small quiet" onClick={() => setReject(r)}>Từ chối</button>
                  </div>)}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {list && list.length === 0 && <div className="empty">Không có yêu cầu đính chính.</div>}
      </div>
      <ReasonDialog open={!!accept} title="Chấp nhận đính chính" label="Ghi chú gửi người học" minLength={2} confirmLabel="Tạo đợt cấp thay thế"
        onClose={() => setAccept(null)}
        onConfirm={async (note, form) => {
          const r = await api(`/api/corrections/${accept.id}/accept`, { json: { note, newSerialNo: form.newSerialNo.value, newRegistryNo: form.newRegistryNo.value } });
          setAccept(null);
          window.location.href = `/admin/batches/${r.newBatchId}`;
        }}>
        <p className="muted">Văn bằng thay thế cần số hiệu và số vào sổ mới.</p>
        <label className="field"><span>Số hiệu mới</span><input name="newSerialNo" required /></label>
        <label className="field"><span>Số vào sổ mới</span><input name="newRegistryNo" required /></label>
      </ReasonDialog>
      <ReasonDialog open={!!reject} title="Từ chối đính chính" label="Lý do từ chối" confirmLabel="Từ chối yêu cầu"
        onClose={() => setReject(null)}
        onConfirm={async (note) => { await api(`/api/corrections/${reject.id}/reject`, { json: { note } }); setReject(null); reload(); }} />
    </>
  );
}
