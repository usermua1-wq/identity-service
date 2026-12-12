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

Frontend (`frontend/`, Node 24): `npm install`, then `npm run dev` (port 5173; proxies `/identity` to `localhost:8080` or `$BACKEND_URL`, so no CORS in dev; Vite 8 allows only one dev server per project, use `vite preview --port N` for a second one), `npm test` (Vitest), `npm run build` (`tsc -b` + Vite). Versions are recent: React 19, antd 6, React Router 7, TypeScript 7, Vite 8. antd 6 renamed some props (e.g. `Alert title`, `Space orientation`, `Drawer size`); let `tsc` tell you.

No linter or formatter is configured. Git has `core.autocrlf=true`, so a checkout can turn files into CRLF; multi-line `perl -0` or `sed` edits then silently match nothing. Normalize with `sed -i 's/\r$//'` first. MapStruct and Lombok run as annotation processors. The generated mapper classes (`*MapperImpl`) are in `target/generated-sources/annotations`.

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
  2. Data scope: `DataScopeService` (`checkClassAccess`, `checkStudentAccess`), implemented by `DefaultDataScopeService`: ADMIN sees all; TEACHER sees classes whose `teacher.user` is them and students currently in those classes; FAMILY sees students linked through `AccountStudent` and their classes. An unknown id answers 403 like someone else's. Portal services (`TeacherPortalService`, `FamilyPortalService`) call it before loading by id; their list endpoints filter by the current user directly.
- `CurrentUserProvider` gives the logged-in `User`.

### Domain model

- `User` (table `users`): UUID `id`, unique `username`, `passwordHash` (bcrypt), one `role` (`enums.Role`: `ADMIN`, `TEACHER`, `FAMILY`), `status` (`enums.UserStatus`: `ACTIVE`, `LOCKED`), `mustChangePassword`, `failedLoginCount`, `lockedUntil`, `lastLogin`, `createdAt`, and optional contact fields `fullName`, `phone`, `email`.
- Two different locks: `status = LOCKED` is set by an Admin and lasts until unlocked; `lockedUntil` is the temporary lock after failed logins and expires by itself. Unlock clears both.
- Accounts are never deleted (BR-14); there is no delete endpoint.
- `AuditLog` (table `audit_log`): `userId` of the actor (null for system actions), `action` (`enums.AuditAction`), `tableName`, `recordId`, `oldValue`/`newValue` as JSON text (`@Lob`), `ip`, `createdAt`. Services call `AuditService.record(...)` explicitly, in the same transaction, after every create/update/delete. For users the snapshot is `UserSnapshot`, which leaves out the password hash; write a similar snapshot record for each new audited entity, never log the entity itself.
- `InvalidatedToken` gets audit fields from `BaseEntity`.
- Phase 2 entities: `Subject`, `Level`, `Room`, `Teacher` (1:1 `User`; name/phone/email live on the `User`, not copied), `Student` (code `HS00001…` generated), `AccountStudent`, `Clazz` (table `classes`; only `closed` is stored, UPCOMING/ACTIVE come from `statusOn(today)`), `ClassSchedule` (weekday 2 = Monday … 8 = Sunday), `Enrollment` (TRIAL/ACTIVE take a seat, ON_HOLD frees it, LEFT ends it; a transfer ends the old row and creates a new one with `transferredFromId`). Their audit snapshots are in `AuditSnapshots`; table names are constants on `AuditService`.
- BR-03/BR-04 live in `ScheduleRules` (repository checks, Vietnamese messages naming the clashing class) and `Schedules` (pure date/time overlap math). Clash messages (codes 1030–1033, 1044) are shown by the frontend as the server wrote them.
- Phase 3 entities: `Session` (table `sessions`; one per class, date and time; remembers the weekly slot it came from in `originDate`/`originStartTime`, unique per class, so generation never duplicates; type REGULAR or MAKEUP, `wholeClass` for makeups; `teacher` is who actually teaches, a substitute if set), `Attendance` (one per session and student), `AbsenceNotice` (family-reported absence, optional `makeupSession`), `Notification` (in-web alerts per user). `Enrollment.heldAt` is when a hold started.
- `SessionGenerator` creates sessions from schedules and keeps upcoming ones in step when a class changes, closes or loses its teacher; it has no `@PreAuthorize` because `SessionJobs` (nightly cron `app.sessions.generate-cron`, and once at startup) and the phase 2 services call it. `Rosters.of(session)` decides who is on a session (enrolled that day, makeup guests, anyone already marked). `SessionRules.checkFree` is BR-04 for a single session. Session settings live in `AppSessionProperties` (`app.sessions.*`).
- Phase 4 (fees, paid ahead): `FeePlan` (per class, from a date; MONTHLY or PER_SESSION), `Invoice` (one per student and month `period` "yyyy-MM", code PT00001…, DRAFT → ISSUED/PARTIAL/PAID/OVERDUE, or VOID; `previousDebt` is the remainder of the older invoice, which then gets `carriedToId` and is locked), `InvoiceLine` (CHARGE for the month, ADJUSTMENT settling the previous month, MANUAL with a reason), `Payment` (BL00001…), `EnrollmentHold` (hold history). `Enrollment.billableFrom` is when fees start (null on trial; `BillableFromBackfill` fills old rows at startup). Money is whole `long` đồng. `FeeCalculator` and `Billing` are pure and hold all the math; `InvoiceGenerator` builds drafts (called by `InvoiceService` and `InvoiceJobs`, so no `@PreAuthorize`), as does `InvoiceOverdueTask` for the daily overdue job. Settings in `AppFeeProperties` (`app.fees.*`).
- Phase 5 (learning): `Comment` (SESSION comments per session and student, by whoever taught it; MONTHLY per class, student and `period`; `class_id` added to the spec's fields), `Homework` (link attachment only, `assignedOn` decides who it is for) and `HomeworkResult` (`alertedAt` so the NOT_DONE alert goes once), `ClassTest` (table `class_tests`, the spec's "Test"; `published` is one-way) and `TestScore` (`BigDecimal`, one decimal). `LearningAccess` holds the shared rules: `ownClass` (writing: the class's own teacher only), `readableClass` (reading: ADMIN or that teacher), who is on a sheet on a date, and score checks. Read endpoints exist under both `/teacher` and `/admin` (GET only for the Admin) and share the same service methods (`hasAnyRole`). Families read through `FamilyLearningService` (published scores only, BR-09). Settings in `AppLearningProperties` (`app.learning.*`).
- The MySQL database may still hold the old tables `user`, `role`, `permission` and their join tables from before phase 1. Nothing uses them.

### Frontend

`frontend/src/`: `api/` (axios client with the token in `localStorage`, typed endpoints, error messages), `auth/` (`AuthContext`, `RequireAuth` guard, `roles.ts` with `homePathForRole`/`redirectFor`), `layouts/AppLayout` (sider menu per role, drawer on mobile, bare page while a password change is forced), `pages/` (`admin/`, `teacher/`, `family/`; shared labels and schedule formatting in `pages/labels.ts`; `family/useChild` keeps the chosen child across family pages), `hooks/useAsync.ts` (`useAsync` load-with-toast, `useRunner` action-with-toast), `components/` (`CredentialModal`, `AttendanceSheet` shared by the teacher and Admin attendance screens, `NotificationBell` in the header, `WeekNav`, `SessionTags`, `InvoiceView` for invoice lines and payments shared by Admin and family; `CommentSheetEditor` and `ScoreChart` (plain SVG) for phase 5, with `pages/learning/` holding the views shared by teacher and Admin (`mode` prop) and `progress.ts` building chart series; money via `formatMoney` in `labels.ts`; `.no-print` hides things when printing a receipt). After login each role goes to `/admin`, `/teacher` or `/family`. The UI guard is only a convenience; the server enforces every rule.

## Tests

- `Phase1AcceptanceTest` is a `@SpringBootTest` + MockMvc on H2 covering phase 1's acceptance criteria end to end, one `@Nested` class per criterion. It replaces the clock with a `@Primary` `MutableClock` and resets the tables in `@BeforeEach`. Use it as the model for each later phase's acceptance test (`PhaseNAcceptanceTest`). `Phase2AcceptanceTest` imports `Phase1AcceptanceTest.ClockConfig` so both share one Spring context, and cleans every table in `@AfterEach` (children before `users`), because the H2 database is shared; later phases should do the same. `Phase3AcceptanceTest` does the same; the test config turns off the session job (`generate-cron: "-"`, `generate-on-startup: false`), so a test generates sessions by creating a class or calling `/admin/sessions/generate`. `Phase4AcceptanceTest` does the same; fee jobs are off in tests (`app.fees.*-cron: "-"`), and every acceptance test cleans `test_scores`, `class_tests`, `homework_results`, `homework`, `comments`, then `payments`, `invoices`, `fee_plans`, `enrollment_holds` first (`Phase5AcceptanceTest` likewise). Read JSON bodies with `getContentAsString(StandardCharsets.UTF_8)`, or Vietnamese text comes back garbled.
- `configuration/TokenSecurityTest` is a `@WebMvcTest` through the real security filter chain with mocked repositories; it imports `SecurityConfig`, `CustomJwtDecoder`, `AuthenticationService`, `AppConfig` and enables `AppSecurityProperties`. `util/TestTokens` builds tokens with a chosen key and dates.
- Service tests (`AuthenticationServiceTest`, `UserServiceTest`) build the service by hand with Mockito mocks, a real `BCryptPasswordEncoder(4)` and a `MutableClock`. `AuthenticationServiceTest` sets `SIGNED_KEY`, `TOKEN_DURATION` and `REFRESHABLE_DURATION` by name through `ReflectionTestUtils`; renaming those fields breaks it.
- `UserRepositoryTest` uses `@DataJpaTest` with H2.
- On the test classpath, `src/test/resources/application.yaml` replaces the main one completely. It sets `spring.jwt.*` and `app.security.*`, and has no context path (MockMvc paths start at `/admin/...`). H2 runs with `globally_quoted_identifiers`, which also quotes `columnDefinition`, so don't use `columnDefinition = "TEXT"`; use `@Lob`.
- `pom.xml` includes Testcontainers dependencies, but no test uses them.
- The test write-ups in the repo root (`TEST_GUIDE.md`, `*_SUMMARY.md`, `COMPLETION_CHECKLIST.md`, `DOCUMENTATION_INDEX.md`) predate phase 1 and are out of date. Trust the code over these files.
