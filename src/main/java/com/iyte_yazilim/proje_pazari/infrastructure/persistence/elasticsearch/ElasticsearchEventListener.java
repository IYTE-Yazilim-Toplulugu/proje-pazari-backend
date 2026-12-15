package com.iyte_yazilim.proje_pazari.infrastructure.persistence.elasticsearch;

import com.iyte_yazilim.proje_pazari.application.services.ElasticsearchSyncService;
import com.iyte_yazilim.proje_pazari.domain.events.ProjectCreatedEvent;
import com.iyte_yazilim.proje_pazari.domain.events.ProjectDeletedEvent;
import com.iyte_yazilim.proje_pazari.domain.events.ProjectUpdatedEvent;
import com.iyte_yazilim.proje_pazari.domain.events.UserDeletedEvent;
import com.iyte_yazilim.proje_pazari.domain.events.UserRegisteredEvent;
import com.iyte_yazilim.proje_pazari.domain.events.UserUpdatedEvent;
import com.iyte_yazilim.proje_pazari.infrastructure.metrics.BusinessMetricsService;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.PendingIndexRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.PendingIndexEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.PendingIndexStatus;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.PendingIndexType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(
        name = "spring.data.elasticsearch.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ElasticsearchEventListener {

    private final ElasticsearchSyncService syncService;
    private final BusinessMetricsService metricsService;
    private final PendingIndexRepository pendingIndexRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleProjectCreated(ProjectCreatedEvent event) {
        try {
            log.debug("Indexing newly created project: {}", event.projectId());
            syncService.indexProject(event.projectId());
            metricsService.incrementEsIndexSuccess();
        } catch (Exception e) {
            metricsService.incrementEsIndexFailure();
            log.error(
                    "Failed to index newly created project {}: {}",
                    event.projectId(),
                    e.getMessage(),
                    e);
            enqueuePendingIndex(PendingIndexType.PROJECT, event.projectId());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleProjectUpdated(ProjectUpdatedEvent event) {
        try {
            log.debug("Re-indexing updated project: {}", event.projectId());
            syncService.indexProject(event.projectId());
            metricsService.incrementEsIndexSuccess();
        } catch (Exception e) {
            metricsService.incrementEsIndexFailure();
            log.error(
                    "Failed to re-index updated project {}: {}",
                    event.projectId(),
                    e.getMessage(),
                    e);
            enqueuePendingIndex(PendingIndexType.PROJECT, event.projectId());
        }
    }

    /**
     * Queues a project or user for retry indexing, skipping the insert when a {@code PENDING} entry
     * for the same one already exists. Avoids accumulating duplicate rows when it fails to index
     * repeatedly during an outage.
     */
    private void enqueuePendingIndex(PendingIndexType type, String id) {
        if (pendingIndexRepository.existsByEntityTypeAndEntityIdAndStatus(
                type, id, PendingIndexStatus.PENDING)) {
            return;
        }
        pendingIndexRepository.save(PendingIndexEntity.of(type, id));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserUpdated(UserUpdatedEvent event) {
        try {
            log.debug("Re-indexing updated user: {}", event.userId());
            syncService.indexUser(event.userId());
        } catch (Exception e) {
            log.error("Failed to re-index updated user {}: {}", event.userId(), e.getMessage(), e);
            enqueuePendingIndex(PendingIndexType.USER, event.userId());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserRegistered(UserRegisteredEvent event) {
        try {
            log.debug("Indexing newly registered user: {}", event.getUserId());
            syncService.indexUser(event.getUserId().toString());
        } catch (Exception e) {
            log.error(
                    "Failed to index newly registered user {}: {}",
                    event.getUserId(),
                    e.getMessage(),
                    e);
            enqueuePendingIndex(PendingIndexType.USER, event.getUserId().toString());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleProjectDeleted(ProjectDeletedEvent event) {
        try {
            log.debug("Removing deleted project from index: {}", event.projectId());
            syncService.deleteProjectIndex(event.projectId());
            metricsService.incrementEsDeleteSuccess();
        } catch (Exception e) {
            metricsService.incrementEsDeleteFailure();
            log.error(
                    "Failed to remove project {} from index: {}",
                    event.projectId(),
                    e.getMessage(),
                    e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserDeleted(UserDeletedEvent event) {
        try {
            log.debug("Removing deleted user from index: {}", event.getUserId());
            syncService.deleteUserIndex(event.getUserId());
            metricsService.incrementEsDeleteSuccess();
        } catch (Exception e) {
            metricsService.incrementEsDeleteFailure();
            log.error(
                    "Failed to remove user {} from index: {}",
                    event.getUserId(),
                    e.getMessage(),
                    e);
        }
    }
}
