package com.loancore360.m22.service;

import com.loancore360.m22.exception.FileStorageException;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.service.impl.FileStorageServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.nio.file.*;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileStorageServiceImpl Unit Tests")
class FileStorageServiceImplTest {

    @TempDir
    Path tempDir;

    private FileStorageServiceImpl fileStorageService;

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageServiceImpl();
        ReflectionTestUtils.setField(fileStorageService, "uploadDir", tempDir.toString());
    }

    @Test
    @DisplayName("store() should save file to uploadDir/{applicationId}/ and return file URI")
    void store_success() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "aadhaar.pdf", "application/pdf", "pdf content".getBytes());

        String uri = fileStorageService.store(file, 10L);

        assertThat(uri).isNotNull();
        assertThat(uri).contains("10");
        assertThat(uri).endsWith(".pdf");
        assertThat(Path.of(uri)).exists();
    }

    @Test
    @DisplayName("store() should generate unique UUID filename, not use original name")
    void store_usesUUIDNotOriginalName() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "aadhaar.pdf", "application/pdf", "content".getBytes());

        String uri = fileStorageService.store(file, 10L);

        // UUID format: 8-4-4-4-12 hex chars
        String filename = Path.of(uri).getFileName().toString();
        String nameWithoutExt = filename.replace(".pdf", "");
        assertThat(nameWithoutExt).matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    @Test
    @DisplayName("store() should create directory for applicationId if it does not exist")
    void store_createsDirectory() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "doc.pdf", "application/pdf", "content".getBytes());

        fileStorageService.store(file, 999L);

        Path appDir = tempDir.resolve("999");
        assertThat(appDir).isDirectory();
    }

    @Test
    @DisplayName("store() should preserve file extension")
    void store_preservesExtension() {
        MockMultipartFile pngFile = new MockMultipartFile(
                "file", "photo.png", "image/png", "image-bytes".getBytes());

        String uri = fileStorageService.store(pngFile, 10L);

        assertThat(uri).endsWith(".png");
    }

    @Test
    @DisplayName("loadAsResource() should return readable Resource for existing file")
    void loadAsResource_existingFile() throws IOException {
        Path dir = tempDir.resolve("10");
        Files.createDirectories(dir);
        Path file = dir.resolve("test.pdf");
        Files.write(file, "content".getBytes());

        Resource resource = fileStorageService.loadAsResource(file.toString());

        assertThat(resource.exists()).isTrue();
        assertThat(resource.isReadable()).isTrue();
    }

    @Test
    @DisplayName("loadAsResource() should throw ResourceNotFoundException for non-existent file")
    void loadAsResource_notExisting() {
        String nonExistentPath = tempDir.resolve("nonexistent.pdf").toString();

        assertThatThrownBy(() -> fileStorageService.loadAsResource(nonExistentPath))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not found");
    }

    @Test
    @DisplayName("delete() should remove file from filesystem")
    void delete_success() throws IOException {
        Path dir = tempDir.resolve("10");
        Files.createDirectories(dir);
        Path file = dir.resolve("to-delete.pdf");
        Files.write(file, "content".getBytes());

        fileStorageService.delete(file.toString());

        assertThat(file).doesNotExist();
    }

    @Test
    @DisplayName("delete() should not throw if file does not exist (idempotent)")
    void delete_nonExistingFile_noException() {
        String nonExistentPath = tempDir.resolve("ghost.pdf").toString();

        assertThatCode(() -> fileStorageService.delete(nonExistentPath))
                .doesNotThrowAnyException();
    }
}
