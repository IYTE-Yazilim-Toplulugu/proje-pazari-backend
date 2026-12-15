package com.iyte_yazilim.proje_pazari.infrastructure.persistence;

import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserConsentEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository for KVKK consent records. */
public interface UserConsentRepository extends JpaRepository<UserConsentEntity, String> {

    List<UserConsentEntity> findByUser_IdOrderByAcceptedAtAsc(String userId);
}
