package com.example.todolist.repository;

import com.example.todolist.model.UserAccount;
import java.util.Optional;
import java.util.List;

public interface UserRepository extends StoreRepository<UserAccount> {
    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByUsernameOrEmailAddress(String username, String emailAddress);
    Optional<UserAccount> findByUsernameAndTenantId(String username, String tenantId);
    Optional<UserAccount> findByEmailAddressAndTenantId(String emailAddress, String tenantId);
    boolean existsByUsernameOrEmailAddress(String username, String emailAddress);
    boolean existsByEmailAddress(String emailAddress);
    List<UserAccount> findByTenantIdOrderByNameAsc(String tenantId);
    long countByTenantId(String tenantId);
}
