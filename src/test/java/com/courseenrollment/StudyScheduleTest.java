package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import com.courseenrollment.model.StudySchedule;
import com.courseenrollment.model.StudySchedule.StudySession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.courseenrollment.CaseBook.*;
import static org.junit.jupiter.api.Assertions.*;

class StudyScheduleTest {
    private final Fixture f = new Fixture();
    private final StudySchedule schedule = new StudySchedule();

    static Stream<Row> days() throws IOException {
        return rows("weekly");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("days")
    void rollingSevenCalendarDays(Row row) throws Exception {
        var course = f.course("甲", 2, 3);
        // Retry if the local date changes between data preparation and the query.
        for (int attempt = 0; attempt < 2; attempt++) {
            var today = LocalDate.now();
            var start = today.plusDays(row.number("day")).atTime(LocalTime.parse(row.get("time")));
            var plan = new StudySchedule();
            plan.addStudySession(course, start, Duration.ofMinutes(row.number("minutes")));
            var minutes = plan.getWeeklyStudyHours(List.of(course)).get(course).toMinutes();
            if (today.equals(LocalDate.now())) {
                row.check(minutes + "分钟", "D=" + today + "，开始=" + start);
                return;
            }
        }
        fail("Date changed during both attempts");
    }

    static Stream<Row> boundaries() throws IOException {
        return probes("WKX[0-9]+");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundaries")
    void scheduleLifecycle(Row row) throws Exception {
        if (row.id().equals("WKX2")) {
            try {
                var hours = (Map<?, ?>) f.portal.getStudentDashboard(f.me).get("weeklyStudyHours");
                row.check(hours.isEmpty() ? "返回空周计划" : "异常的非空计划");
            } catch (NullPointerException ex) {
                row.check("NullPointerException", "新学生未设置 StudySchedule");
            }
            return;
        }
        var a = f.course("甲", 2, 3);
        var b = f.course("乙", 3, 3);
        LocalDateTime date = LocalDate.now().plusDays(1).atTime(10, 0);
        if (row.id().equals("WKX3")) {
            schedule.addStudySession(a, date, Duration.ofHours(1));
            try {
                schedule.addStudySession(a, date.plusHours(3), Duration.ofMinutes(-30));
            } catch (IllegalArgumentException rejected) {
                // Validate the resulting state whether rejected explicitly or silently.
            }
            row.check("记录" + schedule.getCourseStudySessions(a).size() + "，合计"
                    + schedule.getWeeklyStudyHours(List.of(a)).get(a).toMinutes() + "分钟");
            return;
        }
        schedule.addStudySession(a, date, Duration.ofMinutes(30));
        schedule.addStudySession(a, date.plusDays(1), Duration.ofMinutes(90));
        schedule.addStudySession(b, date.plusHours(4), Duration.ofHours(1));
        var courses = List.of(a, b);
        assertEquals(120, schedule.getWeeklyStudyHours(courses).get(a).toMinutes());
        schedule.removeStudySession(a, schedule.getCourseStudySessions(a).get(0));
        var totals = schedule.getWeeklyStudyHours(courses);
        var wanted = schedule.getRecommendedWeeklyStudyHours(courses);
        row.check("甲" + totals.get(a).toMinutes() + "分钟，乙" + totals.get(b).toMinutes()
                + "分钟，建议" + wanted.get(a).toMinutes() + "和" + wanted.get(b).toMinutes() + "分钟");
    }

    @Test
    void noSessionsAndRemovingAnUnknownItemAreSafe() {
        var a = f.course("空", 3, 3);
        var missing = new StudySession(LocalDateTime.now(), Duration.ofMinutes(50));
        schedule.removeStudySession(a, missing);
        assertTrue(schedule.getCourseStudySessions(a).isEmpty());
        assertEquals(Duration.ZERO, schedule.getWeeklyStudyHours(List.of(a)).get(a));
        assertTrue(schedule.getWeeklyStudyHours(List.of()).isEmpty());
    }

    @Test
    void editingTimeAndNotesRecomputesConflict() {
        var time = LocalDateTime.of(2026, 12, 3, 10, 0);
        var a = new StudySession(time, Duration.ofHours(1));
        var b = new StudySession(time.plusMinutes(20), Duration.ofMinutes(30));
        assertTrue(a.hasConflict(b));
        assertTrue(b.hasConflict(a));
        b.setStartTime(time.plusHours(2));
        b.setDuration(Duration.ofHours(2));
        b.setNotes("复习等价类划分");
        assertFalse(a.hasConflict(b));
        assertFalse(b.hasConflict(a));
        assertEquals("复习等价类划分", b.getNotes());
        assertEquals(time.plusHours(4), b.getEndTime());
        assertTrue(b.toString().contains("2 hours"));
    }
}
