package com.loancore360.m22.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {
    String store(MultipartFile file, Long applicationId);
    Resource loadAsResource(String fileUri);
    void delete(String fileUri);
}
