package com.example.todolist.controller;

import com.example.todolist.dto.ApiResponse;
import com.example.todolist.dto.ChangePasswordRequest;
import com.example.todolist.dto.UpdateProfileRequest;
import com.example.todolist.dto.UserProfileResponse;
import com.example.todolist.config.FrontendOriginResolver;
import com.example.todolist.model.UserAccount;
import com.example.todolist.security.UserPrincipal;
import com.example.todolist.service.AvatarStorageService;
import com.example.todolist.service.AuthEmailWorkflowService;
import com.example.todolist.service.AuthService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;

@RestController
@RequestMapping("/api/users")
public class UserProfileController {
    private static final Logger logger = LoggerFactory.getLogger(UserProfileController.class);
    private final AuthService authService;
    private final AvatarStorageService avatarStorage;
    private final AuthEmailWorkflowService emailWorkflow;
    private final FrontendOriginResolver frontendOriginResolver;

    public UserProfileController(
            AuthService authService,
            AvatarStorageService avatarStorage,
            AuthEmailWorkflowService emailWorkflow,
            FrontendOriginResolver frontendOriginResolver) {
        this.authService = authService;
        this.avatarStorage = avatarStorage;
        this.emailWorkflow = emailWorkflow;
        this.frontendOriginResolver = frontendOriginResolver;
    }

    @GetMapping("/me/profile")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getProfile(Authentication authentication) {
        UserAccount user = currentUser(authentication);
        return ResponseEntity.ok(ApiResponse.success(toResponse(user), "Profile retrieved"));
    }

    @PutMapping("/me/profile")
    public ResponseEntity<ApiResponse<UserProfileResponse>> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        try {
            UserAccount user = currentUser(authentication);
            String previousEmail = user.getEmailAddress();
            String frontendOrigin = previousEmail.equalsIgnoreCase(request.emailAddress())
                    ? null : frontendOriginResolver.resolve(servletRequest);
            user = authService.updateOwnProfile(user.getUsername(), user.getTenantId(), request.name(), request.emailAddress());
            if (!previousEmail.equalsIgnoreCase(user.getEmailAddress())) {
                try {
                    emailWorkflow.sendVerification(user, frontendOrigin);
                } catch (MailException ex) {
                    logger.error("Unable to send email verification after profile email change", ex);
                    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(
                            503, "Profile updated, but email confirmation could not be sent. Please request another email.",
                            null, Instant.now().toString()));
                } catch (IllegalStateException ex) {
                    return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(ApiResponse.error(
                            429, ex.getMessage(), null, Instant.now().toString()));
                }
            }
            return ResponseEntity.ok(ApiResponse.success(toResponse(user), "Profile updated"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, ex.getMessage(), null, Instant.now().toString()));
        }
    }

    @PostMapping("/me/password")
    public ResponseEntity<ApiResponse<Object>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            Authentication authentication) {
        try {
            UserAccount user = currentUser(authentication);
            user = authService.changeOwnPassword(
                    user.getUsername(),
                    user.getTenantId(),
                    request.currentPassword(),
                    request.newPassword());
            emailWorkflow.sendPasswordChanged(user);
            return ResponseEntity.ok(ApiResponse.success(null, "Password changed successfully"));
        } catch (MailException ex) {
            logger.error("Password was changed, but the security notification email could not be sent", ex);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(
                    503, "Password changed, but the security email could not be sent. You can sign in with the new password.",
                    null, Instant.now().toString()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                    400, ex.getMessage(), null, Instant.now().toString()));
        }
    }

    @PostMapping("/me/avatar")
    public ResponseEntity<ApiResponse<UserProfileResponse>> uploadAvatar(
            @RequestParam("file") MultipartFile file, Authentication authentication) {
        UserAccount user = currentUser(authentication);
        String previous = user.getAvatarFileName();
        String filename;
        try {
            filename = avatarStorage.store(file);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, ex.getMessage(), null, Instant.now().toString()));
        }
        user.setAvatarFileName(filename);
        try {
            UserAccount saved = authService.saveMember(user);
            avatarStorage.delete(previous);
            return ResponseEntity.ok(ApiResponse.success(toResponse(saved), "Profile image updated"));
        } catch (RuntimeException ex) {
            avatarStorage.delete(filename);
            throw ex;
        }
    }

    @DeleteMapping("/me/avatar")
    public ResponseEntity<ApiResponse<UserProfileResponse>> removeAvatar(Authentication authentication) {
        UserAccount user = currentUser(authentication);
        String previous = user.getAvatarFileName();
        user.setAvatarFileName(null);
        UserAccount saved = authService.saveMember(user);
        avatarStorage.delete(previous);
        return ResponseEntity.ok(ApiResponse.success(toResponse(saved), "Profile image removed"));
    }

    private UserAccount currentUser(Authentication authentication) {
        String tenantId = authentication.getPrincipal() instanceof UserPrincipal principal
                ? principal.getTenantId() : authService.findByUsername(authentication.getName()).getTenantId();
        return authService.findByUsernameOrEmailAndTenantId(authentication.getName(), tenantId);
    }

    private UserProfileResponse toResponse(UserAccount user) {
        return new UserProfileResponse(
                user.getUsername(), user.getName(), user.getEmailAddress(), user.getRole(),
                user.getAccountStatus(), avatarStorage.dataUrl(user.getAvatarFileName()));
    }
}
