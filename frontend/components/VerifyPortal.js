'use client';
import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'next/navigation';
import { api } from '@/lib/api';
import { ErrorNote, PublicTop } from './ui';
import ResultSlip from './ResultSlip';

/** Cong xac minh cong khai: theo ma (UC16) hoac theo tep PDF (UC17). */
export default function VerifyPortal() {
  const params = useSearchParams();
  const [tab, setTab] = useState('code');
  const [code, setCode] = useState('');
  const [file, setFile] = useState(null);
  const [over, setOver] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [result, setResult] = useState(null);
  const fileInput = useRef(null);

  async function byCode(c) {
    setBusy(true); setError(null); setResult(null);
    try {
      setResult(await api(`/api/verify/code/${encodeURIComponent(c.trim().toUpperCase())}`, { anonymous: true }));
    } catch (e) { setError(e); } finally { setBusy(false); }
  }

  async function byFile(f) {
    setBusy(true); setError(null); setResult(null);
    try {
      const form = new FormData();
      form.append('file', f);
      setResult(await api('/api/verify/file', { form, anonymous: true }));
    } catch (e) { setError(e); } finally { setBusy(false); }
  }

  useEffect(() => {
    const c = params.get('code');
    if (c) { setCode(c.toUpperCase()); byCode(c); }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [params]);

  function pick(f) {
    if (!f) return;
    if (f.size > 10 * 1024 * 1024) { setError(new Error('Tệp lớn hơn 10 MB. Hãy dùng tệp PDF văn bằng gốc.')); return; }
    setFile(f);
    byFile(f);
  }

  return (
    <>
      <PublicTop />
      <main className="public">
        <h1>Kiểm tra một văn bằng</h1>
        <p className="lead">
          Nhập mã xác minh in ở góc dưới văn bằng, hoặc tải lên tệp PDF người học gửi cho bạn.
          Kết quả được đối chiếu với sổ cái blockchain của các cơ sở đào tạo, không cần đăng nhập.
        </p>

        <div className="tabs" role="tablist">
          <button role="tab" aria-selected={tab === 'code'} onClick={() => setTab('code')}>Theo mã xác minh</button>
          <button role="tab" aria-selected={tab === 'file'} onClick={() => setTab('file')}>Theo tệp PDF</button>
        </div>

        {tab === 'code' ? (
          <form className="row" onSubmit={(e) => { e.preventDefault(); byCode(code); }}>
            <label className="field" style={{ flex: '1 1 280px', margin: 0 }}>
              <span>Mã xác minh (12 ký tự)</span>
              <input className="code-input" value={code} maxLength={12} spellCheck={false}
                onChange={(e) => setCode(e.target.value.toUpperCase().replace(/[^0-9A-Z]/g, ''))}
                placeholder="VD: K7M2Q9HX4TRB" required />
            </label>
            <button className="btn" style={{ alignSelf: 'flex-end' }} disabled={busy || code.length !== 12}>
              {busy ? 'Đang kiểm tra…' : 'Kiểm tra'}
            </button>
          </form>
        ) : (
          <div
            className={`drop${over ? ' over' : ''}`}
            role="button" tabIndex={0}
            onClick={() => fileInput.current?.click()}
            onKeyDown={(e) => (e.key === 'Enter' || e.key === ' ') && fileInput.current?.click()}
            onDragOver={(e) => { e.preventDefault(); setOver(true); }}
            onDragLeave={() => setOver(false)}
            onDrop={(e) => { e.preventDefault(); setOver(false); pick(e.dataTransfer.files[0]); }}
          >
            <input ref={fileInput} type="file" accept="application/pdf" hidden onChange={(e) => pick(e.target.files[0])} />
            <b>{file ? file.name : 'Kéo tệp PDF vào đây hoặc bấm để chọn'}</b>
            <p className="muted" style={{ margin: '.35rem auto 0' }}>
              {busy ? 'Đang tính giá trị băm và kiểm tra chữ ký số…' : 'Tệp chỉ dùng để tính giá trị băm và kiểm tra chữ ký, tối đa 10 MB.'}
            </p>
          </div>
        )}

        <div style={{ marginTop: '1.25rem' }}><ErrorNote error={error} /></div>
        {result && <ResultSlip result={result} />}
      </main>
    </>
  );
}
