'use client';
import { api } from '@/lib/api';
import { ErrorNote, PublicTop, useLoad } from '@/components/ui';
import ResultSlip from '@/components/ResultSlip';

/** UC15: nha tuyen dung mo lien ket nguoi hoc chia se. */
export default function SharedCredential({ params }) {
  const [result, error, , loading] = useLoad(() => api(`/api/verify/share/${params.token}`, { anonymous: true }), [params.token]);
  return (
    <>
      <PublicTop />
      <main className="public">
        <h1>Văn bằng được chia sẻ với bạn</h1>
        <p className="lead">Người học đã gửi liên kết này để bạn kiểm tra văn bằng. Liên kết có thời hạn và người học có thể thu hồi bất cứ lúc nào.</p>
        {loading && <p className="muted">Đang đối chiếu với sổ cái…</p>}
        <ErrorNote error={error} />
        {result && <ResultSlip result={result} />}
      </main>
    </>
  );
}
