'use client';
// Goi API qua Gateway (duong dan /api duoc Next chuyen tiep). Luu token trong sessionStorage cua tab.

const KEY = 'educhain.session';

export function getSession() {
  if (typeof window === 'undefined') return null;
  try {
    return JSON.parse(sessionStorage.getItem(KEY) || 'null');
  } catch {
    return null;
  }
}

export function setSession(s) {
  if (s) sessionStorage.setItem(KEY, JSON.stringify(s));
  else sessionStorage.removeItem(KEY);
}

export class ApiError extends Error {
  constructor(status, body) {
    super(body?.message || `Yêu cầu thất bại (mã ${status})`);
    this.status = status;
    this.code = body?.code;
    this.body = body;
  }
}

async function refresh() {
  const s = getSession();
  if (!s?.refreshToken) return false;
  const r = await fetch('/api/auth/refresh', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken: s.refreshToken }),
  });
  if (!r.ok) return false;
  const t = await r.json();
  setSession({ ...s, accessToken: t.accessToken, refreshToken: t.refreshToken || s.refreshToken });
  return true;
}

/** api(path, {method, json, form, raw}) - tu dong gan Bearer token, thu lam moi token mot lan khi 401. */
export async function api(path, opts = {}, retried = false) {
  const s = getSession();
  const headers = { ...(opts.headers || {}) };
  if (s?.accessToken && !opts.anonymous) headers.Authorization = `Bearer ${s.accessToken}`;
  let body;
  if (opts.json !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(opts.json);
  } else if (opts.form) {
    body = opts.form;
  }
  const r = await fetch(path, { method: opts.method || (body ? 'POST' : 'GET'), headers, body });
  if (r.status === 401 && !retried && s?.refreshToken && !opts.anonymous) {
    const body401 = await r.clone().json().catch(() => ({}));
    if (!String(body401.code || '').startsWith('OTP') && (await refresh())) return api(path, opts, true);
  }
  if (!r.ok) {
    const b = await r.json().catch(() => ({}));
    if (r.status === 429 && !b.message) b.message = 'Bạn thao tác quá nhanh. Đợi một phút rồi thử lại.';
    throw new ApiError(r.status, b);
  }
  if (opts.raw) return r;
  if (r.status === 204) return null;
  const type = r.headers.get('content-type') || '';
  return type.includes('json') ? r.json() : r.text();
}

/** Mo tep PDF can xac thuc trong tab moi (khong the dung <a href> vi can header Authorization). */
export async function openPdf(path, download) {
  const r = await api(path, { raw: true });
  const blob = await r.blob();
  const url = URL.createObjectURL(blob);
  if (download) {
    const a = document.createElement('a');
    a.href = url;
    a.download = download;
    a.click();
  } else {
    window.open(url, '_blank', 'noopener');
  }
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}

export function hasRole(session, ...roles) {
  return !!session?.user?.roles?.some((r) => roles.includes(r));
}
