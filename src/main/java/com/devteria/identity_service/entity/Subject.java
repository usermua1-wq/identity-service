package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.SubjectGrade;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * AD-03: a subject taught at the center, e.g. Toán. Beyond the spec (2026-12-13) a subject belongs to a school
 * stage ({@code grade}: THCS or THPT, optional), so the same name may exist once per stage.
 */
@Entity
@Table(name = "subjects", uniqueConstraints = @UniqueConstraint(name = "uk_subjects_name_grade",
        columnNames = {"name", "grade"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Subject {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @Column(nullable = false, length = 100)
    String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    SubjectGrade grade;
}
