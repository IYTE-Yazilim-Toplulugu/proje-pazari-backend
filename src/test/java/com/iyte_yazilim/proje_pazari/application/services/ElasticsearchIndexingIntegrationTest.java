package com.iyte_yazilim.proje_pazari.application.services;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.f4b6a3.ulid.Ulid;
import com.iyte_yazilim.proje_pazari.IntegrationTestBase;
import com.iyte_yazilim.proje_pazari.domain.enums.ProjectStatus;
import com.iyte_yazilim.proje_pazari.domain.events.ProjectCreatedEvent;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.PendingIndexRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectSearchRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.PendingIndexStatus;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.PendingIndexType;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectDocument;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Regression coverage for issue #176: newly created projects were never indexed because the
 * entity-to-document mapping ran outside a transaction and blew up on the lazy {@code
 * requiredSkills} collection.
 *
 * <p>Combines the two existing Testcontainers patterns: PostgreSQL via {@link IntegrationTestBase}
 * and Elasticsearch started statically (like the PostgreSQL container there) because this class
 * needs both containers up before the Spring context is created. The asynchronous
 * {@code @TransactionalEventListener(AFTER_COMMIT)} indexing path is exercised for real by saving a
 * project and publishing {@link ProjectCreatedEvent} inside a transaction. There is no Awaitility
 * in this codebase's test dependencies, so waiting is done with a deadline poll loop.
 */
class ElasticsearchIndexingIntegrationTest extends IntegrationTestBase {

    private static final ElasticsearchContainer elasticsearch =
            new ElasticsearchContainer(
                            DockerImageName.parse(
                                            "docker.elastic.co/elasticsearch/elasticsearch:9.2.2")
                                    .asCompatibleSubstituteFor(
                                            "docker.elastic.co/elasticsearch/elasticsearch"))
                    .withEnv("xpack.security.enabled", "false")
                    .withEnv("xpack.security.http.ssl.enabled", "false");

    static {
        elasticsearch.start();
    }

    @DynamicPropertySource
    static void elasticsearchProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.elasticsearch.uris", elasticsearch::getHttpHostAddress);
        registry.add("spring.data.elasticsearch.enabled", () -> "true");
        registry.add("spring.data.elasticsearch.repositories.enabled", () -> "true");
        registry.add("spring.autoconfigure.exclude", () -> ""); // Remove exclusions for this test
    }

    @Autowired private ProjectRepository projectRepository;

    @Autowired private ProjectSearchRepository projectSearchRepository;

    @Autowired private PendingIndexRepository pendingIndexRepository;

    @Autowired private PendingIndexRetryService pendingIndexRetryService;

    @Autowired private ProjectSearchService projectSearchService;

    @Autowired private ElasticsearchOperations elasticsearchOperations;

    @Autowired private ApplicationEventPublisher eventPublisher;

    @Autowired private PlatformTransactionManager transactionManager;

    @BeforeEach
    void resetElasticsearchIndex() {
        pendingIndexRepository.deleteAll();
        elasticsearchOperations.indexOps(ProjectDocument.class).delete();
        elasticsearchOperations.indexOps(ProjectDocument.class).create();
        elasticsearchOperations.indexOps(ProjectDocument.class).putMapping();
    }

    @Test
    @DisplayName("Created project with requiredSkills becomes searchable in Elasticsearch")
    void createdProjectWithRequiredSkills_becomesSearchableInElasticsearch() throws Exception {
        String projectId = Ulid.fast().toString();
        String title = "IndexingProbe" + uniqueSuffix();
        UserEntity owner = saveOwner();

        persistProjectAndPublishCreatedEvent(buildProject(projectId, title, owner), owner);

        ProjectDocument document = awaitIndexed(projectId);

        assertThat(document.getRequiredSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");
        assertThat(document.getTitle()).isEqualTo(title);

        elasticsearchOperations.indexOps(ProjectDocument.class).refresh();
        assertThat(projectSearchService.searchProjects(title))
                .extracting(ProjectDocument::getId)
                .contains(projectId);
    }

    @Test
    @DisplayName("Failed indexing queues pending_index entry and retry indexes the project")
    void failedIndexing_fallsBackToPendingQueueAndRetryIndexesProject() throws Exception {
        String projectId = Ulid.fast().toString();
        String title = "RetryIndexing" + uniqueSuffix();
        UserEntity owner = saveOwner();

        // Simulate a failed indexing attempt: the created event fires for a project that is not
        // in the database yet, so the async listener cannot index it and enqueues a
        // pending_index row instead.
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(
                        status ->
                                eventPublisher.publishEvent(createdEvent(projectId, title, owner)));

        awaitPending(projectId);

        assertThat(projectSearchRepository.findById(projectId)).isEmpty();

        // The project is persisted after the fact (as if it had been created during the outage).
        projectRepository.save(buildProject(projectId, title, owner));

        pendingIndexRetryService.retryPendingIndexes();

        // The retry does not delete the row; it moves it out of the PENDING queue as DONE.
        assertThat(
                        pendingIndexRepository.existsByEntityTypeAndEntityIdAndStatus(
                                PendingIndexType.PROJECT, projectId, PendingIndexStatus.PENDING))
                .isFalse();
        assertThat(pendingIndexRepository.findByStatus(PendingIndexStatus.DONE))
                .anyMatch(entry -> entry.getEntityId().equals(projectId));

        ProjectDocument document = awaitIndexed(projectId);
        assertThat(document.getRequiredSkills()).containsExactlyInAnyOrder("Java", "Spring Boot");

        elasticsearchOperations.indexOps(ProjectDocument.class).refresh();
        assertThat(projectSearchService.searchProjects(title))
                .extracting(ProjectDocument::getId)
                .contains(projectId);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String uniqueSuffix() {
        return String.valueOf(System.nanoTime() & Long.MAX_VALUE);
    }

    private UserEntity saveOwner() {
        UserEntity owner = new UserEntity();
        owner.setEmail("indexing-owner-" + System.nanoTime() + "@std.iyte.edu.tr");
        owner.setPassword("test-password");
        owner.setFirstName("Index");
        owner.setLastName("Owner");
        return userRepository.save(owner);
    }

    private ProjectEntity buildProject(String id, String title, UserEntity owner) {
        ProjectEntity project = new ProjectEntity();
        project.setId(id);
        project.setTitle(title);
        project.setDescription("Project used to verify Elasticsearch indexing of required skills.");
        project.setSummary("Indexing verification project summary");
        project.setStatus(ProjectStatus.DRAFT);
        project.setOwner(owner);
        project.setApplications(List.of());
        project.setMaxTeamSize(5);
        project.setRequiredSkills(List.of("Java", "Spring Boot"));
        project.setCategory("Backend");
        return project;
    }

    private ProjectCreatedEvent createdEvent(String projectId, String title, UserEntity owner) {
        return new ProjectCreatedEvent(
                projectId,
                title,
                owner.getId(),
                owner.getEmail(),
                owner.getFirstName() + " " + owner.getLastName(),
                LocalDateTime.now());
    }

    /**
     * Saves the project and publishes the created event in the same transaction, so the {@code
     * AFTER_COMMIT} listener fires on commit exactly as it does for a real project creation.
     */
    private void persistProjectAndPublishCreatedEvent(ProjectEntity project, UserEntity owner) {
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(
                        status -> {
                            projectRepository.save(project);
                            eventPublisher.publishEvent(
                                    createdEvent(project.getId(), project.getTitle(), owner));
                        });
    }

    private ProjectDocument awaitIndexed(String projectId) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < deadline) {
            elasticsearchOperations.indexOps(ProjectDocument.class).refresh();
            var found = projectSearchRepository.findById(projectId);
            if (found.isPresent()) {
                return found.get();
            }
            Thread.sleep(250);
        }
        throw new AssertionError(
                "Project " + projectId + " was not indexed into Elasticsearch within 30s");
    }

    private void awaitPending(String projectId) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < deadline) {
            if (pendingIndexRepository.existsByEntityTypeAndEntityIdAndStatus(
                    PendingIndexType.PROJECT, projectId, PendingIndexStatus.PENDING)) {
                return;
            }
            Thread.sleep(250);
        }
        throw new AssertionError(
                "No PENDING pending_index entry for project " + projectId + " within 30s");
    }
}
