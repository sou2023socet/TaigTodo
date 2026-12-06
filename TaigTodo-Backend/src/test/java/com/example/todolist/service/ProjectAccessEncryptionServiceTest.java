package com.example.todolist.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ProjectAccessEncryptionServiceTest {
    private ProjectAccessEncryptionService encryptionService;

    @BeforeEach
    void setUp() {
        byte[] key = new byte[32];
        java.util.Arrays.fill(key, (byte) 7);
        encryptionService = new ProjectAccessEncryptionService(
                Base64.getEncoder().encodeToString(key), new ObjectMapper());
    }

    @Test
    void roundTripsAssignmentsWithoutStoringProjectNamesInPlaintext() {
        Set<String> projectNames = Set.of("Atlas", "Roadmap");

        String encrypted = encryptionService.encrypt("tenant-a", "employee", projectNames);

        assertTrue(encrypted.startsWith("v1:"));
        assertFalse(encrypted.contains("Atlas"));
        assertEquals(projectNames, encryptionService.decrypt("tenant-a", "employee", encrypted));
    }

    @Test
    void assignmentsCannotBeMovedBetweenTenantsOrUsers() {
        String encrypted = encryptionService.encrypt("tenant-a", "employee", Set.of("Atlas"));

        assertThrows(IllegalStateException.class,
                () -> encryptionService.decrypt("tenant-b", "employee", encrypted));
        assertThrows(IllegalStateException.class,
                () -> encryptionService.decrypt("tenant-a", "other-employee", encrypted));
    }

    @Test
    void rejectsMalformedCiphertextAndInvalidEncryptionKey() {
        assertThrows(IllegalStateException.class,
                () -> encryptionService.decrypt("tenant-a", "employee", "v1:not-base64"));
        assertThrows(IllegalStateException.class,
                () -> new ProjectAccessEncryptionService("invalid", new ObjectMapper()));
    }
}
