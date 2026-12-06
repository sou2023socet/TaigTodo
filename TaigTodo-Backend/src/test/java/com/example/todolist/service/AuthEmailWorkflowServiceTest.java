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
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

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
    @Mock private JavaMailSender mailSender;
    @Mock private JwtTokenProvider jwtTokenProvider;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private AuthEmailWorkflowService workflow;

    @BeforeEach
    void setUp() {
        workflow = new AuthEmailWorkflowService(
                tokenRepository, tokenConsumer, userRepository, mailSender, passwordEncoder,
                jwtTokenProvider, "http://localhost:4200", "no-reply@example.com");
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
        ArgumentCaptor<SimpleMailMessage> emailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(tokenRepository).save(challengeCaptor.capture());
        verify(mailSender).send(emailCaptor.capture());

        AuthToken challenge = challengeCaptor.getValue();
        String code = extract(emailCaptor.getValue().getText(), "(?s)is (\\d{6})\\.");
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

        workflow.sendVerification(user);

        ArgumentCaptor<AuthToken> tokenCaptor = ArgumentCaptor.forClass(AuthToken.class);
        ArgumentCaptor<SimpleMailMessage> emailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        verify(mailSender).send(emailCaptor.capture());

        AuthToken token = tokenCaptor.getValue();
        String link = emailCaptor.getValue().getText().lines()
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
}
