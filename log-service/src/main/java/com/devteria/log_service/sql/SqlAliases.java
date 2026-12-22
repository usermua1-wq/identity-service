package com.devteria.log_service.sql;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import com.devteria.log_service.sql.SqlToken.Kind;

/**
 * Replaces the table aliases Hibernate makes up ({@code u1_0}) by the real table names, so a statement reads as if
 * written by hand, and still means the same:
 * <ul>
 * <li>only one table: {@code select u1_0.id from users u1_0} → {@code select id from users};</li>
 * <li>several tables: {@code from classes c1_0 join rooms r1_0 on r1_0.id=c1_0.room_id} →
 * {@code from classes join rooms on rooms.id=classes.room_id};</li>
 * <li>the same table again: the second one is {@code users users_2}, the third {@code users users_3}.</li>
 * </ul>
 * Aliases written by people and those of derived tables ({@code (select ...) d1_0}) are left alone.
 */
final class SqlAliases {
    private static final Pattern GENERATED = Pattern.compile("[a-z]+\\d+_\\d+", Pattern.CASE_INSENSITIVE);

    private SqlAliases() {
    }

    static List<SqlToken> readable(List<SqlToken> tokens) {
        Map<String, SqlToken> tableOf = new LinkedHashMap<>(); // alias → table
        Set<Integer> declarations = new HashSet<>();
        Set<String> taken = new HashSet<>(); // names used by tables without a generated alias
        for (int i = 0; i < tokens.size(); i++) {
            if (!tokens.get(i).isIdentifier() || !namesTable(tokens, i)) {
                continue;
            }
            int a = i + 1 < tokens.size() && tokens.get(i + 1).isWord("AS") ? i + 2 : i + 1;
            if (a < tokens.size() && generated(tokens.get(a))) {
                if (tableOf.putIfAbsent(key(tokens.get(a).text()), tokens.get(i)) != null) {
                    return tokens; // one alias declared twice (separate scopes): too unclear to rewrite
                }
                declarations.add(a);
            } else {
                taken.add(ParamNamer.clean(tokens.get(i).text()));
            }
        }
        if (tableOf.isEmpty()) {
            return tokens;
        }

        boolean singleTable = tableOf.size() == 1 && taken.isEmpty()
                && tokens.stream().filter(t -> t.isWord("SELECT")).count() <= 1;
        Map<String, String> nameOf = new HashMap<>();
        Set<String> tables = new HashSet<>(taken);
        tableOf.values().forEach(t -> tables.add(ParamNamer.clean(t.text())));
        tableOf.forEach((alias, table) -> {
            String plain = ParamNamer.clean(table.text());
            String name = table.text();
            if (!taken.add(plain)) {
                int n = 2;
                while (tables.contains(plain + "_" + n) || !taken.add(plain + "_" + n)) {
                    n++;
                }
                name = plain + "_" + n;
            }
            nameOf.put(alias, name);
        });

        List<SqlToken> out = new ArrayList<>(tokens.size());
        for (int i = 0; i < tokens.size(); i++) {
            SqlToken token = tokens.get(i);
            if (declarations.contains(i)) {
                String name = nameOf.get(key(token.text()));
                if (name.equals(tableOf.get(key(token.text())).text())) {
                    if (out.get(out.size() - 1).isWord("AS")) {
                        out.remove(out.size() - 1);
                    }
                } else {
                    out.add(new SqlToken(Kind.WORD, name));
                }
                continue;
            }
            out.add(token.kind() == Kind.WORD ? rename(token, nameOf, singleTable) : token);
        }
        return out;
    }

    /** {@code u1_0.id} → {@code users.id}, or {@code id} with a single table; a bare {@code u1_0} → {@code users}. */
    private static SqlToken rename(SqlToken token, Map<String, String> nameOf, boolean singleTable) {
        String text = token.text();
        int dot = text.indexOf('.');
        String name = nameOf.get(key(dot < 0 ? text : text.substring(0, dot)));
        if (name == null) {
            return token;
        }
        if (dot < 0) {
            return new SqlToken(Kind.WORD, name);
        }
        String column = text.substring(dot + 1);
        // a column named like a keyword (year, count...) keeps its table, or it would read as syntax
        boolean bare = singleTable && !column.isEmpty() && !column.equals("*") && !SqlKeywords.isKeyword(column);
        return new SqlToken(Kind.WORD, bare ? column : name + "." + column);
    }

    /** Whether the identifier at i is a table: after FROM, JOIN, INTO, UPDATE, or a comma of a FROM list. */
    private static boolean namesTable(List<SqlToken> tokens, int i) {
        if (i == 0) {
            return false;
        }
        SqlToken before = tokens.get(i - 1);
        if (before.isWord("FROM") || before.isWord("JOIN") || before.isWord("INTO") || before.isWord("UPDATE")) {
            return true;
        }
        if (before.kind() != Kind.COMMA) {
            return false;
        }
        int depth = 0;
        for (int k = i - 2; k >= 0; k--) {
            SqlToken t = tokens.get(k);
            if (t.kind() == Kind.CLOSE) {
                depth++;
            } else if (t.kind() == Kind.OPEN) {
                if (depth-- == 0) {
                    return false;
                }
            } else if (depth == 0 && t.kind() == Kind.WORD) {
                if (t.isWord("FROM")) {
                    return true;
                }
                if (SqlKeywords.CLAUSES.contains(t.upper()) || t.isWord("BY")) {
                    return false;
                }
            }
        }
        return false;
    }

    private static boolean generated(SqlToken token) {
        return token.kind() == Kind.WORD && GENERATED.matcher(token.text()).matches();
    }

    private static String key(String alias) {
        return alias.toLowerCase(Locale.ROOT);
    }
}
