package com.iyte_yazilim.proje_pazari.presentation.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.iyte_yazilim.proje_pazari.TestRateLimitConfig;
import com.iyte_yazilim.proje_pazari.TestRedisConfig;
import com.iyte_yazilim.proje_pazari.domain.interfaces.TokenBlacklistService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestRedisConfig.class, TestRateLimitConfig.class})
@ActiveProfiles("test")
@TestPropertySource(
        properties = {
            "spring.data.elasticsearch.enabled=false",
            "spring.data.elasticsearch.repositories.enabled=false",
            "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.data.elasticsearch.ElasticsearchDataAutoConfiguration,org.springframework.boot.autoconfigure.data.elasticsearch.ElasticsearchRepositoriesAutoConfiguration,org.springframework.boot.autoconfigure.elasticsearch.ElasticsearchRestClientAutoConfiguration",
            "app.cors.allowed-origins=https://projepazari.site",
            "management.health.redis.enabled=false",
            "management.health.elasticsearch.enabled=false"
        })
class SecurityConfigIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private StringRedisTemplate stringRedisTemplate;

    @MockitoBean private TokenBlacklistService tokenBlacklistService;

    @MockitoBean private JavaMailSender javaMailSender;

    @Test
    @DisplayName("GET /actuator/prometheus without authentication is forbidden")
    void actuatorPrometheus_anonymous_isForbidden() throws Exception {
        mockMvc.perform(get("/actuator/prometheus")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /actuator/health without authentication returns 200")
    void actuatorHealth_anonymous_isOk() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("GET avatar file without authentication passes the security layer")
    void avatarFile_anonymous_isNotForbidden() throws Exception {
        // 404 (no such object in local test storage) proves the request reached the
        // controller instead of being stopped by the security filter chain.
        mockMvc.perform(get("/api/v1/files/proje-pazari-avatars/users/user-1/avatar-01TEST.png"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET non-avatar file without authentication is forbidden")
    void nonAvatarFile_anonymous_isForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/files/proje-pazari-files/documents/x.pdf"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CORS preflight from http://localhost:3000 is rejected when not allowed")
    void corsPreflight_localhostOrigin_isRejected() throws Exception {
        mockMvc.perform(
                        options("/api/v1/health")
                                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                                .header(
                                        HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                        "Authorization"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    @DisplayName("CORS preflight from the allowed origin is accepted")
    void corsPreflight_allowedOrigin_isAccepted() throws Exception {
        mockMvc.perform(
                        options("/api/v1/health")
                                .header(HttpHeaders.ORIGIN, "https://projepazari.site")
                                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                                .header(
                                        HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                                        "Authorization"))
                .andExpect(status().isOk())
                .andExpect(
                        header().string(
                                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                                        "https://projepazari.site"));
    }
}
