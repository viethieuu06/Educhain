// Con dau tron: vong chu chay quanh mep, chu lon o giua. Mau theo ket qua xac minh.
const TONES = { ok: '#0E6B5C', bad: '#A8201A', warn: '#9A5A08', none: '#5B6478' };

export default function Seal({ tone = 'ok', ring, mark, size = 132, stamp = true }) {
  const c = TONES[tone] || TONES.none;
  const id = `ring-${tone}`;
  return (
    <div className={`seal${stamp ? ' stamp' : ''}`} aria-hidden="true">
      <svg width={size} height={size} viewBox="0 0 132 132">
        <defs>
          <path id={id} d="M66,66 m-47,0 a47,47 0 1,1 94,0 a47,47 0 1,1 -94,0" />
        </defs>
        <circle cx="66" cy="66" r="62" fill="none" stroke={c} strokeWidth="3" />
        <circle cx="66" cy="66" r="56" fill="none" stroke={c} strokeWidth="1" />
        <circle cx="66" cy="66" r="36" fill="none" stroke={c} strokeWidth="1" />
        <text fill={c} fontSize="9.6" fontWeight="600" letterSpacing="1.4" fontFamily="'Be Vietnam Pro', sans-serif">
          <textPath href={`#${id}`} startOffset="50%" textAnchor="middle">{`${ring} ★ EDUCHAIN ★`}</textPath>
        </text>
        <text x="66" y="71" textAnchor="middle" fill={c} fontSize={mark.length > 7 ? 11 : 13} fontWeight="600"
          fontFamily="'Be Vietnam Pro', sans-serif">{mark}</text>
      </svg>
    </div>
  );
}

/** Dau thu nho dung lam bieu trung. */
export function Mark({ size = 26, color = 'currentColor' }) {
  return (
    <svg width={size} height={size} viewBox="0 0 26 26" aria-hidden="true">
      <circle cx="13" cy="13" r="11.5" fill="none" stroke={color} strokeWidth="2" />
      <circle cx="13" cy="13" r="7.5" fill="none" stroke={color} strokeWidth="1" />
      <path d="M9.5 13.2l2.4 2.4 4.6-5" fill="none" stroke={color} strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
