package com.iyte_yazilim.proje_pazari.application.queries.adminListApplications;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.iyte_yazilim.proje_pazari.application.common.ApiResponse;
import com.iyte_yazilim.proje_pazari.application.common.ResponseCode;
import com.iyte_yazilim.proje_pazari.application.dtos.ApplicationAdminDTO;
import com.iyte_yazilim.proje_pazari.application.dtos.PagedResponse;
import com.iyte_yazilim.proje_pazari.domain.enums.ApplicationStatus;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.ProjectApplicationRepository;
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
class AdminListApplicationsHandlerTest {

    @Mock private ProjectApplicationRepository applicationRepository;

    @InjectMocks private AdminListApplicationsHandler handler;

    @Test
    @DisplayName("Should pass filters and pagination to repository and map admin DTO fields")
    void shouldPassFiltersAndMapAdminDto() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 2, 1, 9, 0);
        LocalDateTime updatedAt = LocalDateTime.of(2026, 2, 2, 9, 0);

        ProjectEntity project = new ProjectEntity();
        project.setId("project-1");
        project.setTitle("Proj");

        UserEntity user = new UserEntity();
        user.setId("user-1");
        user.setFirstName("Can");
        user.setLastName("Kaya");
        user.setEmail("can@example.com");

        ProjectApplicationEntity entity = new ProjectApplicationEntity();
        entity.setId("app-1");
        entity.setProject(project);
        entity.setUser(user);
        entity.setStatus(ApplicationStatus.APPROVED);
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(updatedAt);

        Page<ProjectApplicationEntity> page =
                new PageImpl<>(List.of(entity), PageRequest.of(1, 15), 16L);
        when(applicationRepository.findWithFilters(
                        eq(ApplicationStatus.APPROVED),
                        eq("project-1"),
                        eq("user-1"),
                        any(Pageable.class)))
                .thenReturn(page);

        AdminListApplicationsQuery query =
                new AdminListApplicationsQuery(
                        1, 15, ApplicationStatus.APPROVED, "project-1", "user-1");
        ApiResponse<PagedResponse<ApplicationAdminDTO>> response = handler.handle(query);

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertEquals("Applications retrieved successfully", response.getMessage());
        assertNotNull(response.getData());
        assertEquals(1, response.getData().getContent().size());
        assertEquals(1, response.getData().getPage());
        assertEquals(15, response.getData().getSize());
        assertEquals(16L, response.getData().getTotalElements());
        assertEquals(2, response.getData().getTotalPages());

        ApplicationAdminDTO dto = response.getData().getContent().get(0);
        assertEquals("app-1", dto.applicationId());
        assertEquals("project-1", dto.projectId());
        assertEquals("Proj", dto.projectTitle());
        assertEquals("user-1", dto.applicantId());
        assertEquals("Can Kaya", dto.applicantName());
        assertEquals("can@example.com", dto.applicantEmail());
        assertEquals(ApplicationStatus.APPROVED, dto.status());
        assertEquals(createdAt, dto.createdAt());
        assertEquals(updatedAt, dto.updatedAt());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(applicationRepository)
                .findWithFilters(
                        eq(ApplicationStatus.APPROVED),
                        eq("project-1"),
                        eq("user-1"),
                        captor.capture());
        assertEquals(1, captor.getValue().getPageNumber());
        assertEquals(15, captor.getValue().getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                captor.getValue().getSort().getOrderFor("createdAt").getDirection());
    }

    @Test
    @DisplayName("Should map null project and null user to null DTO fields")
    void shouldMapNullProjectAndUser() {
        ProjectApplicationEntity entity = new ProjectApplicationEntity();
        entity.setId("app-2");
        entity.setProject(null);
        entity.setUser(null);
        entity.setStatus(ApplicationStatus.PENDING);

        Page<ProjectApplicationEntity> page =
                new PageImpl<>(List.of(entity), PageRequest.of(0, 20), 1L);
        when(applicationRepository.findWithFilters(any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        ApiResponse<PagedResponse<ApplicationAdminDTO>> response =
                handler.handle(new AdminListApplicationsQuery(0, 20, null, null, null));

        assertEquals(1, response.getData().getContent().size());
        ApplicationAdminDTO dto = response.getData().getContent().get(0);
        assertEquals("app-2", dto.applicationId());
        assertNull(dto.projectId());
        assertNull(dto.projectTitle());
        assertNull(dto.applicantId());
        assertNull(dto.applicantName());
        assertNull(dto.applicantEmail());
        assertEquals(ApplicationStatus.PENDING, dto.status());
    }

    @Test
    @DisplayName("Should return empty page when no applications match")
    void shouldReturnEmptyPageWhenNoApplications() {
        Page<ProjectApplicationEntity> page = new PageImpl<>(List.of(), PageRequest.of(0, 20), 0L);
        when(applicationRepository.findWithFilters(any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        ApiResponse<PagedResponse<ApplicationAdminDTO>> response =
                handler.handle(
                        new AdminListApplicationsQuery(
                                0, 20, ApplicationStatus.REJECTED, "project-x", null));

        assertEquals(ResponseCode.SUCCESS, response.getCode());
        assertNotNull(response.getData());
        assertTrue(response.getData().getContent().isEmpty());
        assertEquals(0L, response.getData().getTotalElements());
        assertEquals(0, response.getData().getTotalPages());
        verify(applicationRepository)
                .findWithFilters(
                        eq(ApplicationStatus.REJECTED),
                        eq("project-x"),
                        any(),
                        any(Pageable.class));
    }
}
