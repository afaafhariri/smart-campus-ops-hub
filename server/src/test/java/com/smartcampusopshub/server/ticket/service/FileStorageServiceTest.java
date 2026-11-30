package com.smartcampusopshub.server.ticket.service;

import com.smartcampusopshub.server.common.exception.BadRequestException;
import com.smartcampusopshub.server.common.exception.FileStorageException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storesAndLoadsFileWhenOriginalNameContainsDirectoryWithDot() {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "folder.v1/sub/report.pdf",
                "application/pdf",
                "hello".getBytes(StandardCharsets.UTF_8));

        UUID ticketId = UUID.randomUUID();
        String storedPath = storage.storeFile(file, ticketId);

        assertThat(Path.of(storedPath)).startsWith(tempDir.resolve(ticketId.toString()));
        assertThat(storedPath).endsWith(".pdf");

        Resource loaded = storage.loadFileAsResource(storedPath);
        assertThat(loaded.exists()).isTrue();
        assertThat(storage.sanitizeOriginalFileName("folder.v1/sub/report.pdf")).isEqualTo("report.pdf");
    }

    @Test
    void rejectsPathTraversalInFileNameAndLoadOutsideStorageRoot() throws Exception {
        FileStorageService storage = new FileStorageService(tempDir.resolve("uploads").toString());
        MockMultipartFile traversal = new MockMultipartFile(
                "file", "../evil.txt", "text/plain", "x".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> storage.storeFile(traversal, UUID.randomUUID()))
                .isInstanceOf(BadRequestException.class);

        Path outsideFile = tempDir.resolve("secret.txt");
        Files.writeString(outsideFile, "secret");

        assertThatThrownBy(() -> storage.loadFileAsResource(outsideFile.toString()))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining("outside storage directory");
    }

    @Test
    void fallsBackSafelyOnNullOrBlankFilename() {
        FileStorageService storage = new FileStorageService(tempDir.toString());
        assertThat(storage.sanitizeOriginalFileName(null)).isEqualTo("file");
        assertThat(storage.sanitizeOriginalFileName("   ")).isEqualTo("file");
    }
}
