package com.iyte_yazilim.proje_pazari.application.services;

import com.iyte_yazilim.proje_pazari.domain.exceptions.ProjectNotFoundException;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectSearchRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserSearchRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.mappers.ProjectDocumentMapper;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectDocument;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserDocument;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.utils.NameUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(
        name = "spring.data.elasticsearch.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ElasticsearchSyncService {

    private final ProjectRepository projectRepository;
    private final ProjectSearchRepository projectSearchRepository;
    private final UserRepository userRepository;
    private final UserSearchRepository userSearchRepository;
    private final ProjectDocumentMapper mapper;
    private final ElasticsearchOperations elasticsearchOperations;
    private final TransactionTemplate transactionTemplate;

    public ElasticsearchSyncService(
            ProjectRepository projectRepository,
            ProjectSearchRepository projectSearchRepository,
            UserRepository userRepository,
            UserSearchRepository userSearchRepository,
            ProjectDocumentMapper mapper,
            ElasticsearchOperations elasticsearchOperations,
            PlatformTransactionManager transactionManager) {
        this.projectRepository = projectRepository;
        this.projectSearchRepository = projectSearchRepository;
        this.userRepository = userRepository;
        this.userSearchRepository = userSearchRepository;
        this.mapper = mapper;
        this.elasticsearchOperations = elasticsearchOperations;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setReadOnly(true);
    }

    /**
     * Indexes a project, mapping the entity to a document inside a read-only transaction.
     *
     * <p>The mapper touches lazy collections ({@code requiredSkills}, and {@code applications} when
     * not fetched), so this must run with an open session; previously the mapping happened on a
     * detached entity and new projects failed with LazyInitializationException. All callers ({@code
     * ElasticsearchEventListener}, {@code PendingIndexRetryService}) go through the Spring proxy,
     * so the transaction applies. {@code requiredSkills} is deliberately not JOIN FETCHed in {@code
     * findByIdForIndexing}: {@code applications} and {@code requiredSkills} are both List bags, and
     * fetching both would throw MultipleBagFetchException — the collection loads lazily here
     * instead.
     */
    @Transactional(readOnly = true)
    public void indexProject(String projectId) {
        ProjectEntity project =
                projectRepository
                        .findByIdForIndexing(projectId)
                        .orElseThrow(() -> new ProjectNotFoundException(projectId));

        ProjectDocument document = mapper.toDocument(project);
        projectSearchRepository.save(document);
    }

    @Transactional(readOnly = true)
    public void indexUser(String userId) {
        UserEntity user =
                userRepository
                        .findById(userId)
                        .orElseThrow(
                                () ->
                                        new RuntimeException(
                                                "User not found for indexing: " + userId));

        UserDocument document = toUserDocument(user);
        userSearchRepository.save(document);
    }

    public void deleteProjectIndex(String projectId) {
        projectSearchRepository.deleteById(projectId);
    }

    public void deleteUserIndex(String userId) {
        userSearchRepository.deleteById(userId);
    }

    @Async
    public void reindexAllProjects() {
        projectSearchRepository.deleteAll();

        int batchSize = 100;
        Page<ProjectDocument> page;
        int pageNumber = 0;

        do {
            int currentPage = pageNumber;
            // Map inside a read-only transaction: the mapper touches lazy collections.
            // indexProject()
            // is not reused because a self-call would bypass its @Transactional proxy.
            page =
                    transactionTemplate.execute(
                            status ->
                                    projectRepository
                                            .findAll(PageRequest.of(currentPage, batchSize))
                                            .map(mapper::toDocument));
            projectSearchRepository.saveAll(page.getContent());
            pageNumber++;
        } while (page.hasNext());
    }

    @Async
    public void reindexAllUsers() {
        userSearchRepository.deleteAll();

        int batchSize = 100;
        Page<UserDocument> page;
        int pageNumber = 0;

        do {
            int currentPage = pageNumber;
            // Same per-page transaction as reindexAllProjects().
            page =
                    transactionTemplate.execute(
                            status ->
                                    userRepository
                                            .findAll(PageRequest.of(currentPage, batchSize))
                                            .map(this::toUserDocument));
            userSearchRepository.saveAll(page.getContent());
            pageNumber++;
        } while (page.hasNext());
    }

    @Async
    public void deleteAllIndexes() {
        IndexOperations projectIndexOps = elasticsearchOperations.indexOps(ProjectDocument.class);
        if (projectIndexOps.exists()) {
            projectIndexOps.delete();
        }

        IndexOperations userIndexOps = elasticsearchOperations.indexOps(UserDocument.class);
        if (userIndexOps.exists()) {
            userIndexOps.delete();
        }
    }

    private UserDocument toUserDocument(UserEntity entity) {
        UserDocument document = new UserDocument();
        document.setId(entity.getId());
        document.setFirstName(entity.getFirstName());
        document.setLastName(entity.getLastName());
        document.setFullName(NameUtils.buildFullName(entity.getFirstName(), entity.getLastName()));
        document.setEmail(entity.getEmail());
        document.setDescription(entity.getDescription());
        document.setJoinedAt(entity.getCreatedAt());
        return document;
    }
}
