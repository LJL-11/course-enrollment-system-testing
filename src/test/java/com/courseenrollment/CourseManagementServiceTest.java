package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import com.courseenrollment.model.Course;
import com.courseenrollment.service.CourseManagementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CourseManagementServiceTest {
    private final CourseManagementService service = new CourseManagementService();
    private final List<Course> catalogue = new ArrayList<>();

    CourseManagementServiceTest() {
        add("软件测试", "基础知识与测试方法", "计算机", 1, 3, 1, "王宁");
        add("操作系统", "进程与存储", "计算机", 2, 3, 0, "陈林");
        add("离散数学", "命题逻辑与图论", "计算机", 1, 2, 0, "王宁");
        add("数学分析", "函数与极限", "数学", 2, 3, 0, "陈林");
        add("数论基础", "整数与同余", "数学", 1, 2, 2, "李晨");
    }

    private void add(String name, String description, String major, int level, int credits, int left, String teacher) {
        Course c = service.createCourse(name, description, major, level, credits, 2, teacher);
        for (int i = left; i < 2; i++) {
            c.incrementEnrollment();
        }
        catalogue.add(c);
    }

    static Stream<Row> cases() throws IOException {
        String group = System.getProperty("course.filter.group", "all");
        Stream<Row> matrix = CaseBook.rows("filter3", "filter6");
        return switch (group) {
            case "full3" -> matrix.filter(row -> row.id().matches("E[0-9]+"));
            case "pair3" -> matrix.filter(row -> row.id().matches("P[0-9]+"));
            case "full6" -> matrix.filter(row -> row.id().matches("F[0-9]+"));
            case "pair6" -> matrix.filter(row -> row.id().matches("Q[0-9]+"));
            // The 365-run classroom catalogue fixes the invocation indices of FL01–FL04.
            case "classroom" -> Stream.concat(matrix, CaseBook.probes("FL[0-9]+"));
            case "supplement" -> Stream.concat(CaseBook.rows("extended/filter-supplement"),
                    CaseBook.probes("FL[0-9]+"));
            case "all" -> Stream.concat(Stream.concat(matrix, CaseBook.rows("extended/filter-supplement")),
                    CaseBook.probes("FL[0-9]+"));
            default -> throw new IllegalArgumentException("Unknown course.filter.group: " + group);
        };
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void advancedFilters(Row row) throws Exception {
        Map<String, Object> query = new HashMap<>();
        switch (row.id()) {
            case "FL01" -> { }
            case "FL02" -> query.put("searchQuery", catalogue.get(0).getId());
            case "FL03" -> query.putAll(Map.of("instructor", "王", "credits", 2));
            case "FL04" -> query.putAll(Map.of("searchQuery", "不存在的关键词", "availableOnly", true));
            case "SB01", "SB02", "SB03", "SB04", "SB05", "SB06", "SB07",
                 "SB08", "SB09", "SB10", "SB11", "SB12", "SB13", "SB14" -> {
                for (String key : List.of("major", "credits", "level", "instructor", "searchQuery", "availableOnly")) {
                    String value = row.get(key);
                    if (value.isEmpty() && !(row.id().equals("SB09") && key.equals("searchQuery"))) {
                        continue;
                    }
                    Object input = switch (key) {
                        case "credits", "level" -> row.number(key);
                        case "availableOnly" -> row.yes(key);
                        default -> value;
                    };
                    query.put(key, input);
                }
            }
            default -> {
                query.put("major", row.get("major"));
                query.put("credits", row.number("credits"));
                query.put("availableOnly", row.yes("availableOnly"));
                for (String key : List.of("level", "instructor", "searchQuery")) {
                    if (!row.get(key).equals("不限")) {
                        query.put(key, key.equals("level") ? row.number(key) : row.get(key));
                    }
                }
            }
        }
        List<Course> hits = service.getCoursesWithAdvancedFilters(query);
        String result = hits.stream().sorted(Comparator.comparingInt(catalogue::indexOf))
                .map(Course::getName).collect(Collectors.joining("、"));
        row.check(hits.isEmpty() ? "无" : result, "命中" + hits.size() + "门");
        assertEquals(5, service.getAllCourses().size());
        assertTrue(catalogue.containsAll(hits));
    }

    @Test
    void exactAndPartialFiltersHaveDistinctScopes() {
        assertEquals(3, service.getCoursesByMajor("计算机").size());
        assertEquals(2, service.getCoursesByLevel(2).size());
        assertEquals(2, service.filterCoursesByCredits(2).size());
        assertEquals(2, service.filterCoursesByInstructor("王").size());
        assertEquals(2, service.getAvailableCourses().size());
        assertEquals(5, service.filterCoursesByAvailability(false).size());
        assertEquals(service.getAvailableCourses(), service.filterCoursesByAvailability(true));
        assertEquals(2, service.searchCourses("基础").size());
        assertEquals(3, service.searchCourses("计算机").size());
        assertEquals(1, service.searchCourses("李晨").size());
        assertTrue(service.searchCourses("unlisted").isEmpty());
    }

    @Test
    void mixedCaseMajorAndInstructorWithQueryAreCombinedByIntersection() {
        Course course = service.createCourse("Lab", "Project", "COMP", 1, 3, 4, "Dr. Chen");
        assertEquals(List.of(course), service.getCoursesWithAdvancedFilters(
                Map.of("major", "comp", "instructor", "CH", "searchQuery", "chen")));
        assertTrue(service.getCoursesWithAdvancedFilters(Map.of("major", "COMP", "level", 2)).isEmpty());
    }

    @Test
    void creationDeletionAndSnapshotsDoNotLoseOtherCourses() {
        var first = catalogue.get(0);
        assertFalse(service.addCourse(first));
        assertTrue(service.isCourseAvailable(first));
        assertFalse(service.isCourseAvailable(null));
        assertThrows(IllegalArgumentException.class, () -> service.getAvailableSeats(null));
        var snapshot = service.getAllCourses();
        snapshot.clear();
        assertSame(first, service.getCourse(first.getId()));
        assertTrue(service.deleteCourse(first.getId()));
        assertFalse(service.deleteCourse(first.getId()));
        assertNull(service.getCourse(first.getId()));
        assertTrue(service.addCourse(first));
        service.clearAllCourses();
        assertTrue(service.getAllCourses().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"name", "level", "credits", "enrollment", "instructor", "other"})
    void sortChecksKeysAndMembershipInBothDirections(String key) {
        Comparator<Course> by = switch (key) {
            case "name" -> Comparator.comparing(Course::getName);
            case "level" -> Comparator.comparingInt(Course::getLevel);
            case "credits" -> Comparator.comparingInt(Course::getCredits);
            case "enrollment" -> Comparator.comparingInt(Course::getCurrentEnrollment);
            case "instructor" -> Comparator.comparing(Course::getInstructor);
            default -> Comparator.comparing(Course::getId);
        };
        for (boolean ascending : List.of(false, true)) {
            var sorted = service.sortCourses(key, ascending);
            assertEquals(catalogue.size(), sorted.size());
            assertTrue(sorted.containsAll(catalogue));
            var comparator = ascending ? by : Collections.reverseOrder(by);
            for (int i = 1; i < sorted.size(); i++) {
                assertTrue(comparator.compare(sorted.get(i - 1), sorted.get(i)) <= 0);
            }
        }
    }
}
