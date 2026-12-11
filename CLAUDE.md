# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Product spec

`spec/` holds the spec, in Vietnamese, for a management web app for a tutoring center (trung tâm học thêm), split into six phases. `spec/README.md` explains how it is meant to be used. **`PROGRESS.md` records which phase is done, what's next, and the decisions made where the spec was unclear. Read it at the start of a session and update it at the end.**

**Stack (decided 2026-12-12):** a Spring Boot + MySQL backend at the repo root, and a React frontend in `frontend/` (Vite + React + TypeScript + Ant Design, chosen in phase 1).

- Always read `spec/00-context.md` first. It has the three roles (`ADMIN`, `TEACHER`, `FAMILY`), the permission matrix, the shared business rules and the non-functional requirements.
- Work on one phase at a time (`spec/phase-N-*.md`), in order. Build only what that phase describes, and nothing from its "Ngoài phạm vi" (out of scope) list. Write tests for the items under "Tiêu chí nghiệm thu" (acceptance criteria), and report each one as met or not met.
- Codes: `AD-xx`, `GV-xx` and `PH-xx` are features for Admin, Teacher (giáo viên) and Family (phụ huynh/học sinh). `BR-xx` are business rules. BR-01, BR-02, BR-14 and BR-15 are in `00-context.md`; the rest are in the phase files.
- Numbers in the spec, such as 24 hours, 2 make-up sessions a month or the 1st of the month, are configurable defaults. Don't hard-code them. Put them under `app.*` in `application.yaml` (see `AppSecurityProperties`).
- If the spec contradicts itself or leaves something out, ask instead of guessing. Record the answer in `PROGRESS.md`.

## Commands

Backend: Java 21, Spring Boot 3.3.5, Maven wrapper. Use `./mvnw` from Git Bash or `.\mvnw.cmd` from PowerShell/cmd.

- Run all tests: `./mvnw test`. Tests need no MySQL or Docker (they use H2).
- Run one test class: `./mvnw test "-Dtest=UserServiceTest"`
- Run one test method: `./mvnw test "-Dtest=UserServiceTest#createUser"`
- Run one nested class of the acceptance test: `./mvnw test "-Dtest=Phase1AcceptanceTest*TemporaryLock"`
- Build the jar: `./mvnw clean package` (add `-DskipTests` to skip tests)
- Run the app: `./mvnw spring-boot:run`. It needs MySQL on `localhost:3306` with a database named `identity_service` and login `root`/`root`. Hibernate creates the tables (`ddl-auto: update`). On startup, `ApplicationInitConfig` creates an `ADMIN` account (`app.init.admin-username`/`admin-password`, default `admin`/`admin`, must change password) when no ADMIN exists.
- Every URL starts with the context path `/identity`, for example `POST http://localhost:8080/identity/auth/login`.

Frontend (`frontend/`, Node 24): `npm install`, then `npm run dev` (port 5173; proxies `/identity` to `localhost:8080`, so no CORS in dev), `npm test` (Vitest), `npm run build` (`tsc -b` + Vite). Versions are recent: React 19, antd 6, React Router 7, TypeScript 7, Vite 8. antd 6 renamed some props (e.g. `Alert title`, `Space orientation`, `Drawer size`); let `tsc` tell you.

No linter or formatter is configured. MapStruct and Lombok run as annotation processors. The generated mapper classes (`*MapperImpl`) are in `target/generated-sources/annotations`.

## Architecture

The code is layered as `controller` → `service` → `repository` (Spring Data JPA). MapStruct mappers in `mapper/` convert entities to DTOs. Request DTOs are in `dto/request`, and response DTOs (named `*DTO`) are in `dto/response`; lists come back as `PageDTO<T>` (`items`, `page` 0-based, `size`, `totalElements`, `totalPages`). Controllers and services get dependencies through constructor injection with Lombok: `@RequiredArgsConstructor` plus `@FieldDefaults(level = PRIVATE, makeFinal = true)`. In those classes, fields set with `@Value` must be marked `@NonFinal`. The classes in `configuration/` use `@Autowired` fields instead.

Use the injected `Clock` bean (`AppConfig`) for business time, never `Instant.now()`, so tests can move time with `MutableClock`. `PasswordEncoder` lives in `AppConfig`, not `SecurityConfig`, to avoid a bean cycle (`SecurityConfig` → `CustomJwtDecoder` → `AuthenticationService` → `PasswordEncoder`).

### Responses and errors

- Every endpoint returns `ApiResponse<T>` with `code`, `message` and `result`, leaving out null fields. `code` is `1000` on success.
- To fail a request, throw `new AppException(ErrorCode.X)`, or `new AppException(ErrorCode.X, message)` when the message needs a value filled in. `GlobalExceptionHandler` answers with the `ErrorCode`'s HTTP status. Spring MVC errors (404, 405) keep their own status; a bad query parameter becomes 400 `INVALID_KEY`.
- Validation messages are `ErrorCode` names, not text, for example `@Size(min = 3, message = "USERNAME_INVALID")`. The handler looks up the enum by that name and replaces `{min}` in its message with the annotation's `min` value, if it has one. A message that isn't an `ErrorCode` name becomes `INVALID_KEY`.
- The frontend maps codes to Vietnamese text in `frontend/src/api/errors.ts`. Add new codes there too.

### Authentication and authorization

The service issues its own JWTs and also checks them. They are HS512 tokens built with Nimbus JOSE.

- `AuthenticationService` issues tokens from `/auth/login` and `/auth/refresh`. Claims: `sub` (username), `jti` (random UUID), `scope` (`ROLE_<role>`, a single role). The signing key and token lifetimes come from `spring.jwt.*`.
- Login (BR-02): usernames are normalized by `Usernames.normalize` (trim; lowercase emails; strip spaces/dots/dashes from phone numbers) on both create and login. An unknown username answers like a wrong password. After `app.security.max-failed-logins` failures in a row, `lockedUntil` is set for `app.security.lock-duration` and an `AUTO_LOCK` audit row is written. `authenticate` is `@Transactional(noRollbackFor = AppException.class)` so the failure count survives the exception.
- Logout and refresh save the old token's `jti` in the `InvalidatedToken` table (deny list). A token can be refreshed or logged out until `iat + refreshable-duration`, even after its `exp` has passed.
- `SecurityConfig` sets the app up as an OAuth2 resource server using `CustomJwtDecoder`, which calls `AuthenticationService.verifyToken` (signature, expiry, deny list) and then `NimbusJwtDecoder`. It rejects a token by throwing `BadJwtException`; any other exception escapes the filter chain instead of becoming a 401.
- `AccountStatusFilter` runs after the bearer token filter and loads the user on every authenticated request: missing user → 401 `UNAUTHENTICATED`, Admin-locked → 401 `ACCOUNT_LOCKED`, `mustChangePassword` → 403 `PASSWORD_CHANGE_REQUIRED` except for `GET /me`, `POST /me/change-password`, `/auth/logout`, `/auth/refresh`. So locks and resets apply to tokens already issued.
- The authorities converter adds no prefix, so `hasRole('ADMIN')` matches `ROLE_ADMIN`.
- Access control has two layers (spec `00-context.md`), and every endpoint needs both:
  1. Role: URL rules in `SecurityConfig` (`/admin/**` ADMIN, `/teacher/**` TEACHER, `/family/**` FAMILY, public POSTs only under `/auth/*`), **and** `@PreAuthorize` on the service (`UserService` and `AuditService.search` require ADMIN at class/method level). Matcher paths don't include `/identity`. URL denials are written by `JsonAccessDeniedHandler`; `@PreAuthorize` denials by `GlobalExceptionHandler`. Both answer 403 code 1006.
  2. Data scope: `DataScopeService` (`checkClassAccess`, `checkStudentAccess`). The phase 1 `DefaultDataScopeService` lets only ADMIN through; phase 2 must add the lookups for teachers (assigned classes) and family accounts (`AccountStudent`).
- `CurrentUserProvider` gives the logged-in `User`.

### Domain model

- `User` (table `users`): UUID `id`, unique `username`, `passwordHash` (bcrypt), one `role` (`enums.Role`: `ADMIN`, `TEACHER`, `FAMILY`), `status` (`enums.UserStatus`: `ACTIVE`, `LOCKED`), `mustChangePassword`, `failedLoginCount`, `lockedUntil`, `lastLogin`, `createdAt`, and optional contact fields `fullName`, `phone`, `email`.
- Two different locks: `status = LOCKED` is set by an Admin and lasts until unlocked; `lockedUntil` is the temporary lock after failed logins and expires by itself. Unlock clears both.
- Accounts are never deleted (BR-14); there is no delete endpoint.
- `AuditLog` (table `audit_log`): `userId` of the actor (null for system actions), `action` (`enums.AuditAction`), `tableName`, `recordId`, `oldValue`/`newValue` as JSON text (`@Lob`), `ip`, `createdAt`. Services call `AuditService.record(...)` explicitly, in the same transaction, after every create/update/delete. For users the snapshot is `UserSnapshot`, which leaves out the password hash; write a similar snapshot record for each new audited entity, never log the entity itself.
- `InvalidatedToken` gets audit fields from `BaseEntity`.
- The MySQL database may still hold the old tables `user`, `role`, `permission` and their join tables from before phase 1. Nothing uses them.

### Frontend

`frontend/src/`: `api/` (axios client with the token in `localStorage`, typed endpoints, error messages), `auth/` (`AuthContext`, `RequireAuth` guard, `roles.ts` with `homePathForRole`/`redirectFor`), `layouts/AppLayout` (sider menu per role, drawer on mobile, bare page while a password change is forced), `pages/`. After login each role goes to `/admin`, `/teacher` or `/family`. The UI guard is only a convenience; the server enforces every rule.

## Tests

- `Phase1AcceptanceTest` is a `@SpringBootTest` + MockMvc on H2 covering phase 1's acceptance criteria end to end, one `@Nested` class per criterion. It replaces the clock with a `@Primary` `MutableClock` and resets the tables in `@BeforeEach`. Use it as the model for each later phase's acceptance test (`PhaseNAcceptanceTest`).
- `configuration/TokenSecurityTest` is a `@WebMvcTest` through the real security filter chain with mocked repositories; it imports `SecurityConfig`, `CustomJwtDecoder`, `AuthenticationService`, `AppConfig` and enables `AppSecurityProperties`. `util/TestTokens` builds tokens with a chosen key and dates.
- Service tests (`AuthenticationServiceTest`, `UserServiceTest`) build the service by hand with Mockito mocks, a real `BCryptPasswordEncoder(4)` and a `MutableClock`. `AuthenticationServiceTest` sets `SIGNED_KEY`, `TOKEN_DURATION` and `REFRESHABLE_DURATION` by name through `ReflectionTestUtils`; renaming those fields breaks it.
- `UserRepositoryTest` uses `@DataJpaTest` with H2.
- On the test classpath, `src/test/resources/application.yaml` replaces the main one completely. It sets `spring.jwt.*` and `app.security.*`, and has no context path (MockMvc paths start at `/admin/...`). H2 runs with `globally_quoted_identifiers`, which also quotes `columnDefinition`, so don't use `columnDefinition = "TEXT"`; use `@Lob`.
- `pom.xml` includes Testcontainers dependencies, but no test uses them.
- The test write-ups in the repo root (`TEST_GUIDE.md`, `*_SUMMARY.md`, `COMPLETION_CHECKLIST.md`, `DOCUMENTATION_INDEX.md`) predate phase 1 and are out of date. Trust the code over these files.
