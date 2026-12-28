package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import com.courseenrollment.model.Course;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.*;
import static org.junit.jupiter.api.Assertions.*;

@ResourceLock("MainStaticState")
class EnrollmentServiceTest {
    private final Fixture f = new Fixture();

    static Stream<Row> matrix() throws IOException {
        return rows("enrollment");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("matrix")
    void sameConditionsAtTwoEntryPoints(Row row) throws Exception {
        Course previous = f.course("已选课", 2, 3);
        Course target = f.course("目标课", 3, 2);
        // Preload rosters before assigning times so that duplicate+conflict is reachable.
        assertTrue(f.enrollment.enrollStudent(f.me, previous));
        assertTrue(f.enrollment.enrollStudent(row.yes("duplicate") ? f.me : Fixture.student(2), target));
        if (row.yes("full")) {
            assertTrue(f.enrollment.enrollStudent(Fixture.student(3), target));
        }
        Fixture.monday(previous, 9, 0);
        LocalTime start = LocalTime.parse(row.get("start"));
        Fixture.monday(target, start.getHour(), start.getMinute());
        assertEquals(row.yes("conflict"), previous.hasScheduleConflict(target));
        int before = target.getCurrentEnrollment();
        String message;
        if (row.get("entry").equals("门户")) {
            var result = f.portal.enrollInCourse(f.me, target.getId());
            message = result.getMessage();
            assertEquals(result.isSuccess(), message.startsWith("Successfully"));
        } else {
            message = f.menuEnrollment(target);
        }
        long count = f.enrollment.getEnrolledCourses(f.me).stream().filter(c -> c == target).count();
        row.check(message + " 人数" + before + "→" + target.getCurrentEnrollment() + "，本人记录" + count + "条",
                "已有课09:00–10:00，目标课" + start + "–" + start.plusHours(1));
        assertTrue(f.enrollment.getEnrolledCourses(f.me).contains(previous));
    }

    static Stream<Row> probes() throws IOException {
        return CaseBook.probes("EL[0-9]+");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("probes")
    void courseStateAcrossServices(Row row) throws Exception {
        Course target = f.course("目标课", 3, 2);
        Fixture.monday(target, 9, 0);
        var service = f.enrollment;
        assertTrue(service.enrollStudent(f.me, target.getId()));
        switch (row.id()) {
            case "EL01" -> row.check("服务" + service.getEnrolledCourses(f.me).size()
                    + "，门户" + f.portal.getEnrolledCourses(f.me).size()
                    + "，课表含目标课" + yn(f.portal.getStudentSchedule(f.me).contains("目标课")));
            case "EL02" -> {
                var second = f.course("另一门", 2, 3);
                Fixture.monday(second, 9, 30);
                row.check("冲突" + yn(service.hasScheduleConflict(f.me, second))
                        + "，说明" + service.getScheduleConflicts(f.me, second).size()
                        + "，冲突课" + service.getConflictingCourses(second, List.of(target)).size());
            }
            case "EL03" -> row.check("退课" + yn(f.portal.dropCourse(f.me, target.getId()))
                    + "，名单" + service.getEnrolledCourses(f.me).size()
                    + "，学分" + f.me.getTotalCredits() + "，余量" + f.courses.getAvailableSeats(target)
                    + "，再退" + yn(service.dropCourse(f.me, target.getId())));
            case "EL04" -> {
                service.setGrade(f.me, target, 3.5);
                row.check("成绩" + f.me.getGrade(target) + "，绩点" + decimal(f.portal.calculateGPA(f.me))
                        + "，学分" + f.me.getTotalCredits());
            }
            case "EL05" -> {
                var result = service.getEnrolledCourses(f.me);
                try {
                    result.clear();
                } catch (UnsupportedOperationException immutableSnapshot) {
                    // An immutable snapshot is equally safe for callers.
                }
                row.check("原名单" + service.getEnrolledCourses(f.me).size() + "，课程人数" + target.getCurrentEnrollment());
            }
            case "EL06" -> {
                var other = Fixture.student(2);
                assertTrue(service.enrollStudent(other, target));
                service.clearEnrollments();
                row.check("选课记录" + (service.getEnrolledCourses(f.me).size()+service.getEnrolledCourses(other).size())
                        + "，课程人数" + target.getCurrentEnrollment()
                        + "，学生持课" + (f.me.getEnrolledCourses().size()+other.getEnrolledCourses().size()));
            }
            default -> throw new AssertionError(row.id());
        }
    }

    @Test
    void unknownCourseAndOutsiderLeaveStateIntact() {
        var target = f.course("Intro", 1, 1);
        assertFalse(f.enrollment.enrollStudent(f.me, "absent"));
        assertEquals("Course not found.", f.portal.enrollInCourse(f.me, "absent").getMessage());
        assertFalse(f.enrollment.dropCourse(f.me, "absent"));
        assertFalse(f.portal.dropCourse(f.me, "absent"));
        assertFalse(f.enrollment.dropCourse(f.me, target));
        f.enrollment.setGrade(f.me, target, 3);
        assertNull(f.me.getGrade(target));
        assertTrue(f.enrollment.enrollStudent(f.me, target));
        assertFalse(f.enrollment.dropCourse(Fixture.student(2), target));
        assertEquals(1, target.getCurrentEnrollment());
        assertTrue(f.enrollment.getAvailableCourses().isEmpty());
        assertTrue(f.portal.getAvailableCourses().isEmpty());
        assertTrue(f.portal.searchCourses("Intro").isEmpty());
        assertTrue(f.enrollment.dropCourse(f.me, target));
        assertEquals(List.of(target), f.portal.searchCourses("intro"));
        assertEquals(List.of(target), f.enrollment.getAvailableCourses());
    }

    @Test
    void independentCourseAndStudentAreNeverReportedAsConflicts() {
        var target = f.course("甲", 1, 3);
        var other = f.course("乙", 1, 3);
        Fixture.monday(target, 9, 0);
        Fixture.monday(other, 15, 0);
        f.enrollment.enrollStudent(f.me, target);
        assertFalse(f.enrollment.hasScheduleConflict(f.me, other));
        assertTrue(f.enrollment.getScheduleConflicts(f.me, other).isEmpty());
        assertTrue(f.enrollment.getConflictingCourses(other, List.of(target)).isEmpty());
        assertTrue(f.enrollment.getStudentEnrollments(Fixture.student(2)).isEmpty());
    }
}
