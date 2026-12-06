package com.example.todolist.dto;

public class AuthResponse {

    private String username;
    private String tenantId;
    private String token;
    private boolean requiresEmailCode;
    private boolean emailVerificationRequired;
    private boolean registrationPending;
    private String challengeId;

    public AuthResponse(String username, String tenantId, String token) {
        this(username, tenantId, token, false, false, false, null);
    }

    public AuthResponse(
            String username, String tenantId, String token, boolean requiresEmailCode,
            boolean emailVerificationRequired, boolean registrationPending, String challengeId) {
        this.username = username;
        this.tenantId = tenantId;
        this.token = token;
        this.requiresEmailCode = requiresEmailCode;
        this.emailVerificationRequired = emailVerificationRequired;
        this.registrationPending = registrationPending;
        this.challengeId = challengeId;
    }

    public String getUsername() {
        return username;
    }

    public String getTenantId() {
        return tenantId;
    }

    public String getToken() {
        return token;
    }

    public boolean isRequiresEmailCode() { return requiresEmailCode; }
    public boolean isEmailVerificationRequired() { return emailVerificationRequired; }
    public boolean isRegistrationPending() { return registrationPending; }
    public String getChallengeId() { return challengeId; }
}
