package com.hellmakima.late;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Translation of the old Python `src/tests/test.py`.
 *
 * Each case builds a task, walks its occurrences from `next_occurrence` with
 * `generate_next_time`, and compares the result with the expected times from
 * the Python test. Run with ./test.sh. Exits non-zero on the first failure so
 * the runner notices.
 */
public final class TaskScheduleTest {

    private static final ZoneId ZONE = ZoneId.of("UTC");
    private static final DateTimeFormatter SHOW =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss EEEE");

    private static final class Case {
        final String name;
        final Task task;
        final int limit;
        final ZonedDateTime end;
        final List<ZonedDateTime> expected;

        Case(String name, Task task, int limit, ZonedDateTime end, List<ZonedDateTime> expected) {
            this.name = name;
            this.task = task;
            this.limit = limit;
            this.end = end;
            this.expected = expected;
        }
    }

    private TaskScheduleTest() {
    }

    public static void main(String[] args) {
        List<Case> cases = cases();
        int failed = 0;

        for (Case item : cases) {
            List<ZonedDateTime> actual = occurrences(item.task, item.limit, item.end);

            System.out.println(item.name + ":");
            for (ZonedDateTime time : actual) {
                System.out.println("  " + SHOW.format(time));
            }

            if (!actual.equals(item.expected)) {
                failed++;
                System.out.println("  FAIL");
                System.out.println("  expected: " + format(item.expected));
                System.out.println("  actual:   " + format(actual));
                continue;
            }
            if (item.task.is_done()) {
                failed++;
                System.out.println("  FAIL: task should not be done");
                continue;
            }
            System.out.println("  ok");
        }

        if (failed > 0) {
            System.out.println(failed + " case(s) failed");
            System.exit(1);
        }
        System.out.println(cases.size() + " case(s) passed");
    }

    private static List<Case> cases() {
        List<Case> cases = new ArrayList<>();

        // every second monday and tuesday
        cases.add(new Case(
                "every_second_monday_and_tuesday",
                Task.create(
                        "test", null, null,
                        at(2027, 1, 1, 9, 0),
                        null,
                        2,
                        Task.Frequency.week,
                        Arrays.asList(DayOfWeek.MONDAY, DayOfWeek.TUESDAY),
                        null,
                        Task.End.count(8),
                        at(2027, 1, 1, 0, 0)),
                8,
                null,
                times(
                        at(2027, 1, 1, 9, 0),
                        at(2027, 1, 11, 9, 0),
                        at(2027, 1, 12, 9, 0),
                        at(2027, 1, 25, 9, 0),
                        at(2027, 1, 26, 9, 0),
                        at(2027, 2, 8, 9, 0),
                        at(2027, 2, 9, 9, 0),
                        at(2027, 2, 22, 9, 0))));

        // every third day
        List<ZonedDateTime> every_third_day = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            every_third_day.add(at(2027, 1, 1, 9, 0).plusDays(3L * i));
        }
        cases.add(new Case(
                "every_third_day",
                Task.create(
                        "test", null, null,
                        at(2027, 1, 1, 9, 0),
                        null,
                        3,
                        Task.Frequency.day,
                        null,
                        null,
                        Task.End.count(8),
                        at(2027, 1, 1, 0, 0)),
                8,
                null,
                every_third_day));

        // 30th of every 3rd month
        cases.add(new Case(
                "30th_of_every_3rd_month",
                Task.create(
                        "test", null, null,
                        at(2026, 11, 30, 9, 0),
                        null,
                        3,
                        Task.Frequency.month,
                        null,
                        Task.MonthlyMode.date(at(2026, 11, 30, 9, 0)),
                        Task.End.count(8),
                        at(2027, 1, 1, 0, 0)),
                8,
                null,
                times(
                        at(2026, 11, 30, 9, 0),
                        at(2027, 2, 28, 9, 0),
                        at(2027, 5, 30, 9, 0),
                        at(2027, 8, 30, 9, 0),
                        at(2027, 11, 30, 9, 0),
                        at(2028, 2, 29, 9, 0),
                        at(2028, 5, 30, 9, 0),
                        at(2028, 8, 30, 9, 0))));

        // repeat until a fixed end date
        cases.add(new Case(
                "repeat_end_date",
                Task.create(
                        "test", null, null,
                        at(2027, 1, 1, 9, 0),
                        null,
                        4,
                        Task.Frequency.year,
                        null,
                        null,
                        Task.End.date(at(2034, 1, 1, 9, 0)),
                        at(2027, 1, 1, 0, 0)),
                1000,
                at(2034, 1, 1, 9, 0),
                times(
                        at(2027, 1, 1, 9, 0),
                        at(2031, 1, 1, 9, 0))));

        return cases;
    }

    private static List<ZonedDateTime> occurrences(Task task, int limit, ZonedDateTime end) {
        List<ZonedDateTime> out = new ArrayList<>();
        ZonedDateTime next = task.get_next_occurrence();
        while (out.size() < limit) {
            if (end != null && next.isAfter(end)) {
                break;
            }
            out.add(next);
            next = task.generate_next_time(next);
        }
        return out;
    }

    private static ZonedDateTime at(int year, int month, int day, int hour, int minute) {
        return LocalDateTime.of(year, month, day, hour, minute).atZone(ZONE);
    }

    private static List<ZonedDateTime> times(ZonedDateTime... values) {
        return new ArrayList<>(Arrays.asList(values));
    }

    private static List<String> format(List<ZonedDateTime> values) {
        List<String> out = new ArrayList<>();
        for (ZonedDateTime value : values) {
            out.add(SHOW.format(value));
        }
        return out;
    }
}
