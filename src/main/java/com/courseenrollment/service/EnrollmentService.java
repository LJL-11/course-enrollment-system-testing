package com.courseenrollment.service;

import com.courseenrollment.model.Course;
import com.courseenrollment.model.Student;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public class EnrollmentService {
    private final CourseManagementService courseService;
    private final Map<String, Student> enrolledStudents = new HashMap<>();

    public EnrollmentService(CourseManagementService courseService) {
        this.courseService = courseService;
    }

    public boolean enrollStudent(Student student, String courseId) {
        return enrollStudent(student, courseService.getCourse(courseId));
    }

    public boolean enrollStudent(Student student, Course course) {
        if (student == null || course == null || !course.canEnroll()) {
            return false;
        }
        Student owner = enrolledStudents.getOrDefault(student.getStudentId(), student);
        if (owner.getEnrolledCourses().contains(course) || hasScheduleConflict(owner, course)) {
            return false;
        }
        enrolledStudents.put(owner.getStudentId(), owner);
        owner.enrollInCourse(course);
        course.incrementEnrollment();
        return true;
    }

    public boolean dropCourse(Student student, Course course) {
        if (student == null || course == null) {
            return false;
        }
        Student owner = enrolledStudents.get(student.getStudentId());
        if (owner == null) {
            return false;
        }
        for (Course selected : owner.getEnrolledCourses()) {
            if (selected.equals(course)) {
                owner.dropCourse(selected);
                selected.decrementEnrollment();
                if (owner.getEnrolledCourses().isEmpty()) {
                    enrolledStudents.remove(owner.getStudentId());
                }
                return true;
            }
        }
        return false;
    }

    public boolean dropCourse(Student student, String courseId) {
        return dropCourse(student, courseService.getCourse(courseId));
    }

    public List<Course> getAvailableCourses() {
        return courseService.getAvailableCourses();
    }

    public List<Course> getEnrolledCourses(Student student) {
        return enrolledStudents.getOrDefault(student.getStudentId(), student).getEnrolledCourses();
    }

    public List<Course> getStudentEnrollments(Student student) {
        return getEnrolledCourses(student);
    }

    public boolean hasScheduleConflict(Student student, Course newCourse) {
        return getEnrolledCourses(student).stream().anyMatch(newCourse::hasScheduleConflict);
    }

    public List<String> getScheduleConflicts(Student student, Course newCourse) {
        List<String> conflicts = new ArrayList<>();
        for (Course selected : getConflictingCourses(newCourse, getEnrolledCourses(student))) {
            conflicts.add(String.format("Schedule conflict between %s and %s",
                    newCourse.getName(), selected.getName()));
        }
        return conflicts;
    }

    public void setGrade(Student student, Course course, double grade) {
        Student owner = enrolledStudents.getOrDefault(student.getStudentId(), student);
        owner.setGrade(course, grade);
    }

    public List<Course> getConflictingCourses(Course newCourse, List<Course> enrolledCourses) {
        List<Course> conflicts = new ArrayList<>();
        for (Course enrolled : enrolledCourses) {
            if (newCourse.hasScheduleConflict(enrolled)) {
                conflicts.add(enrolled);
            }
        }
        return conflicts;
    }

    public void clearEnrollments() {
        for (Student student : List.copyOf(enrolledStudents.values())) {
            for (Course course : student.getEnrolledCourses()) {
                dropCourse(student, course);
            }
        }
        enrolledStudents.clear();
    }

    /** Rebuild from the relationship table, never add its counts to a serialized count. */
    public void restoreEnrollments(Collection<Student> students, Map<String, List<String>> saved) {
        enrolledStudents.clear();
        for (Course course : courseService.getAllCourses()) {
            course.resetEnrollment();
        }
        for (Student student : students) {
            var ids = new LinkedHashSet<>(saved.getOrDefault(student.getStudentId(), List.of()));
            List<Course> selected = new ArrayList<>();
            for (String id : ids) {
                Course course = courseService.getCourse(id);
                if (course != null && course.canEnroll()) {
                    selected.add(course);
                    course.incrementEnrollment();
                }
            }
            student.restoreCourses(selected);
            if (!selected.isEmpty()) {
                enrolledStudents.put(student.getStudentId(), student);
            }
        }
    }
}
