package com.iyte_yazilim.proje_pazari.presentation.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.iyte_yazilim.proje_pazari.IntegrationTestBase;
import com.iyte_yazilim.proje_pazari.infrastructure.persistence.FlaggedContentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

class ContentControllerIntegrationTest extends IntegrationTestBase {

    private static final String URL = "/api/v1/content/flags/PROJECT/01HQXV5KXBW9FYMN8CJZSP2R4H";

    @Autowired private FlaggedContentRepository flaggedContentRepository;

    @AfterEach
    void cleanFlags() {
        flaggedContentRepository.deleteAll();
    }

    @Test
    void anonymousUserCannotReportContent() throws Exception {
        mockMvc.perform(
                        post(URL)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"SPAM\"}"))
                .andExpect(status().isForbidden());
        assertThat(flaggedContentRepository.count()).isZero();
    }

    @Test
    void signedInUserReportsContentOncePerItem() throws Exception {
        String token =
                createVerifiedUserAndGetToken(
                        "reporter@std.iyte.edu.tr", "SecurePass123!", "Rita", "Reporter");

        for (int i = 0; i < 2; i++) {
            mockMvc.perform(
                            post(URL)
                                    .header("Authorization", "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"reason\":\"SPAM\"}"))
                    .andExpect(status().isOk());
        }

        assertThat(flaggedContentRepository.findAll())
                .singleElement()
                .satisfies(
                        flag -> {
                            assertThat(flag.getContentType()).isEqualTo("PROJECT");
                            assertThat(flag.getReason()).isEqualTo("SPAM");
                            assertThat(flag.getStatus()).isEqualTo("PENDING");
                        });
    }
}
