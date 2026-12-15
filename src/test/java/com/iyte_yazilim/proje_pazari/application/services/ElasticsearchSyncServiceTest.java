package com.iyte_yazilim.proje_pazari.application.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectSearchRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.UserSearchRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.mappers.ProjectDocumentMapper;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectDocument;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserDocument;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

class ElasticsearchSyncServiceTest {

    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final ProjectSearchRepository projectSearchRepository =
            mock(ProjectSearchRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserSearchRepository userSearchRepository = mock(UserSearchRepository.class);
    private final ProjectDocumentMapper mapper = mock(ProjectDocumentMapper.class);
    private final ElasticsearchOperations operations = mock(ElasticsearchOperations.class);
    private final PlatformTransactionManager transactionManager =
            mock(PlatformTransactionManager.class);

    private ElasticsearchSyncService service;

    @BeforeEach
    void setUp() {
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        service =
                new ElasticsearchSyncService(
                        projectRepository,
                        projectSearchRepository,
                        userRepository,
                        userSearchRepository,
                        mapper,
                        operations,
                        transactionManager);
    }

    @Test
    void reindexAllProjects_mapsEveryPageInsideATransaction() {
        ProjectEntity first = new ProjectEntity();
        ProjectEntity second = new ProjectEntity();
        ProjectDocument firstDoc = new ProjectDocument();
        ProjectDocument secondDoc = new ProjectDocument();
        when(mapper.toDocument(first)).thenReturn(firstDoc);
        when(mapper.toDocument(second)).thenReturn(secondDoc);
        when(projectRepository.findAll(PageRequest.of(0, 100)))
                .thenReturn(new PageImpl<>(List.of(first), PageRequest.of(0, 100), 101));
        when(projectRepository.findAll(PageRequest.of(1, 100)))
                .thenReturn(new PageImpl<>(List.of(second), PageRequest.of(1, 100), 101));

        service.reindexAllProjects();

        InOrder order = inOrder(projectSearchRepository);
        order.verify(projectSearchRepository).deleteAll();
        order.verify(projectSearchRepository).saveAll(List.of(firstDoc));
        order.verify(projectSearchRepository).saveAll(List.of(secondDoc));
        verify(transactionManager, times(2)).commit(any());
    }

    @Test
    void reindexAllUsers_copiesUserFields() {
        UserEntity user = new UserEntity();
        user.setId("u1");
        user.setFirstName("Ada");
        user.setLastName("Lovelace");
        when(userRepository.findAll(PageRequest.of(0, 100)))
                .thenReturn(new PageImpl<>(List.of(user), PageRequest.of(0, 100), 1));

        service.reindexAllUsers();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<UserDocument>> saved = ArgumentCaptor.forClass(List.class);
        verify(userSearchRepository).saveAll(saved.capture());
        assertThat(saved.getValue())
                .singleElement()
                .extracting(UserDocument::getId)
                .isEqualTo("u1");
        verify(transactionManager).commit(any());
    }

    @Test
    void indexProject_savesMappedDocument() {
        ProjectEntity project = new ProjectEntity();
        ProjectDocument document = new ProjectDocument();
        when(projectRepository.findByIdForIndexing("p1")).thenReturn(Optional.of(project));
        when(mapper.toDocument(project)).thenReturn(document);

        service.indexProject("p1");

        verify(projectSearchRepository).save(document);
    }

    @Test
    void deleteAllIndexes_deletesOnlyExistingIndexes() {
        IndexOperations projectOps = mock(IndexOperations.class);
        IndexOperations userOps = mock(IndexOperations.class);
        when(operations.indexOps(ProjectDocument.class)).thenReturn(projectOps);
        when(operations.indexOps(UserDocument.class)).thenReturn(userOps);
        when(projectOps.exists()).thenReturn(true);
        when(userOps.exists()).thenReturn(false);

        service.deleteAllIndexes();

        verify(projectOps).delete();
        verify(userOps, never()).delete();
    }
}
