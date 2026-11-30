package com.smartcampusopshub.server.ticket.service;

import com.smartcampusopshub.server.common.exception.BadRequestException;
import com.smartcampusopshub.server.common.exception.FileStorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.regex.Pattern;

@Slf4j
@Service
public class FileStorageService {

    private static final Pattern SAFE_EXTENSION_PATTERN = Pattern.compile("^\\.[A-Za-z0-9]{1,20}$");

    private final Path fileStorageLocation;

    public FileStorageService(@Value("${app.file.upload-dir}") String uploadDir) {
        this.fileStorageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.fileStorageLocation);
        } catch (IOException e) {
            throw new FileStorageException("Could not create upload directory", e);
        }
    }

    public String sanitizeOriginalFileName(String rawFileName) {
        if (!StringUtils.hasText(rawFileName)) {
            return "file";
        }
        String normalized = rawFileName.replace('\\', '/');
        if (normalized.contains("..")) {
            throw new BadRequestException("Invalid file name: " + rawFileName);
        }
        int lastSlash = normalized.lastIndexOf('/');
        String baseName = lastSlash >= 0 ? normalized.substring(lastSlash + 1) : normalized;
        baseName = baseName.replaceAll("[\\r\\n\\x00]", "").trim();
        if (!StringUtils.hasText(baseName) || ".".equals(baseName) || "..".equals(baseName)) {
            return "file";
        }
        return baseName.length() > 255 ? baseName.substring(0, 255) : baseName;
    }

    public String storeFile(MultipartFile file, UUID ticketId) {
        String baseName = sanitizeOriginalFileName(file.getOriginalFilename());

        String extension = "";
        int dotIndex = baseName.lastIndexOf('.');
        if (dotIndex > 0 && dotIndex < baseName.length() - 1) {
            String candidate = baseName.substring(dotIndex);
            if (SAFE_EXTENSION_PATTERN.matcher(candidate).matches()) {
                extension = candidate;
            }
        }

        String storedFileName = UUID.randomUUID() + extension;
        Path ticketDir = this.fileStorageLocation.resolve(ticketId.toString()).normalize();
        if (!ticketDir.startsWith(this.fileStorageLocation)) {
            throw new FileStorageException("Invalid ticket storage directory");
        }

        Path targetLocation = ticketDir.resolve(storedFileName).normalize();
        if (!targetLocation.startsWith(ticketDir)) {
            throw new FileStorageException("Cannot store file outside ticket directory");
        }

        try {
            Files.createDirectories(ticketDir);
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
            log.info("Stored file {} for ticket {}", storedFileName, ticketId);
            return targetLocation.toString();
        } catch (IOException e) {
            throw new FileStorageException("Could not store file: " + baseName, e);
        }
    }

    public Resource loadFileAsResource(String filePath) {
        try {
            Path path = resolveConfinedPath(filePath);
            Resource resource = new UrlResource(path.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            } else {
                throw new FileStorageException("File not found: " + filePath);
            }
        } catch (MalformedURLException e) {
            throw new FileStorageException("File not found: " + filePath, e);
        }
    }

    public void deleteFile(String filePath) {
        try {
            Path path = resolveConfinedPath(filePath);
            Files.deleteIfExists(path);
            log.info("Deleted file: {}", filePath);
        } catch (IOException | FileStorageException e) {
            log.error("Could not delete file: {}", filePath, e);
        }
    }

    private Path resolveConfinedPath(String filePath) {
        if (!StringUtils.hasText(filePath)) {
            throw new FileStorageException("File path must not be empty");
        }
        Path path = Paths.get(filePath).toAbsolutePath().normalize();
        if (!path.startsWith(this.fileStorageLocation)) {
            throw new FileStorageException("Access to path outside storage directory is not allowed");
        }
        return path;
    }
}
