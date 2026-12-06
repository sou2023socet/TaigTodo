package com.example.todolist.service;

import com.example.todolist.dto.AuthResponse;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.model.AuthToken;
import com.example.todolist.model.AuthTokenType;
import com.example.todolist.model.UserAccount;
import com.example.todolist.repository.AuthTokenConsumer;
import com.example.todolist.repository.AuthTokenRepository;
import com.example.todolist.repository.UserRepository;
import com.example.todolist.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class AuthEmailWorkflowService {
    private static final Duration VERIFICATION_TTL = Duration.ofHours(24);
    private static final Duration LOGIN_CODE_TTL = Duration.ofMinutes(10);
    private static final Duration RESET_TTL = Duration.ofMinutes(30);
    private static final Duration SEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_CODE_ATTEMPTS = 5;

    private final AuthTokenRepository tokenRepository;
    private final AuthTokenConsumer tokenConsumer;
    private final UserRepository userRepository;
    private final JavaMailSender mailSender;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final String frontendUrl;
    private final String fromAddress;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthEmailWorkflowService(
            AuthTokenRepository tokenRepository,
            AuthTokenConsumer tokenConsumer,
            UserRepository userRepository,
            JavaMailSender mailSender,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            @Value("${app.frontend-url}") String frontendUrl,
            @Value("${app.mail-from}") String fromAddress) {
        this.tokenRepository = tokenRepository;
        this.tokenConsumer = tokenConsumer;
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.frontendUrl = frontendUrl;
        this.fromAddress = fromAddress;
    }

    public void sendVerification(UserAccount user) {
        if (user.isEmailVerified()) return;
        ensureCooldown(user, AuthTokenType.EMAIL_VERIFICATION);
        String token = createToken(user, AuthTokenType.EMAIL_VERIFICATION, VERIFICATION_TTL);
        String link = UriComponentsBuilder.fromUriString(frontendUrl)
                .path("/verify-email")
                .queryParam("token", token)
                .build().toUriString();
        try {
            send(user.getEmailAddress(), "Confirm your TaigTodo email",
                    "Hello " + user.getName() + ",\n\nConfirm your email address using this link:\n"
                            + link + "\n\nThis link expires in 24 hours. If you did not create this account, ignore this email.");
        } catch (RuntimeException ex) {
            tokenRepository.deleteByTypeAndTokenHash(AuthTokenType.EMAIL_VERIFICATION, hash(token));
            throw ex;
        }
    }

    public void resendVerification(String usernameOrEmail, String tenantId) {
        String identifier = usernameOrEmail.trim();
        var user = identifier.contains("@")
                ? userRepository.findByEmailAddressAndTenantId(identifier.toLowerCase(), tenantId)
                : userRepository.findByUsernameAndTenantId(identifier, tenantId);
        user.filter(account -> account.getAccountStatus() == AccountStatus.ACTIVE && !account.isEmailVerified())
                .ifPresent(this::sendVerification);
    }

    public void verifyRegistration(String rawToken) {
        AuthToken token = consumeValidToken(AuthTokenType.EMAIL_VERIFICATION, rawToken);
        UserAccount user = userRepository.findByUsernameAndTenantId(token.getUsername(), token.getTenantId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired verification link"));
        if (!user.getEmailAddress().equalsIgnoreCase(token.getEmailAddress())) {
            throw new IllegalArgumentException("Invalid or expired verification link");
        }
        user.setEmailVerified(true);
        userRepository.save(user);
        tokenRepository.deleteByUsernameAndTenantIdAndType(
                user.getUsername(), user.getTenantId(), AuthTokenType.EMAIL_VERIFICATION);
    }

    public AuthResponse startLogin(UserAccount user) {
        ensureCooldown(user, AuthTokenType.LOGIN_CODE);
        tokenRepository.deleteByUsernameAndTenantIdAndType(
                user.getUsername(), user.getTenantId(), AuthTokenType.LOGIN_CODE);
        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        AuthToken challenge = new AuthToken();
        challenge.setUsername(user.getUsername());
        challenge.setTenantId(user.getTenantId());
        challenge.setEmailAddress(user.getEmailAddress());
        challenge.setType(AuthTokenType.LOGIN_CODE);
        challenge.setTokenHash(passwordEncoder.encode(code));
        challenge.setCreatedAt(Instant.now());
        challenge.setExpiresAt(Instant.now().plus(LOGIN_CODE_TTL));
        AuthToken savedChallenge = tokenRepository.save(challenge);
        try {
            send(user.getEmailAddress(), "Your TaigTodo sign-in code",
                    "Your TaigTodo sign-in code is " + code + ". It expires in 10 minutes. "
                            + "If you did not try to sign in, you can ignore this message.");
        } catch (RuntimeException ex) {
            tokenRepository.delete(savedChallenge);
            throw ex;
        }
        return new AuthResponse(
                user.getUsername(), user.getTenantId(), null, true, false, false, savedChallenge.getId());
    }

    public AuthResponse completeLogin(String challengeId, String code) {
        AuthToken challenge = tokenRepository.findById(challengeId)
                .filter(token -> token.getType() == AuthTokenType.LOGIN_CODE
                        && token.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired sign-in code"));
        if (challenge.getFailedAttempts() >= MAX_CODE_ATTEMPTS) {
            tokenRepository.delete(challenge);
            throw new IllegalArgumentException("Invalid or expired sign-in code");
        }
        if (!passwordEncoder.matches(code, challenge.getTokenHash())) {
            challenge.setFailedAttempts(challenge.getFailedAttempts() + 1);
            if (challenge.getFailedAttempts() >= MAX_CODE_ATTEMPTS) tokenRepository.delete(challenge);
            else tokenRepository.save(challenge);
            throw new IllegalArgumentException("Invalid or expired sign-in code");
        }
        AuthToken consumedChallenge = tokenConsumer.consume(
                        challengeId, AuthTokenType.LOGIN_CODE, challenge.getTokenHash(), Instant.now())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired sign-in code"));

        UserAccount user = userRepository.findByUsernameAndTenantId(consumedChallenge.getUsername(), consumedChallenge.getTenantId())
                .filter(account -> account.getAccountStatus() == AccountStatus.ACTIVE && account.isEmailVerified())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired sign-in code"));
        return new AuthResponse(user.getUsername(), user.getTenantId(), jwtTokenProvider.generateToken(user));
    }

    public void requestPasswordReset(String emailAddress, String tenantId) {
        userRepository.findByEmailAddressAndTenantId(emailAddress.trim().toLowerCase(), tenantId)
                .filter(user -> user.getAccountStatus() == AccountStatus.ACTIVE && user.isEmailVerified())
                .ifPresent(user -> {
                    if (isCoolingDown(user, AuthTokenType.PASSWORD_RESET)) return;
                    tokenRepository.deleteByUsernameAndTenantIdAndType(
                            user.getUsername(), user.getTenantId(), AuthTokenType.PASSWORD_RESET);
                    String token = createToken(user, AuthTokenType.PASSWORD_RESET, RESET_TTL);
                    String link = UriComponentsBuilder.fromUriString(frontendUrl)
                            .path("/reset-password")
                            .queryParam("token", token)
                            .build().toUriString();
                    try {
                        send(user.getEmailAddress(), "Reset your TaigTodo password",
                                "A password reset was requested for your TaigTodo account. Set a new password here:\n"
                                        + link + "\n\nThis link expires in 30 minutes. If you did not request this, ignore this email.");
                    } catch (RuntimeException ex) {
                        tokenRepository.deleteByTypeAndTokenHash(AuthTokenType.PASSWORD_RESET, hash(token));
                        throw ex;
                    }
                });
    }

    public void resetPassword(String rawToken, String rawPassword) {
        AuthToken token = consumeValidToken(AuthTokenType.PASSWORD_RESET, rawToken);
        UserAccount user = userRepository.findByUsernameAndTenantId(token.getUsername(), token.getTenantId())
                .filter(account -> account.getAccountStatus() == AccountStatus.ACTIVE
                        && account.getEmailAddress().equalsIgnoreCase(token.getEmailAddress()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired password reset link"));
        user.setPassword(passwordEncoder.encode(rawPassword));
        userRepository.save(user);
        tokenRepository.deleteByUsernameAndTenantIdAndType(
                user.getUsername(), user.getTenantId(), AuthTokenType.PASSWORD_RESET);
        tokenRepository.deleteByUsernameAndTenantIdAndType(
                user.getUsername(), user.getTenantId(), AuthTokenType.LOGIN_CODE);
    }

    private String createToken(UserAccount user, AuthTokenType type, Duration ttl) {
        tokenRepository.deleteByUsernameAndTenantIdAndType(user.getUsername(), user.getTenantId(), type);
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String rawToken = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        AuthToken token = new AuthToken();
        token.setId(UUID.randomUUID().toString());
        token.setUsername(user.getUsername());
        token.setTenantId(user.getTenantId());
        token.setEmailAddress(user.getEmailAddress());
        token.setType(type);
        token.setTokenHash(hash(rawToken));
        token.setCreatedAt(Instant.now());
        token.setExpiresAt(Instant.now().plus(ttl));
        tokenRepository.save(token);
        return rawToken;
    }

    private AuthToken consumeValidToken(AuthTokenType type, String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Invalid or expired link");
        }
        return tokenConsumer.consume(type, hash(rawToken), Instant.now())
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired link"));
    }

    private void ensureCooldown(UserAccount user, AuthTokenType type) {
        if (isCoolingDown(user, type)) {
            throw new IllegalStateException("Please wait before requesting another email");
        }
    }

    private boolean isCoolingDown(UserAccount user, AuthTokenType type) {
        return tokenRepository.findFirstByUsernameAndTenantIdAndTypeOrderByCreatedAtDesc(
                        user.getUsername(), user.getTenantId(), type)
                .map(token -> token.getCreatedAt().plus(SEND_COOLDOWN).isAfter(Instant.now()))
                .orElse(false);
    }

    private void send(String recipient, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
