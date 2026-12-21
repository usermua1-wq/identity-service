package com.devteria.identity_service.service;

import com.devteria.identity_service.configuration.AppSecurityProperties;
import com.devteria.identity_service.dto.request.AuthenticationRequest;
import com.devteria.identity_service.dto.request.VerifyTokenRequest;
import com.devteria.identity_service.dto.response.AuthenticationDTO;
import com.devteria.identity_service.dto.response.VerifyTokenDTO;
import com.devteria.identity_service.entity.InvalidatedToken;
import com.devteria.identity_service.entity.User;
import com.devteria.identity_service.enums.AuditAction;
import com.devteria.identity_service.enums.UserStatus;
import com.devteria.identity_service.exception.AppException;
import com.devteria.identity_service.exception.ErrorCode;
import com.devteria.identity_service.repository.InvalidatedTokenRepository;
import com.devteria.identity_service.repository.UserRepository;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.ParseException;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationService {
    private static final DateTimeFormatter LOCKED_UNTIL_FORMAT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    UserRepository userRepository;
    InvalidatedTokenRepository invalidatedTokenRepository;
    PasswordEncoder passwordEncoder;
    AppSecurityProperties securityProperties;
    AuditService auditService;
    Clock clock;

    @NonFinal
    @Value("${spring.jwt.signingKey}")
    protected String SIGNED_KEY;
    @NonFinal
    @Value("${spring.jwt.token-duration}")
    protected long TOKEN_DURATION;
    @NonFinal
    @Value("${spring.jwt.refreshable-duration}")
    protected long REFRESHABLE_DURATION;

    /**
     * Logs in. BR-02: after maxFailedLogins wrong passwords in a row the account is locked for lockDuration.
     * The failed-login count is saved even though the call ends with an exception, hence noRollbackFor.
     */
    @Transactional(noRollbackFor = AppException.class)
    public AuthenticationDTO authenticate(AuthenticationRequest request) {
        // An unknown username gets the same answer as a wrong password, so usernames can't be probed.
        User user = userRepository.findByUsername(Usernames.normalize(request.getUsername()))
                .orElseThrow(() -> new AppException(ErrorCode.WRONG_PASSWORD));
        Instant now = clock.instant();

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AppException(ErrorCode.ACCOUNT_LOCKED);
        }
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw temporarilyLocked(user.getLockedUntil());
        }

        if (request.getPassword() == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            int failures = user.getFailedLoginCount() + 1;
            if (failures >= securityProperties.maxFailedLogins()) {
                UserSnapshot before = UserSnapshot.of(user);
                user.setFailedLoginCount(0);
                user.setLockedUntil(now.plus(securityProperties.lockDuration()));
                userRepository.save(user);
                auditService.record(AuditAction.AUTO_LOCK, AuditService.USERS_TABLE, user.getId(), before,
                        UserSnapshot.of(user));
                throw temporarilyLocked(user.getLockedUntil());
            }
            user.setFailedLoginCount(failures);
            userRepository.save(user);
            throw new AppException(ErrorCode.WRONG_PASSWORD);
        }

        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        user.setLastLogin(now);
        userRepository.save(user);
        return authenticated(user);
    }

    public void logout(VerifyTokenRequest request) throws ParseException, JOSEException {
        try {
            // Accept any token that could still be refreshed, so logging out also stops it being refreshed.
            var signedToken = verify(request.getToken(), true);
            String jti = signedToken.getJWTClaimsSet().getJWTID();
            Date expirationTime = signedToken.getJWTClaimsSet().getExpirationTime();
            InvalidatedToken invalidatedToken = InvalidatedToken.builder()
                    .id(jti)
                    .expiryDate(expirationTime)
                    .build();
            invalidatedTokenRepository.save(invalidatedToken);
        } catch (AppException e) {
          log.info(ErrorCode.TOKEN_EXPIRED.getMessage()) ;
        }
    }

    public String generateToken(User user) {
        byte[] secretBytes = SIGNED_KEY.getBytes();

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(user.getUsername())
                .issueTime(new Date())
                .issuer("Self_Learning_Staff")
                .expirationTime(new Date(Instant.now().plus(TOKEN_DURATION, ChronoUnit.SECONDS).toEpochMilli()))
                .jwtID(UUID.randomUUID().toString())
                .claim("scope", buildScope(user))
                .build();

        SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.HS512), claims);
        try {
            JWSSigner signer = new MACSigner(secretBytes);
            signedJWT.sign(signer);
            return signedJWT.serialize();
        } catch (JOSEException e) {
            throw new RuntimeException("Token generation failed", e);
        }
    }

    public AuthenticationDTO refreshToken(VerifyTokenRequest request) throws ParseException, JOSEException {
        SignedJWT signedJWT = verify(request.getToken(), true);
        var username = signedJWT.getJWTClaimsSet().getSubject();
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AppException(ErrorCode.ACCOUNT_LOCKED);
        }

        String jti = signedJWT.getJWTClaimsSet().getJWTID();
        Date expirationTime = signedJWT.getJWTClaimsSet().getExpirationTime();
        invalidatedTokenRepository.save(InvalidatedToken.builder()
                .id(jti)
                .expiryDate(expirationTime)
                .build());
        return authenticated(user);
    }

    public VerifyTokenDTO verifyToken(VerifyTokenRequest request) throws ParseException, JOSEException {
        boolean valid = true;
        try {
            verify(request.getToken(), false);
        } catch (AppException | ParseException e) {
            // ParseException: not a JWT at all (garbage, empty). The API gateway asks here on every request,
            // so this must answer "not valid", not a 500.
            valid = false;
        }
        return VerifyTokenDTO.builder()
                .valid(valid)
                .build();
    }

    private AuthenticationDTO authenticated(User user) {
        return AuthenticationDTO.builder()
                .token(generateToken(user))
                .authenticated(true)
                .role(user.getRole())
                .mustChangePassword(user.isMustChangePassword())
                .build();
    }

    private AppException temporarilyLocked(Instant lockedUntil) {
        String until = LOCKED_UNTIL_FORMAT.format(lockedUntil.atZone(clock.getZone()));
        return new AppException(ErrorCode.ACCOUNT_TEMPORARILY_LOCKED,
                ErrorCode.ACCOUNT_TEMPORARILY_LOCKED.getMessage().replace("{until}", until));
    }

    /** One role per user, so the scope is a single authority such as ROLE_TEACHER. */
    private static String buildScope(User user) {
        return user.getRole() == null ? "" : "ROLE_" + user.getRole().name();
    }

    private SignedJWT verify(String token, boolean isRefresh) throws ParseException, JOSEException {
        byte[] secretBytes = SIGNED_KEY.getBytes();
        JWSVerifier verifier = new MACVerifier(secretBytes);
        SignedJWT signedJWT = SignedJWT.parse(token);

        // Check the signature first: nothing in the claims can be trusted until it passes.
        if (!signedJWT.verify(verifier)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        // A refresh is allowed until issue time + REFRESHABLE_DURATION; anything else needs an unexpired token.
        JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
        Date expiration = isRefresh
                ? new Date(claims.getIssueTime().toInstant().plus(REFRESHABLE_DURATION, ChronoUnit.SECONDS).toEpochMilli())
                : claims.getExpirationTime();
        if (!expiration.after(new Date())) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        if (invalidatedTokenRepository.existsById(claims.getJWTID())) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        return signedJWT;
    }
}
