package com.devteria.log_service.sql;

import java.util.Locale;
import java.util.Set;

/** The SQL words the formatter writes in upper case and treats as syntax rather than names. */
final class SqlKeywords {
    private SqlKeywords() {
    }

    static final Set<String> KEYWORDS = Set.of(
            "SELECT", "DISTINCT", "FROM", "WHERE", "AND", "OR", "NOT", "IN", "IS", "NULL", "LIKE", "ILIKE", "REGEXP",
            "BETWEEN", "EXISTS", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "CROSS", "FULL", "NATURAL", "ON", "USING",
            "AS", "GROUP", "BY", "ORDER", "ASC", "DESC", "HAVING", "LIMIT", "OFFSET", "FETCH", "FIRST", "NEXT", "ROWS",
            "ROW", "ONLY", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "UNION", "ALL", "CASE", "WHEN",
            "THEN", "ELSE", "END", "TRUE", "FALSE", "FOR", "WITH", "RETURNING", "ESCAPE", "ANY", "SOME", "CAST",
            "CREATE", "ALTER", "DROP", "TABLE", "INDEX", "ADD", "COLUMN", "CONSTRAINT", "PRIMARY", "KEY", "FOREIGN",
            "REFERENCES", "UNIQUE", "DEFAULT", "IF", "SHOW", "DUPLICATE", "COUNT", "SUM", "MIN", "MAX", "AVG",
            "COALESCE", "LOWER", "UPPER", "TRIM", "CONCAT", "SUBSTRING", "EXTRACT", "YEAR", "MONTH", "DAY");

    /** Function-like keywords that are followed directly by "(" (no space). */
    static final Set<String> FUNCTIONS = Set.of(
            "COUNT", "SUM", "MIN", "MAX", "AVG", "COALESCE", "LOWER", "UPPER", "TRIM", "CONCAT", "SUBSTRING",
            "EXTRACT", "CAST", "YEAR", "MONTH", "DAY", "IF");

    /** Clause words that start a new line at the statement's indent. */
    static final Set<String> CLAUSES = Set.of(
            "SELECT", "FROM", "WHERE", "GROUP BY", "ORDER BY", "HAVING", "LIMIT", "OFFSET", "FETCH", "VALUES", "SET",
            "UNION", "UNION ALL", "INSERT INTO", "UPDATE", "DELETE FROM", "DELETE", "FOR UPDATE", "RETURNING");

    static boolean isKeyword(String word) {
        return KEYWORDS.contains(word.toUpperCase(Locale.ROOT));
    }
}
