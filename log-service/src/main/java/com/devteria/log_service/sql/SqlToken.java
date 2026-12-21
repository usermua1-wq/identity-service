package com.devteria.log_service.sql;

import java.util.Locale;

/** One lexical piece of an SQL statement. */
public record SqlToken(Kind kind, String text) {

    public enum Kind {
        WORD, STRING, QUOTED, NUMBER, PARAM, OPEN, CLOSE, COMMA, SEMICOLON, OPERATOR, OTHER
    }

    public boolean isWord(String word) {
        return kind == Kind.WORD && text.equalsIgnoreCase(word);
    }

    public String upper() {
        return text.toUpperCase(Locale.ROOT);
    }

    /** A word that is not an SQL keyword: a table, column, alias or function name. */
    public boolean isIdentifier() {
        return (kind == Kind.WORD && !SqlKeywords.isKeyword(text)) || kind == Kind.QUOTED;
    }
}
