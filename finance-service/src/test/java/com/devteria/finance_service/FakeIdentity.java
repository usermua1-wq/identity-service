package com.devteria.finance_service;

import com.devteria.finance_service.identity.IdentityData;
import com.devteria.finance_service.identity.IdentityData.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Stands in for the identity service over HTTP: the accounts, students, classes and sessions a test gives it, and the
 * events it received. Its own side of /internal/billing is tested there (BillingApiTest). A token is the username.
 */
class FakeIdentity {
    static final String KEY = "test-service-key-0123456789abcdef";
    static final LocalDate START = LocalDate.parse("2026-12-14");
    static final LocalDate END = LocalDate.parse("2027-05-31");

    private final ObjectMapper json = new ObjectMapper().findAndRegisterModules();
    private final HttpServer server;

    final Map<String, Me> accounts = new ConcurrentHashMap<>();
    final Map<String, List<String>> children = new ConcurrentHashMap<>();
    final Map<String, Student> students = new LinkedHashMap<>();
    final Map<String, BillingClass> classes = new LinkedHashMap<>();
    final Map<String, Enrollment> enrollments = new LinkedHashMap<>();
    final Map<String, List<Session>> extraSessions = new HashMap<>();
    final Set<String> cancelled = new HashSet<>();
    final List<Event> events = new CopyOnWriteArrayList<>();
    volatile Settings settings;
    /** Answers 503 to everything. */
    volatile boolean down;
    /** Answers 400 to a delivery that contains this text. */
    volatile String refuses;

    FakeIdentity() {
        try {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        }));
        server.createContext("/identity", this::handle);
        server.start();
    }

    String uri() {
        return "http://localhost:" + server.getAddress().getPort() + "/identity";
    }

    void reset() {
        for (Map<?, ?> m : List.of(accounts, children, students, classes, enrollments, extraSessions)) m.clear();
        cancelled.clear();
        events.clear();
        settings = new Settings(1, 10, 3);
        down = false;
        refuses = null;
        account("admin", "ADMIN", null, false);
    }

    void account(String username, String role, String fullName, boolean mustChangePassword) {
        accounts.put(username, new Me("id-" + username, username, fullName, role, mustChangePassword));
    }

    String student(String name) {
        String id = "student-" + (students.size() + 1);
        students.put(id, new Student(id, "HS%05d".formatted(students.size() + 1), name));
        return id;
    }

    /** A FAMILY account; returns its token. */
    String family(String username, String... studentIds) {
        account(username, "FAMILY", null, false);
        children.put(username, List.of(studentIds));
        return username;
    }

    String clazz(String name, Integer... weekdays) {
        String id = "class-" + (classes.size() + 1);
        classes.put(id, new BillingClass(id, name, List.of(weekdays), List.of()));
        return id;
    }

    String enroll(String student, String clazz) {
        return enroll(student, clazz, START, 0);
    }

    String enroll(String student, String clazz, LocalDate from, int discountPercent) {
        String id = "enrollment-" + (enrollments.size() + 1);
        enrollments.put(id, new Enrollment(id, student, clazz, EnrollmentStatus.ACTIVE, from, null, null, from,
                discountPercent, List.of()));
        return id;
    }

    String trial(String student, String clazz) {
        String id = enroll(student, clazz);
        change(id, EnrollmentStatus.TRIAL, null, null, null, List.of());
        return id;
    }

    void activate(String id, LocalDate day) {
        change(id, EnrollmentStatus.ACTIVE, null, null, day, List.of());
    }

    void hold(String id, LocalDate day) {
        change(id, EnrollmentStatus.ON_HOLD, null, day, enrollments.get(id).billableFrom(), List.of(new Hold(day, null)));
    }

    void leave(String id, LocalDate day) {
        change(id, EnrollmentStatus.LEFT, day, null, enrollments.get(id).billableFrom(), List.of());
    }

    private void change(String id, EnrollmentStatus status, LocalDate leftAt, LocalDate heldAt, LocalDate billableFrom,
                        List<Hold> holds) {
        Enrollment e = enrollments.get(id);
        enrollments.put(id, new Enrollment(id, e.studentId(), e.classId(), status, e.joinedAt(), leftAt, heldAt,
                billableFrom, e.discountPercent(), holds));
    }

    void cancel(String clazz, String date) {
        cancelled.add(clazz + date);
    }

    void makeupForAll(String clazz, String date) {
        extraSessions.computeIfAbsent(clazz, c -> new ArrayList<>()).add(new Session(LocalDate.parse(date),
                LocalTime.of(9, 0), SessionType.MAKEUP, SessionStatus.SCHEDULED, true));
    }

    List<Audit> audits() {
        return events.stream().map(Event::audit).filter(Objects::nonNull).toList();
    }

    List<Notice> notices(String type) {
        return events.stream().map(Event::notice).filter(n -> n != null && n.type().equals(type)).toList();
    }

    // ----- HTTP -----

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (down) {
                answer(exchange, 503, 9999, null);
                return;
            }
            String path = exchange.getRequestURI().getPath().substring("/identity".length());
            if (path.startsWith("/internal/billing/")) {
                if (!KEY.equals(exchange.getRequestHeaders().getFirst("X-Service-Key"))) {
                    answer(exchange, 401, 1007, null);
                    return;
                }
                billing(exchange, path.substring("/internal/billing/".length()));
                return;
            }
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");
            Me me = authorization == null ? null : accounts.get(authorization.replace("Bearer ", ""));
            if (me == null) {
                answer(exchange, 401, "Bearer locked".equals(authorization) ? 1010 : 1007, null);
            } else if (path.equals("/me")) {
                answer(exchange, 200, 1000, me);
            } else if (path.equals("/family/students")) {
                answer(exchange, 200, 1000, children.get(me.username()).stream().map(students::get).toList());
            } else {
                answer(exchange, 404, 9999, null);
            }
        }
    }

    private void billing(HttpExchange exchange, String path) throws IOException {
        if (path.equals("directory")) {
            answer(exchange, 200, 1000, Map.of("students", students.values(),
                    "classes", classes.values().stream().map(c -> new Named(c.id(), c.name())).toList(),
                    "admins", accounts.values().stream().filter(a -> a.role().equals("ADMIN"))
                            .map(a -> new Named(a.id(), a.fullName() != null ? a.fullName() : a.username())).toList()));
        } else if (path.equals("settings")) {
            answer(exchange, 200, 1000, settings);
        } else if (path.matches("months/.*/prepare") && exchange.getRequestMethod().equals("POST")) {
            answer(exchange, 200, 1000, month(YearMonth.parse(path.split("/")[1])));
        } else if (path.equals("events")) {
            String body = new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            if (refuses != null && body.contains(refuses)) {
                answer(exchange, 400, 9998, null);
                return;
            }
            for (JsonNode e : json.readTree(body).get("events")) {
                IdentityData.Event event = json.treeToValue(e, IdentityData.Event.class);
                if (events.stream().noneMatch(seen -> seen.id().equals(event.id()))) {
                    events.add(event);
                }
            }
            answer(exchange, 200, 1000, Map.of());
        } else {
            answer(exchange, 404, 9999, null);
        }
    }

    /** As the identity service answers: fees started, and not left before the previous month. */
    private BillingMonth month(YearMonth month) {
        LocalDate from = month.minusMonths(1).atDay(1);
        LocalDate to = month.atEndOfMonth();
        List<Enrollment> billable = enrollments.values().stream()
                .filter(e -> e.billableFrom() != null && !e.billableFrom().isAfter(to))
                .filter(e -> e.leftAt() == null || !e.leftAt().isBefore(from))
                .sorted(Comparator.comparing((Enrollment e) -> students.get(e.studentId()).code())
                        .thenComparing(e -> classes.get(e.classId()).name()))
                .toList();
        return new BillingMonth(billable, billable.stream().map(Enrollment::classId).distinct().map(classes::get)
                .map(c -> new BillingClass(c.id(), c.name(), c.weekdays(), sessions(c, from, to))).toList());
    }

    private List<Session> sessions(BillingClass c, LocalDate from, LocalDate to) {
        List<Session> list = new ArrayList<>();
        from.datesUntil(to.plusDays(1)).filter(d -> !d.isBefore(START) && !d.isAfter(END))
                .filter(d -> c.weekdays().contains(d.getDayOfWeek().getValue() + 1))
                .forEach(d -> list.add(new Session(d, LocalTime.of(18, 0), SessionType.REGULAR,
                        cancelled.contains(c.id() + d) ? SessionStatus.CANCELLED : SessionStatus.SCHEDULED, false)));
        extraSessions.getOrDefault(c.id(), List.of()).stream()
                .filter(s -> !s.date().isBefore(from) && !s.date().isAfter(to)).forEach(list::add);
        return list;
    }

    private void answer(HttpExchange exchange, int status, int code, Object result) throws IOException {
        Map<String, Object> body = new HashMap<>();
        body.put("code", code);
        body.put("result", result);
        byte[] bytes = json.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
