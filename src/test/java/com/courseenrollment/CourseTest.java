package com.courseenrollment;

import com.courseenrollment.CaseBook.Row;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@ResourceLock("MainStaticState")
class CourseTest {
    private final Fixture f = new Fixture();

    static Stream<Row> capacity() throws IOException {
        return Stream.concat(CaseBook.rows("capacity"), CaseBook.probes("CPX[0-9]+"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("capacity")
    void capacityAtFinalSeat(Row row) throws Exception {
        if (row.id().equals("CPX1")) {
            var c = f.course("已满课", 3, 2);
            c.incrementEnrollment();
            c.incrementEnrollment();
            try {
                c.setMaxEnrollment(1);
            } catch (IllegalArgumentException rejected) {
                // Both explicit rejection and a no-op preserve the capacity invariant.
            }
            row.check("上限" + c.getMaxEnrollment() + "，人数" + c.getCurrentEnrollment()
                    + "，余量" + f.courses.getAvailableSeats(c));
            return;
        }
        var target = f.course("容量实验", 2, row.number("capacity"));
        for (int i = 0; i < row.number("before"); i++) {
            assertTrue(f.enrollment.enrollStudent(Fixture.student(i + 2), target));
        }
        int count = target.getCurrentEnrollment(), available = f.courses.getAvailableSeats(target);
        assertEquals(!row.yes("full"), target.canEnroll());
        String prompt = f.menuEnrollment(target);
        row.check("人数" + count + "→" + target.getCurrentEnrollment() + "，余量" + available + "→"
                + f.courses.getAvailableSeats(target) + "。" + prompt, prompt);
        assertFalse(f.courses.isCourseAvailable(target));
        assertEquals(!row.yes("full"), f.enrollment.getEnrolledCourses(f.me).contains(target));
    }

    @Test
    void stayInBoundsOnRepeatedIncrementAndDecrement() {
        var c = f.course("A", 3, 1);
        c.decrementEnrollment();
        assertEquals(0, c.getCurrentEnrollment());
        c.incrementEnrollment();
        c.incrementEnrollment();
        assertEquals(1, c.getCurrentEnrollment());
        assertFalse(c.canEnroll());
        c.setMaxEnrollment(2);
        assertTrue(c.canEnroll());
        c.decrementEnrollment();
        assertEquals(0, c.getCurrentEnrollment());
    }

    @Test
    void sessionAndPrerequisiteCopiesPreventExternalMutation() {
        var c = f.course("Advanced", 3, 3);
        var prerequisite = f.course("Intro", 2, 2);
        c.addPrerequisite(prerequisite);
        c.getPrerequisites().clear();
        assertEquals(List.of(prerequisite), c.getPrerequisites());
        c.removePrerequisite(prerequisite);
        assertTrue(c.getPrerequisites().isEmpty());
        c.setInstructor("陈林");
        assertEquals("陈林", c.getInstructor());
        Fixture.monday(c, 9, 15);
        var slots = c.getSchedule().getSessions().get(DayOfWeek.MONDAY);
        var slot = slots.get(0);
        assertEquals(LocalTime.of(9, 15), slot.getStartTime());
        assertEquals(LocalTime.of(10, 15), slot.getEndTime());
        assertEquals("A101", slot.getLocation());
        assertEquals(Duration.ofHours(1), slot.getDuration());
        slots.clear();
        assertEquals(1, c.getSchedule().getSessions().get(DayOfWeek.MONDAY).size());
    }

    @Test
    void overlapIsSymmetricAndDifferentWeekdaysDoNotConflict() {
        var a = f.course("A", 2, 3);
        var b = f.course("B", 2, 3);
        Fixture.monday(a, 9, 0);
        b.setSchedule(DayOfWeek.TUESDAY, LocalTime.of(9, 30), Duration.ofMinutes(75), "B202");
        assertFalse(a.hasScheduleConflict(b));
        Fixture.monday(b, 11, 0);
        assertFalse(a.hasScheduleConflict(b));
        assertFalse(b.hasScheduleConflict(a));
        Fixture.monday(b, 9, 50);
        assertTrue(a.hasScheduleConflict(b));
        assertTrue(b.hasScheduleConflict(a));
    }
}
