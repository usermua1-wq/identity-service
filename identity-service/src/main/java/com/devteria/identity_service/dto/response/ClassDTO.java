package com.devteria.identity_service.dto.response;

import com.devteria.identity_service.entity.Clazz;
import com.devteria.identity_service.enums.ClassStatus;

import java.time.LocalDate;
import java.util.List;

/** AD-05 and GV-02. enrolledCount counts the students who take a seat (TRIAL and ACTIVE). */
public record ClassDTO(String id, String name, SubjectDTO subject, LevelDTO level, TeacherBriefDTO teacher,
                       RoomDTO room, LocalDate startDate, LocalDate endDate, int maxStudents, long enrolledCount,
                       ClassStatus status, List<ScheduleSlotDTO> schedules) {
    public static ClassDTO of(Clazz c, long enrolledCount, LocalDate today) {
        return new ClassDTO(c.getId(), c.getName(), SubjectDTO.of(c.getSubject()), LevelDTO.of(c.getLevel()),
                TeacherBriefDTO.of(c.getTeacher()), RoomDTO.of(c.getRoom()), c.getStartDate(), c.getEndDate(),
                c.getMaxStudents(), enrolledCount, c.statusOn(today),
                c.getSchedules().stream().map(ScheduleSlotDTO::of).toList());
    }
}
