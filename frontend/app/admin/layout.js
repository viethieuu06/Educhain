'use client';
import { useEffect, useState } from 'react';
import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { getSession, setSession, hasRole } from '@/lib/api';
import { ROLES } from '@/lib/format';
import { Brand } from '@/components/ui';

const NAV = [
  { href: '/admin', label: 'Tổng quan', roles: ['ADMIN', 'OFFICER', 'SIGNER'] },
  { href: '/admin/batches', label: 'Đợt cấp văn bằng', roles: ['ADMIN', 'OFFICER', 'SIGNER'] },
  { href: '/admin/credentials', label: 'Tra cứu văn bằng', roles: ['ADMIN', 'OFFICER', 'SIGNER'] },
  { href: '/admin/revocations', label: 'Thu hồi', roles: ['ADMIN', 'OFFICER', 'SIGNER'] },
  { href: '/admin/corrections', label: 'Yêu cầu đính chính', roles: ['ADMIN', 'OFFICER', 'SIGNER'] },
  { href: '/admin/audit', label: 'Nhật ký hệ thống', roles: ['ADMIN', 'SIGNER'] },
  { group: 'Quản trị mạng', roles: ['ADMIN'] },
  { href: '/admin/institutions', label: 'Cơ sở đào tạo', roles: ['ADMIN'] },
  { href: '/admin/users', label: 'Tài khoản', roles: ['ADMIN'] },
  { href: '/admin/api-clients', label: 'Khách hàng API', roles: ['ADMIN'] },
];

export default function AdminLayout({ children }) {
  const router = useRouter();
  const path = usePathname();
  const [session, setS] = useState(null);

  useEffect(() => {
    const s = getSession();
    if (!s) router.replace('/login');
    else if (!hasRole(s, 'ADMIN', 'OFFICER', 'SIGNER')) router.replace('/wallet');
    else setS(s);
  }, [router]);

  if (!session) return null;
  const roles = session.user.roles;
  const current = (href) => (href === '/admin' ? path === '/admin' : path.startsWith(href));
  return (
    <div className="shell">
      <aside className="rail">
        <Brand href="/admin" light />
        <nav aria-label="Chức năng">
          {NAV.filter((n) => n.roles.some((r) => roles.includes(r))).map((n) =>
            n.group ? <p key={n.group}>{n.group}</p> : (
              <Link key={n.href} href={n.href} aria-current={current(n.href) ? 'page' : undefined}>{n.label}</Link>
            ))}
        </nav>
        <div className="who">
          <b>{session.user.fullName}</b>
          {roles.map((r) => ROLES[r]).join(', ')}
          {session.user.institutionCode ? `, ${session.user.institutionCode}` : ''}
          <div style={{ marginTop: '.5rem' }}>
            <a href="#" onClick={(e) => { e.preventDefault(); setSession(null); router.push('/login'); }}>Đăng xuất</a>
          </div>
        </div>
      </aside>
      <main className="main">{children}</main>
    </div>
  );
}
