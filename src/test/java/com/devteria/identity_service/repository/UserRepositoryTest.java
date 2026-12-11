package com.devteria.identity_service.repository;

import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@DisplayName("UserRepository Tests")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .username("0912345678")
                .passwordHash("encoded-password")
                .role(Role.FAMILY)
                .fullName("Test User")
                .build();
    }

    @Test
    @DisplayName("Saves a user with defaults: ACTIVE, no failed logins, creation time set")
    void testSaveUser() {
        User savedUser = userRepository.saveAndFlush(testUser);

        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(savedUser.getFailedLoginCount()).isZero();
        assertThat(savedUser.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Finds a user by username")
    void testFindUserByUsername() {
        userRepository.save(testUser);

        Optional<User> foundUser = userRepository.findByUsername("0912345678");

        assertThat(foundUser).isPresent();
        assertThat(foundUser.get().getRole()).isEqualTo(Role.FAMILY);
    }

    @Test
    @DisplayName("existsByUsername and existsByRole")
    void testExists() {
        assertThat(userRepository.existsByUsername("0912345678")).isFalse();
        assertThat(userRepository.existsByRole(Role.FAMILY)).isFalse();

        userRepository.save(testUser);

        assertThat(userRepository.existsByUsername("0912345678")).isTrue();
        assertThat(userRepository.existsByRole(Role.FAMILY)).isTrue();
        assertThat(userRepository.existsByRole(Role.ADMIN)).isFalse();
    }

    @Test
    @DisplayName("The database rejects a second user with the same username (BR-01)")
    void testUsernameIsUnique() {
        userRepository.saveAndFlush(testUser);
        User duplicate = User.builder().username("0912345678").passwordHash("x").role(Role.TEACHER).build();

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
