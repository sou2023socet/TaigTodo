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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthEmailWorkflowServiceTest {
    @Mock private AuthTokenRepository tokenRepository;
    @Mock private AuthTokenConsumer tokenConsumer;
    @Mock private UserRepository userRepository;
    @Mock private EmailDeliveryService emailDeliveryService;
    @Mock private JwtTokenProvider jwtTokenProvider;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private AuthEmailWorkflowService workflow;

    @BeforeEach
    void setUp() {
        workflow = new AuthEmailWorkflowService(
                tokenRepository, tokenConsumer, userRepository, emailDeliveryService, passwordEncoder,
                jwtTokenProvider);
    }

    @Test
    void signInCodeIsSentHashedAndConsumedBeforeJwtIsIssued() {
        UserAccount user = activeUser();
        when(tokenRepository.findFirstByUsernameAndTenantIdAndTypeOrderByCreatedAtDesc(
                user.getUsername(), user.getTenantId(), AuthTokenType.LOGIN_CODE)).thenReturn(Optional.empty());
        when(tokenRepository.save(any(AuthToken.class))).thenAnswer(invocation -> {
            AuthToken saved = new AuthToken();
            saved.setId("persisted-login-challenge");
            saved.setTokenHash(((AuthToken) invocation.getArgument(0)).getTokenHash());
            return saved;
        });

        AuthResponse challengeResponse = workflow.startLogin(user);
        ArgumentCaptor<AuthToken> challengeCaptor = ArgumentCaptor.forClass(AuthToken.class);
        verify(tokenRepository).save(challengeCaptor.capture());
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailDeliveryService).sendHtml(
                eq(user.getEmailAddress()), eq("Your TaigTodo sign-in code"), bodyCaptor.capture(), any());

        AuthToken challenge = challengeCaptor.getValue();
        String code = extract(bodyCaptor.getValue(), "(?s)is (\\d{6})\\.");
        assertTrue(passwordEncoder.matches(code, challenge.getTokenHash()));
        assertNull(challengeResponse.getToken());
        assertTrue(challengeResponse.isRequiresEmailCode());
        assertEquals("persisted-login-challenge", challengeResponse.getChallengeId());

        when(tokenRepository.findById(challengeResponse.getChallengeId())).thenReturn(Optional.of(challenge));
        when(tokenConsumer.consume(eq(challengeResponse.getChallengeId()), eq(AuthTokenType.LOGIN_CODE),
                eq(challenge.getTokenHash()), any())).thenReturn(Optional.of(challenge));
        when(userRepository.findByUsernameAndTenantId(user.getUsername(), user.getTenantId()))
                .thenReturn(Optional.of(user));
        when(jwtTokenProvider.generateToken(user)).thenReturn("issued-jwt");

        AuthResponse authenticated = workflow.completeLogin(challengeResponse.getChallengeId(), code);

        assertEquals("issued-jwt", authenticated.getToken());
        verify(tokenConsumer).consume(eq(challengeResponse.getChallengeId()), eq(AuthTokenType.LOGIN_CODE),
                eq(challenge.getTokenHash()), any());
    }

    @Test
    void verificationEmailContainsRawTokenWhileDatabaseStoresOnlyItsHash() {
        UserAccount user = activeUser();
        user.setEmailVerified(false);
        when(tokenRepository.findFirstByUsernameAndTenantIdAndTypeOrderByCreatedAtDesc(
                user.getUsername(), user.getTenantId(), AuthTokenType.EMAIL_VERIFICATION)).thenReturn(Optional.empty());
        when(tokenRepository.save(any(AuthToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        workflow.sendVerification(user, "http://localhost:4200");

        ArgumentCaptor<AuthToken> tokenCaptor = ArgumentCaptor.forClass(AuthToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailDeliveryService).sendHtml(
                eq(user.getEmailAddress()), eq("Confirm your TaigTodo email"), bodyCaptor.capture(), any());

        AuthToken token = tokenCaptor.getValue();
        String link = bodyCaptor.getValue().lines()
                .filter(line -> line.contains("/verify-email?token="))
                .findFirst().orElseThrow();
        String rawToken = link.substring(link.indexOf("token=") + "token=".length());
        assertNotEquals(rawToken, token.getTokenHash());

        when(tokenConsumer.consume(eq(AuthTokenType.EMAIL_VERIFICATION), any(), any()))
                .thenReturn(Optional.of(token));
        when(userRepository.findByUsernameAndTenantId(user.getUsername(), user.getTenantId()))
                .thenReturn(Optional.of(user));

        workflow.verifyRegistration(rawToken);

        assertTrue(user.isEmailVerified());
        verify(tokenConsumer).consume(eq(AuthTokenType.EMAIL_VERIFICATION), any(), any());
    }

    @Test
    void accountRecoveryEmailsAccountDetailsAndAllowsPasswordResetFromDynamicLink() throws NoSuchAlgorithmException {
        UserAccount user = activeUser();
        when(userRepository.findByUsernameOrEmailAddress(user.getEmailAddress(), user.getEmailAddress()))
                .thenReturn(Optional.of(user));
        when(tokenRepository.findFirstByUsernameAndTenantIdAndTypeOrderByCreatedAtDesc(
                user.getUsername(), user.getTenantId(), AuthTokenType.PASSWORD_RESET))
                .thenReturn(Optional.empty());
        when(tokenRepository.save(any(AuthToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        workflow.requestAccountRecovery(user.getEmailAddress(), "https://app.example.test");

        ArgumentCaptor<AuthToken> tokenCaptor = ArgumentCaptor.forClass(AuthToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        AuthToken resetToken = tokenCaptor.getValue();
        assertEquals(AuthTokenType.PASSWORD_RESET, resetToken.getType());
        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailDeliveryService).sendHtml(
                eq(user.getEmailAddress()),
                eq("Your TaigTodo account details and recovery link"),
                bodyCaptor.capture(),
                any());
        String emailBody = bodyCaptor.getValue();
        String rawToken = extract(emailBody, "https://app\\.example\\.test/reset-password\\?token=([^\\s]+)");
        assertTrue(emailBody.contains("Username: " + user.getUsername()));
        assertTrue(emailBody.contains("Workspace ID: " + user.getTenantId()));
        assertNotEquals(rawToken, resetToken.getTokenHash());

        when(tokenConsumer.consume(
                eq(AuthTokenType.PASSWORD_RESET),
                eq(sha256(rawToken)),
                any())).thenReturn(Optional.of(resetToken));
        when(userRepository.findByUsernameAndTenantId(user.getUsername(), user.getTenantId()))
                .thenReturn(Optional.of(user));

        workflow.resetPassword(rawToken, "NewPass1!");

        assertTrue(passwordEncoder.matches("NewPass1!", user.getPassword()));
        verify(emailDeliveryService, times(2)).sendHtml(any(), any(), any(), any());
    }

    @Test
    void accountRecoveryForUnknownEmailSendsRegistrationInvitationAndCooldownMarker() {
        String email = "new-member@example.com";
        when(userRepository.findByUsernameOrEmailAddress(email, email)).thenReturn(Optional.empty());
        when(tokenRepository.findFirstByEmailAddressAndTypeOrderByCreatedAtDesc(
                email, AuthTokenType.ACCOUNT_RECOVERY)).thenReturn(Optional.empty());

        workflow.requestAccountRecovery(email, "https://app.example.test");

        ArgumentCaptor<AuthToken> markerCaptor = ArgumentCaptor.forClass(AuthToken.class);
        verify(tokenRepository).save(markerCaptor.capture());
        assertEquals(email, markerCaptor.getValue().getEmailAddress());
        assertEquals(AuthTokenType.ACCOUNT_RECOVERY, markerCaptor.getValue().getType());
        assertTrue(markerCaptor.getValue().getExpiresAt().isAfter(Instant.now()));

        ArgumentCaptor<String> bodyCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailDeliveryService).sendHtml(
                eq(email), eq("Create your TaigTodo account"), bodyCaptor.capture(), any());
        assertTrue(bodyCaptor.getValue().contains("We could not find a TaigTodo account"));
        assertTrue(bodyCaptor.getValue().contains("https://app.example.test/register"));
        verify(userRepository, never()).save(any(UserAccount.class));
    }

    @Test
    void accountRecoveryForUnknownEmailHonorsInvitationCooldown() {
        String email = "new-member@example.com";
        AuthToken previousNotice = new AuthToken();
        previousNotice.setCreatedAt(Instant.now());
        when(userRepository.findByUsernameOrEmailAddress(email, email)).thenReturn(Optional.empty());
        when(tokenRepository.findFirstByEmailAddressAndTypeOrderByCreatedAtDesc(
                email, AuthTokenType.ACCOUNT_RECOVERY)).thenReturn(Optional.of(previousNotice));

        workflow.requestAccountRecovery(email, "https://app.example.test");

        verify(emailDeliveryService, never()).sendHtml(any(), any(), any(), any());
        verify(tokenRepository, never()).save(any(AuthToken.class));
    }

    private UserAccount activeUser() {
        UserAccount user = new UserAccount("member", "encoded-password", "workspace", "member@example.com");
        user.setName("Workspace Member");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        return user;
    }

    private String extract(String value, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(value);
        assertTrue(matcher.find());
        return matcher.group(1);
    }

    private String sha256(String value) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
