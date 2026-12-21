package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.UserCreationRequest;
import com.devteria.identity_service.dto.request.UserUpdateRequest;
import com.devteria.identity_service.dto.response.PageDTO;
import com.devteria.identity_service.dto.response.UserCredentialDTO;
import com.devteria.identity_service.dto.response.UserDTO;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.Role;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.mapper.UserMapper;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import com.devteria.identity_service.util.Texts;
import jakarta.persistence.criteria.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** AD-01: account management. Admin only. Accounts are never deleted, only locked. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@PreAuthorize("hasRole('ADMIN')")
public class UserService {
    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;
    PasswordPolicy passwordPolicy;
    AuditService auditService;
    CurrentUserProvider currentUserProvider;

    @Transactional
    public UserCredentialDTO createUser(UserCreationRequest request) {
        String username = Usernames.normalize(request.getUsername());
        Usernames.validate(username, request.getRole());
        if (userRepository.existsByUsername(username)) {
            throw new AppException(ErrorCode.USER_EXISTED);
        }

        String phone = Texts.trimToNull(request.getPhone());
        String email = Texts.trimToNull(request.getEmail());
        // The username is usually the contact number or email; fill it in when the Admin left it out.
        if (phone == null && Usernames.isPhone(username)) {
            phone = username;
        }
        if (email == null && Usernames.isEmail(username)) {
            email = username;
        }

        String temporaryPassword = passwordPolicy.generateTemporary();
        User user = userRepository.save(User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(temporaryPassword))
                .role(request.getRole())
                .status(UserStatus.ACTIVE)
                .mustChangePassword(true)
                .fullName(Texts.trimToNull(request.getFullName()))
                .phone(phone)
                .email(email == null ? null : email.toLowerCase(Locale.ROOT))
                .build());

        auditService.record(AuditAction.CREATE, AuditService.USERS_TABLE, user.getId(), null, UserSnapshot.of(user));
        return new UserCredentialDTO(userMapper.toUserDTO(user), temporaryPassword);
    }

    @Transactional(readOnly = true)
    public PageDTO<UserDTO> getUsers(Role role, UserStatus status, String query, Pageable pageable) {
        Specification<User> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            String text = Texts.trimToNull(query);
            if (text != null) {
                String like = "%" + text.toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("username")), like),
                        cb.like(cb.lower(root.get("fullName")), like),
                        cb.like(cb.lower(root.get("phone")), like),
                        cb.like(cb.lower(root.get("email")), like)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageDTO.of(userRepository.findAll(spec, pageable), userMapper::toUserDTO);
    }

    @Transactional(readOnly = true)
    public UserDTO getUser(String userId) {
        return userMapper.toUserDTO(findUser(userId));
    }

    @Transactional
    public UserDTO updateUser(String userId, UserUpdateRequest request) {
        User user = findUser(userId);
        UserSnapshot before = UserSnapshot.of(user);
        applyContact(user, request);
        userRepository.save(user);
        auditService.record(AuditAction.UPDATE, AuditService.USERS_TABLE, user.getId(), before, UserSnapshot.of(user));
        return userMapper.toUserDTO(user);
    }

    @Transactional
    public UserDTO lockUser(String userId) {
        User user = findUser(userId);
        if (user.getId().equals(currentUserProvider.getCurrentUser().getId())) {
            throw new AppException(ErrorCode.CANNOT_LOCK_SELF);
        }
        UserSnapshot before = UserSnapshot.of(user);
        user.setStatus(UserStatus.LOCKED);
        userRepository.save(user);
        auditService.record(AuditAction.LOCK, AuditService.USERS_TABLE, user.getId(), before, UserSnapshot.of(user));
        return userMapper.toUserDTO(user);
    }

    /** Lifts both the Admin lock and the temporary lock after failed logins. */
    @Transactional
    public UserDTO unlockUser(String userId) {
        User user = findUser(userId);
        UserSnapshot before = UserSnapshot.of(user);
        user.setStatus(UserStatus.ACTIVE);
        user.setLockedUntil(null);
        user.setFailedLoginCount(0);
        userRepository.save(user);
        auditService.record(AuditAction.UNLOCK, AuditService.USERS_TABLE, user.getId(), before, UserSnapshot.of(user));
        return userMapper.toUserDTO(user);
    }

    /** "Forgot password" in phase 1: the Admin issues a new temporary password, which must be changed at next login. */
    @Transactional
    public UserCredentialDTO resetPassword(String userId) {
        User user = findUser(userId);
        UserSnapshot before = UserSnapshot.of(user);
        String temporaryPassword = passwordPolicy.generateTemporary();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.setLockedUntil(null);
        user.setFailedLoginCount(0);
        userRepository.save(user);
        auditService.record(AuditAction.RESET_PASSWORD, AuditService.USERS_TABLE, user.getId(), before,
                UserSnapshot.of(user));
        return new UserCredentialDTO(userMapper.toUserDTO(user), temporaryPassword);
    }

    static void applyContact(User user, UserUpdateRequest request) {
        user.setFullName(Texts.trimToNull(request.getFullName()));
        user.setPhone(Texts.trimToNull(request.getPhone()));
        String email = Texts.trimToNull(request.getEmail());
        user.setEmail(email == null ? null : email.toLowerCase(Locale.ROOT));
    }

    private User findUser(String userId) {
        return userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.USER_NOT_FOUND));
    }
}
