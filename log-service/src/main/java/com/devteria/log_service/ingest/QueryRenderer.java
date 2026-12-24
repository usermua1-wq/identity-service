package com.devteria.log_service.ingest;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.devteria.log_service.config.AppLogProperties;
import com.devteria.log_service.sql.SqlFormatter;
import com.devteria.log_service.storage.StoredQuery;

/** Formats a statement with its values filled in, hiding the masked ones. */
@Component
public class QueryRenderer {
    private final Set<String> maskedNames;
    private final int maxValueLength;

    public QueryRenderer(AppLogProperties properties) {
        this.maskedNames = properties.format().maskedParams().stream()
                .map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toUnmodifiableSet());
        this.maxValueLength = properties.format().maxValueLength();
    }

    SqlFormatter.Result format(String sql, List<RequestEvent.Param> params) {
        return SqlFormatter.format(sql, (index, name) -> ParamLiterals.literal(
                index < params.size() ? params.get(index) : null, name, maskedNames, maxValueLength));
    }

    public SqlFormatter.Result format(StoredQuery query) {
        return format(query.sql(), query.params().stream()
                .map(p -> new RequestEvent.Param(p.type(), p.value())).toList());
    }

    boolean masked(String name) {
        return ParamLiterals.masked(name, maskedNames);
    }
}
