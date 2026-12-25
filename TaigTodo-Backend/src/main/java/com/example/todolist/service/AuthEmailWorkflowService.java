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
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class AuthEmailWorkflowService {
    private static final Duration VERIFICATION_TTL = Duration.ofHours(24);
    private static final Duration LOGIN_CODE_TTL = Duration.ofMinutes(10);
    private static final Duration RESET_TTL = Duration.ofMinutes(30);
    private static final Duration SEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_CODE_ATTEMPTS = 5;

    private final AuthTokenRepository tokenRepository;
    private final AuthTokenConsumer tokenConsumer;
    private final UserRepository userRepository;
    private final EmailDeliveryService emailDeliveryService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthEmailWorkflowService(
            AuthTokenRepository tokenRepository,
            AuthTokenConsumer tokenConsumer,
            UserRepository userRepository,
            EmailDeliveryService emailDeliveryService,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider) {
        this.tokenRepository = tokenRepository;
        this.tokenConsumer = tokenConsumer;
        this.userRepository = userRepository;
        this.emailDeliveryService = emailDeliveryService;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    public void sendVerification(UserAccount user, String frontendOrigin) {
        if (user.isEmailVerified()) return;
        ensureCooldown(user, AuthTokenType.EMAIL_VERIFICATION);
        String token = createToken(user, AuthTokenType.EMAIL_VERIFICATION, VERIFICATION_TTL);
        String link = UriComponentsBuilder.fromUriString(frontendOrigin)
                .path("/verify-email")
                .queryParam("token", token)
                .build().toUriString();
        emailDeliveryService.sendHtml(
                user.getEmailAddress(),
                "Confirm your TaigTodo email",
                "Hello " + user.getName() + ",\n\nConfirm your email address: " + link
                        + "\n\nThis link expires in 24 hours. If you did not create this account, ignore this email.",
                AuthEmailTemplate.render(
                        "Confirm your email",
                        "One quick step to activate your account.",
                        "Hello " + user.getName() + ",",
                        "Confirm your email address to finish setting up your TaigTodo account.",
                        List.of(),
                        "Verify email",
                        link,
                        "This link expires in 24 hours. If you did not create this account, you can safely ignore this email."));
    }

    public void resendVerification(String usernameOrEmail, String tenantId, String frontendOrigin) {
        String identifier = usernameOrEmail.trim();
        var user = identifier.contains("@")
                ? userRepository.findByEmailAddressAndTenantId(identifier.toLowerCase(), tenantId)
                : userRepository.findByUsernameAndTenantId(identifier, tenantId);
        user.filter(account -> account.getAccountStatus() == AccountStatus.ACTIVE && !account.isEmailVerified())
                .ifPresent(account -> sendVerification(account, frontendOrigin));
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
        emailDeliveryService.sendHtml(
                user.getEmailAddress(),
                "Your TaigTodo sign-in code",
                "Your TaigTodo sign-in code is " + code + ". It expires in 10 minutes. "
                        + "If you did not try to sign in, you can ignore this message.",
                AuthEmailTemplate.render(
                        "Your sign-in code",
                        "Use this one-time code to continue.",
                        "Hello " + user.getName() + ",",
                        "Enter the following code on the sign-in screen. It can be used once.",
                        List.of(new AuthEmailTemplate.Detail("Sign-in code", code)),
                        null,
                        null,
                        "This code expires in 10 minutes. If you did not try to sign in, you can safely ignore this email."));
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

    public void requestPasswordReset(String emailAddress, String tenantId, String frontendOrigin) {
        userRepository.findByEmailAddressAndTenantId(emailAddress.trim().toLowerCase(), tenantId)
                .filter(user -> user.getAccountStatus() == AccountStatus.ACTIVE && user.isEmailVerified())
                .ifPresent(user -> {
                    if (isCoolingDown(user, AuthTokenType.PASSWORD_RESET)) return;
                    String token = createToken(user, AuthTokenType.PASSWORD_RESET, RESET_TTL);
                    String link = UriComponentsBuilder.fromUriString(frontendOrigin)
                            .path("/reset-password")
                            .queryParam("token", token)
                            .build().toUriString();
                    emailDeliveryService.sendHtml(
                            user.getEmailAddress(),
                            "Reset your TaigTodo password",
                            "A password reset was requested for your TaigTodo account. Set a new password here: "
                                    + link + "\n\nThis link expires in 30 minutes. If you did not request this, ignore this email.",
                            AuthEmailTemplate.render(
                                    "Reset your password",
                                    "A secure link is ready for you.",
                                    "Hello " + user.getName() + ",",
                                    "We received a request to reset the password for your TaigTodo account.",
                                    List.of(),
                                    "Create a new password",
                                    link,
                                    "This link expires in 30 minutes. If you did not request this, you can safely ignore this email."));
                });
    }

    public void requestAccountRecovery(String emailAddress, String frontendOrigin) {
        String normalizedEmail = emailAddress.trim().toLowerCase();
        var account = userRepository.findByUsernameOrEmailAddress(normalizedEmail, normalizedEmail)
                .filter(candidate -> candidate.getEmailAddress() != null
                        && candidate.getEmailAddress().equalsIgnoreCase(normalizedEmail));
        if (account.isEmpty()) {
            sendRegistrationInvitation(normalizedEmail, frontendOrigin);
            return;
        }
        account.filter(candidate -> candidate.getAccountStatus() == AccountStatus.ACTIVE
                        && candidate.isEmailVerified())
                .ifPresent(candidate -> sendAccountRecovery(candidate, frontendOrigin));
    }

    @Transactional(noRollbackFor = MailException.class)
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
        sendPasswordChanged(user);
    }

    public void sendPasswordChanged(UserAccount user) {
        emailDeliveryService.sendHtml(
                user.getEmailAddress(),
                "Your TaigTodo password was changed",
                "The password for your TaigTodo account was changed. If you did not make this change, contact your workspace administrator.",
                AuthEmailTemplate.render(
                        "Your password was changed",
                        "A security update was made to your account.",
                        "Hello " + user.getName() + ",",
                        "The password for your TaigTodo account was changed successfully.",
                        List.of(new AuthEmailTemplate.Detail("Username", user.getUsername())),
                        null,
                        null,
                        "If you did not make this change, contact your workspace administrator immediately."));
    }

    private void sendAccountRecovery(UserAccount account, String frontendOrigin) {
        if (isCoolingDown(account, AuthTokenType.PASSWORD_RESET)) return;
        String token = createToken(account, AuthTokenType.PASSWORD_RESET, RESET_TTL);
        String link = UriComponentsBuilder.fromUriString(frontendOrigin)
                .path("/reset-password")
                .queryParam("token", token)
                .build().toUriString();
        String subject = "Your TaigTodo account details and recovery link";
        String plainText = "We found a TaigTodo account associated with this email address.\n\n"
                + "Username: " + account.getUsername() + "\n"
                + "Workspace ID: " + account.getTenantId() + "\n\n"
                + "Create a new password here: " + link + "\n\n"
                + "This link expires in 30 minutes. If you did not request account recovery, ignore this email.";
        String html = AuthEmailTemplate.render(
                "Your account details",
                "Your username, workspace ID, and a secure reset link.",
                "Hello " + account.getName() + ",",
                "We found a TaigTodo account associated with this email address.",
                List.of(
                        new AuthEmailTemplate.Detail("Username", account.getUsername()),
                        new AuthEmailTemplate.Detail("Workspace ID", account.getTenantId())),
                "Create a new password",
                link,
                "This link expires in 30 minutes. If you did not request account recovery, you can safely ignore this email.");
        emailDeliveryService.sendHtml(account.getEmailAddress(), subject, plainText, html);
    }

    private void sendRegistrationInvitation(String emailAddress, String frontendOrigin) {
        var previousNotice = tokenRepository.findFirstByEmailAddressAndTypeOrderByCreatedAtDesc(
                emailAddress, AuthTokenType.ACCOUNT_RECOVERY);
        if (previousNotice
                .map(token -> token.getCreatedAt().plus(SEND_COOLDOWN).isAfter(Instant.now()))
                .orElse(false)) {
            return;
        }
        previousNotice.ifPresent(tokenRepository::delete);

        Instant now = Instant.now();
        AuthToken cooldown = new AuthToken();
        cooldown.setId(UUID.randomUUID().toString());
        cooldown.setEmailAddress(emailAddress);
        cooldown.setType(AuthTokenType.ACCOUNT_RECOVERY);
        cooldown.setTokenHash(hash(UUID.randomUUID().toString()));
        cooldown.setCreatedAt(now);
        cooldown.setExpiresAt(now.plus(SEND_COOLDOWN));
        tokenRepository.save(cooldown);

        String link = UriComponentsBuilder.fromUriString(frontendOrigin)
                .path("/register")
                .build().toUriString();
        String subject = "Create your TaigTodo account";
        String plainText = "We could not find a TaigTodo account associated with this email address.\n\n"
                + "You can create a new account here: " + link
                + "\n\nIf you already registered with a different email address, use that address to recover your account.";
        String html = AuthEmailTemplate.render(
                "No account found",
                "Continue by creating a TaigTodo account.",
                "Hello,",
                "We could not find a TaigTodo account associated with this email address.",
                List.of(),
                "Create an account",
                link,
                "If you already registered with a different email address, use that address to recover your account.");
        emailDeliveryService.sendHtml(emailAddress, subject, plainText, html);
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

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
