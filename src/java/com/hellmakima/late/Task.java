package com.hellmakima.late;

import java.time.DayOfWeek;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A recurring task: the model and its state transitions.
 *
 * <p>Fields are package-private so {@link TaskJson} can persist them; the
 * package is the module. Schedule math lives in {@link Schedule}.
 */
public class Task {

    int id;
    String name;
    String desc;
    boolean is_active;
    ZonedDateTime start;
    ZonedDateTime next_occurrence;
    ZonedDateTime expiry;
    int complete_count;
    int scheduled_count;
    int interval;
    Frequency frequency;
    List<DayOfWeek> weekdays;
    MonthlyMode monthly_mode;
    End end;

    Task() {
    }

    // ------------------------------------------------------------------
    // Accessors
    // ------------------------------------------------------------------

    public String get_name() {
        return name;
    }

    public boolean is_done() {
        return complete_count > 0;
    }

    public int get_complete_count() {
        return complete_count;
    }

    /** How many occurrences have been scheduled since `start`, including the first. */
    public int get_scheduled_count() {
        return scheduled_count;
    }

    public boolean is_active() {
        return is_active;
    }

    public ZonedDateTime get_next_occurrence() {
        return next_occurrence;
    }

    public ZonedDateTime get_expiry() {
        return expiry;
    }

    // ------------------------------------------------------------------
    // Construction
    // ------------------------------------------------------------------

    /**
     * Creates a new task and computes its first occurrences.
     *
     * @throws IllegalArgumentException when the arguments do not describe a valid schedule
     */
    public static Task create(
            String name,
            String desc,
            Boolean is_active,
            ZonedDateTime start,
            Integer complete_count,
            int interval,
            Frequency frequency,
            List<DayOfWeek> weekdays,
            MonthlyMode monthly_mode,
            End end) {
        return create(
                name,
                desc,
                is_active,
                start,
                complete_count,
                interval,
                frequency,
                weekdays,
                monthly_mode,
                end,
                ZonedDateTime.now());
    }

    /** Same as {@link #create} but with an injected clock, so tests are deterministic. */
    static Task create(
            String name,
            String desc,
            Boolean is_active,
            ZonedDateTime start,
            Integer complete_count,
            int interval,
            Frequency frequency,
            List<DayOfWeek> weekdays,
            MonthlyMode monthly_mode,
            End end,
            ZonedDateTime now) {
        // Validation
        if (interval == 0) {
            throw new IllegalArgumentException("interval must be > 0");
        }
        if (frequency == Frequency.week && weekdays == null) {
            throw new IllegalArgumentException("Weekdays required for weekly tasks");
        }
        if (frequency == Frequency.month && monthly_mode == null) {
            throw new IllegalArgumentException("Monthly mode required for monthly tasks");
        }
        if (weekdays != null && frequency != Frequency.week) {
            throw new IllegalArgumentException("Weekdays only valid for weekly tasks");
        }
        if (monthly_mode != null && frequency != Frequency.month) {
            throw new IllegalArgumentException("Monthly mode only valid for monthly tasks");
        }
        if (weekdays != null && weekdays.isEmpty()) {
            throw new IllegalArgumentException("Weekdays cannot be empty for weekly tasks");
        }

        // Initialization
        List<DayOfWeek> sorted_weekdays = null;
        if (weekdays != null) {
            // TreeSet sorts by DayOfWeek natural order (Monday first) and removes duplicates.
            sorted_weekdays = new ArrayList<>(new TreeSet<>(weekdays));
        }

        Task task = new Task();
        task.id = ThreadLocalRandom.current().nextInt(100000);
        task.name = name;
        task.desc = desc;
        task.is_active = is_active == null ? true : is_active;
        task.start = start;
        task.next_occurrence = now;
        task.expiry = now;
        task.complete_count = complete_count == null ? 0 : complete_count;
        task.interval = interval;
        task.frequency = frequency;
        task.weekdays = sorted_weekdays;
        task.monthly_mode = monthly_mode;
        task.end = end;

        task.next_occurrence = start;
        task.expiry = task.generate_next_time(start);
        task.scheduled_count = 1;
        while (task.expiry.isBefore(now)) {
            task.next_occurrence = task.expiry;
            task.expiry = task.generate_next_time(task.next_occurrence);
            task.scheduled_count += 1;
        }
        task.update_active();

        return task;
    }

    void validate() {
        if (interval == 0) {
            throw new IllegalArgumentException("interval must be > 0");
        }
        if (frequency == Frequency.week && weekdays == null) {
            throw new IllegalArgumentException("Weekdays required for weekly tasks");
        }
        if (frequency == Frequency.month && monthly_mode == null) {
            throw new IllegalArgumentException("Monthly mode required for monthly tasks");
        }
        if (weekdays != null && frequency != Frequency.week) {
            throw new IllegalArgumentException("Weekdays only valid for weekly tasks");
        }
        if (monthly_mode != null && frequency != Frequency.month) {
            throw new IllegalArgumentException("Monthly mode only valid for monthly tasks");
        }
        if (weekdays != null && weekdays.isEmpty()) {
            throw new IllegalArgumentException("Weekdays cannot be empty for weekly tasks");
        }
    }

    // ------------------------------------------------------------------
    // State transitions
    // ------------------------------------------------------------------

    public void advance_schedule() {
        next_occurrence = generate_next_time(next_occurrence);
        expiry = generate_next_time(next_occurrence);
        scheduled_count += 1;
        update_active();
    }

    /** A count end limits occurrences, a date end stops once the next one is past it. */
    private void update_active() {
        if (end == null) {
            return;
        }
        if (end.kind == End.Kind.count && scheduled_count > end.count) {
            is_active = false;
        }
        if (end.kind == End.Kind.date && next_occurrence.isAfter(end.date)) {
            is_active = false;
        }
    }

    public void mark_done() {
        advance_schedule();
        complete_count += 1;
    }

    /** True when the task is in its due window. */
    public boolean is_due(ZonedDateTime now) {
        return is_active && next_occurrence.isBefore(now) && now.isBefore(expiry);
    }

    /** True when the task is due and late (past 24h or on a different calendar day). */
    public boolean is_late(ZonedDateTime now) {
        return is_due(now)
                && (now.isAfter(next_occurrence.plusDays(1))
                    || !now.toLocalDate().equals(next_occurrence.toLocalDate()));
    }

    /** Skip expired windows without counting them as done. */
    public void catch_up(ZonedDateTime now) {
        while (is_active && !now.isBefore(expiry)) {
            advance_schedule();
        }
    }

    /** Advances occurrences from `next_occurrence` until finding the first future time. */
    public ZonedDateTime get_valid_next_time() {
        return get_valid_next_time(ZonedDateTime.now());
    }

    ZonedDateTime get_valid_next_time(ZonedDateTime now) {
        ZonedDateTime next = next_occurrence;

        while (!next.isAfter(now)) {
            next = generate_next_time(next);
        }

        return next;
    }

    /** Calculates the next time this task should run after `from_time`. */
    ZonedDateTime generate_next_time(ZonedDateTime from_time) {
        return Schedule.next(from_time, start, interval, frequency, weekdays, monthly_mode);
    }
}
