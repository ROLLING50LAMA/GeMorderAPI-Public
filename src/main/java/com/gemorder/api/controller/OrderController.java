package com.gemorder.api.controller;

import com.gemorder.api.model.OrderData;
import com.gemorder.api.service.ExtractionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * REST controller exposing health checks and PDF extraction endpoints.
 * Uploaded files are stored under random UUID filenames and deleted immediately
 * after processing to avoid retaining sensitive contract data on disk.
 */
@RestController
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    @Value("${app.upload.temp-dir-name:gem-order-uploads}")
    private String tempDirName;

    @Autowired
    private ExtractionService extractionService;

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("service", "GeM Order Extraction API");
        response.put("version", "1.0.0");
        response.put("timestamp", Instant.now().toString());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/extract")
    public ResponseEntity<?> extractOrder(@RequestParam("pdf") MultipartFile file) {
        if (file.isEmpty()) {
            return errorResponse(HttpStatus.BAD_REQUEST,
                    "No PDF file provided. Please upload a file with parameter name 'pdf'.");
        }

        String contentType = file.getContentType();
        String originalFilename = file.getOriginalFilename();
        boolean validMime = "application/pdf".equalsIgnoreCase(contentType);
        boolean validExt = originalFilename != null && originalFilename.toLowerCase().endsWith(".pdf");

        if (!validMime && !validExt) {
            return errorResponse(HttpStatus.BAD_REQUEST, "Only PDF files are accepted.");
        }

        if (!hasPdfMagicBytes(file)) {
            return errorResponse(HttpStatus.BAD_REQUEST, "Uploaded file does not appear to be a valid PDF.");
        }

        log.info("Processing upload: {} ({} bytes)", originalFilename, file.getSize());

        Path uploadPath = Paths.get(System.getProperty("java.io.tmpdir"), tempDirName);
        try {
            Files.createDirectories(uploadPath);
        } catch (IOException e) {
            log.error("Failed to create temp upload directory: {}", e.getMessage());
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server directory error.");
        }

        String safeName = UUID.randomUUID() + ".pdf";
        Path targetPath = uploadPath.resolve(safeName);
        File tempFile = targetPath.toFile();

        try {
            file.transferTo(tempFile);

            OrderData orderData = extractionService.extract(tempFile);
            orderData.getMeta().setOriginalFilename(originalFilename);
            orderData.getMeta().setProcessedAt(Instant.now().toString());
            orderData.getMeta().setFileSizeBytes(file.getSize());

            Map<String, Object> successResponse = new HashMap<>();
            successResponse.put("success", true);
            successResponse.put("data", orderData);
            return ResponseEntity.ok(successResponse);

        } catch (Exception e) {
            log.error("Error extracting order: {}", e.getMessage(), e);
            return errorResponse(HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to extract data from PDF: " + e.getMessage());
        } finally {
            if (tempFile.exists()) {
                if (tempFile.delete()) {
                    log.info("Cleaned up temporary file: {}", tempFile.getName());
                } else {
                    log.warn("Failed to delete temporary file: {}", tempFile.getAbsolutePath());
                }
            }
        }
    }

    private boolean hasPdfMagicBytes(MultipartFile file) {
        byte[] header = new byte[5];
        try (InputStream is = file.getInputStream()) {
            int read = is.read(header);
            if (read < 4) {
                return false;
            }
            return new String(header, 0, 4, StandardCharsets.US_ASCII).equals("%PDF");
        } catch (IOException e) {
            return false;
        }
    }

    private ResponseEntity<Map<String, Object>> errorResponse(HttpStatus status, String message) {
        Map<String, Object> err = new HashMap<>();
        err.put("success", false);
        err.put("error", message);
        return ResponseEntity.status(status).body(err);
    }
}
