package com.iyte_yazilim.proje_pazari.infrastructure.storage;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.iyte_yazilim.proje_pazari.domain.exceptions.FileStorageException;
import com.iyte_yazilim.proje_pazari.domain.models.FileMetadata;
import com.iyte_yazilim.proje_pazari.domain.models.FileUpload;
import com.iyte_yazilim.proje_pazari.infrastructure.metrics.BusinessMetricsService;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * Integration tests for MinioStorageAdapter using Testcontainers. These tests run against a real
 * S3-compatible server (SeaweedFS, as in docker-compose) in a Docker container.
 *
 * <p>These tests require Docker to be available. If Docker is not accessible, tests will be skipped
 * automatically via @Testcontainers(disabledWithoutDocker = true).
 *
 * <p>On some systems (e.g., Docker Desktop on Linux), you may need to configure Testcontainers.
 * See: <a href="https://java.testcontainers.org/supported_docker_environment/">...</a>
 */
@Testcontainers(disabledWithoutDocker = true)
class MinioStorageAdapterIntegrationTest {

    private static final String ACCESS_KEY = "test-admin";
    private static final String SECRET_KEY = "test-admin-secret";
    private static final String APP_ACCESS_KEY = "test-app";
    private static final String APP_SECRET_KEY = "test-app-secret";
    private static final String BUCKET_NAME = "test-bucket";
    private static final int S3_PORT = 8333;

    /**
     * MinIO no longer publishes server images, so production runs SeaweedFS's S3 gateway. The
     * container starts with the same entrypoint as docker-compose, so the identities it generates
     * (admin, bucket-scoped app account, anonymous avatar reads) are tested here as well.
     */
    @Container
    static GenericContainer<?> s3Container =
            new GenericContainer<>(DockerImageName.parse("chrislusf/seaweedfs:4.58"))
                    .withCopyFileToContainer(
                            MountableFile.forHostPath("docker/seaweedfs/entrypoint.sh"),
                            "/sw-entrypoint.sh")
                    .withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint("/bin/sh"))
                    .withCommand("/sw-entrypoint.sh")
                    .withEnv("S3_ADMIN_ACCESS_KEY", ACCESS_KEY)
                    .withEnv("S3_ADMIN_SECRET_KEY", SECRET_KEY)
                    .withEnv("S3_APP_ACCESS_KEY", APP_ACCESS_KEY)
                    .withEnv("S3_APP_SECRET_KEY", APP_SECRET_KEY)
                    .withEnv("S3_FILES_BUCKET", BUCKET_NAME)
                    .withExposedPorts(S3_PORT)
                    .waitingFor(Wait.forHttp("/healthz").forPort(S3_PORT))
                    .withStartupTimeout(java.time.Duration.ofSeconds(120));

    private MinioStorageAdapter adapter;

    @BeforeAll
    static void checkDocker() {
        assumeTrue(
                DockerClientFactory.instance().isDockerAvailable(),
                "Docker is not available, skipping integration tests");
    }

    @BeforeEach
    void setUp() {
        assumeTrue(
                s3Container != null && s3Container.isRunning(), "S3 container should be running");
        String minioUrl = s3Url();

        // Create a real SimpleMeterRegistry for timer metrics
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Timer uploadTimer = registry.timer("minio.upload");

        BusinessMetricsService metricsService = mock(BusinessMetricsService.class);
        when(metricsService.getMinioUploadTimer()).thenReturn(uploadTimer);

        adapter =
                new MinioStorageAdapter(
                        minioUrl, ACCESS_KEY, SECRET_KEY, BUCKET_NAME, metricsService);
    }

    @Test
    void shouldStoreAndRetrieveFile() {
        // Given
        byte[] content = "Hello, MinIO!".getBytes();
        FileUpload file = new FileUpload("test.txt", "text/plain", content, content.length);
        String path = "test/hello.txt";

        // When
        String url = adapter.store(file, path);

        // Then
        assertNotNull(url);
        assertTrue(url.contains(path) || url.contains("hello.txt"));
        assertTrue(adapter.exists(path));
    }

    @Test
    void shouldGeneratePresignedUrl() {
        // Given
        byte[] content = "Test content".getBytes();
        FileUpload file =
                new FileUpload("presigned-test.txt", "text/plain", content, content.length);
        String path = "test/presigned-test.txt";
        adapter.store(file, path);

        // When
        String presignedUrl = adapter.generatePresignedUrl(path, 60);

        // Then
        assertNotNull(presignedUrl);
        assertTrue(presignedUrl.contains("X-Amz") || presignedUrl.contains(path));
    }

    @Test
    void shouldDeleteFile() {
        // Given
        byte[] content = "To be deleted".getBytes();
        FileUpload file = new FileUpload("delete-test.txt", "text/plain", content, content.length);
        String path = "test/delete-test.txt";
        adapter.store(file, path);
        assertTrue(adapter.exists(path));

        // When
        adapter.delete(path);

        // Then
        assertFalse(adapter.exists(path));
    }

    @Test
    void shouldReturnFalseForNonExistentFile() {
        // When
        boolean exists = adapter.exists("nonexistent/file.txt");

        // Then
        assertFalse(exists);
    }

    @Test
    void shouldGetFileMetadata() {
        // Given
        byte[] content = "Metadata test content".getBytes();
        FileUpload file =
                new FileUpload("metadata-test.txt", "text/plain", content, content.length);
        String path = "test/metadata-test.txt";
        adapter.store(file, path);

        // When
        FileMetadata metadata = adapter.getMetadata(path);

        // Then
        assertNotNull(metadata);
        assertEquals(path, metadata.path());
        assertEquals(content.length, metadata.size());
        assertEquals("text/plain", metadata.contentType());
        assertNotNull(metadata.lastModified());
    }

    @Test
    void shouldThrowExceptionForNonExistentFileMetadata() {
        // When/Then
        assertThrows(FileStorageException.class, () -> adapter.getMetadata("nonexistent/file.txt"));
    }

    @Test
    void shouldStoreFileWithDifferentContentTypes() {
        // Given - Image file
        byte[] imageContent = new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47}; // PNG header
        FileUpload imageFile =
                new FileUpload("image.png", "image/png", imageContent, imageContent.length);
        String imagePath = "profiles/user123.png";

        // When
        String imageUrl = adapter.store(imageFile, imagePath);

        // Then
        assertNotNull(imageUrl);
        assertTrue(adapter.exists(imagePath));

        FileMetadata metadata = adapter.getMetadata(imagePath);
        assertEquals("image/png", metadata.contentType());
    }

    @Test
    void shouldHandleNestedPaths() {
        // Given
        byte[] content = "Nested content".getBytes();
        FileUpload file = new FileUpload("deep.txt", "text/plain", content, content.length);
        String path = "level1/level2/level3/deep.txt";

        // When
        String url = adapter.store(file, path);

        // Then
        assertNotNull(url);
        assertTrue(adapter.exists(path));
    }

    private static String s3Url() {
        return "http://" + s3Container.getHost() + ":" + s3Container.getMappedPort(S3_PORT);
    }

    @Test
    void appAccountCanUseItsBucketsButNotOthers() {
        // Buckets are created by the admin (the storage-setup container in docker-compose).
        adapter.store(
                new FileUpload("seed.txt", "text/plain", "seed".getBytes(), 4), "seed/seed.txt");
        MinioStorageAdapter appAdapter =
                new MinioStorageAdapter(s3Url(), APP_ACCESS_KEY, APP_SECRET_KEY, BUCKET_NAME);
        byte[] content = "app".getBytes();

        appAdapter.store(
                new FileUpload("a.txt", "text/plain", content, content.length), "app/a.txt");
        assertTrue(appAdapter.exists("app/a.txt"));

        MinioStorageAdapter otherBucket =
                new MinioStorageAdapter(
                        s3Url(), APP_ACCESS_KEY, APP_SECRET_KEY, "not-an-app-bucket");
        assertThrows(
                FileStorageException.class,
                () ->
                        otherBucket.store(
                                new FileUpload("b.txt", "text/plain", content, content.length),
                                "b.txt"));
    }

    @Test
    void avatarsArePublicButFilesAreNot() throws Exception {
        byte[] content = "avatar".getBytes();
        adapter.store(
                new FileUpload("a.png", "image/png", content, content.length),
                "proje-pazari-avatars/users/u1/avatar-1.png");
        adapter.store(
                new FileUpload("doc.pdf", "application/pdf", content, content.length),
                "private/doc.pdf");

        assertEquals(200, anonymousGet("/proje-pazari-avatars/users/u1/avatar-1.png"));
        assertEquals(403, anonymousGet("/" + BUCKET_NAME + "/private/doc.pdf"));
    }

    private static int anonymousGet(String path) throws Exception {
        var request =
                java.net.http.HttpRequest.newBuilder(java.net.URI.create(s3Url() + path)).build();
        return java.net.http.HttpClient.newHttpClient()
                .send(request, java.net.http.HttpResponse.BodyHandlers.discarding())
                .statusCode();
    }

    private MinioStorageAdapter adapterWithPublicUrl(String publicUrl) {
        return new MinioStorageAdapter(
                s3Url(),
                ACCESS_KEY,
                SECRET_KEY,
                BUCKET_NAME,
                "proje-pazari-avatars",
                "proje-pazari-documents",
                "proje-pazari-backups",
                publicUrl,
                mock(BusinessMetricsService.class));
    }

    @Test
    void presignedUrlsUseThePublicEndpointWhenConfigured() {
        adapter.store(new FileUpload("a.txt", "text/plain", "a".getBytes(), 1), "public/a.txt");

        String url =
                adapterWithPublicUrl("https://files.example.com")
                        .generatePresignedUrl("public/a.txt", 5);

        assertTrue(url.startsWith("https://files.example.com/" + BUCKET_NAME + "/public/a.txt?"));
    }

    @Test
    void presignedUrlSignedForThePublicHostIsAccepted() throws Exception {
        byte[] content = "public bytes".getBytes();
        adapter.store(
                new FileUpload("p.txt", "text/plain", content, content.length), "public/p.txt");
        // Same server, reached through a different host name, as a browser would via the proxy.
        String publicUrl = s3Url().replace(s3Container.getHost(), "127.0.0.1");

        String url = adapterWithPublicUrl(publicUrl).generatePresignedUrl("public/p.txt", 5);

        assertTrue(url.startsWith(publicUrl));
        var response =
                java.net.http.HttpClient.newHttpClient()
                        .send(
                                java.net.http.HttpRequest.newBuilder(java.net.URI.create(url))
                                        .build(),
                                java.net.http.HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals("public bytes", response.body());
    }
}
