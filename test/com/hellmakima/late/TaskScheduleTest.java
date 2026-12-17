package com.hellmakima.late;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Schedule tests. The first four cases are the translation of the old Python
 * `src/tests/test.py`; the rest cover intervals, week modes, month-end
 * overflows, leap years, end conditions, state changes and validation.
 *
 * Every case is written as data: a name, the inputs it builds, and the exact
 * expected output. Run with ./test.sh. Exits non-zero on any failure.
 */
public final class TaskScheduleTest {

    private static final ZoneId ZONE = ZoneId.of("UTC");
    private static final DateTimeFormatter SHOW =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss EEEE");

    private static final ZonedDateTime START = at(2027, 1, 1, 9, 0);
    private static final ZonedDateTime NOW = at(2027, 1, 1, 0, 0);

    private static int passed;
    private static int failed;

    private TaskScheduleTest() {
    }

    public static void main(String[] args) {
        weekly_cases();
        monthly_date_cases();
        monthly_week_cases();
        yearly_cases();
        daily_cases();
        end_date_cases();
        state_cases();
        count_end_cases();
        date_end_cases();
        validation_cases();
        json_cases();
        widget_cases();

        System.out.println();
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ------------------------------------------------------------------
    // Weekly
    // ------------------------------------------------------------------

    private static void weekly_cases() {
        // Checks: the start day is the first occurrence, then the task lands on
        //         Monday and Tuesday of every second week.
        // Input: start Fri 2027-01-01 09:00, interval 2, weekdays [MON, TUE],
        //        end count 8, now 2027-01-01 00:00.
        // Output: the start, then Mon/Tue pairs two weeks apart, 8 occurrences.
        schedule(
                "weekly: every second monday and tuesday",
                Task.create("test", null, null, START, null, 2, Frequency.week,
                        Arrays.asList(DayOfWeek.MONDAY, DayOfWeek.TUESDAY),
                        null, End.count(8), NOW),
                8, null,
                at(2027, 1, 1, 9, 0),
                at(2027, 1, 11, 9, 0),
                at(2027, 1, 12, 9, 0),
                at(2027, 1, 25, 9, 0),
                at(2027, 1, 26, 9, 0),
                at(2027, 2, 8, 9, 0),
                at(2027, 2, 9, 9, 0),
                at(2027, 2, 22, 9, 0));

        // Checks: interval 1 walks every listed weekday in order and wraps to
        //         the next week.
        // Input: start Mon 2027-01-04 09:00, interval 1, weekdays [MON, WED, FRI],
        //        end count 9.
        // Output: Mon/Wed/Fri for three weeks.
        schedule(
                "weekly: interval 1 mon wed fri",
                Task.create("test", null, null, at(2027, 1, 4, 9, 0), null, 1,
                        Frequency.week,
                        Arrays.asList(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                        null, End.count(9), at(2027, 1, 4, 0, 0)),
                9, null,
                at(2027, 1, 4, 9, 0),
                at(2027, 1, 6, 9, 0),
                at(2027, 1, 8, 9, 0),
                at(2027, 1, 11, 9, 0),
                at(2027, 1, 13, 9, 0),
                at(2027, 1, 15, 9, 0),
                at(2027, 1, 18, 9, 0),
                at(2027, 1, 20, 9, 0),
                at(2027, 1, 22, 9, 0));

        // Checks: a single weekday still skips the right number of weeks
        //         (regression: interval used to be ignored for one weekday).
        // Input: start Fri 2027-01-01 09:00, interval 2, weekdays [MON],
        //        end count 4.
        // Output: start, then every second Monday.
        schedule(
                "weekly: interval 2 single monday",
                Task.create("test", null, null, START, null, 2, Frequency.week,
                        Collections.singletonList(DayOfWeek.MONDAY),
                        null, End.count(4), NOW),
                4, null,
                at(2027, 1, 1, 9, 0),
                at(2027, 1, 11, 9, 0),
                at(2027, 1, 25, 9, 0),
                at(2027, 2, 8, 9, 0));

        // Checks: interval 3 on a single weekday keeps a 21 day gap.
        // Input: start Fri 2027-01-01 09:00, interval 3, weekdays [FRI],
        //        end count 4.
        // Output: every third Friday.
        schedule(
                "weekly: interval 3 single friday",
                Task.create("test", null, null, START, null, 3, Frequency.week,
                        Collections.singletonList(DayOfWeek.FRIDAY),
                        null, End.count(4), NOW),
                4, null,
                at(2027, 1, 1, 9, 0),
                at(2027, 1, 22, 9, 0),
                at(2027, 2, 12, 9, 0),
                at(2027, 3, 5, 9, 0));

        // Checks: a start in the middle of a week aligns to the start week,
        //         so the first Tuesday is in the week after next.
        // Input: start Thu 2027-01-07 09:00, interval 2, weekdays [TUE],
        //        end count 4.
        // Output: start, then Tuesdays two weeks later.
        schedule(
                "weekly: interval 2 single tuesday from thursday start",
                Task.create("test", null, null, at(2027, 1, 7, 9, 0), null, 2,
                        Frequency.week,
                        Collections.singletonList(DayOfWeek.TUESDAY),
                        null, End.count(4), at(2027, 1, 7, 0, 0)),
                4, null,
                at(2027, 1, 7, 9, 0),
                at(2027, 1, 19, 9, 0),
                at(2027, 2, 2, 9, 0),
                at(2027, 2, 16, 9, 0));
    }

    // ------------------------------------------------------------------
    // Monthly, fixed date
    // ------------------------------------------------------------------

    private static void monthly_date_cases() {
        // Checks: the 30th survives short months and leap years.
        // Input: start 2026-11-30 09:00, interval 3, monthly mode date,
        //        end count 8, now 2027-01-01 00:00.
        // Output: 30th of every third month, Feb 28 or Feb 29.
        schedule(
                "monthly date: 30th of every 3rd month",
                Task.create("test", null, null, at(2026, 11, 30, 9, 0), null, 3,
                        Frequency.month, null,
                        MonthlyMode.date(at(2026, 11, 30, 9, 0)),
                        End.count(8), at(2027, 1, 1, 0, 0)),
                8, null,
                at(2026, 11, 30, 9, 0),
                at(2027, 2, 28, 9, 0),
                at(2027, 5, 30, 9, 0),
                at(2027, 8, 30, 9, 0),
                at(2027, 11, 30, 9, 0),
                at(2028, 2, 29, 9, 0),
                at(2028, 5, 30, 9, 0),
                at(2028, 8, 30, 9, 0));

        // Checks: the 31st clamps to the last day of every shorter month.
        // Input: start 2027-01-31 09:00, interval 1, monthly mode date,
        //        end count 13.
        // Output: 31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31, 31.
        schedule(
                "monthly date: 31st overflow",
                Task.create("test", null, null, at(2027, 1, 31, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.date(at(2027, 1, 31, 9, 0)),
                        End.count(13), at(2027, 1, 31, 0, 0)),
                13, null,
                at(2027, 1, 31, 9, 0),
                at(2027, 2, 28, 9, 0),
                at(2027, 3, 31, 9, 0),
                at(2027, 4, 30, 9, 0),
                at(2027, 5, 31, 9, 0),
                at(2027, 6, 30, 9, 0),
                at(2027, 7, 31, 9, 0),
                at(2027, 8, 31, 9, 0),
                at(2027, 9, 30, 9, 0),
                at(2027, 10, 31, 9, 0),
                at(2027, 11, 30, 9, 0),
                at(2027, 12, 31, 9, 0),
                at(2028, 1, 31, 9, 0));

        // Checks: Feb 2028 takes the 31st as Feb 29, not Feb 28.
        // Input: start 2028-01-31 09:00, interval 1, monthly mode date,
        //        end count 3.
        // Output: Jan 31, Feb 29 (leap), Mar 31.
        schedule(
                "monthly date: 31st in leap february",
                Task.create("test", null, null, at(2028, 1, 31, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.date(at(2028, 1, 31, 9, 0)),
                        End.count(3), at(2028, 1, 31, 0, 0)),
                3, null,
                at(2028, 1, 31, 9, 0),
                at(2028, 2, 29, 9, 0),
                at(2028, 3, 31, 9, 0));

        // Checks: Jan 29 clamps to Feb 28 in a non-leap year and returns to 29.
        // Input: start 2027-01-29 09:00, interval 1, monthly mode date,
        //        end count 3.
        // Output: Jan 29, Feb 28, Mar 29.
        schedule(
                "monthly date: 29th january overflow",
                Task.create("test", null, null, at(2027, 1, 29, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.date(at(2027, 1, 29, 9, 0)),
                        End.count(3), at(2027, 1, 29, 0, 0)),
                3, null,
                at(2027, 1, 29, 9, 0),
                at(2027, 2, 28, 9, 0),
                at(2027, 3, 29, 9, 0));

        // Checks: interval 12 rolls the year once and keeps the day.
        // Input: start 2026-11-30 09:00, interval 12, monthly mode date,
        //        end count 3.
        // Output: the same date for three years.
        schedule(
                "monthly date: interval 12",
                Task.create("test", null, null, at(2026, 11, 30, 9, 0), null, 12,
                        Frequency.month, null,
                        MonthlyMode.date(at(2026, 11, 30, 9, 0)),
                        End.count(3), at(2026, 11, 30, 0, 0)),
                3, null,
                at(2026, 11, 30, 9, 0),
                at(2027, 11, 30, 9, 0),
                at(2028, 11, 30, 9, 0));
    }

    // ------------------------------------------------------------------
    // Monthly, week of month
    // ------------------------------------------------------------------

    private static void monthly_week_cases() {
        // Checks: first Monday walks every month across a year boundary.
        // Input: start 2027-01-04 09:00 (first Monday), interval 1, week first,
        //        end count 13.
        // Output: the first Monday of each month into Jan 2028.
        schedule(
                "monthly week: first monday",
                Task.create("test", null, null, at(2027, 1, 4, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.week(Week.first),
                        End.count(13), at(2027, 1, 4, 0, 0)),
                13, null,
                at(2027, 1, 4, 9, 0),
                at(2027, 2, 1, 9, 0),
                at(2027, 3, 1, 9, 0),
                at(2027, 4, 5, 9, 0),
                at(2027, 5, 3, 9, 0),
                at(2027, 6, 7, 9, 0),
                at(2027, 7, 5, 9, 0),
                at(2027, 8, 2, 9, 0),
                at(2027, 9, 6, 9, 0),
                at(2027, 10, 4, 9, 0),
                at(2027, 11, 1, 9, 0),
                at(2027, 12, 6, 9, 0),
                at(2028, 1, 3, 9, 0));

        // Checks: last Friday steps back from the real last day of each month.
        // Input: start 2027-01-29 09:00 (last Friday), interval 1, week last,
        //        end count 13.
        // Output: the last Friday of each month into Jan 2028.
        schedule(
                "monthly week: last friday",
                Task.create("test", null, null, at(2027, 1, 29, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.week(Week.last),
                        End.count(13), at(2027, 1, 29, 0, 0)),
                13, null,
                at(2027, 1, 29, 9, 0),
                at(2027, 2, 26, 9, 0),
                at(2027, 3, 26, 9, 0),
                at(2027, 4, 30, 9, 0),
                at(2027, 5, 28, 9, 0),
                at(2027, 6, 25, 9, 0),
                at(2027, 7, 30, 9, 0),
                at(2027, 8, 27, 9, 0),
                at(2027, 9, 24, 9, 0),
                at(2027, 10, 29, 9, 0),
                at(2027, 11, 26, 9, 0),
                at(2027, 12, 31, 9, 0),
                at(2028, 1, 28, 9, 0));

        // Checks: second Tuesday with interval 2 skips a month each time.
        // Input: start 2027-01-12 09:00, interval 2, week second, end count 7.
        // Output: second Tuesday of Jan, Mar, May, Jul, Sep, Nov, Jan 2028.
        schedule(
                "monthly week: second tuesday interval 2",
                Task.create("test", null, null, at(2027, 1, 12, 9, 0), null, 2,
                        Frequency.month, null,
                        MonthlyMode.week(Week.second),
                        End.count(7), at(2027, 1, 12, 0, 0)),
                7, null,
                at(2027, 1, 12, 9, 0),
                at(2027, 3, 9, 9, 0),
                at(2027, 5, 11, 9, 0),
                at(2027, 7, 13, 9, 0),
                at(2027, 9, 14, 9, 0),
                at(2027, 11, 9, 9, 0),
                at(2028, 1, 11, 9, 0));

        // Checks: third Wednesday is the 3rd time that weekday appears.
        // Input: start 2027-01-20 09:00, interval 1, week third, end count 6.
        // Output: Jan, Feb, Mar, Apr, May, Jun third Wednesday.
        schedule(
                "monthly week: third wednesday",
                Task.create("test", null, null, at(2027, 1, 20, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.week(Week.third),
                        End.count(6), at(2027, 1, 20, 0, 0)),
                6, null,
                at(2027, 1, 20, 9, 0),
                at(2027, 2, 17, 9, 0),
                at(2027, 3, 17, 9, 0),
                at(2027, 4, 21, 9, 0),
                at(2027, 5, 19, 9, 0),
                at(2027, 6, 16, 9, 0));

        // Checks: fourth Thursday handles months with five Thursdays.
        // Input: start 2027-01-28 09:00, interval 1, week fourth, end count 5.
        // Output: Jan, Feb, Mar, Apr, May fourth Thursday.
        schedule(
                "monthly week: fourth thursday",
                Task.create("test", null, null, at(2027, 1, 28, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.week(Week.fourth),
                        End.count(5), at(2027, 1, 28, 0, 0)),
                5, null,
                at(2027, 1, 28, 9, 0),
                at(2027, 2, 25, 9, 0),
                at(2027, 3, 25, 9, 0),
                at(2027, 4, 22, 9, 0),
                at(2027, 5, 27, 9, 0));

        // Checks: last Monday with interval 3 across a year boundary.
        // Input: start 2026-11-30 09:00 (last Monday), interval 3, week last,
        //        end count 4.
        // Output: Nov 2026, Feb, May, Aug 2027.
        schedule(
                "monthly week: last monday interval 3",
                Task.create("test", null, null, at(2026, 11, 30, 9, 0), null, 3,
                        Frequency.month, null,
                        MonthlyMode.week(Week.last),
                        End.count(4), at(2026, 11, 30, 0, 0)),
                4, null,
                at(2026, 11, 30, 9, 0),
                at(2027, 2, 22, 9, 0),
                at(2027, 5, 31, 9, 0),
                at(2027, 8, 30, 9, 0));
    }

    // ------------------------------------------------------------------
    // Yearly
    // ------------------------------------------------------------------

    private static void yearly_cases() {
        // Checks: Feb 29 falls back to Feb 28 on non-leap years and returns to
        //         Feb 29 on the next leap year.
        // Input: start 2024-02-29 09:00, interval 1, end count 6.
        // Output: 29, 28, 28, 28, 29, 28.
        schedule(
                "yearly: feb 29 interval 1",
                Task.create("test", null, null, at(2024, 2, 29, 9, 0), null, 1,
                        Frequency.year, null, null,
                        End.count(6), at(2024, 2, 29, 0, 0)),
                6, null,
                at(2024, 2, 29, 9, 0),
                at(2025, 2, 28, 9, 0),
                at(2026, 2, 28, 9, 0),
                at(2027, 2, 28, 9, 0),
                at(2028, 2, 29, 9, 0),
                at(2029, 2, 28, 9, 0));

        // Checks: interval 4 stays on leap years.
        // Input: start 2024-02-29 09:00, interval 4, end count 3.
        // Output: 2024, 2028, 2032 all on Feb 29.
        schedule(
                "yearly: feb 29 interval 4",
                Task.create("test", null, null, at(2024, 2, 29, 9, 0), null, 4,
                        Frequency.year, null, null,
                        End.count(3), at(2024, 2, 29, 0, 0)),
                3, null,
                at(2024, 2, 29, 9, 0),
                at(2028, 2, 29, 9, 0),
                at(2032, 2, 29, 9, 0));

        // Checks: a year-end date rolls over correctly.
        // Input: start 2026-12-31 09:00, interval 1, end count 3.
        // Output: Dec 31 for three years.
        schedule(
                "yearly: dec 31 interval 1",
                Task.create("test", null, null, at(2026, 12, 31, 9, 0), null, 1,
                        Frequency.year, null, null,
                        End.count(3), at(2026, 12, 31, 0, 0)),
                3, null,
                at(2026, 12, 31, 9, 0),
                at(2027, 12, 31, 9, 0),
                at(2028, 12, 31, 9, 0));

        // Checks: a fixed end date stops a yearly task before the next one.
        // Input: start 2027-01-01 09:00, interval 4, end date 2034-01-01 09:00.
        // Output: 2027 and 2031 only.
        schedule(
                "yearly: repeat end date",
                Task.create("test", null, null, at(2027, 1, 1, 9, 0), null, 4,
                        Frequency.year, null, null,
                        End.date(at(2034, 1, 1, 9, 0)),
                        at(2027, 1, 1, 0, 0)),
                1000, at(2034, 1, 1, 9, 0),
                at(2027, 1, 1, 9, 0),
                at(2031, 1, 1, 9, 0));
    }

    // ------------------------------------------------------------------
    // Daily
    // ------------------------------------------------------------------

    private static void daily_cases() {
        // Checks: every third day keeps the clock time.
        // Input: start 2027-01-01 09:00, interval 3, end count 8.
        // Output: start plus 3 days, eight times.
        schedule(
                "daily: every third day",
                Task.create("test", null, null, START, null, 3, Frequency.day,
                        null, null, End.count(8), NOW),
                8, null,
                at(2027, 1, 1, 9, 0),
                at(2027, 1, 4, 9, 0),
                at(2027, 1, 7, 9, 0),
                at(2027, 1, 10, 9, 0),
                at(2027, 1, 13, 9, 0),
                at(2027, 1, 16, 9, 0),
                at(2027, 1, 19, 9, 0),
                at(2027, 1, 22, 9, 0));

        // Checks: a multi-day interval crosses the new year.
        // Input: start 2026-12-30 09:00, interval 5, end count 4.
        // Output: Dec 30, Jan 4, Jan 9, Jan 14.
        schedule(
                "daily: interval 5 across new year",
                Task.create("test", null, null, at(2026, 12, 30, 9, 0), null, 5,
                        Frequency.day, null, null,
                        End.count(4), at(2026, 12, 30, 0, 0)),
                4, null,
                at(2026, 12, 30, 9, 0),
                at(2027, 1, 4, 9, 0),
                at(2027, 1, 9, 9, 0),
                at(2027, 1, 14, 9, 0));

        // Checks: interval 1 steps one day at a time.
        // Input: start 2027-01-01 09:00, interval 1, end count 3.
        // Output: Jan 1, Jan 2, Jan 3.
        schedule(
                "daily: interval 1",
                Task.create("test", null, null, START, null, 1, Frequency.day,
                        null, null, End.count(3), NOW),
                3, null,
                at(2027, 1, 1, 9, 0),
                at(2027, 1, 2, 9, 0),
                at(2027, 1, 3, 9, 0));

        // Checks: a count of 1 produces exactly one occurrence.
        // Input: start 2027-01-01 09:00, interval 1, end count 1.
        // Output: just the start.
        schedule(
                "daily: end count 1",
                Task.create("test", null, null, START, null, 1, Frequency.day,
                        null, null, End.count(1), NOW),
                1, null,
                at(2027, 1, 1, 9, 0));
    }

    // ------------------------------------------------------------------
    // Fixed end dates
    // ------------------------------------------------------------------

    private static void end_date_cases() {
        // Checks: the occurrence exactly on the end date is kept.
        // Input: start 2027-01-01 09:00, interval 2, end date 2027-01-05 09:00.
        // Output: Jan 1, Jan 3, Jan 5.
        schedule(
                "end date: exact match is included",
                Task.create("test", null, null, START, null, 2, Frequency.day,
                        null, null, End.date(at(2027, 1, 5, 9, 0)), NOW),
                1000, at(2027, 1, 5, 9, 0),
                at(2027, 1, 1, 9, 0),
                at(2027, 1, 3, 9, 0),
                at(2027, 1, 5, 9, 0));

        // Checks: an occurrence after the end date is dropped, even when the
        //         previous one was before it.
        // Input: start 2027-01-31 09:00, interval 1, monthly date, end date
        //        2027-03-01 09:00.
        // Output: Jan 31 and Feb 28 only.
        schedule(
                "end date: stops before next occurrence",
                Task.create("test", null, null, at(2027, 1, 31, 9, 0), null, 1,
                        Frequency.month, null,
                        MonthlyMode.date(at(2027, 1, 31, 9, 0)),
                        End.date(at(2027, 3, 1, 9, 0)),
                        at(2027, 1, 31, 0, 0)),
                1000, at(2027, 3, 1, 9, 0),
                at(2027, 1, 31, 9, 0),
                at(2027, 2, 28, 9, 0));
    }

    // ------------------------------------------------------------------
    // State
    // ------------------------------------------------------------------

    private static void state_cases() {
        // Checks: an existing complete_count is kept on creation.
        // Input: daily task created with complete_count 3.
        // Output: count 3, is_done true.
        Task done = Task.create("done", null, null, START, 3, 1, Frequency.day,
                null, null, null, NOW);
        check("state: complete_count preserved", 3, done.get_complete_count());
        check("state: is_done with count 3", true, done.is_done());

        // Checks: mark_done advances the schedule and increments the count.
        // Input: daily task from 2027-01-01 09:00, mark_done twice.
        // Output: count 2, next occurrence 2027-01-03 09:00.
        Task marked = Task.create("marked", null, null, START, null, 1,
                Frequency.day, null, null, null, NOW);
        marked.mark_done();
        marked.mark_done();
        check("state: count after 2 marks", 2, marked.get_complete_count());
        check("state: next after 2 marks", at(2027, 1, 3, 9, 0),
                marked.get_next_occurrence());

        // Checks: get_valid_next_time skips occurrences that are not in the
        //         future.
        // Input: daily task from 2026-01-01 09:00, now 2026-01-05 12:00.
        // Output: next_occurrence 2026-01-05 09:00, valid next 2026-01-06 09:00.
        Task old = Task.create("old", null, null, at(2026, 1, 1, 9, 0), null, 1,
                Frequency.day, null, null, null, at(2026, 1, 5, 12, 0));
        check("state: daily keeps today's date", at(2026, 1, 5, 9, 0),
                old.get_next_occurrence());
        check("state: valid next skips today", at(2026, 1, 6, 9, 0),
                old.get_valid_next_time(at(2026, 1, 5, 12, 0)));

        // Checks: a daily task expires at its next occurrence, with no
        //         midnight special case.
        // Input: daily task from 2027-01-01 08:00.
        // Output: next Jan 1 08:00, expiry Jan 2 08:00.
        Task daily = Task.create("daily", null, null, at(2027, 1, 1, 8, 0), null, 1,
                Frequency.day, null, null, null, NOW);
        check("state: daily next", at(2027, 1, 1, 8, 0),
                daily.get_next_occurrence());
        check("state: daily expiry is next occurrence", at(2027, 1, 2, 8, 0),
                daily.get_expiry());

        // Checks: marking a monthly week task advances by one month.
        // Input: first Monday 2027-01-04 09:00, mark_done.
        // Output: next 2027-02-01 09:00, count 1.
        Task monthly = Task.create("monthly", null, null, at(2027, 1, 4, 9, 0), null, 1,
                Frequency.month, null,
                MonthlyMode.week(Week.first), null, at(2027, 1, 4, 0, 0));
        monthly.mark_done();
        check("state: monthly next after mark", at(2027, 2, 1, 9, 0),
                monthly.get_next_occurrence());
        check("state: monthly count after mark", 1, monthly.get_complete_count());
    }

    // ------------------------------------------------------------------
    // Count end
    // ------------------------------------------------------------------

    private static void count_end_cases() {
        // Checks: count 3 stays active for the first three occurrences and
        //         flips inactive when a fourth would be scheduled.
        // Input: daily task, end count 3, now 2027-01-01 00:00, mark_done 3x.
        // Output: scheduled_count 1,2,3,4 and active true,true,true,false.
        Task three = Task.create("three", null, null, START, null, 1, Frequency.day,
                null, null, End.count(3), NOW);
        check("count end: initial scheduled", 1, three.get_scheduled_count());
        check("count end: initial active", true, three.is_active());
        three.mark_done();
        check("count end: scheduled after 1", 2, three.get_scheduled_count());
        check("count end: active after 1", true, three.is_active());
        three.mark_done();
        check("count end: scheduled after 2", 3, three.get_scheduled_count());
        check("count end: active after 2", true, three.is_active());
        three.mark_done();
        check("count end: scheduled after 3", 4, three.get_scheduled_count());
        check("count end: inactive after 3", false, three.is_active());

        // Checks: count 1 flips inactive on the first advance.
        // Input: daily task, end count 1, mark_done once.
        // Output: scheduled_count 2, inactive.
        Task one = Task.create("one", null, null, START, null, 1, Frequency.day,
                null, null, End.count(1), NOW);
        check("count end: one initial scheduled", 1, one.get_scheduled_count());
        check("count end: one initial active", true, one.is_active());
        one.mark_done();
        check("count end: one scheduled after mark", 2, one.get_scheduled_count());
        check("count end: one inactive after mark", false, one.is_active());

        // Checks: creating from a past start counts the skipped occurrences,
        //         and deactivates when the count is already exceeded.
        // Input: daily start 2027-01-01 09:00, now 2027-01-05 12:00, count 3.
        // Output: scheduled_count 5 (Jan 5 is the fifth), inactive.
        Task late = Task.create("late", null, null, START, null, 1, Frequency.day,
                null, null, End.count(3), at(2027, 1, 5, 12, 0));
        check("count end: catch up scheduled", 5, late.get_scheduled_count());
        check("count end: catch up inactive", false, late.is_active());

        // Checks: an end date never flips is_active.
        // Input: daily task, end date 2027-01-02 09:00, mark_done once.
        // Output: scheduled_count 2, still active.
        Task dated = Task.create("dated", null, null, START, null, 1,
                Frequency.day, null, null,
                End.date(at(2027, 1, 2, 9, 0)), NOW);
        check("count end: date initial active", true, dated.is_active());
        dated.mark_done();
        check("count end: date after mark scheduled", 2, dated.get_scheduled_count());
        check("count end: date after mark active", true, dated.is_active());

        // Checks: no end keeps the task active forever.
        // Input: daily task with no end, mark_done once.
        // Output: scheduled_count 2, still active.
        Task open = Task.create("open", null, null, START, null, 1,
                Frequency.day, null, null, null, NOW);
        open.mark_done();
        check("count end: open scheduled after mark", 2, open.get_scheduled_count());
        check("count end: open active after mark", true, open.is_active());

        // Checks: an inactive task and its counter survive a JSON round trip.
        // Input: count 1 task after one mark_done.
        // Output: inactive, scheduled_count 2.
        List<Task> back = TaskJson.from_str(TaskJson.to_str(Collections.singletonList(one)));
        check("count end: inactive survives json", false, back.get(0).is_active());
        check("count end: counter survives json", 2, back.get(0).get_scheduled_count());
    }

    // ------------------------------------------------------------------
    // Date end
    // ------------------------------------------------------------------

    private static void date_end_cases() {
        // Checks: an occurrence exactly on the end date is still active, and
        //         the task deactivates when the next one goes past it.
        // Input: daily task, end date 2027-01-03 09:00, now 2027-01-01 00:00,
        //        mark_done 3x.
        // Output: next Jan 1, Jan 2, Jan 3 (active), Jan 4 (inactive).
        Task bounded = Task.create("bounded", null, null, START, null, 1,
                Frequency.day, null, null,
                End.date(at(2027, 1, 3, 9, 0)), NOW);
        check("date end: initial active", true, bounded.is_active());
        bounded.mark_done();
        check("date end: active before last", true, bounded.is_active());
        bounded.mark_done();
        check("date end: active on end date", true, bounded.is_active());
        check("date end: next is end date", at(2027, 1, 3, 9, 0),
                bounded.get_next_occurrence());
        bounded.mark_done();
        check("date end: inactive past end date", false, bounded.is_active());
        check("date end: next past end date", at(2027, 1, 4, 9, 0),
                bounded.get_next_occurrence());

        // Checks: a start after the end date deactivates at creation.
        // Input: start 2027-01-05 09:00, end date 2027-01-03 09:00.
        // Output: inactive with one occurrence scheduled.
        Task after = Task.create("after", null, null, at(2027, 1, 5, 9, 0), null, 1,
                Frequency.day, null, null,
                End.date(at(2027, 1, 3, 9, 0)), NOW);
        check("date end: start after date scheduled", 1, after.get_scheduled_count());
        check("date end: start after date inactive", false, after.is_active());

        // Checks: catching up from a past start can push the next occurrence
        //         past the end date, which deactivates the task.
        // Input: daily start 2027-01-01 09:00, now 2027-01-05 12:00,
        //        end date 2027-01-03 09:00.
        // Output: scheduled_count 5, inactive, next 2027-01-05 09:00.
        Task caught = Task.create("caught", null, null, START, null, 1,
                Frequency.day, null, null,
                End.date(at(2027, 1, 3, 9, 0)), at(2027, 1, 5, 12, 0));
        check("date end: catch up scheduled", 5, caught.get_scheduled_count());
        check("date end: catch up inactive", false, caught.is_active());
        check("date end: catch up next", at(2027, 1, 5, 9, 0),
                caught.get_next_occurrence());

        // Checks: a date-ended inactive task survives a JSON round trip.
        // Input: the task whose start is after its end date.
        // Output: inactive with one occurrence scheduled.
        List<Task> back = TaskJson.from_str(TaskJson.to_str(Collections.singletonList(after)));
        check("date end: inactive survives json", false, back.get(0).is_active());
        check("date end: counter survives json", 1, back.get(0).get_scheduled_count());
    }

    // ------------------------------------------------------------------
    // Validation
    // ------------------------------------------------------------------

    private static void validation_cases() {
        // Checks: interval 0 is rejected.
        expect_error(
                "validation: interval 0",
                () -> Task.create("x", null, null, START, null, 0, Frequency.day,
                        null, null, null, NOW),
                "interval must be > 0");

        // Checks: a weekly task without weekdays is rejected.
        expect_error(
                "validation: weekly without weekdays",
                () -> Task.create("x", null, null, START, null, 1, Frequency.week,
                        null, null, null, NOW),
                "Weekdays required for weekly tasks");

        // Checks: a monthly task without a monthly mode is rejected.
        expect_error(
                "validation: monthly without mode",
                () -> Task.create("x", null, null, START, null, 1, Frequency.month,
                        null, null, null, NOW),
                "Monthly mode required for monthly tasks");

        // Checks: weekdays on a non-weekly task are rejected.
        expect_error(
                "validation: weekdays on daily",
                () -> Task.create("x", null, null, START, null, 1, Frequency.day,
                        Collections.singletonList(DayOfWeek.MONDAY), null, null, NOW),
                "Weekdays only valid for weekly tasks");

        // Checks: a monthly mode on a non-monthly task is rejected.
        expect_error(
                "validation: mode on yearly",
                () -> Task.create("x", null, null, START, null, 1, Frequency.year,
                        null, MonthlyMode.week(Week.first), null, NOW),
                "Monthly mode only valid for monthly tasks");

        // Checks: an empty weekday list is rejected.
        expect_error(
                "validation: empty weekdays",
                () -> Task.create("x", null, null, START, null, 1, Frequency.week,
                        new ArrayList<DayOfWeek>(), null, null, NOW),
                "Weekdays cannot be empty for weekly tasks");
    }

    // ------------------------------------------------------------------
    // JSON
    // ------------------------------------------------------------------


    // ------------------------------------------------------------------
    // Widget logic
    // ------------------------------------------------------------------

    private static void widget_cases() {
        ZonedDateTime now = at(2027, 1, 1, 10, 30);
        long now_ms = now.toInstant().toEpochMilli();

        // No tasks: next update is next hour boundary.
        expect_long("widget: next hour when no tasks",
                WidgetLogic.next_update_at(Collections.<Task>emptyList(), now),
                at(2027, 1, 1, 11, 0).toInstant().toEpochMilli());
        expect_long("widget: next hour helper",
                WidgetLogic.next_hour(now_ms),
                at(2027, 1, 1, 11, 0).toInstant().toEpochMilli());

        // Earliest future due task wins.
        Task later = Task.create("later", null, null, at(2027, 1, 1, 12, 0), null, 1,
                Frequency.day, null, null, null, at(2027, 1, 1, 0, 0));
        Task soon = Task.create("soon", null, null, at(2027, 1, 1, 10, 45), null, 1,
                Frequency.day, null, null, null, at(2027, 1, 1, 0, 0));
        expect_long("widget: picks earliest future due",
                WidgetLogic.next_update_at(Arrays.asList(later, soon), now),
                at(2027, 1, 1, 10, 45).toInstant().toEpochMilli());

        // Due-now task has next_occurrence in the past; fall back to next hour.
        Task due_now = Task.create("due", null, null, at(2027, 1, 1, 9, 0), null, 1,
                Frequency.day, null, null, null, at(2027, 1, 1, 0, 0));
        expect_long("widget: due now falls back to next hour",
                WidgetLogic.next_update_at(Collections.singletonList(due_now), now),
                at(2027, 1, 1, 11, 0).toInstant().toEpochMilli());

        // Inactive task ignored.
        Task inactive = Task.create("inactive", null, Boolean.FALSE, at(2027, 1, 1, 10, 45), null, 1,
                Frequency.day, null, null, null, at(2027, 1, 1, 0, 0));
        expect_long("widget: inactive ignored",
                WidgetLogic.next_update_at(Collections.singletonList(inactive), now),
                at(2027, 1, 1, 11, 0).toInstant().toEpochMilli());

        // Due count matches homepage logic (catch_up + is_due).
        Task due = Task.create("due", null, null, at(2027, 1, 1, 9, 0), null, 1,
                Frequency.day, null, null, null, at(2027, 1, 1, 0, 0));
        Task future = Task.create("future", null, null, at(2027, 1, 1, 12, 0), null, 1,
                Frequency.day, null, null, null, at(2027, 1, 1, 0, 0));
        Task off = Task.create("off", null, Boolean.FALSE, at(2027, 1, 1, 9, 0), null, 1,
                Frequency.day, null, null, null, at(2027, 1, 1, 0, 0));
        expect_int("widget: count due tasks",
                WidgetLogic.count_pending_tasks(Arrays.asList(due, future, off), now),
                1);

        // Reschedule rule: keep only when existing is future and not later than desired.
        expect_true("widget: keep earlier existing", WidgetLogic.should_keep_existing(1000, 1500, 2000));
        expect_true("widget: keep equal existing", WidgetLogic.should_keep_existing(1000, 2000, 2000));
        expect_false("widget: replace when desired earlier", WidgetLogic.should_keep_existing(1000, 3000, 2000));
        expect_false("widget: replace when missing", WidgetLogic.should_keep_existing(1000, 0, 2000));
        expect_false("widget: replace when expired", WidgetLogic.should_keep_existing(3000, 2000, 4000));
        expect_long("widget: normalize desired in past", WidgetLogic.normalize_desired(now_ms, now_ms - 1), at(2027, 1, 1, 11, 0).toInstant().toEpochMilli());
        expect_long("widget: normalize desired future", WidgetLogic.normalize_desired(now_ms, now_ms + 5000), now_ms + 5000);
    }
    private static void json_cases() {
        // Checks: a monthly week task with an end count survives a JSON round trip.
        // Input: last Friday monthly task, complete_count 2, end count 5.
        // Output: all fields and the re-serialized string match.
        Task task = Task.create("backup", "desc", null, at(2027, 1, 29, 9, 0), 2, 1,
                Frequency.month, null,
                MonthlyMode.week(Week.last), End.count(5),
                at(2027, 1, 29, 0, 0));
        List<Task> back = TaskJson.from_str(TaskJson.to_str(Collections.singletonList(task)));
        check("json: size", 1, back.size());
        check("json: name", "backup", back.get(0).get_name());
        check("json: complete_count", 2, back.get(0).get_complete_count());
        check("json: scheduled_count", 1, back.get(0).get_scheduled_count());
        check("json: next_occurrence", task.get_next_occurrence(),
                back.get(0).get_next_occurrence());
        check("json: expiry", task.get_expiry(), back.get(0).get_expiry());
        check("json: stable reserialize", TaskJson.to_str(Collections.singletonList(task)),
                TaskJson.to_str(back));

        // Checks: weekly weekdays survive a round trip in sorted order.
        // Input: weekly task, interval 2, weekdays [MON, WED], no end.
        // Output: the re-serialized string matches.
        Task weekly = Task.create("weekly", null, null, at(2027, 1, 4, 9, 0), null, 2,
                Frequency.week,
                Arrays.asList(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY),
                null, null, at(2027, 1, 4, 0, 0));
        List<Task> reloaded = TaskJson.from_str(TaskJson.to_str(Collections.singletonList(weekly)));
        check("json: weekly stable reserialize", TaskJson.to_str(Collections.singletonList(weekly)),
                TaskJson.to_str(reloaded));
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static void schedule(String name, Task task, int limit, ZonedDateTime end,
            ZonedDateTime... expected) {
        List<ZonedDateTime> actual = occurrences(task, limit, end);
        List<ZonedDateTime> want = Arrays.asList(expected);

        if (want.equals(actual)) {
            passed++;
            System.out.println("ok   " + name + " (" + actual.size() + ")");
        } else {
            failed++;
            System.out.println("FAIL " + name);
            System.out.println("  expected: " + format(want));
            System.out.println("  actual:   " + format(actual));
        }

        check(name + " not done", false, task.is_done());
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

    private static void expect_error(String name, Runnable action, String message) {
        try {
            action.run();
            failed++;
            System.out.println("FAIL " + name + ": no exception");
        } catch (IllegalArgumentException e) {
            check(name, message, e.getMessage());
        }
    }

    private static void expect_true(String name, boolean actual) {
        if (actual) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
            System.out.println("  expected: true");
            System.out.println("  actual:   false");
        }
    }

    private static void expect_false(String name, boolean actual) {
        expect_true(name, !actual);
    }

    private static void expect_long(String name, long actual, long expected) {
        if (actual == expected) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
            System.out.println("  expected: " + expected);
            System.out.println("  actual:   " + actual);
        }
    }

    private static void expect_int(String name, int actual, int expected) {
        if (actual == expected) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
            System.out.println("  expected: " + expected);
            System.out.println("  actual:   " + actual);
        }
    }

    private static void check(String name, Object expected, Object actual) {
        if (Objects.equals(expected, actual)) {
            passed++;
            System.out.println("ok   " + name);
        } else {
            failed++;
            System.out.println("FAIL " + name);
            System.out.println("  expected: " + expected);
            System.out.println("  actual:   " + actual);
        }
    }

    private static ZonedDateTime at(int year, int month, int day, int hour, int minute) {
        return LocalDateTime.of(year, month, day, hour, minute).atZone(ZONE);
    }

    private static List<String> format(List<ZonedDateTime> values) {
        List<String> out = new ArrayList<>();
        for (ZonedDateTime value : values) {
            out.add(SHOW.format(value));
        }
        return out;
    }
}
