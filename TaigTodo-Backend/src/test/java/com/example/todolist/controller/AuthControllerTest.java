package com.example.todolist.controller;

import com.example.todolist.dto.AuthResponse;
import com.example.todolist.dto.LoginCodeRequest;
import com.example.todolist.dto.LoginRequest;
import com.example.todolist.config.FrontendOriginResolver;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.model.UserAccount;
import com.example.todolist.security.JwtTokenProvider;
import com.example.todolist.service.AuthEmailWorkflowService;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.LoginAttemptService;
import com.example.todolist.service.TrustedBrowserService;
import com.example.todolist.service.CaptchaVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {
    @Mock private AuthService authService;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private LoginAttemptService loginAttemptService;
    @Mock private AuthEmailWorkflowService emailWorkflow;
    @Mock private TrustedBrowserService trustedBrowserService;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private CaptchaVerificationService captchaVerificationService;
    @Mock private FrontendOriginResolver frontendOriginResolver;

    private AuthController controller;

    @BeforeEach
    void setUp() {
        controller = new AuthController(
                authService, authenticationManager, loginAttemptService,
                emailWorkflow, trustedBrowserService, jwtTokenProvider, captchaVerificationService,
                frontendOriginResolver);
    }

    @Test
    void validTrustedBrowserSkipsEmailCodeAfterPasswordAuthentication() {
        UserAccount user = activeUser();
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(mock(Authentication.class));
        when(authService.findByUsernameOrEmailAndTenantId("member", "tenant")).thenReturn(user);
        when(trustedBrowserService.isTrusted("browser-cookie", "member", "tenant")).thenReturn(true);
        when(jwtTokenProvider.generateToken(user)).thenReturn("issued-jwt");

        var response = controller.login(loginRequest(), "browser-cookie");

        assertEquals(200, response.getStatusCode().value());
        assertEquals("issued-jwt", response.getBody().getData().getToken());
        verify(emailWorkflow, never()).startLogin(any());
    }

    @Test
    void otpVerificationCreatesTrustedCookieOnlyWhenRequested() {
        when(emailWorkflow.completeLogin("challenge", "123456"))
                .thenReturn(new AuthResponse("member", "tenant", "issued-jwt"));
        when(trustedBrowserService.createTrustedBrowserToken("member", "tenant"))
                .thenReturn("opaque-token");
        when(trustedBrowserService.createCookie("opaque-token"))
                .thenReturn(ResponseCookie.from(TrustedBrowserService.COOKIE_NAME, "opaque-token")
                        .httpOnly(true).path("/api/auth").maxAge(172800).build());

        var response = controller.verifyLoginCode(new LoginCodeRequest("challenge", "123456", true));

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("HttpOnly"));
        assertTrue(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("Max-Age=172800"));
    }

    @Test
    void otpVerificationDoesNotTrustBrowserByDefault() {
        when(emailWorkflow.completeLogin("challenge", "123456"))
                .thenReturn(new AuthResponse("member", "tenant", "issued-jwt"));

        var response = controller.verifyLoginCode(new LoginCodeRequest("challenge", "123456", false));

        assertEquals(200, response.getStatusCode().value());
        assertNull(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE));
        verifyNoInteractions(trustedBrowserService);
    }

    @Test
    void captchaChallengeEndpointReturnsQuestionAndExpiry() {
        var expiresAt = java.time.Instant.parse("2026-12-25T00:00:00Z");
        when(captchaVerificationService.createChallenge()).thenReturn(
                new CaptchaVerificationService.CaptchaChallenge(
                        "challenge-id", "3 + 4", expiresAt));

        var response = controller.captchaChallenge();

        assertEquals(200, response.getStatusCode().value());
        assertEquals("challenge-id", response.getBody().getData().challengeId());
        assertEquals("3 + 4", response.getBody().getData().question());
        assertEquals(expiresAt, response.getBody().getData().expiresAt());
    }

    private UserAccount activeUser() {
        UserAccount user = new UserAccount("member", "encoded-password", "tenant", "member@example.com");
        user.setEmailVerified(true);
        user.setAccountStatus(AccountStatus.ACTIVE);
        return user;
    }

    private LoginRequest loginRequest() {
        LoginRequest request = new LoginRequest();
        request.setUsername("member");
        request.setTenantId("tenant");
        request.setPassword("valid-password");
        return request;
    }
}
