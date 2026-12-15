package com.iyte_yazilim.proje_pazari.presentation.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.iyte_yazilim.proje_pazari.IntegrationTestBase;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Writes the OpenAPI document to {@code build/openapi.json}. CI uploads it as an artifact; the
 * frontend generates its TypeScript types from it (see the frontend's {@code
 * lib/api/openapi.json}).
 */
class OpenApiExportTest extends IntegrationTestBase {

    @Test
    void exportsOpenApiDocument() throws Exception {
        String json =
                mockMvc.perform(get("/v3/api-docs"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8);

        var document = objectMapper.readTree(json);
        assertThat(document.path("paths").has("/api/v1/projects")).isTrue();

        Path output = Path.of("build", "openapi.json");
        Files.createDirectories(output.getParent());
        Files.writeString(
                output,
                objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(document),
                StandardCharsets.UTF_8);
    }
}
