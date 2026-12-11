package vn.edu.actvn.educhain.institution;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface InstitutionRepository extends JpaRepository<Institution, UUID> {
    Optional<Institution> findByCode(String code);
    boolean existsByCode(String code);
    List<Institution> findAllByOrderByCreatedAtDesc();
}

interface InstitutionKeyRepository extends JpaRepository<InstitutionKey, UUID> {
    List<InstitutionKey> findByInstitutionIdOrderByValidFromDesc(UUID institutionId);
}
