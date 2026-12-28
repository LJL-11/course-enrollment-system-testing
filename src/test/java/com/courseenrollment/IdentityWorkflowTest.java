package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import com.courseenrollment.model.Student;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.yn;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ResourceLock("MainStaticState")
class IdentityWorkflowTest {
    private final Fixture f = new Fixture();

    static Stream<Row> identities() throws IOException {
        return CaseBook.rows("identity");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("identities")
    void registrationHandler(Row row) throws Exception {
        String first = f.invokeMenu("handleRegistration", "Lin\nHe\nalpha\none@example.test\nExample1!\n");
        assertTrue(first.contains("Registration successful!"));
        String surname = row.yes("sameSurname") ? "He" : "Xu";
        String email = row.yes("sameEmail") ? "one@example.test" : "two@example.test";
        String out = f.invokeMenu("handleRegistration", "Bo\n" + surname + "\nbeta\n" + email + "\nExample1!\n");
        String actual = out.contains("Registration successful!") ? "Registration successful!" :
                out.contains("Registration failed:") ? out.substring(out.indexOf("Registration failed:")).strip() :
                out.substring(out.lastIndexOf("Email: ") + "Email: ".length()).strip();
        row.check(actual, "已登记学生" + f.auth.getAllStudents().size() + "人");
    }

    static Stream<Row> probes() throws IOException {
        return CaseBook.probes("A[0-9]+");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("probes")
    void accountConsistency(Row row) throws Exception {
        var s = new Student("mei", "Example1!", "mei@example.test", "Mei", "Lin", "S103002", "CS", 1);
        if (row.id().equals("A05")) {
            row.check("名" + s.getFirstName() + "，姓" + s.getLastName() + "，邮箱" + s.getEmail());
            return;
        }
        // Keep the constructor defect separate from registration, profile and password checks.
        s.setEmail("mei@example.test");
        if (row.id().equals("A04")) {
            row.check("注册" + yn(f.auth.register(s)) + "，列入名单" + yn(f.auth.getAllStudents().contains(s))
                    + "，登录" + yn(f.auth.login("mei", "Example1!") == s));
            return;
        }
        f.auth.registerUser(s);
        switch (row.id()) {
            case "A01" -> row.check("修改" + yn(f.auth.changePassword("mei", "Example1!", "Change2!"))
                    + "，旧登录" + yn(f.auth.login("mei", "Example1!") == s)
                    + "，新登录" + yn(f.auth.login("mei", "Change2!") == s));
            case "A02" -> {
                f.portal.updateStudentProfile(s, "other@example.test", null);
                row.check("旧邮箱" + yn(f.auth.isEmailRegistered("mei@example.test"))
                        + "，新邮箱" + yn(f.auth.isEmailRegistered("other@example.test")));
            }
            case "A03" -> {
                s.setUsername("corrected");
                f.auth.clearAllUsersExceptAdmin();
                row.check("总名单学生" + f.auth.getAllUsers().stream().filter(Student.class::isInstance).count()
                        + "，学生名单" + f.auth.getAllStudents().size() + "，管理员" + f.auth.getAllAdmins().size());
            }
            default -> throw new AssertionError(row.id());
        }
    }
}
