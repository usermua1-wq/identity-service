package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    /** BR-01: unique. ADMIN: any name; TEACHER and FAMILY: a phone number or an email. */
    @Column(nullable = false, unique = true)
    String username;

    @Column(nullable = false)
    String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    UserStatus status = UserStatus.ACTIVE;

    boolean mustChangePassword;

    int failedLoginCount;

    /** Set after too many failed logins (BR-02); the account can't log in before this time. */
    Instant lockedUntil;

    Instant lastLogin;

    @CreationTimestamp
    @Column(updatable = false)
    Instant createdAt;

    // Contact details, all optional. Each role edits its own through /me.
    String fullName;
    String phone;
    String email;
}
