package com.courseenrollment.service;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.courseenrollment.model.Admin;
import com.courseenrollment.model.Course;
import com.courseenrollment.model.Student;
import com.courseenrollment.model.User;

public class DataPersistenceService {
    private static final Logger logger = LoggerFactory.getLogger(DataPersistenceService.class);
    private static final String USERS_FILE = "users.dat";
    private static final String COURSES_FILE = "courses.dat";
    private static final DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final String DATA_DIR = "data";
    private static final String ENROLLMENTS_FILE = DATA_DIR + "/enrollments.csv";

    private final AuthenticationService authService;
    private final CourseManagementService courseService;
    private final Path backupDirectory;
    private final EnrollmentService enrollmentService;

    public DataPersistenceService(String backupDirectory, CourseManagementService courseService,
                                  AuthenticationService authService) {
        this(backupDirectory, courseService, authService, new EnrollmentService(courseService));
    }

    public DataPersistenceService(String backupDirectory, CourseManagementService courseService,
                                  AuthenticationService authService, EnrollmentService enrollmentService) {
        this.backupDirectory = Path.of(backupDirectory);
        this.courseService = courseService;
        this.authService = authService;
        this.enrollmentService = enrollmentService;
        try {
            Files.createDirectories(this.backupDirectory);
            Files.createDirectories(Path.of(DATA_DIR));
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create data directories", e);
        }
    }

    public void loadAccounts() {
        var accounts = loadUsers();
        if (!accounts.isEmpty()) {
            authService.loadDirectory(AuthenticationService.savedDirectory(accounts));
        }
    }

    public String createBackup() {
        String prefix = "backup_" + LocalDateTime.now().format(dateFormatter) + "_";
        try {
            Path dir = Files.createTempDirectory(backupDirectory, prefix);
            saveUsers(new ArrayList<>(authService.getAllUsers()), dir.resolve(USERS_FILE).toString());
            saveCourses(courseService.getAllCourses(), dir.resolve(COURSES_FILE).toString());
            var records = new HashMap<String, List<String>>();
            for (Student student : authService.getAllStudents()) {
                List<String> ids = enrollmentService.getEnrolledCourses(student).stream().map(Course::getId).toList();
                if (!ids.isEmpty()) {
                    records.put(student.getStudentId(), ids);
                }
            }
            // An empty live roster is authoritative, including immediately after a drop.
            // A stale disk snapshot must not resurrect selections in the backup.
            writeEnrollments(dir.resolve("enrollments.csv"), records);
            return "Backup created successfully at: " + dir;
        } catch (IOException e) {
            return "Failed to create backup: " + e.getMessage();
        }
    }

    public String restoreBackup(String backupDir) {
        try {
            Path dir = Path.of(backupDir);
            // Finish reading and validating all files before replacing any live directory.
            var users = AuthenticationService.savedDirectory(loadUsers(dir.resolve(USERS_FILE).toString()));
            var courses = loadCourses(dir.resolve(COURSES_FILE).toString());
            var records = readEnrollments(dir.resolve("enrollments.csv"));
            validateBackup(users.values(), courses, records);
            writeEnrollments(Path.of(ENROLLMENTS_FILE), records);
            authService.loadDirectory(users);
            courseService.clearAllCourses();
            courses.forEach(courseService::addCourse);
            enrollmentService.restoreEnrollments(authService.getAllStudents(), records);
            return "Backup restored successfully from: " + backupDir;
        } catch (IOException | ClassNotFoundException | IllegalArgumentException e) {
            return "Failed to restore backup: " + e.getMessage();
        }
    }

    private static void validateBackup(Collection<User> users, List<Course> courses,
                                       Map<String, List<String>> records) throws IOException {
        var ids = new HashSet<String>();
        for (User user : users) {
            if (user instanceof Student student) {
                ids.add(student.getStudentId());
            }
        }
        Map<String, Integer> remaining = new HashMap<>();
        for (Course course : courses) {
            if (remaining.put(course.getId(), course.getMaxEnrollment()) != null) {
                throw new IOException("Duplicate course ID");
            }
        }
        for (var entry : records.entrySet()) {
            List<String> selected = entry.getValue();
            if (!ids.contains(entry.getKey()) || selected.size() != new HashSet<>(selected).size()) {
                throw new IOException("Invalid enrollment record");
            }
            for (String id : selected) {
                if (remaining.getOrDefault(id, 0) < 1) {
                    throw new IOException("Unknown or overbooked course");
                }
                remaining.put(id, remaining.get(id) - 1);
            }
        }
    }

    public List<String> listBackups() {
        try (var entries = Files.list(backupDirectory)) {
            return entries.filter(Files::isDirectory)
                    .filter(path -> Files.isRegularFile(path.resolve("enrollments.csv")))
                    .map(Path::getFileName).map(Path::toString).sorted().toList();
        } catch (IOException e) {
            logger.error("Failed to list backups", e);
            return new ArrayList<>();
        }
    }

    @FunctionalInterface
    private interface Writer {
        void write(Path path) throws IOException;
    }

    private static void replace(Path target, Writer write) throws IOException {
        Path temp = Files.createTempFile(target.toAbsolutePath().getParent(), "saving-", ".tmp");
        try {
            write.write(temp);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void saveUsers(List<User> users, String filePath) throws IOException {
        replace(Path.of(filePath), temp -> {
            try (var out = new ObjectOutputStream(Files.newOutputStream(temp))) {
                out.writeObject(users);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private List<User> loadUsers(String filePath) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(
                Files.newInputStream(Paths.get(filePath)))) {
            Object obj = ois.readObject();
            if (obj instanceof List<?> list) {
                // Verify that all elements are User objects
                if (list.stream().allMatch(item -> item instanceof User)) {
                    return (List<User>) list;
                }
            }
            throw new ClassNotFoundException("Invalid user data format");
        }
    }

    private void saveCourses(List<Course> courses, String filePath) throws IOException {
        replace(Path.of(filePath), temp -> {
            try (var out = new ObjectOutputStream(Files.newOutputStream(temp))) {
                out.writeObject(courses);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private List<Course> loadCourses(String filePath) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(
                Files.newInputStream(Paths.get(filePath)))) {
            Object obj = ois.readObject();
            if (obj instanceof List<?> list) {
                // Verify that all elements are Course objects
                if (list.stream().allMatch(item -> item instanceof Course)) {
                    return (List<Course>) list;
                }
            }
            throw new ClassNotFoundException("Invalid course data format");
        }
    }

    public void saveUsers(Collection<User> users) {
        try {
            saveUsers(new ArrayList<>(users), DATA_DIR + File.separator + USERS_FILE);
        } catch (IOException e) {
            logger.error("Failed to save users", e);
        }
    }

    public List<User> loadUsers() {
        if (!Files.isRegularFile(Path.of(DATA_DIR, USERS_FILE))) {
            return new ArrayList<>();
        }
        try {
            return loadUsers(DATA_DIR + File.separator + USERS_FILE);
        } catch (IOException | ClassNotFoundException e) {
            logger.error("Failed to load users", e);
            return new ArrayList<>();
        }
    }

    public void saveCourses(Collection<Course> courses) {
        try {
            saveCourses(new ArrayList<>(courses), DATA_DIR + File.separator + COURSES_FILE);
        } catch (IOException e) {
            logger.error("Failed to save courses", e);
        }
    }

    public List<Course> loadCourses() {
        if (!Files.isRegularFile(Path.of(DATA_DIR, COURSES_FILE))) {
            return new ArrayList<>();
        }
        try {
            return loadCourses(DATA_DIR + File.separator + COURSES_FILE);
        } catch (IOException | ClassNotFoundException e) {
            logger.error("Failed to load courses", e);
            return new ArrayList<>();
        }
    }

    public void saveEnrollments(Map<String, List<String>> studentEnrollments) {
        try {
            writeEnrollments(Path.of(ENROLLMENTS_FILE), studentEnrollments);
        } catch (IOException e) {
            logger.error("Failed to save enrollments", e);
        }
    }

    private static void writeEnrollments(Path path, Map<String, List<String>> records) throws IOException {
        replace(path, temp -> {
            CSVFormat format = CSVFormat.DEFAULT.builder().setHeader("StudentId", "CourseIds").build();
            try (var printer = new CSVPrinter(Files.newBufferedWriter(temp), format)) {
                for (var entry : records.entrySet()) {
                    printer.printRecord(entry.getKey(), String.join(",", entry.getValue()));
                }
            }
        });
    }

    public Map<String, List<String>> loadEnrollments() {
        Path path = Path.of(ENROLLMENTS_FILE);
        try {
            return Files.exists(path) ? readEnrollments(path) : new HashMap<>();
        } catch (IOException | IllegalArgumentException e) {
            logger.error("Failed to load enrollments", e);
            return new HashMap<>();
        }
    }

    private static Map<String, List<String>> readEnrollments(Path path) throws IOException {
        Map<String, List<String>> result = new HashMap<>();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build();
        try (var parser = new CSVParser(Files.newBufferedReader(path), format)) {
            if (!parser.getHeaderNames().equals(List.of("StudentId", "CourseIds"))) {
                throw new IOException("Invalid enrollment header");
            }
            for (CSVRecord record : parser.getRecords()) {
                if (!record.isConsistent()) {
                    throw new IOException("Invalid enrollment row");
                }
                String id = record.get("StudentId");
                String value = record.get("CourseIds");
                List<String> courses = value.isEmpty() ? List.of() : Arrays.asList(value.split(",", -1));
                if (id.isBlank() || result.putIfAbsent(id, courses) != null) {
                    throw new IOException("Missing or duplicate student ID");
                }
            }
        }
        return result;
    }

    public void exportDataToCSV(String directory) {
        try {
            Files.createDirectories(Paths.get(directory));
            exportUsersToCSV(directory + File.separator + "users.csv");
            exportCoursesToCSV(directory + File.separator + "courses.csv");
            exportEnrollmentsToCSV(directory + File.separator + "enrollments.csv");
        } catch (IOException e) {
            logger.error("Failed to export data", e);
        }
    }

    private void exportUsersToCSV(String filePath) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(Paths.get(filePath));
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT
                .withHeader("Type", "ID", "Username", "FirstName", "LastName", "Email", "Major"))) {

            for (Student student : authService.getAllStudents()) {
                printer.printRecord("Student",
                    student.getStudentId(),
                    student.getUsername(),
                    student.getFirstName(),
                    student.getLastName(),
                    student.getEmail(),
                    student.getMajor());
            }

            for (Admin admin : authService.getAllAdmins()) {
                printer.printRecord("Admin",
                    admin.getAdminId(),
                    admin.getUsername(),
                    admin.getFirstName(),
                    admin.getLastName(),
                    admin.getEmail(),
                    admin.getDepartment());
            }
        }
    }

    private void exportCoursesToCSV(String filePath) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(Paths.get(filePath));
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT
                .withHeader("ID", "Name", "Description", "Major", "Level", "Credits",
                          "Enrollment", "MaxEnrollment", "Instructor"))) {

            for (Course course : courseService.getAllCourses()) {
                printer.printRecord(
                    course.getId(),
                    course.getName(),
                    course.getDescription(),
                    course.getMajor(),
                    course.getLevel(),
                    course.getCredits(),
                    course.getCurrentEnrollment(),
                    course.getMaxEnrollment(),
                    course.getInstructor()
                );
            }
        }
    }

    private void exportEnrollmentsToCSV(String filePath) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(Paths.get(filePath));
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT
                .withHeader("StudentID", "CourseID", "Grade"))) {

            for (Student student : authService.getAllStudents()) {
                for (Course course : student.getEnrolledCourses()) {
                    printer.printRecord(
                        student.getStudentId(),
                        course.getId(),
                        String.format(Locale.ROOT, "%.2f", student.getCourseGrade(course))
                    );
                }
            }
        }
    }
}
