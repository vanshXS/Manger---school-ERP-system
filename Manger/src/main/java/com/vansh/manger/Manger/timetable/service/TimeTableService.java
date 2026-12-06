package com.vansh.manger.Manger.timetable.service;

import com.vansh.manger.Manger.common.entity.School;
import com.vansh.manger.Manger.teacher.entity.Teacher;
import com.vansh.manger.Manger.teacher.entity.TeacherAssignment;
import com.vansh.manger.Manger.timetable.entity.TimeTable;
import com.vansh.manger.Manger.timetable.repository.TimeTableRepository;
import com.vansh.manger.Manger.teacher.repository.TeacherAssignmentRepository;
import com.vansh.manger.Manger.teacher.repository.TeacherRespository;
import com.vansh.manger.Manger.classroom.repository.ClassroomRespository;
import com.vansh.manger.Manger.common.util.AdminSchoolConfig;
import com.vansh.manger.Manger.timetable.dto.TimeTableRequestDTO;
import com.vansh.manger.Manger.timetable.dto.TimeTableResponseDTO;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TimeTableService {

    private final TimeTableRepository timeTableRepository;
    private final TeacherAssignmentRepository teacherAssignmentRepository;
    private final TeacherRespository teacherRespository;
    private final ClassroomRespository classroomRespository;
    private final AdminSchoolConfig adminSchoolConfig;

    public TimeTableResponseDTO mapToResponse(TimeTable timeTable) {
        return TimeTableResponseDTO.builder()
                .id(timeTable.getId())
                .teacherName(timeTable.getTeacherAssignment().getTeacher().getFirstName() + " " + timeTable.getTeacherAssignment().getTeacher().getLastName())
                .subjectName(timeTable.getTeacherAssignment().getSubject().getName())
                .classroomName(timeTable.getTeacherAssignment().getClassroom().getGradeLevel() + " " + timeTable.getTeacherAssignment().getClassroom().getSection())
                .day(String.valueOf(timeTable.getDay()))
                .startTime(timeTable.getStartTime())
                .endTime(timeTable.getEndTime())
                .build();
    }

    @Transactional
    public TimeTableResponseDTO createTimeTable(TimeTableRequestDTO requestDTO) {
        School school = adminSchoolConfig.requireCurrentSchool();
        validateTimeRange(requestDTO.getStartTime(), requestDTO.getEndTime());

        TeacherAssignment teacherAssignment = teacherAssignmentRepository.findById(requestDTO.getTeacherAssignmentId())
                .orElseThrow(() -> new IllegalArgumentException("No valid assignment found. Assign the teacher, subject, and classroom first."));

        validateAssignment(teacherAssignment, school);
        DayOfWeek day = parseDay(requestDTO.getDay());

        boolean teacherBusy = timeTableRepository
                .existsByTeacherAssignment_Teacher_IdAndDayAndStartTimeLessThanEqualAndEndTimeGreaterThanEqual(
                        teacherAssignment.getTeacher().getId(), day, requestDTO.getEndTime(), requestDTO.getStartTime());
        if (teacherBusy) {
            throw new IllegalStateException("Teacher is already scheduled during this time.");
        }

        boolean classBusy = timeTableRepository
                .existsByTeacherAssignment_Classroom_IdAndDayAndStartTimeLessThanEqualAndEndTimeGreaterThanEqual(
                        teacherAssignment.getClassroom().getId(), day, requestDTO.getEndTime(), requestDTO.getStartTime());
        if (classBusy) {
            throw new IllegalStateException("Classroom is already booked during this time.");
        }

        TimeTable timeTable = TimeTable.builder()
                .teacherAssignment(teacherAssignment)
                .day(day)
                .startTime(requestDTO.getStartTime())
                .endTime(requestDTO.getEndTime())
                .school(school)
                .build();

        return mapToResponse(timeTableRepository.save(timeTable));
    }

    @Transactional
    public TimeTableResponseDTO updateTimeTable(Long timetableId, TimeTableRequestDTO update) {
        School school = adminSchoolConfig.requireCurrentSchool();
        validateTimeRange(update.getStartTime(), update.getEndTime());

        TimeTable existing = timeTableRepository.findByIdAndSchool_Id(timetableId, school.getId())
                .orElseThrow(() -> new IllegalArgumentException("Timetable not found or does not belong to your school."));

        TeacherAssignment teacherAssignment = teacherAssignmentRepository.findById(update.getTeacherAssignmentId())
                .orElseThrow(() -> new IllegalArgumentException("No valid assignment found. Assign the teacher, subject, and classroom first."));

        validateAssignment(teacherAssignment, school);
        DayOfWeek day = parseDay(update.getDay());

        boolean teacherBusy = timeTableRepository.existsTeacherConflictExcludingId(
                teacherAssignment.getTeacher().getId(), day, update.getStartTime(), update.getEndTime(), existing.getId());
        if (teacherBusy) {
            throw new IllegalStateException("Teacher is already scheduled during this time.");
        }

        boolean classBusy = timeTableRepository.existsClassroomConflictExcludingId(
                teacherAssignment.getClassroom().getId(), day, update.getStartTime(), update.getEndTime(), existing.getId());
        if (classBusy) {
            throw new IllegalStateException("Classroom is already booked during this time.");
        }

        existing.setTeacherAssignment(teacherAssignment);
        existing.setStartTime(update.getStartTime());
        existing.setEndTime(update.getEndTime());
        existing.setDay(day);

        return mapToResponse(timeTableRepository.save(existing));
    }

    private void validateAssignment(TeacherAssignment assignment, School school) {
        if (assignment.getClassroom() == null || assignment.getClassroom().getSchool() == null
                || !assignment.getClassroom().getSchool().getId().equals(school.getId())) {
            throw new IllegalArgumentException("Assignment does not belong to your school.");
        }
        if (assignment.getTeacher() == null) {
            throw new IllegalArgumentException("The assignment has no teacher.");
        }
    }

    private void validateTimeRange(LocalTime startTime, LocalTime endTime) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new IllegalArgumentException("Start time must be before end time.");
        }
    }

    private DayOfWeek parseDay(String day) {
        if (day == null || day.isBlank()) {
            throw new IllegalArgumentException("A valid day is required.");
        }
        try {
            return DayOfWeek.valueOf(day.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid day: " + day, ex);
        }
    }

    public void deleteTimeTable(Long timeTableId) {
        School school = adminSchoolConfig.requireCurrentSchool();
        TimeTable timeTable = timeTableRepository.findByIdAndSchool_Id(timeTableId, school.getId())
                .orElseThrow(() -> new IllegalArgumentException("Timetable not found or does not belong to your school."));
        timeTableRepository.delete(timeTable);
    }

    @Transactional
    public List<TimeTableResponseDTO> getAll() {
        School school = adminSchoolConfig.requireCurrentSchool();
        return timeTableRepository.findBySchool_Id(school.getId()).stream().map(this::mapToResponse).toList();
    }

    public List<TimeTableResponseDTO> getByTeacherId(Long teacherId) {
        School school = adminSchoolConfig.requireCurrentSchool();
        Teacher teacher = teacherRespository.findByIdAndSchool_Id(teacherId, school.getId())
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found or does not belong to your school."));
        return timeTableRepository.findByTeacherAssignment_Teacher_Id(teacher.getId()).stream().map(this::mapToResponse).toList();
    }

    public List<TimeTableResponseDTO> getMyTimeTable(String email) {
        Teacher teacher = teacherRespository.findByEmailAndSchool_Id(email, adminSchoolConfig.requireCurrentSchool().getId())
                .orElseThrow(() -> new IllegalArgumentException("Teacher not found."));
        return timeTableRepository.findByTeacherAssignment_Teacher_Id(teacher.getId()).stream().map(this::mapToResponse).toList();
    }

    public List<TimeTableResponseDTO> getByClassroomId(Long classroomId) {
        School school = adminSchoolConfig.requireCurrentSchool();
        classroomRespository.findByIdAndSchool(classroomId, school)
                .orElseThrow(() -> new IllegalArgumentException("Classroom not found or does not belong to your school."));
        return timeTableRepository.findByTeacherAssignment_Classroom_Id(classroomId).stream().map(this::mapToResponse).toList();
    }
}
