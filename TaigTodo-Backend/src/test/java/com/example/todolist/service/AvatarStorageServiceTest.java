package com.example.todolist.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarStorageServiceTest {
    @TempDir
    Path tempDirectory;

    @Test
    void dataUrlReturnsNullWhenStoredAvatarIsMissing() {
        AvatarStorageService service = new AvatarStorageService(tempDirectory.toString());

        String result = service.dataUrl("123e4567-e89b-12d3-a456-426614174000.png");

        assertThat(result).isNull();
    }

    @Test
    void dataUrlReturnsNullForInvalidStoredAvatarReference() {
        AvatarStorageService service = new AvatarStorageService(tempDirectory.toString());

        String result = service.dataUrl("../missing.png");

        assertThat(result).isNull();
    }

    @Test
    void dataUrlEncodesExistingAvatar() throws Exception {
        AvatarStorageService service = new AvatarStorageService(tempDirectory.toString());
        String filename = "123e4567-e89b-12d3-a456-426614174000.png";
        byte[] image = "avatar".getBytes(StandardCharsets.UTF_8);
        Files.write(tempDirectory.resolve(filename), image);

        String result = service.dataUrl(filename);

        assertThat(result).isEqualTo("data:image/png;base64,YXZhdGFy");
    }
}
