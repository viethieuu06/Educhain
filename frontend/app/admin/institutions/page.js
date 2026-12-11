'use client';
import { useState } from 'react';
import { api } from '@/lib/api';
import { INST_STATUS, date } from '@/lib/format';
import { ErrorNote, ReasonDialog, Tag, useLoad } from '@/components/ui';

/** QT01/UC03: tham dinh va kich hoat co so dao tao tren mang. */
export default function Institutions() {
  const [list, error, reload] = useLoad(() => api('/api/institutions'));
  const [dialog, setDialog] = useState(null);
  const [actionError, setActionError] = useState(null);
  return (
    <>
      <div className="page-head"><div><h1>Cơ sở đào tạo</h1><p>Duyệt hồ sơ sẽ gán danh tính MSP trên mạng blockchain và cấp chứng thư ký số cho cơ sở.</p></div></div>
      <ErrorNote error={error || actionError} />
      <div className="table-wrap">
        <table>
          <thead><tr><th>Mã</th><th>Tên</th><th>Đại diện</th><th>MSP</th><th>Trạng thái</th><th></th></tr></thead>
          <tbody>
            {(list || []).map((i) => (
              <tr key={i.id}>
                <td>{i.code}</td>
                <td>{i.name}<div className="muted">QĐ thành lập {i.establishmentDecision}, gửi ngày {date(i.createdAt)}</div>{i.reviewNote && <div className="muted">Ghi chú: {i.reviewNote}</div>}</td>
                <td>{i.representative}<div className="muted">{i.contactEmail}</div></td>
                <td>{i.mspId}</td>
                <td><Tag value={i.status} labels={INST_STATUS} /></td>
                <td><div className="row" style={{ gap: '.35rem', justifyContent: 'flex-end' }}>
                  {i.status !== 'ACTIVE' && <button className="btn small" onClick={() => setDialog({ type: 'approve', i })}>Kích hoạt</button>}
                  {(i.status === 'PENDING') && <button className="btn small quiet" onClick={() => setDialog({ type: 'info', i })}>Yêu cầu bổ sung</button>}
                  {i.status === 'ACTIVE' && <button className="btn small quiet" onClick={() => setDialog({ type: 'suspend', i })}>Tạm ngừng</button>}
                </div></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <ReasonDialog open={dialog?.type === 'approve'} title={`Kích hoạt ${dialog?.i.name || ''}`} label="Ghi chú thẩm định" minLength={2} confirmLabel="Kích hoạt"
        onClose={() => setDialog(null)}
        onConfirm={async (note, form) => { await api(`/api/institutions/${dialog.i.id}/approve`, { json: { note, mspId: form.mspId.value } }); setDialog(null); reload(); }}>
        <label className="field"><span>MSP ID trên mạng Fabric</span><input name="mspId" defaultValue={dialog?.i.mspId || ''} placeholder="Org2MSP" required /></label>
      </ReasonDialog>
      <ReasonDialog open={dialog?.type === 'info'} title="Yêu cầu bổ sung hồ sơ" label="Nội dung cần bổ sung" confirmLabel="Gửi yêu cầu"
        onClose={() => setDialog(null)}
        onConfirm={async (note) => { await api(`/api/institutions/${dialog.i.id}/request-info`, { json: { note } }); setDialog(null); reload(); }} />
      <ReasonDialog open={dialog?.type === 'suspend'} danger title="Tạm ngừng cơ sở đào tạo" label="Lý do tạm ngừng" confirmLabel="Tạm ngừng"
        onClose={() => setDialog(null)}
        onConfirm={async (note) => {
          try { await api(`/api/institutions/${dialog.i.id}/suspend`, { json: { note } }); } catch (e) { setActionError(e); }
          setDialog(null); reload();
        }}>
        <p className="muted">Cơ sở sẽ không phát hành được văn bằng mới (BR10). Văn bằng đã cấp vẫn xác minh được.</p>
      </ReasonDialog>
    </>
  );
}
