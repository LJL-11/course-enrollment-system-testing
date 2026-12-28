package com.courseenrollment;

import com.courseenrollment.model.Course;
import com.courseenrollment.model.Student;
import com.courseenrollment.service.AuthenticationService;
import com.courseenrollment.service.CourseManagementService;
import com.courseenrollment.service.EnrollmentService;
import com.courseenrollment.service.ReportService;
import com.courseenrollment.service.StudentPortalService;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Synthetic, per-invocation state. No persistent services are created here. */
final class Fixture {
    final CourseManagementService courses = new CourseManagementService();
    final EnrollmentService enrollment = new EnrollmentService(courses);
    final StudentPortalService portal = new StudentPortalService(enrollment, courses);
    final AuthenticationService auth = new AuthenticationService();
    final ReportService report = new ReportService(courses, auth, enrollment);
    final Student me = student(1);

    static Student student(int i) {
        return new Student("learner" + i, "Example1!", "learner" + i + "@example.test",
                "Learner" + i, "Family" + i, "S" + (100000 + i), "CS", 1);
    }

    Course course(String name, int credits, int capacity) {
        return courses.createCourse(name, "课程简介", "CS", 1, credits, capacity, "王宁");
    }

    static void monday(Course course, int hour, int minute) {
        course.setSchedule(DayOfWeek.MONDAY, LocalTime.of(hour, minute), Duration.ofHours(1), "A101");
    }

    String menuEnrollment(Course course) throws Exception {
        String out = invokeMenu("handleCourseEnrollment", course.getId() + "\n", me);
        String prompt = "Enter course ID to enroll: ";
        if (!out.contains(prompt)) {
            throw new AssertionError("Missing enrollment prompt: " + out);
        }
        return out.substring(out.lastIndexOf(prompt) + prompt.length()).strip();
    }

    /** Invoke only handlers without filesystem access. Always restore Main and stdout. */
    synchronized String invokeMenu(String method, String input, Student... student) throws Exception {
        Map<Field, Object> saved = new LinkedHashMap<>();
        PrintStream original = System.out;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (var scanner = new Scanner(input); var output = new PrintStream(bytes, true, UTF_8)) {
            var fields = Map.of("authService", auth, "courseService", courses,
                    "studentPortal", portal, "enrollmentService", enrollment, "scanner", scanner);
            for (var entry : fields.entrySet()) {
                Field field = Main.class.getDeclaredField(entry.getKey());
                field.setAccessible(true);
                saved.put(field, field.get(null));
                field.set(null, entry.getValue());
            }
            System.setOut(output);
            var types = student.length == 0 ? new Class<?>[0] : new Class<?>[]{Student.class};
            var handler = Main.class.getDeclaredMethod(method, types);
            handler.setAccessible(true);
            handler.invoke(null, (Object[]) student);
            return bytes.toString(UTF_8);
        } finally {
            System.setOut(original);
            for (var entry : saved.entrySet()) {
                entry.getKey().set(null, entry.getValue());
            }
        }
    }
}
