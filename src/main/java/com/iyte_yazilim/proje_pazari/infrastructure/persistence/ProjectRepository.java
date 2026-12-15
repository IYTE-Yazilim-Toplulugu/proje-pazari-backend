package com.iyte_yazilim.proje_pazari.infrastructure.persistence;

import com.iyte_yazilim.proje_pazari.domain.enums.ProjectStatus;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** ProjectRepository - JPA Repository for persistence layer */
public interface ProjectRepository extends JpaRepository<ProjectEntity, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProjectEntity p WHERE p.id = :id")
    Optional<ProjectEntity> findByIdWithLock(@Param("id") String id);

    // requiredSkills is intentionally not JOIN FETCHed here: applications and requiredSkills are
    // both List bags, and fetching both in one query throws MultipleBagFetchException. Callers
    // must run within a transaction so requiredSkills can load lazily (see
    // ElasticsearchSyncService.indexProject).
    @Query(
            "SELECT p FROM ProjectEntity p "
                    + "LEFT JOIN FETCH p.owner "
                    + "LEFT JOIN FETCH p.applications "
                    + "WHERE p.id = :id")
    Optional<ProjectEntity> findByIdForIndexing(@Param("id") String id);

    @Query("SELECT p FROM ProjectEntity p WHERE p.owner.id = :ownerId")
    List<ProjectEntity> findByOwnerId(@Param("ownerId") String ownerId);

    long countByStatus(ProjectStatus status);

    long countByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    @Query(
            value =
                    "SELECT p FROM ProjectEntity p "
                            + "LEFT JOIN FETCH p.owner "
                            + "LEFT JOIN FETCH p.applications "
                            + "WHERE (:status IS NULL OR p.status = :status) AND "
                            + "(:ownerId IS NULL OR p.owner.id = :ownerId) AND "
                            + "(:search IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) "
                            + "OR LOWER(p.description) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))",
            countQuery =
                    "SELECT COUNT(p) FROM ProjectEntity p "
                            + "WHERE (:status IS NULL OR p.status = :status) AND "
                            + "(:ownerId IS NULL OR p.owner.id = :ownerId) AND "
                            + "(:search IS NULL OR LOWER(p.title) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) "
                            + "OR LOWER(p.description) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))")
    Page<ProjectEntity> findWithFilters(
            @Param("status") ProjectStatus status,
            @Param("ownerId") String ownerId,
            @Param("search") String search,
            Pageable pageable);

    @Query(
            value =
                    "SELECT p FROM ProjectEntity p "
                            + "LEFT JOIN FETCH p.owner "
                            + "LEFT JOIN FETCH p.applications",
            countQuery = "SELECT COUNT(p) FROM ProjectEntity p")
    Page<ProjectEntity> findAllWithApplications(Pageable pageable);
}
