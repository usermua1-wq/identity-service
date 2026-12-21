package com.devteria.log_service.sql;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.devteria.log_service.sql.SqlToken.Kind;

/**
 * Names every {@code ?} of a statement after what it is bound to, since JDBC only knows positions:
 * <ul>
 * <li>{@code INSERT INTO t (a, b) VALUES (?, ?)} → the column at the same position: {@code a}, {@code b};</li>
 * <li>{@code x.col = ?}, {@code col <> ?}, {@code col LIKE ?}, {@code lower(col) LIKE lower(?)},
 * {@code SET col = ?} → {@code col};</li>
 * <li>{@code col IN (?, ?)}, {@code col BETWEEN ? AND ?} → {@code col} for each;</li>
 * <li>{@code LIMIT ?}, {@code LIMIT ?, ?} (MySQL: offset, count), {@code OFFSET ?}, {@code FETCH FIRST ? ROWS}
 * → {@code limit} / {@code offset};</li>
 * <li>{@code ? = col} → {@code col};</li>
 * <li>anything else → {@code param<n>} (1-based).</li>
 * </ul>
 * Table aliases and quotes are dropped and names are lower case: {@code u1_0.username} → {@code username}.
 */
public final class ParamNamer {
    private static final Set<String> COMPARISONS = Set.of("=", "<>", "!=", "<", ">", "<=", ">=");
    private static final Set<String> STOP_WORDS = Set.of(
            "SELECT", "WHERE", "AND", "OR", "ON", "SET", "VALUES", "WHEN", "THEN", "ELSE", "CASE", "HAVING", "FROM",
            "BY", "RETURNING");

    private ParamNamer() {
    }

    public static List<String> names(List<SqlToken> t) {
        List<String> columns = insertColumns(t);
        int values = indexOfWord(t, "VALUES");
        List<String> names = new ArrayList<>();
        for (int j = 0; j < t.size(); j++) {
            if (t.get(j).kind() != Kind.PARAM) {
                continue;
            }
            String name = null;
            if (!columns.isEmpty() && values >= 0 && j > values) {
                int position = tuplePosition(t, values, j);
                if (position >= 0 && position < columns.size()) {
                    name = columns.get(position);
                }
            }
            if (name == null) {
                name = fromLeft(t, j);
            }
            if (name == null) {
                name = fromRight(t, j);
            }
            names.add(name != null ? name : "param" + (names.size() + 1));
        }
        return names;
    }

    /** The column list of an INSERT, or empty. */
    private static List<String> insertColumns(List<SqlToken> t) {
        int into = -1;
        for (int k = 0; k + 1 < t.size(); k++) {
            if (t.get(k).isWord("INSERT") && t.get(k + 1).isWord("INTO")) {
                into = k + 1;
                break;
            }
        }
        if (into < 0 || into + 2 >= t.size() || t.get(into + 2).kind() != Kind.OPEN) {
            return List.of();
        }
        List<String> columns = new ArrayList<>();
        int depth = 0;
        for (int k = into + 2; k < t.size(); k++) {
            SqlToken x = t.get(k);
            if (x.kind() == Kind.OPEN) {
                depth++;
            } else if (x.kind() == Kind.CLOSE) {
                if (--depth == 0) {
                    break;
                }
            } else if (depth == 1 && (x.kind() == Kind.WORD || x.kind() == Kind.QUOTED)) {
                columns.add(clean(x.text()));
            }
        }
        return columns;
    }

    /** Position of the param inside its VALUES tuple (0-based), or -1. */
    private static int tuplePosition(List<SqlToken> t, int values, int j) {
        int depth = 0;
        int position = -1;
        for (int k = values + 1; k <= j; k++) {
            SqlToken x = t.get(k);
            if (x.kind() == Kind.OPEN) {
                if (depth == 0) {
                    position = 0;
                }
                depth++;
            } else if (x.kind() == Kind.CLOSE) {
                depth--;
            } else if (x.kind() == Kind.COMMA && depth == 1) {
                position++;
            }
        }
        return depth >= 1 ? position : -1;
    }

    private static String fromLeft(List<SqlToken> t, int j) {
        int balance = 0;
        for (int k = j - 1; k >= 0; k--) {
            SqlToken x = t.get(k);
            switch (x.kind()) {
                case CLOSE -> balance++;
                case OPEN -> {
                    if (balance > 0) {
                        balance--;
                    } else {
                        // The param sits inside this paren: an IN list, a function call, or something unknown.
                        SqlToken before = k > 0 ? t.get(k - 1) : null;
                        if (before != null && before.isWord("IN")) {
                            return operand(t, skipNot(t, k - 2));
                        }
                        boolean function = before != null && before.kind() == Kind.WORD
                                && (!SqlKeywords.isKeyword(before.text())
                                        || SqlKeywords.FUNCTIONS.contains(before.upper()));
                        if (!function) {
                            return null;
                        }
                        k--; // continue left of the function name
                    }
                }
                case OPERATOR -> {
                    if (balance == 0 && COMPARISONS.contains(x.text())) {
                        return operand(t, k - 1);
                    }
                }
                case WORD -> {
                    if (balance != 0) {
                        break;
                    }
                    String word = x.upper();
                    switch (word) {
                        case "LIKE", "ILIKE", "REGEXP", "BETWEEN" -> {
                            return operand(t, skipNot(t, k - 1));
                        }
                        case "AND" -> {
                            if (k >= 2 && t.get(k - 2).isWord("BETWEEN")) {
                                return operand(t, skipNot(t, k - 3));
                            }
                            return null;
                        }
                        case "LIMIT" -> {
                            return j + 1 < t.size() && t.get(j + 1).kind() == Kind.COMMA ? "offset" : "limit";
                        }
                        case "OFFSET" -> {
                            return "offset";
                        }
                        case "FETCH", "FIRST", "NEXT" -> {
                            return "limit";
                        }
                        default -> {
                            if (STOP_WORDS.contains(word)) {
                                return null;
                            }
                        }
                    }
                }
                default -> {
                }
            }
        }
        return null;
    }

    /** {@code ? = col}. */
    private static String fromRight(List<SqlToken> t, int j) {
        if (j + 2 < t.size() && t.get(j + 1).kind() == Kind.OPERATOR && COMPARISONS.contains(t.get(j + 1).text())) {
            return operand(t, j + 2);
        }
        return null;
    }

    private static int skipNot(List<SqlToken> t, int k) {
        return k >= 0 && t.get(k).isWord("NOT") ? k - 1 : k;
    }

    /** The column name in the operand ending (or, for {@code ? = col}, starting) at index k. */
    private static String operand(List<SqlToken> t, int k) {
        if (k < 0 || k >= t.size()) {
            return null;
        }
        SqlToken x = t.get(k);
        if (x.isIdentifier() && !(k + 1 < t.size() && t.get(k + 1).kind() == Kind.OPEN)) {
            return clean(x.text());
        }
        if (x.kind() == Kind.CLOSE) {
            // lower(s1_0.full_name) → full_name: the right-most plain identifier inside the parens.
            int balance = 0;
            for (int m = k; m >= 0; m--) {
                SqlToken y = t.get(m);
                if (y.kind() == Kind.CLOSE) {
                    balance++;
                } else if (y.kind() == Kind.OPEN) {
                    if (--balance == 0) {
                        return null;
                    }
                } else if (y.isIdentifier() && !(m + 1 < t.size() && t.get(m + 1).kind() == Kind.OPEN)) {
                    return clean(y.text());
                }
            }
        }
        return null;
    }

    static String clean(String identifier) {
        String s = identifier;
        int dot = s.lastIndexOf('.');
        if (dot >= 0 && dot < s.length() - 1) {
            s = s.substring(dot + 1);
        }
        s = s.replace("`", "").replace("\"", "");
        return s.toLowerCase(Locale.ROOT);
    }

    private static int indexOfWord(List<SqlToken> t, String word) {
        for (int k = 0; k < t.size(); k++) {
            if (t.get(k).isWord(word)) {
                return k;
            }
        }
        return -1;
    }
}
