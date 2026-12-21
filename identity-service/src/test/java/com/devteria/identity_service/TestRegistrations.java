package com.devteria.identity_service;

import com.devteria.identity_service.entity.TeachingRegistration;
import com.devteria.identity_service.repository.LevelRepository;
import com.devteria.identity_service.repository.SubjectRepository;
import com.devteria.identity_service.repository.TeacherRepository;
import com.devteria.identity_service.repository.TeachingRegistrationRepository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Since 2026-12-18 a class is opened from a teacher's teaching registration. The acceptance tests still describe a
 * class the old way (teacher, subject, level, dates, weekly slots); {@link #classBody} saves a matching registration
 * straight to the database (tests use classes longer than the 3-month registration limit, which has its own test) and
 * returns the new request body. Bodies that aren't old-style class bodies pass through unchanged.
 */
final class TestRegistrations {
    private TestRegistrations() {
    }

    record Repos(TeachingRegistrationRepository registrations, TeacherRepository teachers,
                 SubjectRepository subjects, LevelRepository levels) {
    }

    @SuppressWarnings("unchecked")
    static Object classBody(Object body, Repos repos) {
        if (!(body instanceof Map<?, ?> map) || !map.containsKey("teacherId") || !map.containsKey("schedules")) {
            return body;
        }
        List<Map<String, Object>> slots = (List<Map<String, Object>>) map.get("schedules");
        TreeSet<Integer> weekdays = new TreeSet<>();
        String start = null;
        String end = null;
        for (Map<String, Object> slot : slots) {
            weekdays.add(((Number) slot.get("weekday")).intValue());
            String s = String.valueOf(slot.get("startTime"));
            String e = String.valueOf(slot.get("endTime"));
            if (start != null && (!start.equals(s) || !end.equals(e))) {
                throw new IllegalArgumentException("A registration has one time of day for all its weekdays: " + slots);
            }
            start = s;
            end = e;
        }
        TeachingRegistration registration = repos.registrations().save(TeachingRegistration.builder()
                .teacher(repos.teachers().findById((String) map.get("teacherId")).orElseThrow())
                .subject(repos.subjects().findById((String) map.get("subjectId")).orElseThrow())
                .level(repos.levels().findById((String) map.get("levelId")).orElseThrow())
                .startTime(LocalTime.parse(start))
                .endTime(LocalTime.parse(end))
                .weekdays(weekdays)
                .startDate(LocalDate.parse(String.valueOf(map.get("startDate"))))
                .endDate(LocalDate.parse(String.valueOf(map.get("endDate"))))
                .build());
        Map<String, Object> request = new HashMap<>();
        request.put("name", map.get("name"));
        request.put("registrationId", registration.getId());
        request.put("roomId", map.get("roomId"));
        request.put("maxStudents", map.get("maxStudents"));
        return request;
    }
}
