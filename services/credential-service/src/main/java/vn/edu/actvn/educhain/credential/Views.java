package vn.edu.actvn.educhain.credential;

import java.util.LinkedHashMap;
import java.util.Map;

/** Chuyen thuc the thanh JSON tra ve (tach khoi thuc the JPA). */
final class Views {
    private Views() {}

    static Map<String, Object> template(DegreeTemplate t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.id);
        m.put("code", t.code);
        m.put("name", t.name);
        m.put("degreeTitle", t.degreeTitle);
        m.put("institutionCode", t.institutionCode);
        return m;
    }

    static Map<String, Object> batch(IssuanceBatch b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.id);
        m.put("institutionCode", b.institutionCode);
        m.put("template", template(b.template));
        m.put("decisionNo", b.decisionNo);
        m.put("decisionDate", b.decisionDate);
        m.put("status", b.status);
        m.put("total", b.total);
        m.put("signedCount", b.signedCount);
        m.put("createdBy", b.createdBy);
        m.put("createdAt", b.createdAt);
        m.put("submittedAt", b.submittedAt);
        m.put("approvedBy", b.approvedBy);
        m.put("approvedAt", b.approvedAt);
        m.put("rejectReason", b.rejectReason);
        m.put("issuedBy", b.issuedBy);
        m.put("issuedAt", b.issuedAt);
        m.put("merkleRoot", b.merkleRoot);
        m.put("txIds", b.txIds == null ? java.util.List.of() : java.util.List.of(b.txIds.split(",")));
        m.put("blockNo", b.blockNo);
        m.put("failureReason", b.failureReason);
        m.put("replacesCredentialId", b.replacesCredentialId);
        return m;
    }

    static Map<String, Object> credential(Credential c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id);
        m.put("batchId", c.batch.id);
        m.put("institutionCode", c.institutionCode);
        m.put("studentCode", c.holder.studentCode);
        m.put("email", c.holder.email);
        m.put("fullName", c.fullName);
        m.put("dateOfBirth", c.dateOfBirth);
        m.put("major", c.major);
        m.put("classification", c.classification);
        m.put("graduationYear", c.graduationYear);
        m.put("serialNo", c.serialNo);
        m.put("registryNo", c.registryNo);
        m.put("verifyCode", c.verifyCode);
        m.put("status", c.status);
        m.put("sha256Hash", c.sha256Hash);
        m.put("txId", c.txId);
        m.put("issuedAt", c.issuedAt);
        m.put("revokedAt", c.revokedAt);
        m.put("revokeReason", c.revokeReason);
        m.put("replacesId", c.replacesId);
        m.put("replacedById", c.replacedById);
        m.put("degreeTitle", c.batch.template.degreeTitle);
        m.put("decisionNo", c.batch.decisionNo);
        return m;
    }

    static Map<String, Object> revocation(RevocationRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id);
        m.put("credential", credential(r.credential));
        m.put("reasonCode", r.reasonCode);
        m.put("reasonText", r.reasonText);
        m.put("decisionNo", r.decisionNo);
        m.put("status", r.status);
        m.put("requestedBy", r.requestedBy);
        m.put("createdAt", r.createdAt);
        m.put("decidedBy", r.decidedBy);
        m.put("decidedAt", r.decidedAt);
        m.put("rejectReason", r.rejectReason);
        m.put("txId", r.txId);
        return m;
    }

    static Map<String, Object> correction(CorrectionRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.id);
        m.put("credential", credential(r.credential));
        m.put("requestedBy", r.requestedBy);
        m.put("fieldName", r.fieldName);
        m.put("currentValue", r.currentValue);
        m.put("requestedValue", r.requestedValue);
        m.put("explanation", r.explanation);
        m.put("status", r.status);
        m.put("handledBy", r.handledBy);
        m.put("handledAt", r.handledAt);
        m.put("note", r.note);
        m.put("newBatchId", r.newBatchId);
        m.put("createdAt", r.createdAt);
        return m;
    }
}
