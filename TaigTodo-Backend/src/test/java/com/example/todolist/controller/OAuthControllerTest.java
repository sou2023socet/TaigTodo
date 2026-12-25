package com.example.todolist.controller;

import com.example.todolist.dto.RegisterRequest;
import com.example.todolist.dto.SocialSignupContextRequest;
import com.example.todolist.dto.SocialSignupRequest;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.model.UserAccount;
import com.example.todolist.security.JwtTokenProvider;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.CaptchaVerificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;

import java.lang.reflect.Field;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthControllerTest {
    private static final String SIGNUP_TOKEN = "abcdefghijklmnopqrstuvwxyz0123456789ABCD";

    @Mock private AuthService authService;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private CaptchaVerificationService captchaVerificationService;

    @Test
    void oauthStateIsBoundToHttpOnlyBrowserCookie() {
        OAuthController controller = controller();

        var start = controller.start("google");

        assertTrue(start.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("HttpOnly"));
        assertTrue(start.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("SameSite=Lax"));
        assertTrue(start.getHeaders().getFirst(HttpHeaders.LOCATION).contains("state="));
        String query = URI.create(start.getHeaders().getLocation().toString()).getRawQuery();
        String state = query.substring(query.indexOf("state=") + "state=".length());

        var callback = controller.callback("google", "provider-code", state, null, "different-state");

        assertTrue(callback.getHeaders().getLocation().toString().contains("oauthError=oauth-denied"));
        assertTrue(callback.getHeaders().getFirst(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));
        verifyNoInteractions(authService, jwtTokenProvider);
    }

    @Test
    void startRejectsAProviderWithMissingClientSecret() {
        OAuthController controller = new OAuthController(
                authService,
                jwtTokenProvider,
                captchaVerificationService,
                "http://localhost:4200",
                "http://localhost:8080/api/auth/oauth",
                "google-client",
                "",
                "",
                "",
                "",
                "",
                false);

        var response = controller.start("google");

        assertTrue(response.getHeaders().getLocation().toString().contains("oauthError=not-configured"));
        verifyNoInteractions(authService, jwtTokenProvider);
    }

    @Test
    void signupContextReturnsVerifiedProviderIdentityAndSuggestedUsername() throws Exception {
        OAuthController controller = controller();
        addPendingSignup(controller, new OAuthController.ProviderIdentity(
                "member@example.com", "Workspace Member", true, "workspace.member"));

        var response = controller.signupContext(new SocialSignupContextRequest(SIGNUP_TOKEN));

        assertEquals(200, response.getStatusCode().value());
        assertEquals("member@example.com", response.getBody().getData().emailAddress());
        assertEquals("Workspace Member", response.getBody().getData().name());
        assertEquals("workspace.member", response.getBody().getData().suggestedUsername());
    }

    @Test
    void socialSignupRequiresCaptchaAndCreatesVerifiedAccount() throws Exception {
        OAuthController controller = controller();
        addPendingSignup(controller, new OAuthController.ProviderIdentity(
                "member@example.com", "Workspace Member", true, "member"));
        when(authService.register(any(RegisterRequest.class))).thenAnswer(invocation -> {
            RegisterRequest request = invocation.getArgument(0);
            UserAccount user = new UserAccount(
                    request.getUsername(), "encoded-password", request.getTenantId(), request.getEmailAddress());
            user.setName(request.getName());
            user.setAccountStatus(AccountStatus.ACTIVE);
            return user;
        });
        when(authService.saveMember(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtTokenProvider.generateToken(any(UserAccount.class))).thenReturn("issued-jwt");

        var response = controller.completeSignup(new SocialSignupRequest(
                SIGNUP_TOKEN, "member", "workspace", "StrongPass1!", "captcha-token"));

        assertEquals(200, response.getStatusCode().value());
        assertEquals("issued-jwt", response.getBody().getData().getToken());
        ArgumentCaptor<RegisterRequest> requestCaptor = ArgumentCaptor.forClass(RegisterRequest.class);
        verify(authService).register(requestCaptor.capture());
        RegisterRequest request = requestCaptor.getValue();
        assertEquals("member", request.getUsername());
        assertEquals("workspace", request.getTenantId());
        assertEquals("member@example.com", request.getEmailAddress());
        assertTrue(response.getBody().getData().getUsername().equals("member"));
        verify(captchaVerificationService).verify("captcha-token");
    }

    @Test
    void signupTokenCannotBeReusedAfterAccountCreation() throws Exception {
        OAuthController controller = controller();
        addPendingSignup(controller, new OAuthController.ProviderIdentity(
                "member@example.com", "Workspace Member", true, "member"));
        when(authService.register(any(RegisterRequest.class))).thenAnswer(invocation -> {
            RegisterRequest request = invocation.getArgument(0);
            UserAccount user = new UserAccount(
                    request.getUsername(), "encoded-password", request.getTenantId(), request.getEmailAddress());
            user.setAccountStatus(AccountStatus.ACTIVE);
            return user;
        });
        when(authService.saveMember(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtTokenProvider.generateToken(any(UserAccount.class))).thenReturn("issued-jwt");

        controller.completeSignup(new SocialSignupRequest(
                SIGNUP_TOKEN, "member", "workspace", "StrongPass1!", "captcha-token"));
        var secondAttempt = controller.completeSignup(new SocialSignupRequest(
                SIGNUP_TOKEN, "member", "workspace", "StrongPass1!", "captcha-token"));

        assertEquals(400, secondAttempt.getStatusCode().value());
    }

    @SuppressWarnings("unchecked")
    private void addPendingSignup(OAuthController controller, OAuthController.ProviderIdentity identity)
            throws ReflectiveOperationException {
        Field field = OAuthController.class.getDeclaredField("pendingSocialSignups");
        field.setAccessible(true);
        Map<String, OAuthController.PendingSocialSignup> pending =
                (Map<String, OAuthController.PendingSocialSignup>) field.get(controller);
        pending.put(SIGNUP_TOKEN, new OAuthController.PendingSocialSignup(
                identity, Instant.now().plusSeconds(600)));
    }

    private OAuthController controller() {
        return new OAuthController(
                authService,
                jwtTokenProvider,
                captchaVerificationService,
                "http://localhost:4200",
                "http://localhost:8080/api/auth/oauth",
                "google-client",
                "google-secret",
                "",
                "",
                "",
                "",
                false);
    }
}
