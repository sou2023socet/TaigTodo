package com.example.todolist.service;

import com.example.todolist.model.UserAccount;
import com.example.todolist.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private WorkspaceRoleService workspaceRoleService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, workspaceRoleService);
    }

    @Test
    void updatesUsernameAndStoresOnlyTheEncodedTemporaryPassword() {
        UserAccount member = member();
        when(userRepository.findByUsernameAndTenantId("owner", "tenant"))
                .thenReturn(Optional.of(member));
        when(userRepository.findByUsername("new-owner")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("temporary-password")).thenReturn("encoded-password");
        when(userRepository.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserAccount updated = authService.updateMemberProfile(
                "owner", "tenant", " Workspace Owner ", "OWNER@example.com",
                " new-owner ", "temporary-password");

        assertEquals("new-owner", updated.getUsername());
        assertEquals("Workspace Owner", updated.getName());
        assertEquals("owner@example.com", updated.getEmailAddress());
        assertEquals("encoded-password", updated.getPassword());
        verify(passwordEncoder).encode("temporary-password");
    }

    @Test
    void leavesPasswordUnchangedWhenNoTemporaryPasswordIsProvided() {
        UserAccount member = member();
        when(userRepository.findByUsernameAndTenantId("owner", "tenant"))
                .thenReturn(Optional.of(member));
        when(userRepository.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserAccount updated = authService.updateMemberProfile(
                "owner", "tenant", "Owner", "owner@example.com", "owner", null);

        assertEquals("old-hash", updated.getPassword());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void rejectsAnotherMembersUsername() {
        when(userRepository.findByUsernameAndTenantId("owner", "tenant"))
                .thenReturn(Optional.of(member()));
        when(userRepository.findByUsername("taken"))
                .thenReturn(Optional.of(new UserAccount("taken", "hash", "tenant", "taken@example.com")));

        assertThrows(IllegalArgumentException.class, () -> authService.updateMemberProfile(
                "owner", "tenant", "Owner", "owner@example.com", "taken", null));
        verify(userRepository, never()).save(any(UserAccount.class));
    }

    private UserAccount member() {
        return new UserAccount("owner", "old-hash", "tenant", "owner@example.com");
    }
}
