package com.vansh.manger.Manger.file.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.PostConstruct;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private static final Logger log = LoggerFactory.getLogger(FileController.class);

    @Value("${app.upload.base-dir:${user.home}/manger/uploads}")
    private String baseDirectory;

    @GetMapping("/students/{filename:.+}")
    public ResponseEntity<Resource> getStudentImage(@PathVariable String filename) {
        return serveFile("students", filename);
    }

    @GetMapping("/teachers/{filename:.+}")
    public ResponseEntity<Resource> getTeacherImage(@PathVariable String filename) {
        return serveFile("teachers", filename);
    }

    @GetMapping("/logos/{filename:.+}")
    public ResponseEntity<Resource> getSchoolLogo(@PathVariable String filename) {
        return serveFile("logos", filename);
    }

    private ResponseEntity<Resource> serveFile(String directory, String filename) {
        try {
            if (filename == null || filename.isBlank()
                    || filename.contains("/") || filename.contains("\\")
                    || !Path.of(filename).getFileName().toString().equals(filename)) {
                return ResponseEntity.notFound().build();
            }

            Path root = Paths.get(baseDirectory).toAbsolutePath().normalize();
            Path allowedDirectory = root.resolve(directory).normalize();
            Path candidate = allowedDirectory.resolve(filename).normalize();

            if (!allowedDirectory.startsWith(root) || !candidate.startsWith(allowedDirectory)) {
                log.warn("Rejected file request outside upload directory");
                return ResponseEntity.notFound().build();
            }

            // Resolve symlinks as well as '..' segments so a symlink cannot escape the
            // intended upload directory.
            Path realDirectory = allowedDirectory.toRealPath();
            Path realFile = candidate.toRealPath();
            if (!realFile.startsWith(realDirectory) || !Files.isRegularFile(realFile)
                    || !Files.isReadable(realFile)) {
                return ResponseEntity.notFound().build();
            }

            String contentType = determineContentType(filename);
            if ("application/octet-stream".equals(contentType)) {
                return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).build();
            }

            Resource resource = new UrlResource(realFile.toUri());
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.X_CONTENT_TYPE_OPTIONS, "nosniff")
                    .header(HttpHeaders.CACHE_CONTROL, "private, max-age=86400")
                    .body(resource);
        } catch (java.nio.file.NoSuchFileException e) {
            return ResponseEntity.notFound().build();
        } catch (IOException | RuntimeException e) {
            log.error("Unable to serve requested upload", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private String determineContentType(String filename) {
        String lowerFilename = filename.toLowerCase();
        if (lowerFilename.endsWith(".jpg") || lowerFilename.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lowerFilename.endsWith(".png")) {
            return "image/png";
        }
        if (lowerFilename.endsWith(".gif")) {
            return "image/gif";
        }
        if (lowerFilename.endsWith(".webp")) {
            return "image/webp";
        }
        return "application/octet-stream";
    }

    @PostConstruct
    public void init() {
        try {
            Path root = Paths.get(baseDirectory).toAbsolutePath().normalize();
            Files.createDirectories(root.resolve("students"));
            Files.createDirectories(root.resolve("teachers"));
            Files.createDirectories(root.resolve("logos"));
            log.info("Upload directories verified under {}", root);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to initialize upload directories", e);
        }
    }
}
