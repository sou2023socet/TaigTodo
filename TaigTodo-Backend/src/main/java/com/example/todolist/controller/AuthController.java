package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.AuthResponse;
import com.example.todolist.dto.AuthEmailRequest;
import com.example.todolist.dto.AuthTokenRequest;
import com.example.todolist.dto.LoginCodeRequest;
import com.example.todolist.dto.LoginRequest;
import com.example.todolist.dto.PasswordResetRequest;
import com.example.todolist.dto.ResendVerificationRequest;
import com.example.todolist.dto.RegisterRequest;
import com.example.todolist.model.UserAccount;
import com.example.todolist.service.AuthEmailWorkflowService;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.CaptchaVerificationService;
import com.example.todolist.config.FrontendOriginResolver;
import com.example.todolist.dto.AccountRecoveryRequest;
import com.example.todolist.dto.CaptchaChallengeResponse;
import com.example.todolist.service.LoginAttemptService;
import com.example.todolist.service.TrustedBrowserService;
import com.example.todolist.security.JwtTokenProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);

    private final AuthService authService;
    private final AuthenticationManager authenticationManager;
    private final LoginAttemptService loginAttemptService;
    private final AuthEmailWorkflowService emailWorkflow;
    private final TrustedBrowserService trustedBrowserService;
    private final JwtTokenProvider jwtTokenProvider;
    private final CaptchaVerificationService captchaVerificationService;
    private final FrontendOriginResolver frontendOriginResolver;

    public AuthController(
        AuthService authService,
        AuthenticationManager authenticationManager,
        LoginAttemptService loginAttemptService,
        AuthEmailWorkflowService emailWorkflow,
        TrustedBrowserService trustedBrowserService,
        JwtTokenProvider jwtTokenProvider,
        CaptchaVerificationService captchaVerificationService,
        FrontendOriginResolver frontendOriginResolver) {
        this.authService = authService;
        this.authenticationManager = authenticationManager;
        this.loginAttemptService = loginAttemptService;
        this.emailWorkflow = emailWorkflow;
        this.trustedBrowserService = trustedBrowserService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.captchaVerificationService = captchaVerificationService;
        this.frontendOriginResolver = frontendOriginResolver;
    }

    @GetMapping("/captcha")
    public ResponseEntity<ApiResponse<CaptchaChallengeResponse>> captchaChallenge() {
        CaptchaVerificationService.CaptchaChallenge challenge =
                captchaVerificationService.createChallenge();
        CaptchaChallengeResponse response =
                new CaptchaChallengeResponse(
                        challenge.challengeId(),
                        challenge.question(),
                        challenge.expiresAt());
        return ResponseEntity.ok(ApiResponse.success(response, "CAPTCHA challenge"));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest servletRequest) {
        try {
            captchaVerificationService.verify(request.getCaptchaToken());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
        String frontendOrigin = frontendOriginResolver.resolve(servletRequest);
        logger.info("Registration attempt for user: {} email: {}", request.getUsername(), request.getEmailAddress());
        UserAccount user = authService.register(request);
        AuthResponse response = new AuthResponse(
                user.getUsername(), user.getTenantId(), null, false, false, true, null);
        try {
            emailWorkflow.sendVerification(user, frontendOrigin);
        } catch (MailException ex) {
            logger.error("Unable to send registration verification email for user: {}", user.getUsername(), ex);
            return ResponseEntity.status(503).body(ApiResponse.error(
                    503, "Account created, but the verification email could not be sent. Please request another email.",
                    null, java.time.Instant.now().toString()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(429).body(ApiResponse.error(
                    429, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
        logger.info("Registration successful for user: {}", user.getUsername());
        return ResponseEntity.ok(ApiResponse.success(response, "Check your email to verify your account"));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            @CookieValue(name = TrustedBrowserService.COOKIE_NAME, required = false) String trustedBrowserToken) {
        try {
            captchaVerificationService.verify(request.getCaptchaToken());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
        logger.info("Login attempt for principal: {}", request.getUsername());

        if (loginAttemptService.isBlocked(request.getUsername())) {
            logger.warn("Login blocked for principal: {} - Too many failed attempts", request.getUsername());
            return ResponseEntity.status(429).body(ApiResponse.error(429, "Too many failed login attempts. Try again later.", null, java.time.Instant.now().toString()));
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername() + "|" + request.getTenantId(), request.getPassword())
            );
            loginAttemptService.loginSucceeded(request.getUsername());
            UserAccount user = authService.findByUsernameOrEmailAndTenantId(request.getUsername(), request.getTenantId());
            if (!user.isEmailVerified()) {
                AuthResponse response = new AuthResponse(
                        user.getUsername(), user.getTenantId(), null, false, true, false, null);
                return ResponseEntity.ok(ApiResponse.success(response, "Verify your email before signing in"));
            }
            if (trustedBrowserService.isTrusted(
                    trustedBrowserToken, user.getUsername(), user.getTenantId())) {
                AuthResponse response = new AuthResponse(
                        user.getUsername(), user.getTenantId(), jwtTokenProvider.generateToken(user));
                return ResponseEntity.ok(ApiResponse.success(response, "Login successful"));
            }
            AuthResponse response;
            try {
                response = emailWorkflow.startLogin(user);
            } catch (MailException ex) {
                logger.error("Unable to send sign-in code for user: {}", user.getUsername(), ex);
                return ResponseEntity.status(503).body(ApiResponse.error(
                        503, "Unable to send a sign-in code right now. Please try again later.",
                        null, java.time.Instant.now().toString()));
            } catch (IllegalStateException ex) {
                return ResponseEntity.status(429).body(ApiResponse.error(
                        429, ex.getMessage(), null, java.time.Instant.now().toString()));
            }
            logger.info("Password accepted; email code sent for user: {} tenant: {}", user.getUsername(), user.getTenantId());
            ResponseEntity.BodyBuilder responseBuilder = ResponseEntity.ok();
            if (trustedBrowserToken != null && !trustedBrowserToken.isBlank()) {
                responseBuilder.header(HttpHeaders.SET_COOKIE, trustedBrowserService.expireCookie().toString());
            }
            return responseBuilder.body(ApiResponse.success(response, "A sign-in code was sent to your email"));
        } catch (AuthenticationException ex) {
            loginAttemptService.loginFailed(request.getUsername());
            logger.warn("Login failed for principal: {} - Invalid credentials", request.getUsername());
            return ResponseEntity.status(401).body(ApiResponse.error(401, "Invalid credentials", null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping("/login/verify")
    public ResponseEntity<ApiResponse<AuthResponse>> verifyLoginCode(@Valid @RequestBody LoginCodeRequest request) {
        try {
            AuthResponse response = emailWorkflow.completeLogin(request.challengeId(), request.code());
            ResponseEntity.BodyBuilder responseBuilder = ResponseEntity.ok();
            if (request.trustBrowser()) {
                String trustedToken = trustedBrowserService.createTrustedBrowserToken(
                        response.getUsername(), response.getTenantId());
                responseBuilder.header(
                        HttpHeaders.SET_COOKIE, trustedBrowserService.createCookie(trustedToken).toString());
            }
            return responseBuilder.body(ApiResponse.success(response, "Login successful"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(401).body(ApiResponse.error(
                    401, "Invalid or expired sign-in code", null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping("/register/verify")
    public ResponseEntity<ApiResponse<Object>> verifyRegistration(@Valid @RequestBody AuthTokenRequest request) {
        try {
            emailWorkflow.verifyRegistration(request.token());
            return ResponseEntity.ok(ApiResponse.success(null, "Email verified. You can now sign in."));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping("/register/resend-verification")
    public ResponseEntity<ApiResponse<Object>> resendVerification(
            @Valid @RequestBody ResendVerificationRequest request,
            HttpServletRequest servletRequest) {
        String frontendOrigin = frontendOriginResolver.resolve(servletRequest);
        try {
            emailWorkflow.resendVerification(request.usernameOrEmail(), request.tenantId(), frontendOrigin);
            return ResponseEntity.ok(ApiResponse.success(null, "If the account needs verification, an email will be sent"));
        } catch (MailException ex) {
            logger.error("Unable to send a verification email", ex);
            return ResponseEntity.status(503).body(ApiResponse.error(
                    503, "Unable to send the verification email right now. Please try again later.",
                    null, java.time.Instant.now().toString()));
        } catch (IllegalStateException ex) {
            return ResponseEntity.status(429).body(ApiResponse.error(
                    429, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping("/password/forgot")
    public ResponseEntity<ApiResponse<Object>> requestPasswordReset(
            @Valid @RequestBody AuthEmailRequest request,
            HttpServletRequest servletRequest) {
        try {
            captchaVerificationService.verify(request.captchaToken());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
        String frontendOrigin = frontendOriginResolver.resolve(servletRequest);
        try {
            emailWorkflow.requestPasswordReset(request.emailAddress(), request.tenantId(), frontendOrigin);
            return ResponseEntity.ok(ApiResponse.success(
                    null, "If an active account matches those details, password reset instructions will be sent"));
        } catch (MailException ex) {
            logger.error("Unable to send a password reset email", ex);
            return ResponseEntity.status(503).body(ApiResponse.error(
                    503, "Unable to send password reset instructions right now. Please try again later.",
                    null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping("/password/reset")
    public ResponseEntity<ApiResponse<Object>> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        try {
            emailWorkflow.resetPassword(request.token(), request.password());
            return ResponseEntity.ok(ApiResponse.success(null, "Password updated. You can now sign in."));
        } catch (MailException ex) {
            logger.error("Password was updated, but the security notification email could not be sent", ex);
            return ResponseEntity.status(503).body(ApiResponse.error(
                    503, "Password updated, but the security email could not be sent. You can sign in with the new password.",
                    null, java.time.Instant.now().toString()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
    }

    @PostMapping("/account/recovery/request")
    public ResponseEntity<ApiResponse<Object>> requestAccountRecovery(
            @Valid @RequestBody AccountRecoveryRequest request,
            HttpServletRequest servletRequest) {
        try {
            captchaVerificationService.verify(request.captchaToken());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, java.time.Instant.now().toString()));
        }
        String frontendOrigin = frontendOriginResolver.resolve(servletRequest);
        try {
            emailWorkflow.requestAccountRecovery(request.emailAddress(), frontendOrigin);
            return ResponseEntity.ok(ApiResponse.success(
                    null, "If an account matches, account details and recovery instructions will be sent"));
        } catch (MailException ex) {
            logger.error("Unable to send an account recovery email", ex);
            return ResponseEntity.status(503).body(ApiResponse.error(
                    503, "Unable to send account recovery instructions right now. Please try again later.",
                    null, java.time.Instant.now().toString()));
        }
    }
}
