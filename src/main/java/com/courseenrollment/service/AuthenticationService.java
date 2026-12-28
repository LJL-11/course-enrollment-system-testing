package com.courseenrollment.service;

import com.courseenrollment.model.Admin;
import com.courseenrollment.model.Student;
import com.courseenrollment.model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class AuthenticationService {
    // Usernames and profile emails are mutable. Keep one source of truth indexed by
    // the immutable ID, so a profile edit cannot leave stale uniqueness indexes.
    private final Map<String, User> users = new LinkedHashMap<>();

    public AuthenticationService() {
        registerUser(new Admin("admin", "admin123", "System", "Administrator", "admin@system.com", "IT"));
    }

    private static void validate(User user, Collection<User> current) {
        if (current.stream().anyMatch(u -> Objects.equals(u.getUsername(), user.getUsername()))) {
            throw new IllegalArgumentException("Username already exists");
        }
        if (current.stream().anyMatch(u -> Objects.equals(u.getEmail(), user.getEmail()))) {
            throw new IllegalArgumentException("Email already registered");
        }
        if (user instanceof Student student && current.stream().anyMatch(u -> u instanceof Student existing
                && Objects.equals(existing.getStudentId(), student.getStudentId()))) {
            throw new IllegalArgumentException("Student ID already registered");
        }
    }

    public void registerUser(User user) {
        validate(user, users.values());
        user.setPassword(hashPassword(user.getPassword()));
        users.put(user.getId(), user);
    }

    public boolean register(User user) {
        try {
            registerUser(user);
            return true;
        } catch (IllegalArgumentException duplicate) {
            return false;
        }
    }

    // Only the local persistence adapter uses this path. A saved account already
    // contains its digest. Never send it through the plaintext registration path.
    static Map<String, User> savedDirectory(Collection<User> saved) {
        Map<String, User> staged = new LinkedHashMap<>();
        for (User user : saved) {
            validate(user, staged.values());
            if (staged.putIfAbsent(user.getId(), user) != null) {
                throw new IllegalArgumentException("Duplicate account ID in saved data");
            }
        }
        return staged;
    }

    void loadDirectory(Map<String, User> staged) {
        users.clear();
        users.putAll(staged);
    }

    public User login(String username, String password) {
        User user = getUser(username);
        return user != null && password != null && user.getPassword().equals(hashPassword(password)) ? user : null;
    }

    public boolean changePassword(String username, String oldPassword, String newPassword) {
        User user = login(username, oldPassword);
        if (user == null || newPassword == null) {
            return false;
        }
        user.setPassword(hashPassword(newPassword));
        return true;
    }

    public User getUser(String username) {
        return users.values().stream().filter(u -> Objects.equals(username, u.getUsername()))
                .findFirst().orElse(null);
    }

    public List<Student> getAllStudents() {
        return users.values().stream().filter(Student.class::isInstance).map(Student.class::cast)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public List<Admin> getAllAdmins() {
        return users.values().stream().filter(Admin.class::isInstance).map(Admin.class::cast)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    public Collection<User> getAllUsers() {
        return new ArrayList<>(users.values());
    }

    public boolean isAdmin(User user) {
        return user instanceof Admin;
    }

    public boolean isStudent(User user) {
        return user instanceof Student;
    }

    public boolean isEmailRegistered(String email) {
        return users.values().stream().anyMatch(user -> Objects.equals(user.getEmail(), email));
    }

    public boolean isUsernameRegistered(String username) {
        return getUser(username) != null;
    }

    public boolean isStudentIdRegistered(String studentId) {
        return users.values().stream().anyMatch(u -> u instanceof Student student
                && Objects.equals(student.getStudentId(), studentId));
    }

    public void clearAllUsersExceptAdmin() {
        users.values().removeIf(Student.class::isInstance);
    }

    public void clearAllUsers() {
        users.clear();
    }

    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Failed to hash password", e);
        }
    }
}
