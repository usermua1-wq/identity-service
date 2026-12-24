package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String>, JpaSpecificationExecutor<User> {
    boolean existsByUsername(String username);
    boolean existsByRole(Role role);
    java.util.List<User> findByRole(Role role);
    Optional<User> findByUsername(String username);

    /** Phase 6: active accounts of one role, by name (message contacts). */
    java.util.List<User> findByRoleAndStatusOrderByFullNameAscUsernameAsc(Role role,
            com.devteria.identity_service.enums.UserStatus status);
}
