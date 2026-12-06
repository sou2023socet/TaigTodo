package com.example.todolist.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;
import java.util.TreeSet;

@Service
public class ProjectAccessEncryptionService {
    private static final String VERSION = "v1:";
    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final SecretKeySpec key;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    public ProjectAccessEncryptionService(
            @Value("${app.project-access-encryption-key:}") String base64Key,
            ObjectMapper objectMapper) {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(base64Key);
            if (keyBytes.length != 32) {
                throw new IllegalStateException("Project access encryption key must decode to exactly 32 bytes");
            }
            this.key = new SecretKeySpec(keyBytes, "AES");
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Project access encryption key must be valid Base64", ex);
        }
        this.objectMapper = objectMapper;
    }

    public String encrypt(String tenantId, String username, Set<String> projectNames) {
        try {
            byte[] nonce = new byte[NONCE_LENGTH];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(associatedData(tenantId, username));
            byte[] plaintext = objectMapper.writeValueAsBytes(new TreeSet<>(projectNames));
            byte[] ciphertext = cipher.doFinal(plaintext);
            ByteBuffer payload = ByteBuffer.allocate(nonce.length + ciphertext.length);
            payload.put(nonce).put(ciphertext);
            return VERSION + Base64.getEncoder().encodeToString(payload.array());
        } catch (GeneralSecurityException | java.io.IOException ex) {
            throw new IllegalStateException("Unable to encrypt project access data", ex);
        }
    }

    public Set<String> decrypt(String tenantId, String username, String encryptedProjectNames) {
        if (encryptedProjectNames == null || encryptedProjectNames.isBlank()) {
            return Set.of();
        }
        if (!encryptedProjectNames.startsWith(VERSION)) {
            throw new IllegalStateException("Unsupported project access encryption format");
        }
        try {
            byte[] payload = Base64.getDecoder().decode(encryptedProjectNames.substring(VERSION.length()));
            if (payload.length <= NONCE_LENGTH) {
                throw new IllegalStateException("Invalid encrypted project access data");
            }
            ByteBuffer buffer = ByteBuffer.wrap(payload);
            byte[] nonce = new byte[NONCE_LENGTH];
            buffer.get(nonce);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            cipher.updateAAD(associatedData(tenantId, username));
            byte[] plaintext = cipher.doFinal(ciphertext);
            return Set.copyOf(objectMapper.readValue(plaintext, new TypeReference<TreeSet<String>>() { }));
        } catch (GeneralSecurityException | java.io.IOException | IllegalArgumentException ex) {
            throw new IllegalStateException("Unable to decrypt project access data", ex);
        }
    }

    private byte[] associatedData(String tenantId, String username) {
        if (tenantId == null || tenantId.isBlank() || username == null || username.isBlank()) {
            throw new IllegalArgumentException("Tenant and username are required for project access encryption");
        }
        return ("project-access:v1\n" + tenantId + "\n" + username).getBytes(StandardCharsets.UTF_8);
    }
}
