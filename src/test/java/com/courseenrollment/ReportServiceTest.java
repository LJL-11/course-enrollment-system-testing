package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.*;
import static org.junit.jupiter.api.Assertions.*;

class ReportServiceTest {
    private final Fixture f = new Fixture();

    static Stream<Row> counts() throws IOException {
        return rows("report");
    }

    private static String value(String report, String key) {
        var matcher = Pattern.compile("(?m)^" + Pattern.quote(key) + ": (.+)$").matcher(report);
        assertTrue(matcher.find(), "Missing report field " + key);
        return matcher.group(1).strip().replace(',', '.');
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("counts")
    void averageIsPerCourseNotPooled(Row row) throws Exception {
        var a = f.course("甲", 3, row.number("capacityA"));
        var b = f.course("乙", 3, 2);
        for (int i = 0; i < row.number("countA"); i++) {
            a.incrementEnrollment();
        }
        for (int i = 0; i < row.number("countB"); i++) {
            b.incrementEnrollment();
        }
        String stats = f.report.generateSystemStatisticsReport();
        row.check("人次=" + value(stats, "Total Enrollments") + "，平均选课率="
                + value(stats, "Average Enrollment Rate"), "甲" + a.getCurrentEnrollment()
                + "/" + a.getMaxEnrollment() + "，乙" + b.getCurrentEnrollment() + "/2");
    }

    static Stream<Row> scenarios() throws IOException {
        return probes("RPX[0-9]+");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("scenarios")
    void enrollmentAndPopularity(Row row) throws Exception {
        switch (row.id()) {
            case "RPX1" -> {
                var course = f.course("目标课", 3, 4);
                assertTrue(f.enrollment.enrollStudent(f.me, course));
                row.check("报告含目标课" + yn(f.report.generateStudentReport(f.me).contains("目标课")));
            }
            case "RPX2" -> {
                var a = f.course("半满", 3, 2);
                var b = f.course("满员", 3, 2);
                a.incrementEnrollment();
                b.incrementEnrollment();
                b.incrementEnrollment();
                var rank = f.report.generateCoursePopularityReport();
                var enrollment = f.report.generateEnrollmentReport();
                row.check("满员排前" + yn(rank.contains("满员") && rank.indexOf("满员") < rank.indexOf("半满"))
                        + "，状态正确" + yn(enrollment.contains("Enrollment: 1/2\nAvailability: Available")
                        && enrollment.contains("Enrollment: 2/2\nAvailability: Full")));
            }
            case "RPX3" -> {
                var stats = f.report.generateSystemStatisticsReport();
                row.check("学生" + value(stats, "Total Students") + "，课程" + value(stats, "Total Courses")
                        + "，平均选课率" + value(stats, "Average Enrollment Rate"));
            }
            default -> throw new AssertionError(row.id());
        }
    }

    @Test
    void departmentCourseAndProgressReportsUseTheRightPopulation() {
        var a = f.course("基础", 3, 4);
        Fixture.monday(a, 10, 0);
        f.courses.createCourse("进阶", "高阶课程", "CS", 2, 3, 5, "Z");
        f.courses.createCourse("无关课程", "其他系", "MATH", 1, 1, 5, "Q");
        f.me.enrollInCourse(a);
        f.me.addCourseGrade(a, 3.5);
        f.auth.registerUser(f.me);
        String department = f.report.generateDepartmentReport("CS");
        assertEquals("2", value(department, "Total Courses"));
        assertEquals("1", value(department, "Total Students"));
        assertEquals("3.50", value(department, "Average GPA"));
        assertEquals("0.00", value(f.report.generateDepartmentReport("MATH"), "Average GPA"));
        String major = f.report.generateMajorReport("CS");
        assertTrue(major.indexOf("基础") >= 0 && major.indexOf("基础") < major.indexOf("进阶"));
        assertFalse(major.contains("无关课程"));
        assertTrue(f.report.generateCourseReport(a).contains("10:00 - 11:00 at A101"));
        var progress = f.report.generateStudentProgressReport(f.me);
        assertTrue(progress.contains("基础"));
        assertEquals("3.50", value(progress, "GPA"));
        assertEquals("3", value(progress, "Total Credits"));
        assertTrue(f.report.generateSystemStatisticsReport().contains("CS: 1 students"));
    }

    @Test
    void studentReportShowsGradesOnlyForMarkedCoursesWithAKnownRoster() {
        var a = f.course("已评分", 2, 3);
        var b = f.course("未评分", 3, 3);
        f.me.enrollInCourse(a);
        f.me.enrollInCourse(b);
        f.me.setGrade(a, 3.5);
        var roster = new com.courseenrollment.service.EnrollmentService(f.courses) {
            @Override
            public java.util.List<com.courseenrollment.model.Course> getStudentEnrollments(
                    com.courseenrollment.model.Student student) {
                return java.util.List.of(a, b);
            }
        };
        var report = new com.courseenrollment.service.ReportService(f.courses, f.auth, roster);
        String text = report.generateStudentReport(f.me).replace(',', '.');
        assertTrue(text.contains("已评分 (" + a.getId() + ") - 2 credits - Grade: 3.5"));
        assertTrue(text.contains("未评分 (" + b.getId() + ") - 3 credits\n"));
        assertEquals(1, text.lines().filter(line -> line.contains(" - Grade: ")).count());
    }
}
