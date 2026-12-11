'use client';
import Link from 'next/link';
import { api, getSession, hasRole } from '@/lib/api';
import { BATCH_STATUS, CRED_STATUS, date } from '@/lib/format';
import { ErrorNote, Tag, useLoad } from '@/components/ui';

/** UC19: so lieu tong hop cho cong quan tri. */
export default function Dashboard() {
  const s = getSession();
  const [stats, error] = useLoad(() => api('/api/stats'));
  const [vstats] = useLoad(() => api('/api/admin/verification-stats?days=30').catch(() => null));
  const c = stats?.credentialsByStatus || {};
  const b = stats?.batchesByStatus || {};
  const todo = hasRole(s, 'SIGNER') ? b.PENDING_APPROVAL || 0 : (b.DRAFT || 0) + (b.REJECTED || 0);
  return (
    <>
      <div className="page-head">
        <div>
          <h1>Tổng quan</h1>
          <p>{hasRole(s, 'ADMIN') ? 'Toàn mạng EduChain' : `Cơ sở đào tạo ${s.user.institutionCode}`}</p>
        </div>
        {hasRole(s, 'OFFICER') && <Link className="btn" href="/admin/batches?new=1">Nhập danh sách tốt nghiệp</Link>}
      </div>
      <ErrorNote error={error} />
      <div className="figures">
        <div><b>{c.ISSUED || 0}</b><span>văn bằng đang có hiệu lực</span></div>
        <div><b>{c.REVOKED || 0}</b><span>đã thu hồi</span></div>
        <div><b>{c.REPLACED || 0}</b><span>đã thay thế bằng bản đính chính</span></div>
        <div><b>{vstats?.total ?? '–'}</b><span>lượt xác minh trong 30 ngày</span></div>
      </div>

      {todo > 0 && (
        <div className="note warn" style={{ marginTop: '1.25rem' }}>
          {hasRole(s, 'SIGNER') ? `Có ${todo} đợt cấp đang chờ bạn phê duyệt.` : `Có ${todo} đợt cấp đang ở trạng thái nháp hoặc bị trả lại.`}{' '}
          <Link href="/admin/batches">Xem danh sách đợt cấp</Link>
        </div>
      )}

      <section className="section">
        <h2>Đợt cấp gần đây</h2>
        <div className="table-wrap">
          <table>
            <thead><tr><th>Quyết định</th><th>Mẫu</th><th className="num">Số văn bằng</th><th>Trạng thái</th><th>Ngày lập</th></tr></thead>
            <tbody>
              {(stats?.recentBatches || []).map((x) => (
                <tr key={x.id}>
                  <td><Link href={`/admin/batches/${x.id}`}>{x.decisionNo}</Link></td>
                  <td>{x.template.name}</td>
                  <td className="num">{x.total}</td>
                  <td><Tag value={x.status} labels={BATCH_STATUS} /></td>
                  <td>{date(x.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {stats && !stats.recentBatches?.length && <div className="empty">Chưa có đợt cấp nào. Cán bộ đào tạo bắt đầu bằng việc nhập danh sách tốt nghiệp.</div>}
        </div>
      </section>

      {vstats && (
        <section className="section grid-2">
          <div>
            <h2>Kết quả xác minh 30 ngày</h2>
            <table><tbody>
              {Object.entries(vstats.byResult).map(([k, v]) => (<tr key={k}><td><Tag value={k} labels={{ VALID: 'Hợp lệ', REVOKED: 'Đã thu hồi', REPLACED: 'Đã thay thế', TAMPERED: 'Tệp bị sửa', NOT_FOUND: 'Không tìm thấy' }} /></td><td className="num">{v}</td></tr>))}
            </tbody></table>
          </div>
          <div>
            <h2>Kênh xác minh</h2>
            <table><tbody>
              {Object.entries(vstats.byChannel).map(([k, v]) => (<tr key={k}><td>{{ CODE: 'Nhập mã', FILE: 'Tải tệp PDF', SHARE: 'Liên kết chia sẻ', API: 'API đối tác' }[k] || k}</td><td className="num">{v}</td></tr>))}
            </tbody></table>
          </div>
        </section>
      )}
      {Object.keys(c).length > 0 && (
        <p className="muted section">Theo trạng thái: {Object.entries(c).map(([k, v]) => `${CRED_STATUS[k] || k} ${v}`).join('; ')}.</p>
      )}
    </>
  );
}
