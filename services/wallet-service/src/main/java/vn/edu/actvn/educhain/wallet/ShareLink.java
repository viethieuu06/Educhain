package vn.edu.actvn.educhain.wallet;

import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Lien ket chia se (BR09: thoi han 1-30 ngay, co the thu hoi). Chi luu SHA-256 cua token. */
@Entity
@Table(name = "share_links")
class ShareLink {
    @Id UUID id = UUID.randomUUID();
    @Column(name = "credential_id") UUID credentialId;
    @Column(name = "owner_username") String ownerUsername;
    @Column(name = "token_hash") String tokenHash;
    @Column(name = "token_hint") String tokenHint;
    @Column(name = "expires_at") Instant expiresAt;
    boolean revoked;
    @Column(name = "access_count") int accessCount;
    @Column(name = "last_access_at") Instant lastAccessAt;
    @Column(name = "created_at") Instant createdAt = Instant.now();

    boolean usable(Instant now) {
        return !revoked && now.isBefore(expiresAt);
    }
}

interface ShareLinkRepository extends JpaRepository<ShareLink, UUID> {
    Optional<ShareLink> findByTokenHash(String hash);
    List<ShareLink> findByOwnerUsernameOrderByCreatedAtDesc(String owner);
}
