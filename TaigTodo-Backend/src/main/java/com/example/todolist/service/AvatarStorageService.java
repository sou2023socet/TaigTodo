package com.example.todolist.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.UUID;

@Service
public class AvatarStorageService {
    private static final long MAX_UPLOAD_BYTES = 2 * 1024 * 1024;
    private static final int MAX_DIMENSION = 2048;

    private final Path directory;

    public AvatarStorageService(@Value("${app.uploads.directory:uploads}") String directory) {
        this.directory = Paths.get(directory).toAbsolutePath().normalize();
    }

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_UPLOAD_BYTES) {
            throw new IllegalArgumentException("Choose an image smaller than 2 MB");
        }
        String contentType = file.getContentType();
        if (!"image/png".equals(contentType) && !"image/jpeg".equals(contentType)) {
            throw new IllegalArgumentException("Only PNG and JPEG images are supported");
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(file.getBytes()));
            if (image == null || image.getWidth() > MAX_DIMENSION || image.getHeight() > MAX_DIMENSION
                    || (long) image.getWidth() * image.getHeight() > 4_000_000L) {
                throw new IllegalArgumentException("Image dimensions must not exceed 2048 by 2048 pixels");
            }
            ByteArrayOutputStream normalized = new ByteArrayOutputStream();
            if (!ImageIO.write(image, "png", normalized)) {
                throw new IllegalArgumentException("Unable to process this image");
            }
            Files.createDirectories(directory);
            String filename = UUID.randomUUID() + ".png";
            Files.write(pathFor(filename), normalized.toByteArray());
            return filename;
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to store profile image", ex);
        }
    }

    public String dataUrl(String filename) {
        if (filename == null || filename.isBlank()) return null;
        try {
            byte[] image = Files.readAllBytes(pathFor(filename));
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(image);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read profile image", ex);
        }
    }

    public void delete(String filename) {
        if (filename == null || filename.isBlank()) return;
        try {
            Files.deleteIfExists(pathFor(filename));
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to delete profile image", ex);
        }
    }

    private Path pathFor(String filename) {
        if (!filename.matches("[a-f0-9-]{36}\\.png")) {
            throw new IllegalArgumentException("Invalid stored profile image reference");
        }
        Path path = directory.resolve(filename).normalize();
        if (!path.getParent().equals(directory)) {
            throw new IllegalArgumentException("Invalid stored profile image reference");
        }
        return path;
    }
}
