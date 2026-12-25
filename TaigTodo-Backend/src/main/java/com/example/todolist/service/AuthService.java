package com.example.todolist.service;

import com.example.todolist.dto.RegisterRequest;
import com.example.todolist.model.UserAccount;
import com.example.todolist.model.TeamRole;
import com.example.todolist.model.Permission;
import com.example.todolist.model.AccountStatus;
import com.example.todolist.dto.CreateMemberRequest;
import com.example.todolist.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final WorkspaceRoleService workspaceRoleService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, WorkspaceRoleService workspaceRoleService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.workspaceRoleService = workspaceRoleService;
    }

    public UserAccount register(RegisterRequest authRequest) {
        if (authRequest.getEmailAddress() == null || authRequest.getEmailAddress().isBlank()) {
            throw new IllegalArgumentException("Email address is required for registration");
        }

        String emailAddress = authRequest.getEmailAddress().trim().toLowerCase();
        if (userRepository.existsByUsernameOrEmailAddress(authRequest.getUsername(), emailAddress)) {
            throw new IllegalArgumentException("Username or email already exists");
        }

        UserAccount user = new UserAccount(
                authRequest.getUsername(),
                passwordEncoder.encode(authRequest.getPassword()),
                authRequest.getTenantId(),
                emailAddress
        );
        user.setName(authRequest.getName());
        TeamRole defaultRole = userRepository.countByTenantId(authRequest.getTenantId()) == 0 ? TeamRole.OWNER : TeamRole.DEVELOPER;
        String role = defaultRole.name();
        user.setRole(role);
        user.setPermissions(Set.of());
        user.setDeniedPermissions(Set.of());
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(false);
        workspaceRoleService.list(authRequest.getTenantId());

        return userRepository.save(user);
    }

    public UserAccount findByUsernameOrEmail(String usernameOrEmail) {
        return userRepository.findByUsernameOrEmailAddress(usernameOrEmail, usernameOrEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    public Optional<UserAccount> findByEmailAddress(String emailAddress) {
        if (emailAddress == null || emailAddress.isBlank()) return Optional.empty();
        String normalizedEmail = emailAddress.trim().toLowerCase();
        return userRepository.findByUsernameOrEmailAddress(normalizedEmail, normalizedEmail)
                .filter(user -> user.getEmailAddress() != null
                        && user.getEmailAddress().equalsIgnoreCase(normalizedEmail));
    }

    public UserAccount findByUsernameOrEmailAndTenantId(String usernameOrEmail, String tenantId) {
        if (usernameOrEmail.contains("@")) {
            return userRepository.findByEmailAddressAndTenantId(usernameOrEmail, tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("User not found for tenant"));
        }
        return userRepository.findByUsernameAndTenantId(usernameOrEmail, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("User not found for tenant"));
    }

    public UserAccount findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    public List<UserAccount> findMembers(String tenantId) {
        return userRepository.findByTenantIdOrderByNameAsc(tenantId).stream().map(member -> {
            if (member.getRole() == null) {
                member.setRole(TeamRole.DEVELOPER.name());
            }
            if (member.getPermissions() == null) {
                member.setPermissions(Set.of());
                userRepository.save(member);
            }
            if (member.getAccountStatus() == null) member.setAccountStatus(AccountStatus.ACTIVE);
            return member;
        }).toList();
    }

    public UserAccount updateMemberRole(
            String username, String tenantId, String role, Set<Permission> permissions, Set<Permission> deniedPermissions) {
        workspaceRoleService.requireRole(tenantId, role);
        UserAccount member = userRepository.findByUsernameAndTenantId(username, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Team member not found"));
        member.setRole(role);
        member.setPermissions(permissions == null ? Set.of() : permissions);
        member.setDeniedPermissions(deniedPermissions == null ? Set.of() : deniedPermissions);
        return userRepository.save(member);
    }

    public UserAccount createMember(CreateMemberRequest request, String tenantId) {
        if (!tenantId.equals(request.getTenantId())) {
            throw new IllegalArgumentException("Member tenant ID must match the current workspace");
        }
        if (userRepository.existsByUsernameOrEmailAddress(request.getUsername(), request.getEmailAddress())) {
            throw new IllegalArgumentException("Username or email already exists");
        }
        UserAccount member = new UserAccount(
                request.getUsername(), passwordEncoder.encode(request.getPassword()),
                tenantId, request.getEmailAddress());
        member.setName(request.getName());
        workspaceRoleService.requireRole(tenantId, request.getRole());
        member.setRole(request.getRole());
        member.setPermissions(request.getPermissions() == null ? Set.of() : request.getPermissions());
        member.setDeniedPermissions(Set.of());
        member.setAccountStatus(AccountStatus.ACTIVE);
        member.setEmailVerified(true);
        return userRepository.save(member);
    }

    public UserAccount saveMember(UserAccount member) {
        return userRepository.save(member);
    }

    public UserAccount changeOwnPassword(
            String username, String tenantId, String currentPassword, String newPassword) {
        UserAccount member = userRepository.findByUsernameAndTenantId(username, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("User not found for workspace"));
        if (member.getPassword() == null || !passwordEncoder.matches(currentPassword, member.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        if (!isStrongPassword(newPassword)) {
            throw new IllegalArgumentException(
                    "Password must include uppercase, lowercase, a number, and a special character");
        }
        if (passwordEncoder.matches(newPassword, member.getPassword())) {
            throw new IllegalArgumentException("Choose a password you have not used before");
        }
        member.setPassword(passwordEncoder.encode(newPassword));
        return userRepository.save(member);
    }

    public UserAccount updateOwnProfile(String username, String tenantId, String name, String emailAddress) {
        UserAccount member = userRepository.findByUsernameAndTenantId(username, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("User not found for tenant"));
        if (!member.getEmailAddress().equalsIgnoreCase(emailAddress)
                && userRepository.existsByEmailAddress(emailAddress)) {
            throw new IllegalArgumentException("Email address is already in use");
        }
        member.setName(name.trim());
        String normalizedEmail = emailAddress.trim().toLowerCase();
        if (!member.getEmailAddress().equalsIgnoreCase(normalizedEmail)) {
            member.setEmailAddress(normalizedEmail);
            member.setEmailVerified(false);
        }
        return userRepository.save(member);
    }

    public UserAccount updateMemberProfile(
            String username, String tenantId, String name, String emailAddress,
            String newUsername, String temporaryPassword) {
        UserAccount member = userRepository.findByUsernameAndTenantId(username, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("User not found for tenant"));
        String normalizedUsername = newUsername.trim();
        if (normalizedUsername.length() < 3 || normalizedUsername.length() > 100) {
            throw new IllegalArgumentException("Username must be between 3 and 100 characters");
        }
        if (!member.getUsername().equals(normalizedUsername)
                && userRepository.findByUsername(normalizedUsername).isPresent()) {
            throw new IllegalArgumentException("Username is already in use");
        }
        String normalizedEmail = emailAddress.trim().toLowerCase();
        if (!member.getEmailAddress().equalsIgnoreCase(normalizedEmail)
                && userRepository.existsByEmailAddress(normalizedEmail)) {
            throw new IllegalArgumentException("Email address is already in use");
        }
        member.setUsername(normalizedUsername);
        member.setName(name.trim());
        if (!member.getEmailAddress().equalsIgnoreCase(normalizedEmail)) {
            member.setEmailAddress(normalizedEmail);
            member.setEmailVerified(false);
        }
        if (temporaryPassword != null) {
            if (temporaryPassword.isBlank() || temporaryPassword.length() < 8 || temporaryPassword.length() > 128) {
                throw new IllegalArgumentException("Temporary password must be between 8 and 128 characters");
            }
            member.setPassword(passwordEncoder.encode(temporaryPassword));
        }
        return userRepository.save(member);
    }

    public void deleteMember(String username, String tenantId) {
        UserAccount member = userRepository.findByUsernameAndTenantId(username, tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Team member not found"));
        userRepository.delete(member);
    }

    public boolean hasPermission(String username, String tenantId, Permission permission) {
        UserAccount member = findByUsernameOrEmailAndTenantId(username, tenantId);
        return hasPermission(member, permission);
    }

    public boolean hasPermission(UserAccount member, Permission permission) {
        return member.getAccountStatus() == AccountStatus.ACTIVE
                && workspaceRoleService.effectivePermissions(member).contains(permission);
    }

    private boolean isStrongPassword(String password) {
        return password != null && password.length() >= 8 && password.length() <= 128
                && password.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$");
    }
}
