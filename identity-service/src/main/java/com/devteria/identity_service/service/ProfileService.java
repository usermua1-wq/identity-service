package com.devteria.identity_service.service;

import com.devteria.identity_service.dto.request.ChangePasswordRequest;
import com.devteria.identity_service.dto.request.UserUpdateRequest;
import com.devteria.identity_service.dto.response.UserDTO;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.mapper.UserMapper;
import com.devteria.identity_service.repository.UserRepository;
import com.devteria.identity_service.security.CurrentUserProvider;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The logged-in user's own account: profile and password. Every role can use it. */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ProfileService {
    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;
    PasswordPolicy passwordPolicy;
    AuditService auditService;
    CurrentUserProvider currentUserProvider;

    @Transactional(readOnly = true)
    public UserDTO getMyProfile() {
        return userMapper.toUserDTO(currentUserProvider.getCurrentUser());
    }

    @Transactional
    public UserDTO updateMyProfile(UserUpdateRequest request) {
        User user = currentUserProvider.getCurrentUser();
        UserSnapshot before = UserSnapshot.of(user);
        UserService.applyContact(user, request);
        userRepository.save(user);
        auditService.record(AuditAction.UPDATE, AuditService.USERS_TABLE, user.getId(), before, UserSnapshot.of(user));
        return userMapper.toUserDTO(user);
    }

    @Transactional
    public void changeMyPassword(ChangePasswordRequest request) {
        User user = currentUserProvider.getCurrentUser();
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new AppException(ErrorCode.WRONG_CURRENT_PASSWORD);
        }
        if (request.getNewPassword().equals(request.getCurrentPassword())) {
            throw new AppException(ErrorCode.PASSWORD_UNCHANGED);
        }
        passwordPolicy.check(request.getNewPassword());

        UserSnapshot before = UserSnapshot.of(user);
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        auditService.record(AuditAction.CHANGE_PASSWORD, AuditService.USERS_TABLE, user.getId(), before,
                UserSnapshot.of(user));
    }
}
