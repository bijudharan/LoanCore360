package com.loancore360.m22.service.impl;

import com.loancore360.m22.exception.FileStorageException;
import com.loancore360.m22.exception.ResourceNotFoundException;
import com.loancore360.m22.service.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.*;
import java.util.UUID;

@Service
@Slf4j
public class FileStorageServiceImpl implements FileStorageService {

    @Value("${file.upload-dir}")
    private String uploadDir;

    @Override
    public String store(MultipartFile file, Long applicationId) {
        String originalName = StringUtils.cleanPath(file.getOriginalFilename() != null ? file.getOriginalFilename() : "file");
        String extension = originalName.contains(".")
                ? originalName.substring(originalName.lastIndexOf('.'))
                : "";
        String storedName = UUID.randomUUID() + extension;

        try {
            Path appDir = Paths.get(uploadDir, String.valueOf(applicationId));
            Files.createDirectories(appDir);
            Path target = appDir.resolve(storedName);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Stored file {} for application {}", storedName, applicationId);
            return appDir.resolve(storedName).toString();
        } catch (IOException ex) {
            throw new FileStorageException("Failed to store file " + originalName, ex);
        }
    }

    @Override
    public Resource loadAsResource(String fileUri) {
        try {
            Path filePath = Paths.get(fileUri);
            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists() && resource.isReadable()) {
                return resource;
            }
            throw new ResourceNotFoundException("File not found or not readable: " + fileUri);
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("Invalid file URI: " + fileUri);
        }
    }

    @Override
    public void delete(String fileUri) {
        try {
            Path filePath = Paths.get(fileUri);
            Files.deleteIfExists(filePath);
            log.info("Deleted file: {}", fileUri);
        } catch (IOException ex) {
            throw new FileStorageException("Failed to delete file: " + fileUri, ex);
        }
    }
}
