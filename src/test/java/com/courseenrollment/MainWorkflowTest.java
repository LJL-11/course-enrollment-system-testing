package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.yn;
import static org.junit.jupiter.api.Assertions.*;

class MainWorkflowTest {
    private static final String JOIN = "2\nMay\nWong\nlearner\none@example.test\nExample1!\n";
    private static final String LOGIN = "1\nlearner\nExample1!\n";
    private static final String ENROLL = JOIN + LOGIN + "3\nC1000\n";
    @TempDir Path folder;

    static Stream<Row> passwords() throws IOException {
        return CaseBook.rows("password");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("passwords")
    void validatePassword(Row row) throws Exception {
        String text = row.get("sample");
        assertEquals(row.number("length"), text.length());
        assertEquals(row.yes("upper"), text.chars().anyMatch(Character::isUpperCase));
        assertEquals(row.yes("lower"), text.chars().anyMatch(Character::isLowerCase));
        assertEquals(row.yes("digit"), text.chars().anyMatch(Character::isDigit));
        assertEquals(row.yes("special"), text.contains("!"));
        var method = Main.class.getDeclaredMethod("isValidPassword", String.class);
        method.setAccessible(true);
        boolean valid = (boolean) method.invoke(null, text);
        row.check(valid ? "接受" : "拒绝", "isValidPassword=" + valid);
    }

    static Stream<Row> console() throws IOException {
        return CaseBook.probes("CL[0-9]+");
    }

    private String run(String input) throws Exception {
        String out = Sandbox.run(folder, Main.class, input);
        assertTrue(out.contains("Goodbye!"), "Main must exit normally");
        return out;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("console")
    void consoleLifecycle(Row row) throws Exception {
        switch (row.id()) {
            case "CL01" -> {
                var out = run("abc\n-1\n3\n");
                row.check("数字提示" + yn(out.contains("Please enter a number."))
                        + "，范围提示" + yn(out.contains("Please enter 1, 2, or 3."))
                        + "，正常退出" + yn(out.contains("Goodbye!")));
            }
            case "CL02" -> {
                var first = run(JOIN + LOGIN + "6\n3\n");
                var second = run(LOGIN + "6\n3\n");
                row.check("首次登录" + yn(first.contains("Student Menu"))
                                + "，重启登录" + yn(second.contains("Student Menu")),
                        second.contains("Invalid credentials.") ? "Invalid credentials. Please try again." : "Student Menu");
            }
            case "CL03" -> {
                String out = run(ENROLL + "2\n5\n4\nC1000\n2\n6\n3\n");
                row.check("选课" + yn(out.contains("Successfully enrolled in course."))
                        + "，可见课程" + yn(out.contains("Your Courses:\nC1000: Math 101"))
                        + "，可见课表" + yn(out.contains("09:00 - 10:00: Math 101"))
                        + "，退课" + yn(out.contains("Course dropped successfully.")
                            && out.substring(out.indexOf("Course dropped successfully.")).contains("You are not enrolled")),
                        out.contains("No courses enrolled") ? "No courses enrolled" : "Math 101");
            }
            case "CL04" -> {
                String first = run(ENROLL + "1\n6\n3\n");
                String second = run("2\nJay\nZhu\nsecond\ntwo@example.test\nExample2!\n1\nsecond\nExample2!\n1\n6\n3\n");
                row.check("重启前" + lastCount(first) + "，重启后" + lastCount(second),
                        "读取同一门 Math 101 的已选人数，第二次用另一合成学生查询");
            }
            case "CL05" -> {
                run("3\n");
                String out = run("1\nadmin\nadmin123\n1\nBiology\nLab\nBIO\n1\n3\n5\nLi\nn\n3\n4\n3\n");
                String listing = out.substring(out.indexOf("All Courses:"));
                long size = listing.lines().filter(line -> line.matches("C[0-9]+: .*")).count();
                row.check("保留原课" + yn(listing.contains("Math 101")) + "，新课可见"
                        + yn(listing.contains("Biology")) + "，课程数" + size);
            }
            default -> throw new AssertionError(row.id());
        }
    }

    private static int lastCount(String out) {
        var matcher = Pattern.compile("Math 101 \\(3 credits, (\\d+)/30 enrolled\\)").matcher(out);
        int result = -1;
        while (matcher.find()) {
            result = Integer.parseInt(matcher.group(1));
        }
        assertTrue(result >= 0, "Expected Math 101 in the course list");
        return result;
    }

    @Test
    void administrativeCourseLifecycleInIsolatedConsole() throws Exception {
        // Built-in demo role, running only against an empty temporary directory.
        String out = run("1\nadmin\nadmin123\nx\n0\n1\nBiology\nLab\nBIO\n1\n3\n5\nLi\n"
                + "y\n4\n9\n15\nRoom 1\nn\n3\n2\nC1003\n2\nmissing\n4\n3\n");
        assertTrue(out.contains("Admin Menu"));
        assertTrue(out.contains("Course added successfully with ID: C1003"));
        assertTrue(out.contains("Class time added."));
        assertTrue(out.contains("C1003: Biology (3 credits, 0/5 enrolled)"));
        assertTrue(out.contains("Course removed successfully."));
        assertTrue(out.contains("Failed to remove course."));
    }

    @Test
    void rejectedInputsReturnToMenusWithoutCreatingUsers() throws Exception {
        String out = run("2\n\n2\nLin\n\n2\nLin\nLi\nab\n2\nLin\nLi\nabc\nbad\n"
                + "2\nLin\nLi\nabc\nm@example.test\nshort\n" + JOIN + "2\nBo\nYu\nlearner\n"
                + LOGIN + "x\n99\n2\n4\n5\n6\n3\n");
        for (String msg : new String[]{"First name cannot be empty.", "Last name cannot be empty.",
                "Username must be at least 3", "Please enter a valid email", "Password must be at least 8",
                "Username is already taken.", "Invalid input.", "Invalid option.", "No courses enrolled"}) {
            assertTrue(out.contains(msg), msg);
        }
        assertEquals(1, out.split("Registration successful!", -1).length - 1);
    }

    @Test
    @SuppressWarnings("unchecked")
    void expiredSessionCleanupPreservesAnActiveSession() throws Exception {
        var field = Main.class.getDeclaredField("userLastActivity");
        field.setAccessible(true);
        var previous = field.get(null);
        java.util.Map<String, Long> activities = new java.util.HashMap<>();
        activities.put("recent", System.currentTimeMillis());
        activities.put("stale", System.currentTimeMillis() - 31 * 60_000L);
        try {
            field.set(null, activities);
            var cleanup = Main.class.getDeclaredMethod("cleanupInactiveSessions");
            cleanup.setAccessible(true);
            cleanup.invoke(null);
            assertEquals(java.util.Set.of("recent"), activities.keySet());
        } finally {
            field.set(null, previous);
        }
    }
}
