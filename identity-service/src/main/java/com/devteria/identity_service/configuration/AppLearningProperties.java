package com.devteria.identity_service.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * Phase 5 settings (app.learning.* in application.yaml).
 *
 * @param commentTemplates  GV-06: ready-made phrases for quick comments after a session
 * @param lowScorePercent   PH-11: a published score below this percentage of the test's max score alerts the family
 * @param frequentAbsences  GV-11: a student absent at least this many times in a month is listed as absent often
 * @param defaultMaxScore   GV-08: the max score a new test starts with
 */
@ConfigurationProperties(prefix = "app.learning")
public record AppLearningProperties(
        @DefaultValue({"Tập trung tốt", "Tích cực phát biểu", "Hiểu bài nhanh", "Cần tập trung hơn",
                "Cần làm bài tập đầy đủ", "Hay nói chuyện riêng", "Tiến bộ so với buổi trước"})
        List<String> commentTemplates,
        @DefaultValue("50") int lowScorePercent,
        @DefaultValue("3") int frequentAbsences,
        @DefaultValue("10") int defaultMaxScore) {
}
