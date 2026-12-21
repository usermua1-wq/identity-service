package com.devteria.identity_service.entity;

import com.devteria.identity_service.enums.SubjectGrade;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.FieldDefaults;

/**
 * AD-03: a level, e.g. Lớp 9 or Luyện thi vào 10. Beyond the spec (2026-12-13): an optional school stage
 * ({@code grade}, THCS or THPT); a class at a level with a stage only takes subjects of that stage.
 */
@Entity
@Table(name = "levels")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Level {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    String id;

    @Column(nullable = false, unique = true, length = 100)
    String name;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    SubjectGrade grade;
}
