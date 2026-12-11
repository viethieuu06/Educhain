'use client';
import { useState } from 'react';
import { api, getSession, hasRole } from '@/lib/api';
import { dateTime } from '@/lib/format';
import { ErrorNote, useLoad } from '@/components/ui';
import { downloadCsv } from '@/lib/csv';

const ACTIONS = {
  LOGIN: 'Đăng nhập', IMPORT_BATCH: 'Nhập danh sách', EDIT_CREDENTIAL: 'Sửa văn bằng nháp', DELETE_CREDENTIAL: 'Xóa văn bằng nháp',
  SUBMIT_BATCH: 'Trình phê duyệt', APPROVE_BATCH: 'Phê duyệt đợt cấp', REJECT_BATCH: 'Trả lại đợt cấp', ISSUE_BATCH: 'Ký số và phát hành',
  RETRY_BATCH: 'Thử lại đợt cấp', BATCH_ANCHORED: 'Sổ cái xác nhận đợt cấp', BATCH_CHAIN_FAILED: 'Ghi sổ cái thất bại',
  REQUEST_REVOCATION: 'Đề nghị thu hồi', REVOKE_CREDENTIAL: 'Thu hồi văn bằng', REJECT_REVOCATION: 'Từ chối thu hồi',
  REQUEST_CORRECTION: 'Yêu cầu đính chính', ACCEPT_CORRECTION: 'Chấp nhận đính chính', REJECT_CORRECTION: 'Từ chối đính chính',
  CREATE_TEMPLATE: 'Tạo mẫu văn bằng',
};

/** UC19: tra cuu nhat ky; ADMIN kiem tra toan ven chuoi bam. */
export default function Audit() {
  const s = getSession();
  const [filter, setFilter] = useState({ action: '', actor: '', from: '', to: '', page: 0 });
  const [applied, setApplied] = useState(filter);
  const qs = new URLSearchParams(Object.entries(applied).filter(([, v]) => v !== '')).toString();
  const [data, error] = useLoad(() => api(`/api/audit?${qs}`), [qs]);
  const [chain, setChain] = useState(null);
  const set = (k) => (e) => setFilter({ ...filter, [k]: e.target.value });
  return (
    <>
      <div className="page-head">
        <div><h1>Nhật ký hệ thống</h1><p>Chỉ ghi thêm; mỗi bản ghi mang giá trị băm của bản ghi trước nên mọi sửa xóa đều bị phát hiện.</p></div>
        <div className="row">
          <button className="btn quiet" disabled={!data?.items?.length}
            onClick={() => downloadCsv('nhat-ky.csv', ['Thời điểm', 'Thao tác', 'Người thực hiện', 'Cơ sở', 'Đối tượng', 'Mã đối tượng', 'Chi tiết', 'Giá trị băm'],
              data.items.map((a) => [a.time, ACTIONS[a.action] || a.action, a.actor, a.institutionCode, a.objectType, a.objectId, a.detail, a.entryHash]))}>
            Xuất CSV</button>
          {hasRole(s, 'ADMIN') && <button className="btn quiet" onClick={async () => setChain(await api('/api/audit/verify-chain'))}>Kiểm tra toàn vẹn</button>}
        </div>
      </div>
      {chain && <div className={`note ${chain.intact ? 'ok' : 'error'}`}>{chain.intact ? `Chuỗi ${chain.entries} bản ghi toàn vẹn.` : `Chuỗi bị phá vỡ tại bản ghi #${chain.brokenAtId}.`}</div>}
      <form className="row" style={{ marginBottom: '1rem', alignItems: 'flex-end' }} onSubmit={(e) => { e.preventDefault(); setApplied({ ...filter, page: 0 }); }}>
        <label className="field" style={{ margin: 0 }}><span>Thao tác</span>
          <select value={filter.action} onChange={set('action')}><option value="">Tất cả</option>
            {Object.entries(ACTIONS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></label>
        <label className="field" style={{ margin: 0 }}><span>Người thực hiện</span><input value={filter.actor} onChange={set('actor')} /></label>
        <label className="field" style={{ margin: 0 }}><span>Từ ngày</span><input type="date" value={filter.from} onChange={set('from')} /></label>
        <label className="field" style={{ margin: 0 }}><span>Đến ngày</span><input type="date" value={filter.to} onChange={set('to')} /></label>
        <button className="btn">Lọc</button>
      </form>
      <ErrorNote error={error} />
      <div className="table-wrap">
        <table>
          <thead><tr><th>Thời điểm</th><th>Thao tác</th><th>Người thực hiện</th><th>Đối tượng</th><th>Chi tiết</th></tr></thead>
          <tbody>
            {(data?.items || []).map((a) => (
              <tr key={a.id}>
                <td className="num">{dateTime(a.time)}</td>
                <td>{ACTIONS[a.action] || a.action}</td>
                <td>{a.actor}{a.institutionCode && <div className="muted">{a.institutionCode}</div>}</td>
                <td>{a.objectType}<div className="hash muted">{a.objectId?.slice(0, 13)}</div></td>
                <td>{a.detail}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {data && data.items.length === 0 && <div className="empty">Không có bản ghi trong khoảng thời gian này.</div>}
      </div>
      {data && data.totalPages > 1 && (
        <div className="row" style={{ marginTop: '1rem' }}>
          <button className="btn small quiet" disabled={applied.page === 0} onClick={() => setApplied({ ...applied, page: applied.page - 1 })}>Trang trước</button>
          <span className="muted">Trang {data.page + 1}/{data.totalPages}</span>
          <button className="btn small quiet" disabled={data.page + 1 >= data.totalPages} onClick={() => setApplied({ ...applied, page: applied.page + 1 })}>Trang sau</button>
        </div>
      )}
    </>
  );
}
