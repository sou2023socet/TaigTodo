package com.example.todolist.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.security.SecureRandom;
import java.time.Instant;

@Service
public class CaptchaVerificationService {
    private final String secret;
    private final RestTemplate restTemplate = new RestTemplate();
    private final SecureRandom random = new SecureRandom();
    private final Map<String, CaptchaChallengeValue> localChallenges = new ConcurrentHashMap<>();

    public record CaptchaChallenge(String challengeId, String question, Instant expiresAt) {}

    public CaptchaVerificationService(@Value("${app.captcha.secret:}") String secret) {
        this.secret = secret == null ? "" : secret.trim();
    }

    public void verify(String token) {
        if (secret.isBlank()) {
            verifyLocalToken(token);
            return;
        }
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("CAPTCHA verification is required");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("secret", secret);
        body.add("response", token);
        try {
            Map<?, ?> response = restTemplate.postForObject(
                    "https://challenges.cloudflare.com/turnstile/v0/siteverify",
                    new HttpEntity<>(body, headers),
                    Map.class);
            Object success = response == null ? null : response.get("success");
            if (!Boolean.TRUE.equals(success)) {
                Object codes = response == null ? null : response.get("error-codes");
                if (codes instanceof List<?> && !((List<?>) codes).isEmpty()) {
                    throw new IllegalArgumentException("CAPTCHA verification failed");
                }
                throw new IllegalArgumentException("CAPTCHA verification failed");
            }
        } catch (RestClientException ex) {
            throw new IllegalArgumentException("CAPTCHA verification is temporarily unavailable");
        }
    }

    public CaptchaChallenge createChallenge() {
        long left = 2 + random.nextInt(8);
        long right = 1 + random.nextInt(9);
        boolean add = random.nextBoolean();
        if (!add && right > left) {
            long swap = left;
            left = right;
            right = swap;
        }
        long answer = add ? left + right : left - right;
        String id = UUID.randomUUID().toString();
        localChallenges.put(id, new CaptchaChallengeValue(
                id,
                add ? left + " + " + right : left + " - " + right,
                Long.toString(answer),
                Instant.now().plusSeconds(300)));
        localChallenges.entrySet().removeIf(entry ->
                entry.getValue().expiresAt().isBefore(Instant.now()));
        CaptchaChallengeValue value = localChallenges.get(id);
        return new CaptchaChallenge(id, value.question(), value.expiresAt());
    }

    private void verifyLocalToken(String token) {
        if (token == null || !token.startsWith("local:")) {
            throw new IllegalArgumentException("CAPTCHA verification is required");
        }
        String[] parts = token.split(":", 3);
        if (parts.length != 3) {
            throw new IllegalArgumentException("CAPTCHA verification failed");
        }
        CaptchaChallengeValue challenge = localChallenges.remove(parts[1]);
        if (challenge == null || challenge.expiresAt().isBefore(Instant.now())
                || !challenge.answer().equals(parts[2].trim())) {
            throw new IllegalArgumentException("CAPTCHA verification failed");
        }
    }

    private record CaptchaChallengeValue(String challengeId, String question, String answer, Instant expiresAt) {}
}
