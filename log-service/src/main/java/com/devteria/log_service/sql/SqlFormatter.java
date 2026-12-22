package com.devteria.log_service.sql;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.devteria.log_service.sql.SqlToken.Kind;

/**
 * Lays one SQL statement out for people to read: keywords in upper case, one clause per line, select columns,
 * SET assignments, INSERT columns and values one per line, AND/OR conditions on their own lines, subqueries
 * indented. Every {@code ?} is replaced by the value bound to it, and each line that holds values ends with
 * {@code --[name]}, the name {@link ParamNamer} gave them:
 *
 * <pre>
 * SELECT
 *     id,
 *     username
 * FROM users
 * WHERE username = 'admin'  --[username]
 * </pre>
 *
 * Hibernate's made-up table aliases ({@code u1_0}) give way to the table names ({@link SqlAliases}).
 * The result is still valid SQL (values are written as MySQL literals), so it can be pasted into a client.
 */
public final class SqlFormatter {
    private static final int STEP = 4;

    /** Writes the literal for the param at {@code index} (0-based) named {@code name}. */
    @FunctionalInterface
    public interface ValueRenderer {
        String render(int index, String name);
    }

    public record Result(String pretty, List<String> paramNames, String statementType, List<String> tables) {
    }

    /** GROUP: a parenthesised AND/OR condition, laid out one condition per line. */
    private enum ParenKind { SUBQUERY, LIST, GROUP, PLAIN }

    private record Paren(ParenKind kind, int returnIndent, int depth, int inner) {
    }

    private static final class Level {
        final int base;
        String clause = "";
        int depth;
        int betweenDepth = -1;

        Level(int base) {
            this.base = base;
        }
    }

    private static final class Line {
        int indent;
        final StringBuilder text = new StringBuilder();
        final List<String> notes = new ArrayList<>();
    }

    private final List<SqlToken> tokens;
    private final List<String> names;
    private final ValueRenderer renderer;
    private final List<Line> lines = new ArrayList<>();
    private final Deque<Level> levels = new ArrayDeque<>();
    private final Deque<Paren> parens = new ArrayDeque<>();
    private Line current;
    private SqlToken previous;
    private int paramIndex;

    private SqlFormatter(List<SqlToken> tokens, List<String> names, ValueRenderer renderer) {
        this.tokens = tokens;
        this.names = names;
        this.renderer = renderer;
    }

    public static Result format(String sql, ValueRenderer renderer) {
        List<SqlToken> tokens = SqlAliases.readable(SqlTokenizer.tokenize(sql == null ? "" : sql));
        List<String> names = ParamNamer.names(tokens);
        SqlFormatter formatter = new SqlFormatter(tokens, names, renderer);
        String pretty = formatter.layout();
        return new Result(pretty, names, statementType(tokens), tables(tokens));
    }

    // ---- layout ----

    private String layout() {
        levels.push(new Level(0));
        newLine(0);
        for (int i = 0; i < tokens.size(); i++) {
            i = place(i);
        }
        StringBuilder out = new StringBuilder();
        for (Line line : lines) {
            if (line.text.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append('\n');
            }
            out.append(" ".repeat(line.indent)).append(line.text);
            if (!line.notes.isEmpty()) {
                out.append("  --[").append(String.join(", ", distinctInOrder(line.notes))).append(']');
            }
        }
        return out.toString();
    }

    /** Places the token at i (and any it swallows); returns the index of the last token used. */
    private int place(int i) {
        SqlToken token = tokens.get(i);
        Level level = levels.peek();
        switch (token.kind()) {
            case WORD -> {
                return placeWord(i, level);
            }
            case OPEN -> placeOpen(i, level);
            case CLOSE -> placeClose(token);
            case COMMA -> placeComma(token, level);
            case PARAM -> {
                String name = paramIndex < names.size() ? names.get(paramIndex) : "param" + (paramIndex + 1);
                String literal = renderer.render(paramIndex, name);
                append(literal, spaceBefore(token));
                current.notes.add(name);
                paramIndex++;
                previous = token;
            }
            case SEMICOLON -> {
                append(";", false);
                levels.clear();
                parens.clear();
                levels.push(new Level(0));
                newLine(0);
            }
            default -> {
                append(token.text(), spaceBefore(token));
                previous = token;
            }
        }
        return i;
    }

    private int placeWord(int i, Level level) {
        SqlToken token = tokens.get(i);
        String upper = token.upper();
        int last = i;
        String keyword = upper;
        if ((upper.equals("GROUP") || upper.equals("ORDER")) && isWordAt(i + 1, "BY")) {
            keyword = upper + " BY";
            last = i + 1;
        } else if (upper.equals("INSERT") && isWordAt(i + 1, "INTO")) {
            keyword = "INSERT INTO";
            last = i + 1;
        } else if (upper.equals("DELETE") && isWordAt(i + 1, "FROM")) {
            keyword = "DELETE FROM";
            last = i + 1;
        } else if (upper.equals("UNION") && isWordAt(i + 1, "ALL")) {
            keyword = "UNION ALL";
            last = i + 1;
        } else if (upper.equals("FOR") && isWordAt(i + 1, "UPDATE")) {
            keyword = "FOR UPDATE";
            last = i + 1;
        } else if (Set.of("LEFT", "RIGHT", "FULL", "INNER", "CROSS", "NATURAL").contains(upper)) {
            int k = i + 1;
            StringBuilder join = new StringBuilder(upper);
            while (k < tokens.size() && (isWordAt(k, "OUTER") || isWordAt(k, "INNER"))) {
                join.append(' ').append(tokens.get(k).upper());
                k++;
            }
            if (isWordAt(k, "JOIN")) {
                keyword = join.append(" JOIN").toString();
                last = k;
            }
        }

        if (level.depth == 0 && SqlKeywords.CLAUSES.contains(keyword)) {
            newLine(level.base);
            append(keyword, false);
            level.clause = keyword;
            level.betweenDepth = -1;
            previous = new SqlToken(Kind.WORD, keyword);
            if (keyword.equals("SELECT")) {
                if (isWordAt(last + 1, "DISTINCT")) {
                    append("DISTINCT", true);
                    last++;
                }
                newLine(level.base + STEP);
            } else if (keyword.equals("SET")) {
                newLine(level.base + STEP);
            }
            return last;
        }
        if (level.depth == 0 && keyword.endsWith("JOIN")) {
            newLine(level.base);
            append(keyword, false);
            level.clause = "JOIN";
            previous = new SqlToken(Kind.WORD, keyword);
            return last;
        }
        if (level.depth == 0 && keyword.equals("ON") && level.clause.equals("JOIN")) {
            newLine(level.base + STEP);
            append("ON", false);
            previous = token;
            return last;
        }
        boolean condition = isCondition(level);
        Paren group = parens.peek();
        if (keyword.equals("AND") && level.betweenDepth == level.depth) {
            level.betweenDepth = -1; // the AND of BETWEEN x AND y stays on the line
        } else if (group != null && group.kind() == ParenKind.GROUP && level.depth == group.depth()
                && (keyword.equals("AND") || keyword.equals("OR"))) {
            newLine(group.inner());
            append(keyword, false);
            previous = token;
            return last;
        } else if (level.depth == 0 && condition && (keyword.equals("AND") || keyword.equals("OR"))) {
            newLine(level.base + STEP);
            append(keyword, false);
            previous = token;
            return last;
        }
        if (keyword.equals("BETWEEN")) {
            level.betweenDepth = level.depth;
        }
        String text = keyword.equals(upper) && SqlKeywords.isKeyword(upper) ? upper
                : keyword.equals(upper) ? token.text() : keyword;
        append(text, spaceBefore(token));
        previous = token;
        return last;
    }

    private void placeOpen(int i, Level level) {
        SqlToken token = tokens.get(i);
        boolean subquery = isWordAt(i + 1, "SELECT") || isWordAt(i + 1, "WITH");
        if (subquery) {
            append("(", spaceBefore(token));
            parens.push(new Paren(ParenKind.SUBQUERY, current.indent, 0, 0));
            levels.push(new Level(current.indent + STEP));
        } else if (level.depth == 0 && (level.clause.equals("INSERT INTO") || level.clause.equals("VALUES"))) {
            append("(", true);
            parens.push(new Paren(ParenKind.LIST, level.base, 0, 0));
            level.depth++;
            newLine(level.base + STEP);
        } else if (isCondition(level) && opensCondition() && hasTopLevelAndOr(i)) {
            int back = Math.max(current.indent, level.base + STEP);
            append("(", spaceBefore(token));
            level.depth++;
            parens.push(new Paren(ParenKind.GROUP, back, level.depth, back + STEP));
            newLine(back + STEP);
        } else {
            append("(", spaceBefore(token));
            parens.push(new Paren(ParenKind.PLAIN, current.indent, 0, 0));
            level.depth++;
        }
        previous = token;
    }

    private void placeClose(SqlToken token) {
        Paren paren = parens.poll();
        if (paren == null) {
            append(")", false);
        } else if (paren.kind() == ParenKind.SUBQUERY) {
            if (levels.size() > 1) {
                levels.pop();
            }
            newLine(paren.returnIndent());
            append(")", false);
        } else {
            Level level = levels.peek();
            level.depth = Math.max(0, level.depth - 1);
            if (paren.kind() == ParenKind.LIST) {
                newLine(level.base);
            } else if (paren.kind() == ParenKind.GROUP) {
                newLine(paren.returnIndent());
            }
            append(")", false);
        }
        previous = token;
    }

    private static boolean isCondition(Level level) {
        return level.clause.equals("WHERE") || level.clause.equals("HAVING") || level.clause.equals("JOIN");
    }

    /** A "(" right after WHERE, ON, AND, OR, NOT or another "(" starts a condition, not a function call. */
    private boolean opensCondition() {
        if (previous == null) {
            return false;
        }
        if (previous.kind() == Kind.OPEN) {
            return true;
        }
        String word = previous.kind() == Kind.WORD ? previous.upper() : "";
        return word.equals("WHERE") || word.equals("ON") || word.equals("AND") || word.equals("OR")
                || word.equals("NOT") || word.equals("HAVING");
    }

    /** Whether the parens opening at i hold an AND or OR of their own (not one of BETWEEN x AND y). */
    private boolean hasTopLevelAndOr(int i) {
        int balance = 0;
        boolean between = false;
        for (int k = i + 1; k < tokens.size(); k++) {
            SqlToken t = tokens.get(k);
            if (t.kind() == Kind.OPEN) {
                balance++;
            } else if (t.kind() == Kind.CLOSE) {
                if (balance-- == 0) {
                    return false;
                }
            } else if (balance == 0 && t.isWord("BETWEEN")) {
                between = true;
            } else if (balance == 0 && t.isWord("AND") && between) {
                between = false;
            } else if (balance == 0 && (t.isWord("AND") || t.isWord("OR"))) {
                return true;
            }
        }
        return false;
    }

    private void placeComma(SqlToken token, Level level) {
        append(",", false);
        previous = token;
        Paren top = parens.peek();
        if (top != null && top.kind() == ParenKind.LIST && level.depth == 1) {
            newLine(level.base + STEP);
        } else if (level.depth == 0 && (level.clause.equals("SELECT") || level.clause.equals("SET")
                || level.clause.equals("FROM"))) {
            newLine(level.base + STEP);
        }
    }

    private boolean spaceBefore(SqlToken token) {
        if (previous == null || current.text.isEmpty()) {
            return false;
        }
        Kind kind = token.kind();
        if (kind == Kind.CLOSE || kind == Kind.COMMA || kind == Kind.SEMICOLON) {
            return false;
        }
        if (previous.kind() == Kind.OPEN) {
            return false;
        }
        if (kind == Kind.OPEN && previous.kind() == Kind.WORD
                && (!SqlKeywords.isKeyword(previous.text()) || SqlKeywords.FUNCTIONS.contains(previous.upper()))) {
            return false; // function call: count(, lower(
        }
        return true;
    }

    private void append(String text, boolean space) {
        if (space && !current.text.isEmpty()) {
            current.text.append(' ');
        }
        current.text.append(text);
    }

    private void newLine(int indent) {
        if (current != null && current.text.isEmpty()) {
            current.indent = indent;
            return;
        }
        current = new Line();
        current.indent = indent;
        lines.add(current);
        previous = null;
    }

    private boolean isWordAt(int index, String word) {
        return index < tokens.size() && tokens.get(index).isWord(word);
    }

    private static List<String> distinctInOrder(List<String> values) {
        return new ArrayList<>(new LinkedHashSet<>(values));
    }

    // ---- facts about the statement ----

    /** SELECT, INSERT, UPDATE, DELETE, or OTHER (DDL, SET, SHOW, ...). A WITH ... SELECT counts as SELECT. */
    static String statementType(List<SqlToken> tokens) {
        for (SqlToken token : tokens) {
            if (token.kind() == Kind.WORD) {
                String word = token.upper();
                return switch (word) {
                    case "SELECT", "INSERT", "UPDATE", "DELETE" -> word;
                    case "WITH" -> "SELECT";
                    default -> "OTHER";
                };
            }
            if (token.kind() != Kind.OPEN) {
                return "OTHER";
            }
        }
        return "OTHER";
    }

    /** Tables named after FROM, JOIN, INTO, UPDATE (not FOR UPDATE), in order of appearance, lower case. */
    static List<String> tables(List<SqlToken> tokens) {
        Set<String> tables = new LinkedHashSet<>();
        for (int k = 0; k + 1 < tokens.size(); k++) {
            SqlToken token = tokens.get(k);
            boolean introducer = token.isWord("FROM") || token.isWord("JOIN") || token.isWord("INTO")
                    || (token.isWord("UPDATE") && !(k > 0 && tokens.get(k - 1).isWord("FOR")));
            SqlToken next = tokens.get(k + 1);
            if (introducer && next.isIdentifier()) {
                tables.add(ParamNamer.clean(next.text()));
            }
        }
        return new ArrayList<>(tables);
    }
}
