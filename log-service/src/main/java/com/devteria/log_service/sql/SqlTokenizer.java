package com.devteria.log_service.sql;

import java.util.ArrayList;
import java.util.List;

import com.devteria.log_service.sql.SqlToken.Kind;

/** Splits SQL into tokens. Comments are dropped; string literals keep their quotes. */
public final class SqlTokenizer {
    private static final String OPERATOR_CHARS = "=<>+-*/%!&|^~:";

    private SqlTokenizer() {
    }

    public static List<SqlToken> tokenize(String sql) {
        List<SqlToken> out = new ArrayList<>();
        int n = sql.length();
        int i = 0;
        while (i < n) {
            char c = sql.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
            } else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && sql.charAt(i) != '\n') {
                    i++;
                }
            } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                int end = sql.indexOf("*/", i + 2);
                i = end < 0 ? n : end + 2;
            } else if (c == '\'') {
                int end = endOfString(sql, i);
                out.add(new SqlToken(Kind.STRING, sql.substring(i, end)));
                i = end;
            } else if (c == '"' || c == '`') {
                int close = sql.indexOf(c, i + 1);
                int end = close < 0 ? n : close + 1;
                out.add(new SqlToken(Kind.QUOTED, sql.substring(i, end)));
                i = end;
            } else if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(sql.charAt(i + 1)))) {
                int j = i + 1;
                while (j < n && (Character.isLetterOrDigit(sql.charAt(j)) || sql.charAt(j) == '.')) {
                    j++;
                }
                out.add(new SqlToken(Kind.NUMBER, sql.substring(i, j)));
                i = j;
            } else if (Character.isLetter(c) || c == '_' || c == '$' || c == '@' || c == '#') {
                int j = i + 1;
                while (j < n) {
                    char d = sql.charAt(j);
                    if (Character.isLetterOrDigit(d) || d == '_' || d == '$' || d == '.' || d == '#' || d == '@') {
                        j++;
                    } else if (d == '*' && sql.charAt(j - 1) == '.') { // alias.*
                        j++;
                        break;
                    } else {
                        break;
                    }
                }
                out.add(new SqlToken(Kind.WORD, sql.substring(i, j)));
                i = j;
            } else if (c == '?') {
                out.add(new SqlToken(Kind.PARAM, "?"));
                i++;
            } else if (c == '(') {
                out.add(new SqlToken(Kind.OPEN, "("));
                i++;
            } else if (c == ')') {
                out.add(new SqlToken(Kind.CLOSE, ")"));
                i++;
            } else if (c == ',') {
                out.add(new SqlToken(Kind.COMMA, ","));
                i++;
            } else if (c == ';') {
                out.add(new SqlToken(Kind.SEMICOLON, ";"));
                i++;
            } else if (OPERATOR_CHARS.indexOf(c) >= 0) {
                String two = i + 1 < n ? sql.substring(i, i + 2) : "";
                if (two.equals("<=") || two.equals(">=") || two.equals("<>") || two.equals("!=")
                        || two.equals("||") || two.equals("::") || two.equals(":=")) {
                    out.add(new SqlToken(Kind.OPERATOR, two));
                    i += 2;
                } else {
                    out.add(new SqlToken(Kind.OPERATOR, String.valueOf(c)));
                    i++;
                }
            } else {
                out.add(new SqlToken(Kind.OTHER, String.valueOf(c)));
                i++;
            }
        }
        return out;
    }

    /** Index just past the closing quote of the literal starting at {@code start} ('' and \' are escapes). */
    private static int endOfString(String sql, int start) {
        int n = sql.length();
        int j = start + 1;
        while (j < n) {
            char d = sql.charAt(j);
            if (d == '\\' && j + 1 < n) {
                j += 2;
            } else if (d == '\'') {
                if (j + 1 < n && sql.charAt(j + 1) == '\'') {
                    j += 2;
                } else {
                    return j + 1;
                }
            } else {
                j++;
            }
        }
        return n;
    }
}
