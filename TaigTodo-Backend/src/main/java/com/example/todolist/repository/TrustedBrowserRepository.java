package com.example.todolist.repository;

import com.example.todolist.model.TrustedBrowser;
import java.util.Optional;

public interface TrustedBrowserRepository extends StoreRepository<TrustedBrowser> {
    Optional<TrustedBrowser> findByTokenHashAndUsernameAndTenantId(
            String tokenHash, String username, String tenantId);
}
