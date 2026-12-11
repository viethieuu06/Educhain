'use client';
import Seal from './Seal';
import { RESULT, REVOKE_REASONS, date, dateTime } from '@/lib/format';

/** Phieu ket qua xac minh (UC16, UC17, QT06). */
export default function ResultSlip({ result }) {
  const meta = RESULT[result.result] || RESULT.NOT_FOUND;
  const c = result.credential;
  const l = result.ledger;
  const sig = result.signature;
  return (
    <article className="slip" aria-live="polite">
      <p className="print-only">Báo cáo xác minh văn bằng, hệ thống EduChain. Kiểm tra lúc {dateTime(result.checkedAt)}.</p>
      <Seal tone={meta.tone} ring={meta.ring} mark={meta.mark} />
      <h2>{meta.title}</h2>
      <p className="muted msg">{result.message}</p>
      {c && (
        <>
          <div className="holder">{c.fullName}</div>
          <dl>
            <dt>Văn bằng</dt><dd>{c.degreeTitle ? c.degreeTitle.charAt(0) + c.degreeTitle.slice(1).toLowerCase() : ''}</dd>
            <dt>Ngành đào tạo</dt><dd>{c.major}</dd>
            <dt>Xếp loại</dt><dd>{c.classification}</dd>
            <dt>Ngày sinh</dt><dd>{date(c.dateOfBirth)}</dd>
            <dt>Năm tốt nghiệp</dt><dd>{c.graduationYear}</dd>
            <dt>Cơ sở đào tạo</dt><dd>{c.institutionName}</dd>
            <dt>Số hiệu</dt><dd>{c.serialNo}</dd>
            <dt>Số vào sổ</dt><dd>{c.registryNo}</dd>
            <dt>Quyết định</dt><dd>{c.decisionNo}</dd>
            {c.issuedAt && (<><dt>Ngày phát hành</dt><dd>{date(c.issuedAt)}</dd></>)}
            {result.result === 'REVOKED' && (
              <><dt>Lý do thu hồi</dt><dd>{REVOKE_REASONS[l?.reasonCode || c.revokeReason] || c.revokeReason}{c.revokedAt ? `, ngày ${date(c.revokedAt)}` : ''}</dd></>
            )}
            {c.replacedByCode && (
              <><dt>Văn bằng thay thế</dt><dd><a href={`/verify?code=${c.replacedByCode}`}>Mã xác minh {c.replacedByCode}</a></dd></>
            )}
          </dl>
        </>
      )}
      {(l || sig) && (
        <details>
          <summary>Bằng chứng kỹ thuật</summary>
          <dl style={{ marginTop: '.75rem' }}>
            {l?.sha256Hash && (<><dt>Giá trị băm SHA-256</dt><dd className="hash">{l.sha256Hash}</dd></>)}
            {l?.txId && (<><dt>Mã giao dịch</dt><dd className="hash">{l.txId}</dd></>)}
            {l?.issuerMsp && (<><dt>Tổ chức ghi sổ cái</dt><dd>{l.issuerMsp}</dd></>)}
            {l?.merkleRoot && (<><dt>Merkle root của đợt</dt><dd className="hash">{l.merkleRoot}</dd></>)}
            {l && 'merkleProofValid' in l && (<><dt>Bằng chứng Merkle</dt><dd>{l.merkleProofValid ? 'Khớp với Merkle root trên sổ cái' : 'Không khớp'}</dd></>)}
            {sig && (
              <>
                <dt>Chữ ký số trên tệp</dt>
                <dd>{!sig.present ? 'Không có chữ ký' : sig.valid && sig.coversWholeFile ? 'Toàn vẹn' : 'Không hợp lệ hoặc tệp bị thêm nội dung sau khi ký'}</dd>
                {sig.present && (<><dt>Chứng thư ký</dt><dd>{sig.trustedSigner ? 'Đúng chứng thư đã đăng ký của cơ sở đào tạo' : 'Không khớp chứng thư đã đăng ký'}</dd></>)}
                {sig.signerSubject && (<><dt>Chủ thể chứng thư</dt><dd className="hash">{sig.signerSubject}</dd></>)}
              </>
            )}
            {result.fileHash && (<><dt>Băm của tệp tải lên</dt><dd className="hash">{result.fileHash}</dd></>)}
            <dt>Thời điểm kiểm tra</dt><dd>{dateTime(result.checkedAt)}</dd>
          </dl>
        </details>
      )}
      <p className="no-print" style={{ marginTop: '1.25rem' }}>
        <button className="btn quiet" onClick={() => {
          document.querySelectorAll('.slip details').forEach((d) => { d.open = true; });
          window.print();
        }}>Tải báo cáo xác minh</button>
        <span className="muted" style={{ marginLeft: '.75rem', fontSize: 13 }}>Chọn “Lưu dưới dạng PDF” trong hộp thoại in.</span>
      </p>
    </article>
  );
}
