package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.AuthResponse;
import com.example.todolist.dto.RegisterRequest;
import com.example.todolist.dto.SocialSignupContext;
import com.example.todolist.dto.SocialSignupContextRequest;
import com.example.todolist.dto.SocialSignupRequest;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.model.UserAccount;
import com.example.todolist.security.JwtTokenProvider;
import com.example.todolist.service.AuthService;
import com.example.todolist.service.CaptchaVerificationService;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import jakarta.validation.Valid;

import java.net.URI;
import java.time.Duration;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@Validated
@RequestMapping("/api/auth/oauth")
public class OAuthController {
    private static final Logger logger = LoggerFactory.getLogger(OAuthController.class);
    private static final String STATE_COOKIE_NAME = "TAIGTODO_OAUTH_STATE";
    private static final Duration OAUTH_TTL = Duration.ofMinutes(10);
    private static final SecureRandom RANDOM = new SecureRandom();
    private final AuthService authService;
    private final JwtTokenProvider jwtTokenProvider;
    private final CaptchaVerificationService captchaVerificationService;
    private final RestTemplate restTemplate = new RestTemplate();
    private final String frontendUrl;
    private final String redirectBase;
    private final String googleClientId;
    private final String googleClientSecret;
    private final String githubClientId;
    private final String githubClientSecret;
    private final String linkedinClientId;
    private final String linkedinClientSecret;
    private final boolean stateCookieSecure;
    private final Map<String, OAuthState> states = new ConcurrentHashMap<>();
    private final Map<String, PendingSocialSignup> pendingSocialSignups = new ConcurrentHashMap<>();

    public OAuthController(
            AuthService authService,
            JwtTokenProvider jwtTokenProvider,
            CaptchaVerificationService captchaVerificationService,
            @Value("${app.frontend-url}") String frontendUrl,
            @Value("${app.oauth.redirect-base:http://localhost:8080/api/auth/oauth}") String redirectBase,
            @Value("${app.oauth.google.client-id:}") String googleClientId,
            @Value("${app.oauth.google.client-secret:}") String googleClientSecret,
            @Value("${app.oauth.github.client-id:}") String githubClientId,
            @Value("${app.oauth.github.client-secret:}") String githubClientSecret,
            @Value("${app.oauth.linkedin.client-id:}") String linkedinClientId,
            @Value("${app.oauth.linkedin.client-secret:}") String linkedinClientSecret,
            @Value("${app.oauth.state-cookie-secure:false}") boolean stateCookieSecure) {
        this.authService = authService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.captchaVerificationService = captchaVerificationService;
        this.frontendUrl = frontendUrl;
        this.redirectBase = redirectBase.replaceAll("/+$", "");
        this.googleClientId = googleClientId;
        this.googleClientSecret = googleClientSecret;
        this.githubClientId = githubClientId;
        this.githubClientSecret = githubClientSecret;
        this.linkedinClientId = linkedinClientId;
        this.linkedinClientSecret = linkedinClientSecret;
        this.stateCookieSecure = stateCookieSecure;
    }

    @GetMapping("/{provider}/start")
    public ResponseEntity<Void> start(@PathVariable String provider) {
        provider = normalizeProvider(provider);
        if (provider == null) {
            return ResponseEntity.status(302).location(URI.create(frontendUrl + "/login?oauthError=invalid-request")).build();
        }
        if (("google".equals(provider) && !credentialsConfigured(googleClientId, googleClientSecret))
                || ("github".equals(provider) && !credentialsConfigured(githubClientId, githubClientSecret))
                || ("linkedin".equals(provider) && !credentialsConfigured(linkedinClientId, linkedinClientSecret))) {
            return oauthError("not-configured");
        }
        String state = UUID.randomUUID().toString();
        states.put(state, new OAuthState(provider, Instant.now().plus(OAUTH_TTL)));
        states.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(Instant.now()));
        removeExpiredPendingSignups();

        URI location;
        if ("google".equals(provider)) {
            location = UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                    .queryParam("client_id", googleClientId)
                    .queryParam("redirect_uri", redirectBase + "/google/callback")
                    .queryParam("response_type", "code")
                    .queryParam("scope", "openid email profile")
                    .queryParam("state", state)
                    .build().toUri();
        } else if ("github".equals(provider)) {
            location = UriComponentsBuilder.fromUriString("https://github.com/login/oauth/authorize")
                    .queryParam("client_id", githubClientId)
                    .queryParam("redirect_uri", redirectBase + "/github/callback")
                    .queryParam("scope", "read:user user:email")
                    .queryParam("state", state)
                    .build().toUri();
        } else {
            location = UriComponentsBuilder.fromUriString("https://www.linkedin.com/oauth/v2/authorization")
                    .queryParam("response_type", "code")
                    .queryParam("client_id", linkedinClientId)
                    .queryParam("redirect_uri", redirectBase + "/linkedin/callback")
                    .queryParam("scope", "openid profile email")
                    .queryParam("state", state)
                    .build().toUri();
        }
        return ResponseEntity.status(302)
                .location(location)
                .header(HttpHeaders.SET_COOKIE, stateCookie(state).toString())
                .build();
    }

    @GetMapping("/{provider}/callback")
    public ResponseEntity<Void> callback(
            @PathVariable String provider,
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "error", required = false) String error,
            @CookieValue(value = STATE_COOKIE_NAME, required = false) String browserState) {
        provider = normalizeProvider(provider);
        OAuthState oauthState = state == null ? null : states.remove(state);
        if (error != null || provider == null || oauthState == null
                || !state.equals(browserState)
                || oauthState.expiresAt().isBefore(Instant.now())
                || !oauthState.provider().equals(provider)
                || code == null || code.isBlank()) {
            return oauthError("oauth-denied");
        }
        try {
            ProviderIdentity identity = exchangeIdentity(provider, code);
            if (identity == null || identity.email() == null || identity.email().isBlank()) {
                return oauthError("email-unavailable");
            }
            if (!identity.emailVerified()) return oauthError("email-unverified");
            Optional<UserAccount> existing = authService.findByEmailAddress(identity.email());
            if (existing.isEmpty()) return socialSignupRedirect(identity);

            UserAccount user = existing.get();
            if (user.getAccountStatus() != AccountStatus.ACTIVE) {
                return oauthError("account-disabled");
            }
            if (!user.isEmailVerified()) {
                user.setEmailVerified(true);
                user = authService.saveMember(user);
            }
            String token = jwtTokenProvider.generateToken(user);
            URI callback = UriComponentsBuilder.fromUriString(frontendUrl)
                    .path("/oauth/callback")
                    .fragment(UriComponentsBuilder.newInstance()
                            .queryParam("access_token", token)
                            .queryParam("username", user.getUsername())
                            .queryParam("tenantId", user.getTenantId())
                            .build().toUriString())
                    .build().toUri();
            return ResponseEntity.status(302)
                    .location(callback)
                    .header(HttpHeaders.SET_COOKIE, expiredStateCookie().toString())
                    .build();
        } catch (Exception ex) {
            logger.warn("Social sign-in failed for provider {} ({})",
                    provider, ex.getClass().getSimpleName());
            return oauthError("oauth-failed");
        }
    }

    private ProviderIdentity exchangeIdentity(String provider, String code) {
        if ("google".equals(provider)) {
            if (googleClientSecret == null || googleClientSecret.isBlank()) return null;
            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("code", code);
            body.add("client_id", googleClientId);
            body.add("client_secret", googleClientSecret);
            body.add("redirect_uri", redirectBase + "/google/callback");
            body.add("grant_type", "authorization_code");
            Map<?, ?> token = restTemplate.postForObject(
                    "https://oauth2.googleapis.com/token",
                    new HttpEntity<>(body, formHeaders()),
                    Map.class);
            if (token == null) return null;
            HttpHeaders headers = bearerHeaders(token.get("access_token"));
            Map<?, ?> profile = restTemplate.exchange(
                    "https://openidconnect.googleapis.com/v1/userinfo",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class).getBody();
            return profile == null ? null : new ProviderIdentity(
                    normalized(profile.get("email")),
                    normalizedName(profile.get("name"), null, profile.get("email")),
                    Boolean.TRUE.equals(profile.get("email_verified")));
        }
        if ("github".equals(provider)) {
            if (githubClientSecret == null || githubClientSecret.isBlank()) return null;
            HttpHeaders tokenHeaders = formHeaders();
            tokenHeaders.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("code", code);
            body.add("client_id", githubClientId);
            body.add("client_secret", githubClientSecret);
            body.add("redirect_uri", redirectBase + "/github/callback");
            Map<?, ?> token = restTemplate.postForObject(
                    "https://github.com/login/oauth/access_token",
                    new HttpEntity<>(body, tokenHeaders),
                    Map.class);
            if (token == null) return null;
            HttpHeaders headers = bearerHeaders(token.get("access_token"));
            headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
            Map<?, ?> profile = restTemplate.exchange(
                    "https://api.github.com/user",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map.class).getBody();
            Map<?, ?>[] emails = restTemplate.exchange(
                    "https://api.github.com/user/emails",
                    HttpMethod.GET,
                    new HttpEntity<>(headers),
                    Map[].class).getBody();
            if (emails == null) return null;
            for (Map<?, ?> email : emails) {
                if (Boolean.TRUE.equals(email.get("verified"))
                        && Boolean.TRUE.equals(email.get("primary"))) {
                    return new ProviderIdentity(
                            normalized(email.get("email")),
                            normalizedName(
                                    profile == null ? null : profile.get("name"),
                                    profile == null ? null : profile.get("login"),
                                            email.get("email")),
                                    true,
                                    profile == null || profile.get("login") == null
                                            ? null : profile.get("login").toString());
                }
            }
            return null;
        }
        if (linkedinClientSecret == null || linkedinClientSecret.isBlank()) return null;
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("code", code);
        body.add("client_id", linkedinClientId);
        body.add("client_secret", linkedinClientSecret);
        body.add("redirect_uri", redirectBase + "/linkedin/callback");
        body.add("grant_type", "authorization_code");
        Map<?, ?> token = restTemplate.postForObject(
                "https://www.linkedin.com/oauth/v2/accessToken",
                new HttpEntity<>(body, formHeaders()),
                Map.class);
        if (token == null) return null;
        HttpHeaders headers = bearerHeaders(token.get("access_token"));
        Map<?, ?> profile = restTemplate.exchange(
                "https://api.linkedin.com/v2/userinfo",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                Map.class).getBody();
        return profile == null ? null : new ProviderIdentity(
                normalized(profile.get("email")),
                normalizedName(profile.get("name"), null, profile.get("email")),
                Boolean.TRUE.equals(profile.get("email_verified")));
    }

    @PostMapping("/signup/context")
    public ResponseEntity<ApiResponse<SocialSignupContext>> signupContext(
            @Valid @RequestBody SocialSignupContextRequest request) {
        PendingSocialSignup pending = getPendingSignup(request.signupToken());
        if (pending == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, "This social registration has expired. Start again.", null, Instant.now().toString()));
        }
        SocialSignupContext context = new SocialSignupContext(
                pending.identity().email(),
                pending.identity().name(),
                suggestedUsername(pending.identity()));
        return ResponseEntity.ok(ApiResponse.success(context, "Social account details"));
    }

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<AuthResponse>> completeSignup(
            @Valid @RequestBody SocialSignupRequest request) {
        try {
            captchaVerificationService.verify(request.captchaToken());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, Instant.now().toString()));
        }

        PendingSocialSignup pending = getPendingSignup(request.signupToken());
        if (pending == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, "This social registration has expired. Start again.", null, Instant.now().toString()));
        }

        synchronized (pending) {
            if (pendingSocialSignups.get(request.signupToken()) != pending
                    || pending.expiresAt().isBefore(Instant.now())) {
                pendingSocialSignups.remove(request.signupToken(), pending);
                return ResponseEntity.badRequest().body(ApiResponse.error(
                        400, "This social registration has expired. Start again.", null, Instant.now().toString()));
            }
            RegisterRequest registration = new RegisterRequest();
            registration.setUsername(request.username().trim());
            registration.setPassword(request.password());
            registration.setTenantId(request.tenantId().trim());
            registration.setEmailAddress(pending.identity().email());
            registration.setName(pending.identity().name());

            try {
                UserAccount user = authService.register(registration);
                user.setEmailVerified(true);
                user = authService.saveMember(user);
                pendingSocialSignups.remove(request.signupToken(), pending);
                AuthResponse response = new AuthResponse(
                        user.getUsername(),
                        user.getTenantId(),
                        jwtTokenProvider.generateToken(user));
                return ResponseEntity.ok(ApiResponse.success(response, "Social account created"));
            } catch (IllegalArgumentException ex) {
                return ResponseEntity.status(409).body(ApiResponse.error(
                        409, "That username or email is already in use. Choose another username or sign in.",
                        null, Instant.now().toString()));
            }
        }
    }

    private ResponseEntity<Void> socialSignupRedirect(ProviderIdentity identity) {
        String signupToken = createPendingSignupToken();
        pendingSocialSignups.put(signupToken, new PendingSocialSignup(identity, Instant.now().plus(OAUTH_TTL)));
        URI callback = UriComponentsBuilder.fromUriString(frontendUrl)
                .path("/oauth/callback")
                .fragment(UriComponentsBuilder.newInstance()
                        .queryParam("signup_token", signupToken)
                        .build().toUriString())
                .build().toUri();
        return ResponseEntity.status(302)
                .location(callback)
                .header(HttpHeaders.SET_COOKIE, expiredStateCookie().toString())
                .build();
    }

    private String createPendingSignupToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private PendingSocialSignup getPendingSignup(String signupToken) {
        if (signupToken == null) return null;
        PendingSocialSignup pending = pendingSocialSignups.get(signupToken);
        if (pending != null && pending.expiresAt().isBefore(Instant.now())) {
            pendingSocialSignups.remove(signupToken, pending);
            return null;
        }
        return pending;
    }

    private void removeExpiredPendingSignups() {
        Instant now = Instant.now();
        pendingSocialSignups.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
    }

    private String suggestedUsername(ProviderIdentity identity) {
        String source = identity.suggestedUsername();
        if (source == null || source.isBlank()) {
            source = identity.email().substring(0, identity.email().indexOf('@'));
        }
        String username = source.replaceAll("[^A-Za-z0-9_.-]", "");
        if (username.length() < 3) username = "member";
        if (username.length() > 80) username = username.substring(0, 80);
        return username;
    }

    private String normalizedName(Object preferred, Object fallback, Object email) {
        for (Object value : new Object[] { preferred, fallback }) {
            if (value != null && !value.toString().isBlank()) {
                String name = value.toString().trim();
                return name.length() > 200 ? name.substring(0, 200) : name;
            }
        }
        String normalizedEmail = normalized(email);
        if (normalizedEmail == null || !normalizedEmail.contains("@")) return "TaigTodo User";
        return normalizedEmail.substring(0, normalizedEmail.indexOf('@'));
    }

    private ResponseEntity<Void> oauthError(String reason) {
        URI location = URI.create(frontendUrl + "/login?oauthError=" + reason);
        return ResponseEntity.status(302)
                .location(location)
                .header(HttpHeaders.SET_COOKIE, expiredStateCookie().toString())
                .build();
    }

    private ResponseCookie stateCookie(String state) {
        return ResponseCookie.from(STATE_COOKIE_NAME, state)
                .httpOnly(true)
                .secure(stateCookieSecure)
                .sameSite("Lax")
                .path("/api/auth/oauth")
                .maxAge(600)
                .build();
    }

    private ResponseCookie expiredStateCookie() {
        return ResponseCookie.from(STATE_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(stateCookieSecure)
                .sameSite("Lax")
                .path("/api/auth/oauth")
                .maxAge(0)
                .build();
    }

    private boolean credentialsConfigured(String clientId, String clientSecret) {
        return clientId != null && !clientId.isBlank()
                && clientSecret != null && !clientSecret.isBlank();
    }

    private HttpHeaders formHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        return headers;
    }

    private HttpHeaders bearerHeaders(Object accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken == null ? "" : accessToken.toString());
        return headers;
    }

    private String normalizeProvider(String provider) {
        if (provider == null) return null;
        return switch (provider.toLowerCase()) {
            case "google", "github", "linkedin" -> provider.toLowerCase();
            default -> null;
        };
    }

    private String normalized(Object value) {
        if (value == null) return null;
        String email = value.toString().trim().toLowerCase();
        int separator = email.indexOf('@');
        return separator <= 0 || separator == email.length() - 1 || email.length() > 254 ? null : email;
    }

    record ProviderIdentity(String email, String name, boolean emailVerified, String suggestedUsername) {
        ProviderIdentity(String email, String name, boolean emailVerified) {
            this(email, name, emailVerified, null);
        }
    }

    private record OAuthState(String provider, Instant expiresAt) {}
    record PendingSocialSignup(ProviderIdentity identity, Instant expiresAt) {}
}
