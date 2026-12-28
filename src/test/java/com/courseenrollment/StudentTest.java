package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import com.courseenrollment.model.Assignment;
import com.courseenrollment.model.Exam;
import com.courseenrollment.model.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.*;
import static org.junit.jupiter.api.Assertions.*;

class StudentTest {
    private final Fixture f = new Fixture();

    static Stream<Row> cases() throws IOException {
        return rows("assignment");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void assignmentLifecycle(Row row) throws Exception {
        var course = f.course("作业课", 3, 8);
        f.me.enrollInCourse(course);
        var now = LocalDateTime.now();
        var a = new Assignment("作业一", "内容", now.plusDays(row.get("due").equals("已过期") ? -2 : 2), 100);
        var exam = new Exam("期中", "合作", now.plusDays(5), Duration.ofHours(1), "A", 100);
        f.me.addAssignment(course, a);
        f.me.addExam(course, exam);
        if (!row.get("state").equals("未提交")) {
            a.submit();
        }
        if (row.get("state").equals("已批改")) {
            a.setScore(80);
        }
        if (row.get("exam").equals("已考60分")) {
            exam.setScore(60);
        }
        int pending = f.portal.getUpcomingAssignments(f.me).size();
        double progress = f.portal.getCourseProgress(f.me).get(course);
        row.check("已提交" + yn(a.isSubmitted()) + "，得分" + (int) a.getScore()
                + "，迟交" + yn(a.isLate()) + "，待办" + pending + "，进度" + decimal(progress) + "%",
                "有提交时间" + yn(a.getSubmissionDate() != null) + "，考试已完成" + yn(exam.isCompleted()));
        assertEquals(a.isSubmitted(), a.getSubmissionDate() != null);
    }

    static Stream<Row> boundaries() throws IOException {
        return probes("ASX[0-9]+");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundaries")
    void scoreBoundaries(Row row) throws Exception {
        var a = new Assignment("练习", "内容", LocalDateTime.now().plusDays(1), 100);
        a.submit();
        if (!row.id().equals("ASX2")) {
            boolean high = row.id().equals("ASX1");
            a.setScore(80);
            boolean rejected = false;
            try {
                a.setScore(high ? 101 : -1);
            } catch (IllegalArgumentException ex) {
                rejected = true;
            }
            row.check((high ? "超分被拒" : "负分被拒") + yn(rejected) + "，保留" + (int) a.getScore() + "分");
        } else {
            a.setScore(0);
            row.check("已提交" + yn(a.isSubmitted()) + "，得分" + (int) a.getScore());
        }
    }

    @Test
    void courseSpecificCopiesAreIndependent() {
        var course = f.course("选修", 2, 3);
        assertEquals(Role.STUDENT, f.me.getRole());
        assertTrue(f.me.toString().contains(f.me.getStudentId()));
        assertTrue(f.me.getCourseAssignments(course).isEmpty());
        assertTrue(f.me.getCourseExams(course).isEmpty());
        f.me.setGrade(course, 1.0);
        assertNull(f.me.getGrade(course));
        f.me.enrollInCourse(course);
        f.me.setGrade(course, 3.5);
        f.me.getGrades().clear();
        f.me.getEnrolledCourses().clear();
        assertEquals(List.of(course), f.me.getEnrolledCourses());
        assertEquals(3.5, f.me.getGrade(course));
        f.me.addCompletedCourse(course);
        f.me.dropCourse(course);
        f.me.dropCourse(course);
        assertTrue(f.me.getGrades().isEmpty());
        assertEquals(0, f.me.getTotalCredits());
    }

    @Test
    void examTimeAndScoreTransitionsRespectMaximum() {
        var when = LocalDateTime.of(2026, 12, 15, 9, 0);
        var exam = new Exam("A", "details", when, Duration.ofMinutes(90), "A", 100);
        var second = new Exam("B", "details", when.plusHours(1), Duration.ofHours(1), "B", 100);
        assertTrue(exam.hasConflict(second));
        assertTrue(exam.getId().startsWith("E"));
        assertTrue(exam.toString().contains("Not Completed"));
        second.setDateTime(when.plusHours(3));
        assertFalse(exam.hasConflict(second));
        assertFalse(second.hasConflict(exam));
        exam.setTitle("期末");
        exam.setDescription("开卷");
        exam.setLocation("楼一");
        exam.setDuration(Duration.ofMinutes(120));
        exam.setMaxScore(120);
        assertEquals("期末", exam.getTitle());
        assertEquals("开卷", exam.getDescription());
        assertEquals("楼一", exam.getLocation());
        assertEquals(Duration.ofHours(2), exam.getDuration());
        assertEquals(when.plusHours(2), exam.getEndTime());
        assertThrows(IllegalArgumentException.class, () -> exam.setScore(121));
        assertFalse(exam.isCompleted());
        exam.setScore(120);
        assertTrue(exam.isCompleted());
        assertTrue(exam.toString().contains("120"));
    }

    @Test
    void assignmentMetadataSurvivesSubmission() {
        var date = LocalDateTime.now().plusDays(2);
        var task = new Assignment("A", "instructions", date, 100);
        assertTrue(task.getId().startsWith("A"));
        assertTrue(task.toString().contains("Not Submitted"));
        task.setTitle("论文");
        task.setDescription("个人作业");
        task.setMaxScore(30);
        task.setDueDate(date.plusDays(5));
        task.submit();
        task.setScore(30);
        assertEquals("论文", task.getTitle());
        assertEquals("个人作业", task.getDescription());
        assertEquals(date.plusDays(5), task.getDueDate());
        assertEquals(30.0, task.getMaxScore());
        assertEquals(30.0, task.getScore());
        assertFalse(task.toString().contains("Not Submitted"));
    }

    @Test
    void droppingOneGradedCourseRetainsTheOtherGrade() {
        var a = f.course("留读", 3, 10);
        var b = f.course("退选", 2, 10);
        f.me.enrollInCourse(a);
        f.me.enrollInCourse(b);
        f.me.setGrade(a, 3.5);
        f.me.setGrade(b, 2.5);
        f.me.dropCourse(b);
        assertEquals(3.5, f.me.getGpa(), 1e-9);
        assertEquals(3.5, f.me.getGrade(a));
        assertNull(f.me.getGrade(b));
        assertEquals(3, f.me.getTotalCredits());
    }

    @Test
    void changingDepartmentAndReadingRoleDoNotAffectStudentRecords() {
        var admin = f.auth.getAllAdmins().get(0);
        String id = admin.getAdminId();
        admin.setDepartment("教务");
        assertEquals("教务", admin.getDepartment());
        assertEquals(id, admin.getAdminId());
        assertEquals(Role.ADMIN, admin.getRole());
        f.me.setRole(Role.STUDENT);
        assertEquals(Role.STUDENT, f.me.getRole());
        assertTrue(f.auth.getAllStudents().isEmpty());
    }
}
