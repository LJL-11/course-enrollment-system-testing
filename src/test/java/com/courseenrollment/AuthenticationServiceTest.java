package com.courseenrollment;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.courseenrollment.model.Admin;
import com.courseenrollment.model.Student;
import com.courseenrollment.model.User;
import com.courseenrollment.service.AuthenticationService;
import com.courseenrollment.service.CourseManagementService;
import com.courseenrollment.service.EnrollmentService;
import com.courseenrollment.service.StudentPortalService;

@Tag("auth-suite")
class AuthenticationServiceTest {
    private static final String USER = "labstudent02";
    private static final String EMAIL = "student02@example.test";
    private static final String ID = "2026000201";
    private static final String OTHER_USER = "labstudent03";
    private static final String OTHER_EMAIL = "student03@example.test";
    private static final String OTHER_ID = "2026000301";
    private static final String ORIGINAL = "Lab02_Original!";
    private static final String NEW_PASSWORD = "Lab02_Changed!";

    private final AuthenticationService service = new AuthenticationService();
    private Student existing;

    private Student student(String user, String email, String id) {
        Student student = new Student(user, ORIGINAL, email, "Mei", "Lin", id, "Software Engineering", 1);
        // Set the identity fields used by the fixtures independently of Student's constructor mapping.
        student.setFirstName("Mei");
        student.setLastName("Lin");
        student.setEmail(email);
        assertEquals(email, student.getEmail());
        return student;
    }

    @BeforeEach
    void registerExistingStudent() {
        existing = student(USER, EMAIL, ID);
        service.registerUser(existing);
    }

    private StudentPortalService profileService() {
        var courses = new CourseManagementService();
        return new StudentPortalService(new EnrollmentService(courses), courses);
    }

    @Test
    @DisplayName("02-D05 更正学生用户名后保留管理员清理应从两份名单中移除学生")
    void d05_selectiveClearRemovesARenamedStudentFromBothDirectories() {
        existing.setUsername("corrected-student02");
        assertEquals("corrected-student02", existing.getUsername());
        assertEquals(List.of(existing), service.getAllStudents());
        var originalAdmins = List.copyOf(service.getAllAdmins());
        service.clearAllUsersExceptAdmin();
        long allStudents = service.getAllUsers().stream().filter(Student.class::isInstance).count();
        System.out.printf("02-D05 allDirectoryStudents=%d studentRoster=%d adminRoster=%d%n",
                allStudents, service.getAllStudents().size(), service.getAllAdmins().size());
        assertAll(
            () -> assertEquals(0, allStudents, "the full user directory should contain only admins"),
            () -> assertTrue(service.getAllStudents().isEmpty()),
            () -> assertEquals(originalAdmins, service.getAllAdmins()),
            () -> assertEquals(Set.copyOf(originalAdmins), Set.copyOf(service.getAllUsers()))
        );
    }

    @Test
    @DisplayName("02-D06 更正学生用户名后完整清理应清空总名单及两类角色名单")
    void d06_fullClearAfterAStudentRenameLeavesAllDirectoriesEmpty() {
        existing.setUsername("corrected-student02");
        assertEquals("corrected-student02", existing.getUsername());
        assertEquals(List.of(existing), service.getAllStudents());
        service.clearAllUsers();
        System.out.printf("02-D06 all=%d students=%d admins=%d%n", service.getAllUsers().size(),
                service.getAllStudents().size(), service.getAllAdmins().size());
        assertAll(
            () -> assertTrue(service.getAllUsers().isEmpty()),
            () -> assertTrue(service.getAllStudents().isEmpty()),
            () -> assertTrue(service.getAllAdmins().isEmpty())
        );
    }

    @Test
    @DisplayName("02-P01 学生更新个人邮箱后认证服务应登记新邮箱并释放旧邮箱")
    void p01_emailLookupFollowsAPersonalProfileChange() {
        profileService().updateStudentProfile(existing, OTHER_EMAIL, null);
        String storedEmail = service.getUser(USER).getEmail();
        boolean oldUsed = service.isEmailRegistered(EMAIL);
        boolean newUsed = service.isEmailRegistered(OTHER_EMAIL);
        System.out.printf("02-P01 profile=%s oldUsed=%s newUsed=%s%n", storedEmail, oldUsed, newUsed);
        assertAll(
            () -> assertEquals(OTHER_EMAIL, storedEmail),
            () -> assertFalse(oldUsed, "former email should be released"),
            () -> assertTrue(newUsed, "current email should be registered")
        );
    }

    @Test
    @DisplayName("02-P02 只更新专业时原邮箱登记和学生身份保持一致")
    void p02_editingOnlyTheMajorPreservesEmailAndStudentIdentity() {
        profileService().updateStudentProfile(existing, null, "Mathematics");
        System.out.printf("02-P02 major=%s emailUsed=%s students=%d%n",
                existing.getMajor(), service.isEmailRegistered(EMAIL), service.getAllStudents().size());
        assertAll(
            () -> assertEquals("Mathematics", existing.getMajor()),
            () -> assertEquals(EMAIL, existing.getEmail()),
            () -> assertTrue(service.isEmailRegistered(EMAIL)),
            () -> assertSame(existing, service.getUser(USER)),
            () -> assertEquals(List.of(existing), service.getAllStudents())
        );
    }

    @Test
    @DisplayName("02-P03 学生更换邮箱后清理账号应释放曾用邮箱供新生注册")
    void p03_selectiveClearAfterAnEmailChangeReleasesTheFormerAddress() {
        profileService().updateStudentProfile(existing, OTHER_EMAIL, null);
        service.clearAllUsersExceptAdmin();
        assertNull(service.getUser(USER));
        assertTrue(service.getAllStudents().isEmpty());
        assertEquals(1, service.getAllAdmins().size());
        Student newcomer = student(OTHER_USER, EMAIL, OTHER_ID);
        boolean oldUsed = service.isEmailRegistered(EMAIL);
        boolean currentUsed = service.isEmailRegistered(OTHER_EMAIL);
        String result = "accepted";
        try {
            service.registerUser(newcomer);
        } catch (IllegalArgumentException rejected) {
            result = rejected.getMessage();
        }
        String registrationResult = result;
        System.out.printf("02-P03 oldUsedAfterClear=%s newUsedAfterClear=%s registration=%s students=%d%n",
                oldUsed, currentUsed, registrationResult, service.getAllStudents().size());
        assertAll(
            () -> assertFalse(oldUsed, "no former student's email should remain registered"),
            () -> assertFalse(currentUsed),
            () -> assertEquals("accepted", registrationResult),
            () -> assertEquals(List.of(newcomer), service.getAllStudents())
        );
    }

    @Test
    @DisplayName("02-R12 register 返回成功后新生应同时出现在总名单和学生名单")
    void r12_successfulStudentRegistrationAppearsInBothDirectories() {
        Student candidate = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        assertTrue(service.register(candidate));
        boolean inAll = service.getAllUsers().contains(candidate);
        boolean inStudents = service.getAllStudents().contains(candidate);
        System.out.printf("02-R12 accepted=true inAll=%s inStudents=%s students=%d%n",
                inAll, inStudents, service.getAllStudents().size());
        assertAll(
            () -> assertTrue(inAll),
            () -> assertTrue(inStudents, "successful registration must update the student roster"),
            () -> assertEquals(2, service.getAllStudents().size())
        );
    }

    @Test
    @DisplayName("02-R13 register 返回成功后新增管理员应同时出现在总名单和管理员名单")
    void r13_successfulAdminRegistrationAppearsInBothDirectories() {
        Admin staff = new Admin("newstaff02", ORIGINAL, "Min", "Wu", "newstaff02@example.test", "Teaching");
        assertTrue(service.register(staff));
        boolean inAll = service.getAllUsers().contains(staff);
        boolean inAdmins = service.getAllAdmins().contains(staff);
        System.out.printf("02-R13 accepted=true inAll=%s inAdmins=%s admins=%d%n",
                inAll, inAdmins, service.getAllAdmins().size());
        assertAll(
            () -> assertTrue(inAll),
            () -> assertTrue(inAdmins, "successful registration must update the admin roster"),
            () -> assertEquals(2, service.getAllAdmins().size())
        );
    }

    @Test
    @DisplayName("02-R14 跨注册入口遇到已用用户名应保留原学生和两类名单")
    void r14_rejectedCrossEntryRegistrationKeepsOriginalDirectories() {
        var previousUsers = Set.copyOf(service.getAllUsers());
        var previousStudents = List.copyOf(service.getAllStudents());
        var previousAdmins = List.copyOf(service.getAllAdmins());
        Student duplicate = student(USER, OTHER_EMAIL, OTHER_ID);
        boolean accepted = service.register(duplicate);
        System.out.printf("02-R14 accepted=%s sameOriginal=%s all=%d students=%d admins=%d%n",
                accepted, service.getUser(USER) == existing, service.getAllUsers().size(),
                service.getAllStudents().size(), service.getAllAdmins().size());
        assertAll(
            () -> assertFalse(accepted),
            () -> assertSame(existing, service.getUser(USER)),
            () -> assertEquals(previousUsers, Set.copyOf(service.getAllUsers())),
            () -> assertEquals(previousStudents, service.getAllStudents()),
            () -> assertEquals(previousAdmins, service.getAllAdmins())
        );
    }

    @Test
    @Tag("lab2-bpc")
    void r01_allRegistrationFieldsAreNew() {
        Student candidate = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(candidate);
        assertAll(
            () -> assertEquals(2, service.getAllStudents().size()),
            () -> assertSame(candidate, service.login(OTHER_USER, ORIGINAL)),
            () -> assertTrue(service.isEmailRegistered(OTHER_EMAIL)),
            () -> assertTrue(service.isStudentIdRegistered(OTHER_ID))
        );
    }

    private String rejectionFor(Student candidate) {
        String message = assertThrows(IllegalArgumentException.class, () -> service.registerUser(candidate)).getMessage();
        assertAll(
            () -> assertEquals(1, service.getAllStudents().size()),
            () -> assertSame(existing, service.login(USER, ORIGINAL)),
            () -> assertFalse(service.isUsernameRegistered(OTHER_USER)),
            () -> assertFalse(service.isEmailRegistered(OTHER_EMAIL)),
            () -> assertFalse(service.isStudentIdRegistered(OTHER_ID))
        );
        return message;
    }

    @Test
    @Tag("lab2-bpc")
    void r02_duplicateUsernameOnly() {
        assertEquals("Username already exists", rejectionFor(student(USER, OTHER_EMAIL, OTHER_ID)));
    }

    @Test
    @Tag("lab2-bpc")
    void r03_duplicateEmailOnly() {
        assertEquals("Email already registered", rejectionFor(student(OTHER_USER, EMAIL, OTHER_ID)));
    }

    @Test
    @Tag("lab2-bpc")
    void r04_duplicateStudentIdOnly() {
        assertEquals("Student ID already registered", rejectionFor(student(OTHER_USER, OTHER_EMAIL, ID)));
    }

    @Test
    void r05_allRegistrationFieldsAreDuplicates() {
        assertEquals("Username already exists", rejectionFor(student(USER, EMAIL, ID)));
    }

    @Test
    @Tag("lab2-bpc")
    void r06_distinctAdminGoesIntoTheAdminList() {
        Admin admin = new Admin("labstaff02", ORIGINAL, "Lin", "Chen", "staff02@example.test", "Teaching");
        service.registerUser(admin);
        assertAll(
            () -> assertTrue(service.getAllAdmins().contains(admin)),
            () -> assertEquals(2, service.getAllAdmins().size()),
            () -> assertEquals(1, service.getAllStudents().size()),
            () -> assertSame(admin, service.getUser("labstaff02"))
        );
    }

    @Test
    @Tag("lab2-bpc")
    void l01_registeredStudentWithCorrectPassword() {
        assertSame(existing, service.login(USER, ORIGINAL));
    }

    @Test
    @Tag("lab2-bpc")
    void l02_registeredStudentWithWrongPassword() {
        assertNull(service.login(USER, "Lab02_Incorrect!"));
    }

    @Test
    @Tag("lab2-bpc")
    void l03_unregisteredStudent() {
        assertNull(service.login(OTHER_USER, ORIGINAL));
    }

    @Test
    @Tag("known-change-password")
    void c01_correctOriginalPasswordMustAllowChange() {
        boolean before = service.login(USER, ORIGINAL) == existing;
        boolean changed = service.changePassword(USER, ORIGINAL, NEW_PASSWORD);
        boolean originalWorks = service.login(USER, ORIGINAL) != null;
        boolean newWorks = service.login(USER, NEW_PASSWORD) == existing;
        System.out.printf("02-C01 loginBefore=%s changed=%s oldLogin=%s newLogin=%s%n", before, changed, originalWorks, newWorks);
        assertAll(
            () -> assertTrue(before, "original password works before the change"),
            () -> assertTrue(changed, "changePassword should succeed"),
            () -> assertFalse(originalWorks, "old password should stop working"),
            () -> assertTrue(newWorks, "new password should work")
        );
    }

    @Test
    void c02_incorrectOriginalPasswordMustLeaveAccountUnchanged() {
        assertAll(
            () -> assertFalse(service.changePassword(USER, "Lab02_Incorrect!", NEW_PASSWORD)),
            () -> assertSame(existing, service.login(USER, ORIGINAL)),
            () -> assertNull(service.login(USER, NEW_PASSWORD))
        );
    }

    @Test
    void s04_unknownAccountCannotChangePassword() {
        assertFalse(service.changePassword(OTHER_USER, ORIGINAL, NEW_PASSWORD));
        assertNull(service.getUser(OTHER_USER));
        assertSame(existing, service.login(USER, ORIGINAL));
    }

    @Test
    void s05_clearWithNoStudentsKeepsDefaultAdmin() {
        AuthenticationService empty = new AuthenticationService();
        var originalAdmins = empty.getAllAdmins();
        assertEquals(1, originalAdmins.size());
        empty.clearAllUsersExceptAdmin();
        assertEquals(originalAdmins, empty.getAllAdmins());
        assertTrue(empty.getAllStudents().isEmpty());
    }

    @Test
    void s06_clearingOneStudentReleasesEveryIndex() {
        service.clearAllUsersExceptAdmin();
        assertAll(
            () -> assertNull(service.getUser(USER)),
            () -> assertFalse(service.isEmailRegistered(EMAIL)),
            () -> assertFalse(service.isStudentIdRegistered(ID)),
            () -> assertTrue(service.getAllStudents().isEmpty()),
            () -> assertEquals(1, service.getAllAdmins().size())
        );
        Student replacement = student(USER, EMAIL, ID);
        service.registerUser(replacement);
        assertSame(replacement, service.login(USER, ORIGINAL));
    }

    @Test
    void s07_clearingSeveralStudentsKeepsBothAdmins() {
        Student second = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        Student third = student("labstudent04", "student04@example.test", "2026000401");
        Admin anotherAdmin = new Admin("labstaff03", ORIGINAL, "Lin", "Zhou", "staff03@example.test", "Teaching");
        service.registerUser(second);
        service.registerUser(third);
        service.registerUser(anotherAdmin);
        var admins = service.getAllAdmins();
        assertEquals(2, admins.size());
        assertEquals(3, service.getAllStudents().size());
        service.clearAllUsersExceptAdmin();
        assertEquals(Set.copyOf(admins), Set.copyOf(service.getAllUsers()));
        assertEquals(admins, service.getAllAdmins());
        assertTrue(service.getAllStudents().isEmpty());
        for (Student student : List.of(existing, second, third)) {
            assertFalse(service.isUsernameRegistered(student.getUsername()));
            assertFalse(service.isEmailRegistered(student.getEmail()));
            assertFalse(service.isStudentIdRegistered(student.getStudentId()));
        }
    }

    @Test
    void s08_clearAllIsRepeatableAndResetsIndexes() {
        service.clearAllUsers();
        service.clearAllUsers();
        assertAll(
            () -> assertTrue(service.getAllStudents().isEmpty()),
            () -> assertTrue(service.getAllAdmins().isEmpty()),
            () -> assertTrue(service.getAllUsers().isEmpty()),
            () -> assertFalse(service.isUsernameRegistered(USER)),
            () -> assertFalse(service.isUsernameRegistered("admin")),
            () -> assertFalse(service.isEmailRegistered(EMAIL)),
            () -> assertFalse(service.isStudentIdRegistered(ID))
        );
        Student replacement = student(USER, EMAIL, ID);
        service.registerUser(replacement);
        assertSame(replacement, service.login(USER, ORIGINAL));
    }

    @Test
    void s09_roleQueriesAndCollectionCopiesReflectTheStoredUsers() {
        var admin = service.getAllAdmins().get(0);
        assertAll(
            () -> assertTrue(service.isAdmin(admin)),
            () -> assertFalse(service.isStudent(admin)),
            () -> assertTrue(service.isStudent(existing)),
            () -> assertFalse(service.isAdmin(existing))
        );
        service.getAllStudents().clear();
        service.getAllAdmins().clear();
        service.getAllUsers().clear();
        assertEquals(1, service.getAllStudents().size());
        assertEquals(1, service.getAllAdmins().size());
        assertEquals(2, service.getAllUsers().size());
    }

    @Test
    void s10_rejectedRegistrationCanBeCorrectedAndRetried() {
        Student candidate = student(OTHER_USER, EMAIL, OTHER_ID);
        assertEquals("Email already registered", rejectionFor(candidate));
        candidate.setEmail(OTHER_EMAIL);
        service.registerUser(candidate);
        assertSame(candidate, service.login(OTHER_USER, ORIGINAL));
        assertEquals(2, service.getAllStudents().size());
    }

    @Test
    void s11_unicodePasswordRoundTripsThroughRegistrationAndLogin() {
        String password = "课程02-示例!";
        Student candidate = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        candidate.setPassword(password);
        service.registerUser(candidate);
        assertTrue(candidate.getPassword().matches("[0-9a-f]{64}"));
        assertSame(candidate, service.login(OTHER_USER, password));
        assertNull(service.login(OTHER_USER, password + "x"));
    }

    @Test
    void r07_duplicateUsernameAndEmailLeaveTheNewStudentIdAvailable() {
        String reason = rejectionFor(student(USER, EMAIL, OTHER_ID));
        assertTrue(Set.of("Username already exists", "Email already registered").contains(reason), reason);
    }

    @Test
    void r08_duplicateUsernameAndStudentIdLeaveTheNewEmailAvailable() {
        String reason = rejectionFor(student(USER, OTHER_EMAIL, ID));
        assertTrue(Set.of("Username already exists", "Student ID already registered").contains(reason), reason);
    }

    @Test
    void r09_duplicateEmailAndStudentIdLeaveTheNewUsernameAvailable() {
        String reason = rejectionFor(student(OTHER_USER, EMAIL, ID));
        assertTrue(Set.of("Email already registered", "Student ID already registered").contains(reason), reason);
    }

    @Test
    void r11_emailAlreadyUsedByAnAdminCannotBeUsedByANewStudent() {
        String staffEmail = "staff-share02@example.test";
        Admin staff = new Admin("staffshare02", ORIGINAL, "Min", "Wu", staffEmail, "Teaching");
        service.registerUser(staff);
        assertEquals("Email already registered", rejectionFor(student(OTHER_USER, staffEmail, OTHER_ID)));
        assertSame(staff, service.login("staffshare02", ORIGINAL));
        assertEquals(2, service.getAllAdmins().size());
    }

    @Test
    void l06_studentCanRetryWithTheCorrectPasswordAfterOneWrongEntry() {
        assertNull(service.login(USER, "Mistyped02!"));
        assertSame(existing, service.login(USER, ORIGINAL));
        assertEquals(1, service.getAllStudents().size());
    }

    @Test
    void l08_twoStudentsLogInToTheirOwnRecords() {
        Student second = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        String secondPassword = "OtherStudent02!";
        second.setPassword(secondPassword);
        service.registerUser(second);
        assertAll(
            () -> assertSame(existing, service.login(USER, ORIGINAL)),
            () -> assertSame(second, service.login(OTHER_USER, secondPassword)),
            () -> assertNull(service.login(USER, secondPassword)),
            () -> assertNull(service.login(OTHER_USER, ORIGINAL))
        );
    }

    @Test
    @Tag("known-change-password")
    void c04_adminCanChangeTheirOwnPasswordWithTheCorrectOldPassword() {
        String username = "staffchange02";
        Admin staff = new Admin(username, ORIGINAL, "Min", "Wu", "staffchange02@example.test", "Teaching");
        service.registerUser(staff);
        assertSame(staff, service.login(username, ORIGINAL));
        boolean changed = service.changePassword(username, ORIGINAL, NEW_PASSWORD);
        boolean oldLogin = service.login(username, ORIGINAL) == staff;
        boolean newLogin = service.login(username, NEW_PASSWORD) == staff;
        System.out.printf("02-C04 changed=%s oldLogin=%s newLogin=%s%n", changed, oldLogin, newLogin);
        assertAll(
            () -> assertTrue(changed, "admin password change should succeed"),
            () -> assertFalse(oldLogin, "old admin password should stop working"),
            () -> assertTrue(newLogin, "new admin password should work")
        );
    }

    @Test
    void c05_rejectedChangeLeavesBothStudentsCredentialsIntact() {
        String secondPassword = "OtherStudent02!";
        Student second = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        second.setPassword(secondPassword);
        service.registerUser(second);
        assertFalse(service.changePassword(USER, "Mistyped02!", NEW_PASSWORD));
        assertAll(
            () -> assertSame(existing, service.login(USER, ORIGINAL)),
            () -> assertSame(second, service.login(OTHER_USER, secondPassword)),
            () -> assertNull(service.login(USER, NEW_PASSWORD)),
            () -> assertNull(service.login(OTHER_USER, NEW_PASSWORD))
        );
    }

    @Test
    void q01_findUserReturnsTheRightStudentOrAdminAndNullForAMissingName() {
        Admin admin = service.getAllAdmins().get(0);
        assertAll(
            () -> assertSame(existing, service.getUser(USER)),
            () -> assertSame(admin, service.getUser(admin.getUsername())),
            () -> assertNull(service.getUser(OTHER_USER))
        );
    }

    @Test
    void q03_registrationUpdatesAllThreeLookupKeysTogether() {
        assertAll(
            () -> assertFalse(service.isUsernameRegistered(OTHER_USER)),
            () -> assertFalse(service.isEmailRegistered(OTHER_EMAIL)),
            () -> assertFalse(service.isStudentIdRegistered(OTHER_ID))
        );
        Student second = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(second);
        assertAll(
            () -> assertTrue(service.isUsernameRegistered(OTHER_USER)),
            () -> assertTrue(service.isEmailRegistered(OTHER_EMAIL)),
            () -> assertTrue(service.isStudentIdRegistered(OTHER_ID)),
            () -> assertSame(second, service.getUser(OTHER_USER))
        );
    }

    @Test
    void s12_registerReturnsTrueOnceForTheSameUsername() {
        Student first = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        Student duplicate = student(OTHER_USER, "other02@example.test", "2026000402");
        assertTrue(service.register(first));
        assertFalse(service.register(duplicate));
        assertSame(first, service.getUser(OTHER_USER));
    }

    @Test
    void s13_repairUsernameThenEmailAfterTwoCollisions() {
        assertEquals("Username already exists", rejectionFor(student(USER, EMAIL, OTHER_ID)));
        assertEquals("Email already registered", rejectionFor(student(OTHER_USER, EMAIL, OTHER_ID)));
        Student corrected = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(corrected);
        assertSame(corrected, service.login(OTHER_USER, ORIGINAL));
        assertEquals(2, service.getAllStudents().size());
    }

    @Test
    void s14_repairUsernameThenStudentIdAfterTwoCollisions() {
        assertEquals("Username already exists", rejectionFor(student(USER, OTHER_EMAIL, ID)));
        assertEquals("Student ID already registered", rejectionFor(student(OTHER_USER, OTHER_EMAIL, ID)));
        Student corrected = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(corrected);
        assertSame(corrected, service.getUser(OTHER_USER));
        assertTrue(service.isStudentIdRegistered(OTHER_ID));
    }

    @Test
    void s15_repairEmailThenStudentIdAfterTwoCollisions() {
        assertEquals("Email already registered", rejectionFor(student(OTHER_USER, EMAIL, ID)));
        assertEquals("Student ID already registered", rejectionFor(student(OTHER_USER, OTHER_EMAIL, ID)));
        Student corrected = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(corrected);
        assertSame(corrected, service.login(OTHER_USER, ORIGINAL));
        assertTrue(service.isEmailRegistered(OTHER_EMAIL));
    }

    @Test
    void s16_adminRegistrationRejectsAnEmailAlreadyHeldByAStudent() {
        Admin candidate = new Admin("labstaff16", ORIGINAL, "Jun", "Lin", EMAIL, "Teaching");
        var initialAdmins = service.getAllAdmins();
        var error = assertThrows(IllegalArgumentException.class, () -> service.registerUser(candidate));
        assertEquals("Email already registered", error.getMessage());
        assertEquals(initialAdmins, service.getAllAdmins());
        assertNull(service.getUser("labstaff16"));
        assertSame(existing, service.login(USER, ORIGINAL));
    }

    @Test
    void s17_studentRegistrationRejectsAUsernameAlreadyHeldByAnAdmin() {
        Admin staff = new Admin("labstaff17", ORIGINAL, "Lu", "Ma", "staff17@example.test", "Teaching");
        service.registerUser(staff);
        Student candidate = student(staff.getUsername(), OTHER_EMAIL, OTHER_ID);
        var error = assertThrows(IllegalArgumentException.class, () -> service.registerUser(candidate));
        assertEquals("Username already exists", error.getMessage());
        assertSame(staff, service.getUser(staff.getUsername()));
        assertEquals(List.of(existing), service.getAllStudents());
        assertFalse(service.isEmailRegistered(OTHER_EMAIL));
        assertFalse(service.isStudentIdRegistered(OTHER_ID));
    }

    @Test
    void s18_studentsWithTheSameDisplayNameAndPasswordKeepDistinctRecords() {
        Student second = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(second);
        assertEquals(existing.getFirstName(), second.getFirstName());
        assertEquals(existing.getLastName(), second.getLastName());
        assertSame(existing, service.login(USER, ORIGINAL));
        assertSame(second, service.login(OTHER_USER, ORIGINAL));
        assertNotEquals(existing.getId(), second.getId());
        assertEquals(Set.of(existing, second), Set.copyOf(service.getAllStudents()));
    }

    @Test
    void s19_selectiveClearReservesAdminEmailWhileReleasingStudentKeys() {
        String staffEmail = "staff19@example.test";
        Admin staff = new Admin("labstaff19", ORIGINAL, "Xun", "Ma", staffEmail, "Teaching");
        service.registerUser(staff);
        service.clearAllUsersExceptAdmin();
        Student candidate = student(USER, staffEmail, ID);
        var error = assertThrows(IllegalArgumentException.class, () -> service.registerUser(candidate));
        assertEquals("Email already registered", error.getMessage());
        assertFalse(service.isUsernameRegistered(USER));
        assertFalse(service.isStudentIdRegistered(ID));
        candidate.setEmail(EMAIL);
        service.registerUser(candidate);
        assertSame(candidate, service.getUser(USER));
        assertSame(staff, service.getUser(staff.getUsername()));
    }

    @Test
    void s20_selectiveClearProcessesStudentsAddedBetweenTwoCalls() {
        var admins = service.getAllAdmins();
        service.clearAllUsersExceptAdmin();
        assertNull(service.getUser(USER));
        Student next = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(next);
        assertSame(next, service.login(OTHER_USER, ORIGINAL));
        service.clearAllUsersExceptAdmin();
        assertEquals(Set.copyOf(admins), Set.copyOf(service.getAllUsers()));
        assertTrue(service.getAllStudents().isEmpty());
        assertFalse(service.isUsernameRegistered(OTHER_USER));
        assertFalse(service.isEmailRegistered(OTHER_EMAIL));
        assertFalse(service.isStudentIdRegistered(OTHER_ID));
    }

    @Test
    void s21_fullClearReleasesAdminKeysForAReplacementAdmin() {
        String username = "labstaff21";
        String email = "staff21@example.test";
        Admin before = new Admin(username, ORIGINAL, "Jun", "Lin", email, "Teaching");
        service.registerUser(before);
        service.clearAllUsers();
        assertFalse(service.isUsernameRegistered(username));
        assertFalse(service.isEmailRegistered(email));
        Admin replacement = new Admin(username, NEW_PASSWORD, "Yu", "Wu", email, "Library");
        service.registerUser(replacement);
        assertEquals(List.of(replacement), service.getAllAdmins());
        assertSame(replacement, service.login(username, NEW_PASSWORD));
        assertNull(service.login(username, ORIGINAL));
        assertTrue(service.getAllStudents().isEmpty());
    }

    @Test
    void s22_registrationMatchesAnIndependentUtf8DigestVector() {
        String sample = "Course02-测试!";
        // Reference from Python hashlib.sha256(sample.encode("utf-8")).hexdigest().
        String expected = "4bb48d17c95f72d5c3b8b3247c24d3aeca5d818aa84c83d2ed34fcd9ea7f5ea7";
        Student candidate = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        candidate.setPassword(sample);
        service.registerUser(candidate);
        assertEquals(expected, candidate.getPassword());
        assertSame(candidate, service.login(OTHER_USER, sample));
    }

    @Test
    void s23_membershipSnapshotsRemainStableAcrossRegistrationAndClear() {
        var initialStudents = service.getAllStudents();
        var initialUsers = service.getAllUsers();
        var initialMembers = Set.copyOf(initialUsers);
        Student second = student(OTHER_USER, OTHER_EMAIL, OTHER_ID);
        service.registerUser(second);
        assertEquals(3, service.getAllUsers().size());
        var bothStudents = service.getAllStudents();
        assertEquals(List.of(existing, second), bothStudents);
        service.clearAllUsers();
        assertTrue(service.getAllUsers().isEmpty());
        assertEquals(List.of(existing), initialStudents);
        assertEquals(initialMembers, Set.copyOf(initialUsers));
        assertEquals(2, initialMembers.size());
        assertEquals(List.of(existing, second), bothStudents);
    }

    @Test
    void s24_separateServicesCanReuseIdentifiersAndClearIndependently() {
        AuthenticationService otherService = new AuthenticationService();
        Student otherStudent = student(USER, EMAIL, ID);
        otherStudent.setPassword(NEW_PASSWORD);
        otherService.registerUser(otherStudent);
        assertSame(existing, service.login(USER, ORIGINAL));
        assertSame(otherStudent, otherService.login(USER, NEW_PASSWORD));
        otherService.clearAllUsers();
        assertNull(otherService.getUser(USER));
        assertSame(existing, service.login(USER, ORIGINAL));
        assertTrue(service.isEmailRegistered(EMAIL));
        assertTrue(service.isStudentIdRegistered(ID));
        assertEquals(1, service.getAllAdmins().size());
    }

    @ParameterizedTest(name = "lookup field {0}")
    @CsvSource({
        "USERNAME, true,  false, false",
        "EMAIL,    false, true,  false",
        "ID,       false, false, true",
        "UNUSED,   false, false, false"
    })
    void j3_lookupChecksEachKeyInItsOwnIndex(String field, boolean usernameUsed,
            boolean emailUsed, boolean studentIdUsed) {
        String key = switch (field) {
            case "USERNAME" -> USER;
            case "EMAIL" -> EMAIL;
            case "ID" -> ID;
            case "UNUSED" -> "unused-lab03";
            default -> throw new IllegalArgumentException("Unknown fixture field: " + field);
        };
        assertAll(
            () -> assertEquals(usernameUsed, service.isUsernameRegistered(key)),
            () -> assertEquals(emailUsed, service.isEmailRegistered(key)),
            () -> assertEquals(studentIdUsed, service.isStudentIdRegistered(key))
        );
    }

    @Test
    void j3_usernameAndStudentIdMayShareTextAcrossTwoStudents() {
        String numericUsername = "2026330902";
        Student first = student(numericUsername, "first03@example.test", "2026330901");
        Student second = student(first.getStudentId(), "second03@example.test", numericUsername);
        service.registerUser(first);
        service.registerUser(second);
        assertAll(
            () -> assertSame(first, service.getUser(numericUsername)),
            () -> assertSame(second, service.getUser(first.getStudentId())),
            () -> assertTrue(service.isStudentIdRegistered(first.getStudentId())),
            () -> assertTrue(service.isStudentIdRegistered(numericUsername)),
            () -> assertEquals(3, service.getAllStudents().size())
        );
    }

    private User registrationAccount(boolean isStudent, String username, String email, String id) {
        return isStudent ? student(username, email, id)
            : new Admin(username, ORIGINAL, "Min", "Chen", email, "Teaching");
    }

    @ParameterizedTest(name = "existing student={0}, new student={1}, reused email={2}")
    @CsvSource({
        "true,  true,  false", "true,  true,  true",
        "true,  false, false", "true,  false, true",
        "false, true,  false", "false, true,  true",
        "false, false, false", "false, false, true"
    })
    void j3_emailUniquenessAcrossRolePairs(boolean existingIsStudent, boolean newIsStudent,
            boolean reuseEmail) {
        String firstEmail = "owner03@example.test";
        String newEmail = reuseEmail ? firstEmail : "applicant03@example.test";
        User owner = registrationAccount(existingIsStudent, "owner03", firstEmail, "2026330801");
        User candidate = registrationAccount(newIsStudent, "applicant03", newEmail, "2026330802");
        service.registerUser(owner);
        int studentsBefore = service.getAllStudents().size();
        int adminsBefore = service.getAllAdmins().size();

        if (reuseEmail) {
            var failure = assertThrows(IllegalArgumentException.class, () -> service.registerUser(candidate));
            assertEquals("Email already registered", failure.getMessage());
            assertNull(service.getUser("applicant03"));
        } else {
            service.registerUser(candidate);
            assertSame(candidate, service.getUser("applicant03"));
        }
        assertAll(
            () -> assertSame(owner, service.getUser("owner03")),
            () -> assertTrue(service.isEmailRegistered(firstEmail)),
            () -> assertEquals(!reuseEmail, service.isEmailRegistered("applicant03@example.test")),
            () -> assertEquals(!reuseEmail && newIsStudent, service.isStudentIdRegistered("2026330802")),
            () -> assertEquals(studentsBefore + (!reuseEmail && newIsStudent ? 1 : 0), service.getAllStudents().size()),
            () -> assertEquals(adminsBefore + (!reuseEmail && !newIsStudent ? 1 : 0), service.getAllAdmins().size())
        );
    }
}
