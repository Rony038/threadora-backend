package com.bd.threadora.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

@Service
public class FileStorageService {

    // configured in application.yml as: app.upload-dir: uploads/products
    @Value("${app.upload-dir:uploads/products}")
    private String uploadDir;

    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp");
    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5MB

    /**
     * Stores an uploaded file on disk and returns a relative URL path
     * (e.g. "/uploads/products/3f2e1a-shirt.jpg") to save in the DB.
     */
    public String storeProductImage(MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded file is empty");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File too large, max allowed is 5MB");
        }

        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "image"
        );
        String extension = getExtension(originalFilename);

        if (!ALLOWED_EXTENSIONS.contains(extension.toLowerCase())) {
            throw new IllegalArgumentException(
                    "Only image files allowed: " + String.join(", ", ALLOWED_EXTENSIONS));
        }

        try {
            Path uploadPath = Paths.get(uploadDir);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String newFilename = UUID.randomUUID() + "." + extension;
            Path targetPath = uploadPath.resolve(newFilename);

            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            // this matches the static resource mapping configured in WebConfig
            return "/uploads/products/" + newFilename;

        } catch (IOException ex) {
            throw new RuntimeException("Failed to store image: " + ex.getMessage(), ex);
        }
    }

    public void deleteProductImage(String imageUrl) {
        if (imageUrl == null || !imageUrl.startsWith("/uploads/products/")) {
            return; // ignore external/unrelated URLs
        }
        String filename = imageUrl.substring("/uploads/products/".length());
        try {
            Files.deleteIfExists(Paths.get(uploadDir).resolve(filename));
        } catch (IOException ex) {
            // log and continue - a failed cleanup shouldn't block the main operation
            System.err.println("Could not delete image file: " + filename);
        }
    }

    private String getExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex == -1 || dotIndex == filename.length() - 1) {
            throw new IllegalArgumentException("File must have a valid extension");
        }
        return filename.substring(dotIndex + 1);
    }
}
