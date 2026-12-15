package com.iyte_yazilim.proje_pazari.application.queries.adminListProjects;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.PagedResponse;
import com.iyte_yazilim.proje_pazari.application.dtos.ProjectAdminDTO;
import com.iyte_yazilim.proje_pazari.domain.enums.ProjectStatus;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectRepository;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectApplicationEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.ProjectEntity;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.models.UserEntity;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class AdminListProjectsHandlerTest {

    @Mock private ProjectRepository projectRepository;

    @InjectMocks private AdminListProjectsHandler handler;

    @Test
    @DisplayName("Should pass filters and pagination to repository and map admin DTO fields")
    void shouldPassFiltersAndMapAdminDto() {
        LocalDateTime deadline = LocalDateTime.of(2026, 6, 1, 12, 0);
        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 2, 8, 0);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 1, 3, 8, 0);

        UserEntity owner = new UserEntity();
        owner.setId("owner-1");
        owner.setFirstName("Jane");
        owner.setLastName("Doe");
        owner.setEmail("jane@example.com");

        ProjectEntity entity = new ProjectEntity();
        entity.setId("project-1");
        entity.setTitle("Title");
        entity.setDescription("Description");
        entity.setSummary("Summary");
        entity.setStatus(ProjectStatus.OPEN);
        entity.setOwner(owner);
        entity.setApplications(
                List.of(new ProjectApplicationEntity(), new ProjectApplicationEntity()));
        entity.setMaxTeamSize(5);
        entity.setCurrentTeamSize(2);
        entity.setRequiredSkills(List.of("Java", "Spring"));
        entity.setCategory("AI");
        entity.setDeadline(deadline);
        entity.setFeatured(true);
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(updatedAt);

        Page<ProjectEntity> page = new PageImpl<>(List.of(entity), PageRequest.of(2, 10), 21L);
        when(projectRepository.findWithFilters(
                        eq(ProjectStatus.OPEN), eq("owner-1"), eq("java"), any(Pageable.class)))
                .thenReturn(page);

        AdminListProjectsQuery query =
                new AdminListProjectsQuery(2, 10, ProjectStatus.OPEN, "owner-1", "java");
        ApiResponse<PagedResponse<ProjectAdminDTO>> response = handler.handle(query);

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Projects retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(1, response.getData().getContent().size());
        assertEquals(2, response.getData().getPage());
        assertEquals(10, response.getData().getSize());
        assertEquals(21L, response.getData().getTotalElements());
        assertEquals(3, response.getData().getTotalPages());

        ProjectAdminDTO dto = response.getData().getContent().get(0);
        assertEquals("project-1", dto.projectId());
        assertEquals("Title", dto.title());
        assertEquals("Description", dto.description());
        assertEquals("Summary", dto.summary());
        assertEquals(ProjectStatus.OPEN, dto.status());
        assertEquals("owner-1", dto.ownerId());
        assertEquals("Jane Doe", dto.ownerName());
        assertEquals("jane@example.com", dto.ownerEmail());
        assertEquals(5, dto.maxTeamSize());
        assertEquals(2, dto.currentTeamSize());
        assertEquals(List.of("Java", "Spring"), dto.requiredSkills());
        assertEquals("AI", dto.category());
        assertEquals(deadline, dto.deadline());
        assertTrue(dto.featured());
        assertEquals(2, dto.applicationCount());
        assertEquals(createdAt, dto.createdAt());
        assertEquals(updatedAt, dto.updatedAt());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(projectRepository)
                .findWithFilters(
                        eq(ProjectStatus.OPEN), eq("owner-1"), eq("java"), captor.capture());
        assertEquals(2, captor.getValue().getPageNumber());
        assertEquals(10, captor.getValue().getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                captor.getValue().getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    @DisplayName("Should map null owner and null applications to nulls and zero count")
    void shouldMapNullOwnerAndApplications() {
        ProjectEntity entity = new ProjectEntity();
        entity.setId("project-2");
        entity.setTitle("Orphan");
        entity.setStatus(ProjectStatus.DRAFT);
        entity.setOwner(null);
        entity.setApplications(null);
        entity.setFeatured(false);

        Page<ProjectEntity> page = new PageImpl<>(List.of(entity), PageRequest.of(0, 20), 1L);
        when(projectRepository.findWithFilters(any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        ApiResponse<PagedResponse<ProjectAdminDTO>> response =
                handler.handle(new AdminListProjectsQuery(0, 20, null, null, null));

        assertEquals(1, response.getData().getContent().size());
        ProjectAdminDTO dto = response.getData().getContent().get(0);
        assertEquals("project-2", dto.projectId());
        assertNull(dto.ownerId());
        assertNull(dto.ownerName());
        assertNull(dto.ownerEmail());
        assertEquals(0, dto.applicationCount());
        assertFalse(dto.featured());
    }

    @Test
    @DisplayName("Should return empty page when no projects match")
    void shouldReturnEmptyPageWhenNoProjects() {
        Page<ProjectEntity> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0L);
        when(projectRepository.findWithFilters(any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        ApiResponse<PagedResponse<ProjectAdminDTO>> response =
                handler.handle(
                        new AdminListProjectsQuery(0, 20, ProjectStatus.CANCELLED, null, null));

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertTrue(response.getData().getContent().isEmpty());
        assertEquals(0L, response.getData().getTotalElements());
        assertEquals(0, response.getData().getTotalPages());
        verify(projectRepository)
                .findWithFilters(eq(ProjectStatus.CANCELLED), any(), any(), any(Pageable.class));
    }
}
