'use client';
import { useEffect, useState } from 'react';
import { useRouter } from 'next/navigation';
import QRCode from 'qrcode';
import { api, getSession, setSession, openPdf } from '@/lib/api';
import { CORRECTION_FIELDS, CRED_STATUS, REQUEST_STATUS, date, dateTime } from '@/lib/format';
import { Brand, ErrorNote, Tag, useLoad } from '@/components/ui';

function ChangePassword({ onDone }) {
  const [error, setError] = useState(null);
  async function submit(e) {
    e.preventDefault();
    const f = new FormData(e.target);
    if (f.get('newPassword') !== f.get('again')) { setError(new Error('Hai lần nhập mật khẩu mới không khớp.')); return; }
    try {
      await api('/api/auth/change-password', { json: { oldPassword: f.get('oldPassword'), newPassword: f.get('newPassword') } });
      onDone();
    } catch (err) { setError(err); }
  }
  return (
    <form className="panel" onSubmit={submit} style={{ maxWidth: 460, marginBottom: '2rem' }}>
      <h2>Đặt mật khẩu của bạn</h2>
      <p className="muted">Bạn đang dùng mật khẩu tạm gửi qua email. Đặt mật khẩu mới trước khi tiếp tục.</p>
      <label className="field"><span>Mật khẩu tạm</span><input type="password" name="oldPassword" required /></label>
      <label className="field"><span>Mật khẩu mới</span><input type="password" name="newPassword" minLength={8} required /><small>Tối thiểu 8 ký tự.</small></label>
      <label className="field"><span>Nhập lại mật khẩu mới</span><input type="password" name="again" required /></label>
      <ErrorNote error={error} />
      <button className="btn">Lưu mật khẩu</button>
    </form>
  );
}

function ShareResult({ link, onClose }) {
  const [qr, setQr] = useState(null);
  const [copied, setCopied] = useState(false);
  useEffect(() => { QRCode.toDataURL(link.url, { margin: 1, width: 168 }).then(setQr); }, [link.url]);
  return (
    <div className="panel" style={{ display: 'flex', gap: '1.25rem', flexWrap: 'wrap', marginTop: '1rem' }}>
      {qr && <img src={qr} width={168} height={168} alt="Mã QR của liên kết chia sẻ" />}
      <div style={{ flex: '1 1 260px' }}>
        <h3>Liên kết đã sẵn sàng</h3>
        <p>Gửi liên kết hoặc mã QR cho nhà tuyển dụng. Liên kết hết hạn ngày {date(link.expiresAt)}.</p>
        <input readOnly value={link.url} onFocus={(e) => e.target.select()} />
        <div className="row" style={{ marginTop: '.6rem' }}>
          <button className="btn small" onClick={async () => { await navigator.clipboard.writeText(link.url); setCopied(true); }}>{copied ? 'Đã sao chép' : 'Sao chép liên kết'}</button>
          <button className="btn small quiet" onClick={onClose}>Đóng</button>
        </div>
      </div>
    </div>
  );
}

function CredentialBlock({ c, links, onChange }) {
  const [days, setDays] = useState(7);
  const [newLink, setNewLink] = useState(null);
  const [showFix, setShowFix] = useState(false);
  const [error, setError] = useState(null);
  const [info, setInfo] = useState(null);
  const mine = links.filter((l) => l.credentialId === c.id);

  async function share() {
    setError(null);
    try { setNewLink(await api('/api/wallet/share-links', { json: { credentialId: c.id, days: Number(days) } })); onChange(); } catch (e) { setError(e); }
  }
  async function requestFix(e) {
    e.preventDefault();
    const f = new FormData(e.target);
    try {
      await api('/api/wallet/corrections', { json: { credentialId: c.id, fieldName: f.get('field'), requestedValue: f.get('value'), explanation: f.get('why') } });
      setShowFix(false);
      setInfo('Đã gửi yêu cầu đính chính. Kết quả sẽ được gửi qua email.');
      onChange();
    } catch (err) { setError(err); }
  }

  return (
    <article className="slip" style={{ marginTop: '1.25rem' }}>
      <div className="row" style={{ justifyContent: 'space-between' }}>
        <h2 style={{ padding: 0, margin: 0 }}>{c.degreeTitle.charAt(0) + c.degreeTitle.slice(1).toLowerCase()} {c.major.toLowerCase()}</h2>
        <Tag value={c.status} labels={CRED_STATUS} />
      </div>
      <div className="holder" style={{ padding: 0, marginTop: '.5rem' }}>{c.fullName}</div>
      <dl>
        <dt>Cơ sở đào tạo</dt><dd>{c.institutionName}</dd>
        <dt>Xếp loại</dt><dd>{c.classification}, tốt nghiệp năm {c.graduationYear}</dd>
        <dt>Số hiệu</dt><dd>{c.serialNo}</dd>
        <dt>Mã xác minh</dt><dd><b>{c.verifyCode}</b></dd>
        <dt>Ngày phát hành</dt><dd>{date(c.issuedAt)}</dd>
      </dl>
      <ErrorNote error={error} />
      {info && <div className="note ok">{info}</div>}
      <div className="row" style={{ marginTop: '1rem' }}>
        <button className="btn quiet" onClick={() => openPdf(`/api/wallet/credentials/${c.id}/file`, `van-bang-${c.serialNo}.pdf`)}>Tải tệp PDF</button>
        {c.status === 'ISSUED' && (
          <>
            <label className="row" style={{ gap: '.4rem' }}>
              <span className="muted">Chia sẻ trong</span>
              <select value={days} onChange={(e) => setDays(e.target.value)} style={{ width: 'auto' }}>
                {[1, 3, 7, 14, 30].map((d) => <option key={d} value={d}>{d} ngày</option>)}
              </select>
            </label>
            <button className="btn" onClick={share}>Tạo liên kết chia sẻ</button>
            <button className="btn quiet" onClick={() => setShowFix(!showFix)}>Thông tin sai?</button>
          </>
        )}
      </div>
      {newLink && <ShareResult link={newLink} onClose={() => setNewLink(null)} />}
      {showFix && (
        <form onSubmit={requestFix} style={{ marginTop: '1rem', maxWidth: 520 }}>
          <h3>Yêu cầu đính chính</h3>
          <label className="field"><span>Thông tin cần sửa</span>
            <select name="field">{Object.entries(CORRECTION_FIELDS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></label>
          <label className="field"><span>Giá trị đúng</span><input name="value" required /><small>Ngày sinh nhập dạng dd/mm/yyyy.</small></label>
          <label className="field"><span>Giải trình và giấy tờ đối chiếu</span><textarea name="why" minLength={10} required /></label>
          <button className="btn">Gửi yêu cầu</button>
        </form>
      )}
      {mine.length > 0 && (
        <details open={mine.some((l) => l.active)}>
          <summary>Liên kết đã chia sẻ ({mine.length})</summary>
          <table style={{ marginTop: '.5rem' }}>
            <thead><tr><th>Liên kết</th><th>Hết hạn</th><th className="num">Lượt mở</th><th></th></tr></thead>
            <tbody>
              {mine.map((l) => (
                <tr key={l.id}>
                  <td><code>{l.tokenHint}</code></td>
                  <td>{l.revoked ? 'Đã thu hồi' : l.active ? date(l.expiresAt) : 'Đã hết hạn'}</td>
                  <td className="num">{l.accessCount}</td>
                  <td>{l.active && <button className="btn small quiet" onClick={async () => { await api(`/api/wallet/share-links/${l.id}`, { method: 'DELETE' }); onChange(); }}>Thu hồi liên kết</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </details>
      )}
    </article>
  );
}

/** UC09-UC11, UC17: vi van bang cua nguoi hoc. */
export default function Wallet() {
  const router = useRouter();
  const [session, setS] = useState(null);
  useEffect(() => {
    const s = getSession();
    if (!s) router.replace('/login'); else setS(s);
  }, [router]);
  const ready = !!session;
  const [creds, error, reloadCreds] = useLoad(() => (ready ? api('/api/wallet/credentials') : Promise.resolve(null)), [ready]);
  const [links, , reloadLinks] = useLoad(() => (ready ? api('/api/wallet/share-links') : Promise.resolve([])), [ready]);
  const [corrections, , reloadCorr] = useLoad(() => (ready ? api('/api/wallet/corrections') : Promise.resolve([])), [ready]);
  if (!session) return null;
  const reload = () => { reloadCreds(); reloadLinks(); reloadCorr(); };

  return (
    <>
      <header className="public-top">
        <Brand href="/wallet" />
        <nav>
          <span className="muted">{session.user.fullName}</span>
          <a href="#" onClick={(e) => { e.preventDefault(); setSession(null); router.push('/login'); }}>Đăng xuất</a>
        </nav>
      </header>
      <main className="public">
        <h1>Ví văn bằng</h1>
        <p className="lead">Văn bằng do cơ sở đào tạo cấp cho bạn. Mỗi văn bằng có chữ ký số và được ghi trên sổ cái blockchain, nên ai nhận liên kết đều tự kiểm tra được.</p>
        {session.user.mustChangePassword && (
          <ChangePassword onDone={() => { setSession({ ...session, user: { ...session.user, mustChangePassword: false } }); setS(getSession()); }} />
        )}
        <ErrorNote error={error} />
        {creds && creds.length === 0 && <div className="note">Chưa có văn bằng nào trong ví. Văn bằng xuất hiện ở đây ngay sau khi cơ sở đào tạo phát hành.</div>}
        {(creds || []).map((c) => <CredentialBlock key={c.id} c={c} links={links || []} onChange={reload} />)}
        {corrections && corrections.length > 0 && (
          <section className="section">
            <h2>Yêu cầu đính chính đã gửi</h2>
            <table>
              <thead><tr><th>Nội dung</th><th>Ngày gửi</th><th>Kết quả</th></tr></thead>
              <tbody>
                {corrections.map((r) => (
                  <tr key={r.id}>
                    <td>{CORRECTION_FIELDS[r.fieldName]}: {r.requestedValue}</td>
                    <td>{dateTime(r.createdAt)}</td>
                    <td><Tag value={r.status} labels={REQUEST_STATUS} />{r.note && <div className="muted">{r.note}</div>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )}
      </main>
    </>
  );
}
