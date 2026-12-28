package com.courseenrollment.model;

import java.util.*;
import java.io.Serializable;

public class Student extends User implements Serializable {
    private static final long serialVersionUID = 1L;

    private String studentId;
    private String major;
    private int yearLevel;
    private List<Course> enrolledCourses;
    private EmergencyContact emergencyContact;
    private StudySchedule studySchedule;
    private Map<String, Double> courseGrades; // CourseId -> Grade
    private byte[] profilePicture;
    private List<EmergencyContact> emergencyContacts;
    private Map<String, List<Assignment>> courseAssignments; // CourseId -> Assignments
    private Map<String, List<Exam>> courseExams; // CourseId -> Exams
    private List<Course> completedCourses;

    public Student(String username, String password, String email, String firstName, String lastName,
                  String studentId, String major, int yearLevel) {
        super(username, password, firstName, lastName, email, Role.STUDENT);
        this.studentId = studentId;
        this.major = major;
        this.yearLevel = yearLevel;
        this.enrolledCourses = new ArrayList<>();
        this.courseGrades = new HashMap<>();
        this.emergencyContacts = new ArrayList<>();
        this.courseAssignments = new HashMap<>();
        this.courseExams = new HashMap<>();
        this.completedCourses = new ArrayList<>();
    }

    // Profile Management Methods
    public void updateProfilePicture(byte[] profilePicture) {
        this.profilePicture = profilePicture;
    }

    public void addEmergencyContact(EmergencyContact contact) {
        this.emergencyContacts.add(contact);
    }

    public void removeEmergencyContact(EmergencyContact contact) {
        this.emergencyContacts.remove(contact);
    }

    public List<EmergencyContact> getEmergencyContacts() {
        return new ArrayList<>(emergencyContacts);
    }

    // Academic Methods
    public void addCourseGrade(Course course, double grade) {
        setGrade(course, grade);
    }

    public double getGPA() {
        // Ungraded courses contribute to enrolled credits, but not to GPA.
        double points = 0;
        int gradedCredits = 0;
        for (Course course : enrolledCourses) {
            Double grade = getGrade(course);
            if (grade != null) {
                points += grade * course.getCredits();
                gradedCredits += course.getCredits();
            }
        }
        return gradedCredits == 0 ? 0.0 : points / gradedCredits;
    }

    public void addAssignment(Course course, Assignment assignment) {
        courseAssignments.computeIfAbsent(course.getId(), k -> new ArrayList<>()).add(assignment);
    }

    public void addExam(Course course, Exam exam) {
        courseExams.computeIfAbsent(course.getId(), k -> new ArrayList<>()).add(exam);
    }

    public List<Assignment> getCourseAssignments(Course course) {
        return new ArrayList<>(courseAssignments.getOrDefault(course.getId(), new ArrayList<>()));
    }

    public List<Exam> getCourseExams(Course course) {
        return new ArrayList<>(courseExams.getOrDefault(course.getId(), new ArrayList<>()));
    }

    public StudySchedule getStudySchedule() {
        if (studySchedule == null) {
            studySchedule = new StudySchedule();
        }
        return studySchedule;
    }

    // Existing methods
    public String getStudentId() {
        return studentId;
    }

    public String getMajor() {
        return major;
    }

    public int getYearLevel() {
        return yearLevel;
    }

    public String getName() {
        return getFirstName() + " " + getLastName();
    }

    public List<Course> getEnrolledCourses() {
        return new ArrayList<>(enrolledCourses);
    }

    public void enrollInCourse(Course course) {
        if (!enrolledCourses.contains(course)) {
            enrolledCourses.add(course);
        }
    }

    public void dropCourse(Course course) {
        if (enrolledCourses.remove(course)) {
            courseGrades.remove(course.getId());
        }
    }

    /** Rebind deserialized selections to the catalogue without discarding retained grades. */
    public void restoreCourses(List<Course> courses) {
        enrolledCourses = new ArrayList<>(new LinkedHashSet<>(courses));
        Set<String> retained = new HashSet<>();
        for (Course course : enrolledCourses) {
            retained.add(course.getId());
        }
        courseGrades.keySet().retainAll(retained);
    }

    public void setGrade(Course course, double grade) {
        if (enrolledCourses.contains(course)) {
            courseGrades.put(course.getId(), grade);
        }
    }

    public Double getGrade(Course course) {
        return courseGrades.get(course.getId());
    }

    public int getTotalCredits() {
        return enrolledCourses.stream().mapToInt(Course::getCredits).sum();
    }

    public void setEmergencyContact(EmergencyContact contact) {
        this.emergencyContact = contact;
    }

    public EmergencyContact getEmergencyContact() {
        return emergencyContact;
    }

    public void setStudySchedule(StudySchedule schedule) {
        this.studySchedule = schedule;
    }

    public double getGpa() {
        return getGPA();
    }

    public Map<Course, Double> getGrades() {
        Map<Course, Double> result = new HashMap<>();
        for (Course course : enrolledCourses) {
            Double grade = getGrade(course);
            if (grade != null) {
                result.put(course, grade);
            }
        }
        return result;
    }

    public void addCompletedCourse(Course course) {
        completedCourses.add(course);
    }

    public void setMajor(String major) {
        this.major = major;
    }

    public double getCourseGrade(Course course) {
        return courseGrades.getOrDefault(course.getId(), 0.0);
    }

    @Override
    public String toString() {
        return String.format("Student{id=%s, name=%s %s, major=%s}",
                           studentId, getFirstName(), getLastName(), major);
    }
}
