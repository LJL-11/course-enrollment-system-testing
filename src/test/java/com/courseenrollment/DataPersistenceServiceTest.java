package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import com.courseenrollment.model.*;
import com.courseenrollment.service.DataPersistenceService;
import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class DataPersistenceServiceTest {
    @TempDir Path work;

    static Stream<Row> cases() throws IOException {
        return Stream.concat(rows("persistence"), probes("DPX[0-9]+"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void isolatedRoundTrip(Row row) throws Exception {
        // Each invocation has an independent cwd. No user.dir tricks or repository data access.
        String out = Sandbox.run(work, Probe.class, "", row.id(),
                row.fields().getOrDefault("students", "0"), row.fields().getOrDefault("courses", "0"),
                row.fields().getOrDefault("charset", "-"));
        var line = out.lines().filter(s -> s.startsWith("RESULT=")).findFirst().orElseThrow();
        row.check(line.substring("RESULT=".length()), "独立 JVM，临时 data/ 和 backups/ 目录");
    }

    public static final class Probe {
        private final Fixture f = new Fixture();
        private final DataPersistenceService data = new DataPersistenceService("backups", f.courses, f.auth);

        public static void main(String[] args) throws Exception {
            var probe = new Probe();
            var result = switch (args[0]) {
                case "DPX1" -> probe.backupLogin();
                case "DPX2" -> probe.richStudent();
                case "DPX3" -> probe.csvExport();
                case "DPX4" -> probe.backupEnrollments();
                case "DPX5" -> probe.missingBackup();
                case "DPX6" -> probe.incompleteBackup();
                default -> probe.csvRoundTrip(Integer.parseInt(args[1]), Integer.parseInt(args[2]), args[3]);
            };
            System.out.println("RESULT=" + result);
        }

        private String csvRoundTrip(int students, int courses, String text) {
            String prefix = text.equals("中文") ? "学" : "S";
            Map<String, List<String>> original = new LinkedHashMap<>();
            assertTrue(data.loadEnrollments().isEmpty());
            for (int i = 1; i <= students; i++) {
                var ids = new ArrayList<String>();
                for (int j = 1; j <= courses; j++) {
                    ids.add((text.equals("中文") ? "课" : "C") + j);
                }
                original.put(prefix + i, ids);
            }
            data.saveEnrollments(original);
            var read = data.loadEnrollments();
            return read.size() + "名学生，" + read.values().stream().mapToInt(List::size).sum()
                    + "条关系，逐项" + (read.equals(original) ? "一致" : "不一致");
        }

        private String backup() {
            String notice = data.createBackup();
            assertTrue(notice.startsWith("Backup created successfully"), notice);
            List<String> backups = data.listBackups();
            assertEquals(1, backups.size());
            return Path.of("backups", backups.get(0)).toString();
        }

        private String backupLogin() {
            f.auth.registerUser(f.me);
            var c = f.course("存档", 2, 3);
            String dir = backup();
            f.courses.clearAllCourses();
            f.auth.clearAllUsers();
            String result = data.restoreBackup(dir);
            assertTrue(result.startsWith("Backup restored successfully"), result);
            assertNotNull(f.courses.getCourse(c.getId()));
            return "学生" + f.auth.getAllStudents().size() + "，课程" + f.courses.getAllCourses().size()
                    + "，登录" + yn(f.auth.login(f.me.getUsername(), "Example1!") != null);
        }

        private String richStudent() {
            var c = f.course("测试课", 2, 3);
            f.me.enrollInCourse(c);
            var now = LocalDateTime.now();
            var task = new Assignment("作业", "例题", now.plusDays(1), 100);
            task.submit();
            f.me.addAssignment(c, task);
            f.me.addExam(c, new Exam("期末考", "笔试", now.plusDays(5), Duration.ofHours(2), "A", 100));
            f.me.setStudySchedule(new StudySchedule());
            f.me.getStudySchedule().addStudySession(c, now.plusHours(1), Duration.ofHours(1));
            data.saveUsers(List.of(f.me));
            var loaded = data.loadUsers();
            if (loaded.isEmpty()) {
                return "学生0，未读回作业、考试及学习记录";
            }
            var s = (Student) loaded.get(0);
            assertTrue(s.getCourseAssignments(c).get(0).isSubmitted());
            return "学生" + loaded.size() + "，作业" + s.getCourseAssignments(c).size()
                    + "，考试" + s.getCourseExams(c).size()
                    + "，学习记录" + s.getStudySchedule().getCourseStudySessions(c).size();
        }

        private List<Map<String, String>> read(String file) throws IOException {
            var format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build();
            try (var reader = Files.newBufferedReader(Path.of("export", file), UTF_8);
                 var parser = format.parse(reader)) {
                return parser.stream().map(record -> record.toMap()).toList();
            }
        }

        private String csvExport() throws IOException {
            f.auth.registerUser(f.me);
            String name = "测试,\"基础\"";
            var c = f.course(name, 2, 3);
            f.me.enrollInCourse(c);
            f.me.addCourseGrade(c, 3.5);
            data.exportDataToCSV("export");
            var users = read("users.csv");
            var courses = read("courses.csv");
            var selected = read("enrollments.csv");
            assertEquals(1, courses.size());
            assertTrue(users.stream().noneMatch(u -> u.containsKey("Password")));
            assertEquals(c.getId(), selected.get(0).get("CourseID"));
            assertEquals(f.me.getStudentId(), selected.get(0).get("StudentID"));
            return "课程名一致" + yn(name.equals(courses.get(0).get("Name"))) + "，学生行"
                    + users.stream().filter(r -> r.get("Type").equals("Student")).count()
                    + "，选课行" + selected.size() + "，成绩" + selected.get(0).get("Grade");
        }

        private String backupEnrollments() {
            f.auth.registerUser(f.me);
            var course = f.course("甲", 3, 2);
            assertTrue(f.enrollment.enrollStudent(f.me, course));
            var before = Map.of(f.me.getStudentId(), List.of(course.getId()));
            data.saveEnrollments(before);
            var dir = backup();
            data.saveEnrollments(Map.of());
            assertTrue(data.loadEnrollments().isEmpty());
            assertTrue(data.restoreBackup(dir).startsWith("Backup restored successfully"));
            return "选课关系已还原" + yn(before.equals(data.loadEnrollments()));
        }

        private String incompleteBackup() throws IOException {
            f.auth.registerUser(f.me);
            f.course("原有课", 1, 2);
            String dir = backup();
            var newcomer = Fixture.student(2);
            f.auth.registerUser(newcomer);
            var extra = f.course("新增课", 2, 3);
            Files.writeString(Path.of(dir, "courses.dat"), "broken", UTF_8);
            var message = data.restoreBackup(dir);
            return "恢复失败" + yn(message.startsWith("Failed to restore backup"))
                    + "，新增学生保留" + yn(f.auth.getAllStudents().contains(newcomer))
                    + "，新增课程保留" + yn(f.courses.getCourse(extra.getId()) == extra);
        }

        private String missingBackup() {
            f.auth.registerUser(f.me);
            var response = data.restoreBackup("missing");
            return "恢复失败" + yn(response.startsWith("Failed to restore backup"))
                    + "，原名单保留" + yn(f.auth.getAllStudents().equals(List.of(f.me)));
        }
    }
}
