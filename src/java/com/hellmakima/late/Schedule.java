package com.hellmakima.late;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Recurrence math for a task rule. Pure functions: no task state, no clock.
 *
 * <p>{@code start} is the task's original start, because monthly and yearly
 * recurrence must clamp against the start day, not the current one.
 */
public final class Schedule {

    private Schedule() {
    }

    /** Calculates the next time after `from_time` for the given recurrence rule. */
    public static ZonedDateTime next(
            ZonedDateTime from_time,
            ZonedDateTime start,
            int interval,
            Frequency frequency,
            List<DayOfWeek> weekdays,
            MonthlyMode monthly_mode) {
        switch (frequency) {
            case day:
                return from_time.plusDays(interval);

            case week:
                return next_week(from_time, interval, weekdays);

            case month:
                return next_month(from_time, start, interval, monthly_mode);

            case year:
                return next_year(from_time, start, interval);

            default:
                throw new IllegalStateException("Unknown frequency: " + frequency);
        }
    }

    private static ZonedDateTime next_week(
            ZonedDateTime from_time, int interval, List<DayOfWeek> weekdays) {
        DayOfWeek current = from_time.getDayOfWeek();
        int next_day = get_next_weekday(weekdays, current).getValue();
        int current_day = current.getValue();

        int delta = (next_day + 7 - current_day) % 7;
        if (delta == 0) {
            delta = 7;
        }
        // A single weekday list never has `current < next` after the wrap,
        // so `>=` is what makes `interval` apply to that case too.
        if (current_day >= next_day) {
            delta += (interval - 1) * 7;
        }
        return from_time.plusDays(delta);
    }

    private static DayOfWeek get_next_weekday(List<DayOfWeek> weekdays, DayOfWeek current) {
        for (DayOfWeek day : weekdays) {
            if (day.getValue() > current.getValue()) {
                return day;
            }
        }
        return weekdays.get(0);
    }

    private static ZonedDateTime next_month(
            ZonedDateTime from_time, ZonedDateTime start, int interval, MonthlyMode monthly_mode) {
        if (monthly_mode == null || monthly_mode.kind == MonthlyMode.Kind.date) {
            int year = from_time.getYear();
            int month = from_time.getMonthValue() + interval;
            year += (month - 1) / 12;
            month = (month - 1) % 12 + 1;
            return safe_replace_month(from_time, start, year, month);
        }

        DayOfWeek day = from_time.getDayOfWeek();
        int total_months = from_time.getMonthValue() + interval;
        int new_year = from_time.getYear() + (total_months - 1) / 12;
        int new_month = (total_months - 1) % 12 + 1;
        Week week = monthly_mode.week;

        if (week == Week.last) {
            // Find the 1st of the following month and step back 1 day to get the
            // last day of `new_month`.
            int next_month = new_month == 12 ? 1 : new_month + 1;
            int next_year = new_month == 12 ? new_year + 1 : new_year;
            LocalDate last_day = LocalDate.of(next_year, next_month, 1).minusDays(1);

            // Days to step back to hit `day`.
            long days_back = (last_day.getDayOfWeek().getValue() - day.getValue() + 7) % 7;

            LocalDate target_date = last_day.minusDays(days_back);
            return ZonedDateTime.of(target_date, from_time.toLocalTime(), from_time.getZone());
        }

        // Set day to 1 first, so a Feb 29 `from_time` does not make withYear
        // throw on a non-leap target year.
        ZonedDateTime new_time = from_time
                .withDayOfMonth(1)
                .withYear(new_year)
                .withMonth(new_month);

        // Align to the first occurrence of `day` in the month.
        long days_to_add = (day.getValue() - new_time.getDayOfWeek().getValue() + 7) % 7;
        new_time = new_time.plusDays(days_to_add);

        long week_offset = week.value - 1;
        return new_time.plusDays(week_offset * 7);
    }

    /** Puts 28/29/30 if the start day is absent in the given month. */
    private static ZonedDateTime safe_replace_month(
            ZonedDateTime from_time, ZonedDateTime start, int year, int month) {
        int start_day = start.getDayOfMonth();

        int next_month = month == 12 ? 1 : month + 1;
        int next_year = month == 12 ? year + 1 : year;
        int last_day = LocalDate.of(next_year, next_month, 1).minusDays(1).getDayOfMonth();

        int day = Math.min(start_day, last_day);

        // Keep the original time of day and zone.
        return ZonedDateTime.of(
                LocalDate.of(year, month, day), from_time.toLocalTime(), from_time.getZone());
    }

    private static ZonedDateTime next_year(
            ZonedDateTime from_time, ZonedDateTime start, int interval) {
        return safe_replace_year(from_time, start, from_time.getYear() + interval);
    }

    /** Keeps Feb 29 recurrences valid by falling back to Feb 28 on non-leap years. */
    private static ZonedDateTime safe_replace_year(
            ZonedDateTime dt, ZonedDateTime start, int year) {
        // Use the start day, not the current one, otherwise the first Feb 28
        // clamp would keep the recurrence on the 28th forever.
        int day = start.getDayOfMonth();
        if (dt.getMonthValue() == 2 && day == 29 && !is_leap_year(year)) {
            day = 28;
        }

        // Set day to 1 before changing the year, otherwise Feb 29 to a non-leap year
        // would make withYear throw before withDayOfMonth(28) could run.
        return dt.withDayOfMonth(1).withYear(year).withDayOfMonth(day);
    }

    private static boolean is_leap_year(int year) {
        return year % 400 == 0 || (year % 4 == 0 && year % 100 != 0);
    }
}
