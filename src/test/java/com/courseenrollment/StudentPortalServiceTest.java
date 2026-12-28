package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import com.courseenrollment.model.Course;
import com.courseenrollment.model.Assignment;
import com.courseenrollment.model.Exam;
import com.courseenrollment.model.StudySchedule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.*;
import static org.junit.jupiter.api.Assertions.*;

class StudentPortalServiceTest {
    private final Fixture f = new Fixture();

    static Stream<Row> gpa() throws IOException {
        return rows("gpa");
    }

    private String result() {
        return "GPA=" + decimal(f.portal.calculateGPA(f.me)) + "，学分=" + f.me.getTotalCredits();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("gpa")
    void weightedGrades(Row row) throws Exception {
        Course a = f.course("甲", row.number("creditA"), 10);
        Course b = f.course("乙", row.number("creditB"), 10);
        f.me.enrollInCourse(a);
        f.me.enrollInCourse(b);
        f.me.addCourseGrade(a, row.number("gradeA"));
        f.me.addCourseGrade(b, row.number("gradeB"));
        row.check(result(), row.get("calculation"));
        assertEquals(f.me.getGPA(), f.me.getGpa(), 1e-10);
        assertTrue(f.report.generateStudentProgressReport(f.me).contains("甲"));
    }

    static Stream<Row> boundaries() throws IOException {
        return probes("GPX[0-9]+");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundaries")
    void partialGradesCorrectionsAndDropping(Row row) throws Exception {
        Course a = f.course("甲", 2, 10), b = f.course("乙", 3, 10);
        if (row.id().equals("GPX1")) {
            row.check(result());
            return;
        }
        f.me.enrollInCourse(a);
        if (row.id().equals("GPX5")) {
            f.me.enrollInCourse(a);
            row.check("课程" + f.me.getEnrolledCourses().size() + "，学分" + f.me.getTotalCredits());
            return;
        }
        f.me.enrollInCourse(b);
        if (row.id().equals("GPX6")) {
            f.me.setGrade(a, 4.0);
            f.me.setGrade(b, 2.0);
            row.check(result() + "，甲成绩一致" + yn(f.me.getGrade(a) == f.me.getCourseGrade(a)));
            return;
        }
        f.me.addCourseGrade(a, 4.0);
        if (!row.id().equals("GPX2")) {
            f.me.addCourseGrade(b, 2.0);
        }
        switch (row.id()) {
            case "GPX2" -> { }
            case "GPX3" -> f.me.addCourseGrade(a, 3.0);
            case "GPX4" -> f.me.dropCourse(b);
            default -> throw new AssertionError(row.id());
        }
        row.check(result());
    }

    @ParameterizedTest
    @CsvSource({"0,1", "29,1", "30,2", "59,2", "60,3", "89,3", "90,4"})
    void creditBoundariesControlRecommendations(int credits, int expectedLevel) {
        if (credits > 0) {
            f.me.enrollInCourse(f.course("学分累计", credits, 10));
        }
        for (int level = 1; level <= 4; level++) {
            for (int i = 1; i <= 6; i++) {
                f.courses.createCourse("C" + level + i, "课程", "CS", level, i, 20, "Chen");
            }
        }
        var blocked = f.courses.createCourse("Full", "课程", "CS", expectedLevel, 10, 1, "Chen");
        blocked.incrementEnrollment();
        f.courses.createCourse("Other", "跨专业", "MATH", expectedLevel, 12, 20, "Li");
        var result = f.portal.getRecommendedCourses(f.me);
        assertEquals(List.of(6, 5, 4, 3, 2), result.stream().map(Course::getCredits).toList());
        assertTrue(result.stream().allMatch(c -> c.getLevel() == expectedLevel));
    }

    @Test
    void updateAndRemoveContactDetailsAndRespectEmptyInputs() {
        f.portal.updateStudentProfile(f.me, "new@example.test", "MATH");
        f.portal.updateStudentProfile(f.me, "", "");
        assertEquals("new@example.test", f.me.getEmail());
        assertEquals("MATH", f.me.getMajor());
        f.portal.updateProfilePicture(f.me, new byte[]{1, 2, 3});
        f.portal.addEmergencyContact(f.me, "测试联系人", "模拟", "000", "contact@example.test", "测试地址");
        var contact = f.me.getEmergencyContacts().get(0);
        f.portal.setEmergencyContact(f.me, contact);
        assertSame(contact, f.me.getEmergencyContact());
        assertEquals("测试联系人", contact.getName());
        assertEquals("模拟", contact.getRelationship());
        assertEquals("000", contact.getPhone());
        assertEquals("contact@example.test", contact.getEmail());
        assertEquals("测试地址", contact.getAddress());
        assertTrue(contact.toString().contains("测试地址"));
        f.portal.removeEmergencyContact(f.me, contact);
        assertTrue(f.me.getEmergencyContacts().isEmpty());
    }

    @Test
    void dashboardSortsUpcomingEventsAndOmitsCompletedOrPastItems() {
        var now = LocalDateTime.now();
        var course = f.course("Portal", 3, 8);
        f.me.enrollInCourse(course);
        f.portal.setStudySchedule(f.me, new StudySchedule());
        f.portal.generateStudySchedule(f.me, course, now.plusDays(2), Duration.ofMinutes(45));
        for (int days : new int[]{10, -2, 3, 5}) {
            var a = new Assignment("A" + days, "task", now.plusDays(days), 100);
            var e = new Exam("E" + days, "quiz", now.plusDays(days), Duration.ofHours(1), "B", 100);
            if (days == 5) {
                a.submit();
                a.setScore(80);
                e.setScore(50);
            }
            f.me.addAssignment(course, a);
            f.me.addExam(course, e);
        }
        var assignments = f.portal.getUpcomingAssignments(f.me);
        var exams = f.portal.getUpcomingExams(f.me);
        assertEquals(List.of("A3", "A10"), assignments.stream()
                .map(v -> ((Assignment) v.get("assignment")).getTitle()).toList());
        assertEquals(List.of("E3", "E10"), exams.stream().map(v -> ((Exam) v.get("exam")).getTitle()).toList());
        var dashboard = f.portal.getStudentDashboard(f.me);
        assertSame(f.me, dashboard.get("student"));
        assertEquals(3, dashboard.get("totalCredits"));
        assertEquals(60, f.portal.getCourseProgress(f.me).get(course), 1e-8);
        assertEquals(Duration.ofMinutes(45), f.me.getStudySchedule()
                .getWeeklyStudyHours(List.of(course)).get(course));
    }

    @Test
    void scheduleGroupsByDayAndSortsWithinTheDayWhenRosterIsAvailable() {
        // Supply a known roster so that the presentation logic is tested independently of EL01.
        var a = f.course("早课", 3, 5);
        var b = f.course("晚课", 2, 5);
        Fixture.monday(b, 15, 0);
        Fixture.monday(a, 8, 30);
        b.setSchedule(java.time.DayOfWeek.TUESDAY, java.time.LocalTime.of(7, 0), Duration.ofHours(1), "B204");
        var givenRoster = new com.courseenrollment.service.EnrollmentService(f.courses) {
            @Override
            public List<Course> getStudentEnrollments(com.courseenrollment.model.Student student) {
                return List.of(b, a);
            }
        };
        var portal = new com.courseenrollment.service.StudentPortalService(givenRoster, f.courses);
        var text = portal.getStudentSchedule(f.me);
        assertTrue(text.contains("08:30 - 09:30: 早课 (at A101)"));
        assertTrue(text.indexOf("08:30") < text.indexOf("15:00"));
        assertTrue(text.indexOf("MONDAY") < text.indexOf("TUESDAY"));
        assertTrue(text.contains("07:00 - 08:00: 晚课 (at B204)"));
    }
}
