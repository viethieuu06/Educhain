'use client';
import { useCallback, useEffect, useRef, useState } from 'react';
import Link from 'next/link';
import { Mark } from './Seal';

export function Brand({ href = '/', light }) {
  return (
    <Link href={href} className="brand" style={light ? { color: '#fff' } : undefined}>
      <Mark color={light ? '#fff' : '#A8201A'} />
      EduChain
    </Link>
  );
}

export function PublicTop() {
  return (
    <header className="public-top">
      <Brand />
      <nav>
        <Link href="/verify">Xác minh văn bằng</Link>
        <Link href="/register">Đăng ký cơ sở đào tạo</Link>
        <Link href="/login">Đăng nhập</Link>
      </nav>
    </header>
  );
}

const TONE = {
  ISSUED: 'ok', APPROVED: 'ok', ACTIVE: 'ok', ACCEPTED: 'ok', VALID: 'ok',
  REVOKED: 'bad', REJECTED: 'bad', FAILED: 'bad', SUSPENDED: 'bad', TAMPERED: 'bad',
  REPLACED: 'warn', NEED_MORE_INFO: 'warn', PENDING_APPROVAL: 'warn', REQUESTED: 'warn', PENDING: 'warn',
  ISSUING: 'run', PENDING_CHAIN: 'run',
};

export function Tag({ value, labels }) {
  return <span className={`tag ${TONE[value] || ''}`}>{(labels && labels[value]) || value}</span>;
}

export function ErrorNote({ error }) {
  if (!error) return null;
  return (
    <div className="note error" role="alert">
      {error.message}
      {error.body?.errors?.length > 0 && (
        <ul style={{ margin: '.5rem 0 0', paddingLeft: '1.1rem' }}>
          {error.body.errors.slice(0, 30).map((e, i) => (
            <li key={i}>{e.line > 0 ? `Dòng ${e.line}, ` : ''}cột {e.column}: {e.message}</li>
          ))}
        </ul>
      )}
    </div>
  );
}

/** Hop thoai nhap OTP 6 so cho thao tac ky (phat hanh, thu hoi). */
export function OtpDialog({ open, title, description, confirmLabel, danger, onConfirm, onClose }) {
  const ref = useRef(null);
  const [otp, setOtp] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  useEffect(() => {
    const d = ref.current;
    if (!d) return;
    if (open && !d.open) {
      setOtp('');
      setError(null);
      d.showModal();
    }
    if (!open && d.open) d.close();
  }, [open]);

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onConfirm(otp);
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <dialog ref={ref} onClose={onClose}>
      <form onSubmit={submit}>
        <h2>{title}</h2>
        {description && <p className="muted">{description}</p>}
        <label className="field">
          <span>Mã OTP trong ứng dụng xác thực</span>
          <input className="code-input" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6}
            value={otp} onChange={(e) => setOtp(e.target.value.replace(/\D/g, ''))} autoFocus required />
          <small>Mỗi mã chỉ dùng được một lần. Nếu vừa dùng mã để đăng nhập, đợi mã mới.</small>
        </label>
        <ErrorNote error={error} />
        <div className="row">
          <button className={`btn${danger ? ' danger' : ''}`} disabled={busy || otp.length !== 6}>{busy ? 'Đang xử lý…' : confirmLabel}</button>
          <button type="button" className="btn quiet" onClick={onClose}>Hủy</button>
        </div>
      </form>
    </dialog>
  );
}

/** Hop thoai nhap ly do (tu choi, de nghi thu hoi...). */
export function ReasonDialog({ open, title, label, confirmLabel, minLength = 10, children, onConfirm, onClose, danger }) {
  const ref = useRef(null);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  useEffect(() => {
    const d = ref.current;
    if (open && !d.open) {
      setText('');
      setError(null);
      d.showModal();
    }
    if (!open && d.open) d.close();
  }, [open]);
  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onConfirm(text, e.target);
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }
  return (
    <dialog ref={ref} onClose={onClose}>
      <form onSubmit={submit}>
        <h2>{title}</h2>
        {children}
        <label className="field">
          <span>{label}</span>
          <textarea value={text} onChange={(e) => setText(e.target.value)} minLength={minLength} required />
          <small>Tối thiểu {minLength} ký tự. Nội dung được lưu vào nhật ký.</small>
        </label>
        <ErrorNote error={error} />
        <div className="row">
          <button className={`btn${danger ? ' danger' : ''}`} disabled={busy}>{busy ? 'Đang gửi…' : confirmLabel}</button>
          <button type="button" className="btn quiet" onClick={onClose}>Hủy</button>
        </div>
      </form>
    </dialog>
  );
}

/** Tai du lieu khi mo trang; tra ve [data, error, reload]. */
export function useLoad(fn, deps = []) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const [tick, setTick] = useState(0);
  useEffect(() => {
    let alive = true;
    setState((s) => ({ ...s, loading: true }));
    fn().then(
      (data) => alive && setState({ data, error: null, loading: false }),
      (error) => alive && setState({ data: null, error, loading: false }),
    );
    return () => { alive = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);
  const reload = useCallback(() => setTick((t) => t + 1), []);
  return [state.data, state.error, reload, state.loading];
}
