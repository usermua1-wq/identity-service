package com.devteria.log_service.ingest;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Writes a bound value as a MySQL literal for the pretty SQL. */
final class ParamLiterals {
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?([eE][-+]?\\d+)?");
    static final String MASK = "***";

    private ParamLiterals() {
    }

    static boolean masked(String name, Set<String> maskedNames) {
        return name != null && maskedNames.contains(name.toLowerCase(Locale.ROOT));
    }

    static String literal(RequestEvent.Param param, String name, Set<String> maskedNames, int maxLength) {
        if (masked(name, maskedNames)) {
            return "'" + MASK + "'";
        }
        if (param == null) {
            return "?";
        }
        String type = param.type() == null ? "object" : param.type().toLowerCase(Locale.ROOT);
        String value = param.value();
        if (value == null || type.equals("null")) {
            return "NULL";
        }
        return switch (type) {
            case "number" -> NUMBER.matcher(value).matches() ? value : quote(value, maxLength);
            case "boolean" -> Boolean.parseBoolean(value) ? "TRUE" : "FALSE";
            case "bytes" -> "X'" + cut(value, maxLength) + "'";
            default -> quote(value, maxLength);
        };
    }

    /** MySQL string literal: backslash, quote and control characters escaped, long values cut with "…". */
    static String quote(String value, int maxLength) {
        String shown = cut(value, maxLength);
        StringBuilder out = new StringBuilder(shown.length() + 2).append('\'');
        for (char c : shown.toCharArray()) {
            switch (c) {
                case '\'' -> out.append("''");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        return out.append('\'').toString();
    }

    private static String cut(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "…(+" + (value.length() - maxLength) + ")";
    }
}
