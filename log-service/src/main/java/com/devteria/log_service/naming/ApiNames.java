package com.devteria.log_service.naming;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Gives every API a stable, searchable name from its HTTP method and path pattern:
 * {@code {area}.{resource}[.{subresource}...].{method}}, all camelCase, joined by dots.
 * <p>
 * Built on Google's API design guide (AIP-121 resource-oriented design, AIP-131..135 standard methods,
 * AIP-136 custom methods) and the OpenAPI advice that an operationId be unique and follow one consistent pattern:
 * <ul>
 * <li>area = first path segment (admin, teacher, family, me, auth...);</li>
 * <li>resources = the literal segments after it, ids dropped ({@code fee-plans} → {@code feePlans});</li>
 * <li>method = a standard verb: on an item ({@code .../{id}}) GET {@code get}, PUT/PATCH {@code update},
 * DELETE {@code delete}; on a collection (plural last segment) GET {@code list}, POST {@code create};
 * otherwise the last segment is a custom verb: POST {@code .../{id}/close} → {@code close},
 * POST {@code /auth/login} → {@code login}; a GET on a singular segment is {@code get}, PUT/PATCH {@code update},
 * DELETE {@code delete}.</li>
 * </ul>
 * Examples: {@code GET /admin/classes} → {@code admin.classes.list}; {@code POST /admin/classes/{classId}/close}
 * → {@code admin.classes.close}; {@code GET /admin/classes/{classId}/students} →
 * {@code admin.classes.students.list}; {@code PUT /teacher/sessions/{id}/attendance} →
 * {@code teacher.sessions.attendance.update}. Because the name grows from general to specific, a search by prefix
 * ({@code admin}, {@code admin.classes}, {@code admin.classes.close}) narrows the results step by step.
 */
public final class ApiNames {
    private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private ApiNames() {
    }

    /**
     * @param httpMethod  GET, POST...
     * @param pathPattern the matched pattern without the context path, e.g. {@code /admin/classes/{classId}};
     *                    if null, {@code path} is used with id-like segments turned into {@code {id}}
     * @param path        the request path without the context path
     */
    public static String of(String httpMethod, String pathPattern, String path) {
        String pattern = pathPattern != null && !pathPattern.isBlank() ? pathPattern : normalize(path);
        if (pattern == null || httpMethod == null) {
            return null;
        }
        List<String> segments = new ArrayList<>();
        for (String s : pattern.split("/")) {
            if (!s.isBlank()) {
                segments.add(s);
            }
        }
        if (segments.isEmpty()) {
            return "root." + standard(httpMethod, true);
        }
        String method = httpMethod.toUpperCase(Locale.ROOT);
        List<String> parts = new ArrayList<>();
        for (String s : segments) {
            if (!isVariable(s)) {
                parts.add(camel(s));
            }
        }
        String last = segments.get(segments.size() - 1);
        if (segments.size() == 1 && !isVariable(last)) {
            // Only one word: GET /me → me.get, PUT /me → me.update, GET /queries → queries.list
            parts.add(standard(method, !isPlural(last)));
            return String.join(".", parts);
        }
        if (isVariable(last)) {
            parts.add(switch (method) {
                case "GET" -> "get";
                case "PUT", "PATCH" -> "update";
                case "DELETE" -> "delete";
                case "POST" -> "create";
                default -> method.toLowerCase(Locale.ROOT);
            });
            return String.join(".", parts);
        }
        boolean plural = isPlural(last);
        switch (method) {
            case "GET" -> parts.add(plural ? "list" : "get");
            case "POST" -> {
                if (plural) {
                    parts.add("create");
                }
                // else: the last segment is itself the custom verb (close, login, issue...)
            }
            case "PUT", "PATCH" -> parts.add("update");
            case "DELETE" -> parts.add("delete");
            default -> parts.add(method.toLowerCase(Locale.ROOT));
        }
        return String.join(".", parts);
    }

    /** The first segment of the name: admin, teacher, family, me, auth, job, startup... */
    public static String area(String apiName) {
        if (apiName == null) {
            return null;
        }
        int dot = apiName.indexOf('.');
        return dot < 0 ? apiName : apiName.substring(0, dot);
    }

    /** Replaces id-looking segments (numbers, UUIDs, anything with a digit) with {id}. */
    static String normalize(String path) {
        if (path == null) {
            return null;
        }
        StringBuilder out = new StringBuilder();
        for (String s : path.split("/")) {
            if (s.isBlank()) {
                continue;
            }
            boolean id = UUID.matcher(s).matches() || s.chars().anyMatch(Character::isDigit);
            out.append('/').append(id ? "{id}" : s);
        }
        return out.isEmpty() ? "/" : out.toString();
    }

    private static String standard(String method, boolean item) {
        return switch (method.toUpperCase(Locale.ROOT)) {
            case "GET" -> item ? "get" : "list";
            case "POST" -> "create";
            case "PUT", "PATCH" -> "update";
            case "DELETE" -> "delete";
            default -> method.toLowerCase(Locale.ROOT);
        };
    }

    private static boolean isVariable(String segment) {
        return segment.startsWith("{") && segment.endsWith("}");
    }

    /** Nouns with no plural form that still name a collection (POST creates one, GET lists them). */
    private static final java.util.Set<String> UNCOUNTABLE = java.util.Set.of("homework", "feedback", "staff", "data");

    private static boolean isPlural(String segment) {
        String s = segment.toLowerCase(Locale.ROOT);
        return UNCOUNTABLE.contains(s) || (s.endsWith("s") && !s.endsWith("ss"));
    }

    /** fee-plans → feePlans, read_all → readAll. */
    static String camel(String segment) {
        StringBuilder out = new StringBuilder();
        boolean up = false;
        for (char c : segment.toCharArray()) {
            if (c == '-' || c == '_' || c == '.') {
                up = out.length() > 0;
            } else if (up) {
                out.append(Character.toUpperCase(c));
                up = false;
            } else {
                out.append(out.isEmpty() ? Character.toLowerCase(c) : c);
            }
        }
        return out.toString();
    }
}
