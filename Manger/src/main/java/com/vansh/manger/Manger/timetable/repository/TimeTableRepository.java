package com.vansh.manger.Manger.timetable.repository;

import com.vansh.manger.Manger.timetable.entity.TimeTable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TimeTableRepository extends JpaRepository<TimeTable, Long> {

    @EntityGraph(attributePaths = {"teacherAssignment", "teacherAssignment.subject", "teacherAssignment.teacher", "teacherAssignment.classroom"})
    List<TimeTable> findBySchool_Id(Long schoolId);

    Optional<TimeTable> findByIdAndSchool_Id(Long id, Long schoolId);

    @EntityGraph(attributePaths = {"teacherAssignment", "teacherAssignment.subject", "teacherAssignment.teacher", "teacherAssignment.classroom"})
    List<TimeTable> findByTeacherAssignment_Teacher_Id(Long teacherId);

    @EntityGraph(attributePaths = {"teacherAssignment", "teacherAssignment.subject", "teacherAssignment.teacher", "teacherAssignment.classroom"})
    List<TimeTable> findByTeacherAssignment_Teacher_IdAndDay(Long teacherId, DayOfWeek day);

    @EntityGraph(attributePaths = {"teacherAssignment", "teacherAssignment.subject", "teacherAssignment.teacher", "teacherAssignment.classroom"})
    List<TimeTable> findByTeacherAssignment_Classroom_Id(Long classroomId);

    @Query("""
            select case when count(t) > 0 then true else false end
            from TimeTable t
            where t.teacherAssignment.teacher.id = :teacherId
              and t.day = :day
              and t.startTime < :endTime
              and t.endTime > :startTime
            """)
    boolean existsTeacherConflict(@Param("teacherId") Long teacherId,
                                  @Param("day") DayOfWeek day,
                                  @Param("startTime") LocalTime startTime,
                                  @Param("endTime") LocalTime endTime);

    @Query("""
            select case when count(t) > 0 then true else false end
            from TimeTable t
            where t.teacherAssignment.classroom.id = :classroomId
              and t.day = :day
              and t.startTime < :endTime
              and t.endTime > :startTime
            """)
    boolean existsClassroomConflict(@Param("classroomId") Long classroomId,
                                    @Param("day") DayOfWeek day,
                                    @Param("startTime") LocalTime startTime,
                                    @Param("endTime") LocalTime endTime);

    @Query("""
            select case when count(t) > 0 then true else false end
            from TimeTable t
            where t.teacherAssignment.teacher.id = :teacherId
              and t.day = :day
              and t.startTime < :endTime
              and t.endTime > :startTime
              and t.id <> :excludedId
            """)
    boolean existsTeacherConflictExcludingId(@Param("teacherId") Long teacherId,
                                             @Param("day") DayOfWeek day,
                                             @Param("startTime") LocalTime startTime,
                                             @Param("endTime") LocalTime endTime,
                                             @Param("excludedId") Long excludedId);

    @Query("""
            select case when count(t) > 0 then true else false end
            from TimeTable t
            where t.teacherAssignment.classroom.id = :classroomId
              and t.day = :day
              and t.startTime < :endTime
              and t.endTime > :startTime
              and t.id <> :excludedId
            """)
    boolean existsClassroomConflictExcludingId(@Param("classroomId") Long classroomId,
                                               @Param("day") DayOfWeek day,
                                               @Param("startTime") LocalTime startTime,
                                               @Param("endTime") LocalTime endTime,
                                               @Param("excludedId") Long excludedId);
}
