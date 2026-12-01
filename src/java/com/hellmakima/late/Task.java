package com.hellmakima.late;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.ThreadLocalRandom;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A recurring task. Mirrors the original Rust `task.rs` module:
 * the same fields, the same validation rules and the same schedule math,
 * but using java.time instead of chrono and org.json instead of serde.
 */
public class Task {

    public enum Frequency {
        day,
        week,
        month,
        year
    }

    /** Position of a weekday inside a month. `last` is -1 so it never shifts forward. */
    public enum Week {
        first(1),
        second(2),
        third(3),
        fourth(4),
        last(-1);

        private final int value;

        Week(int value) {
            this.value = value;
        }
    }

    /** Either a fixed date or a week-of-month, depending on `kind`. */
    public static final class MonthlyMode {
        public enum Kind {
            date,
            week
        }

        private final Kind kind;
        private final ZonedDateTime date;
        private final Week week;

        private MonthlyMode(Kind kind, ZonedDateTime date, Week week) {
            this.kind = kind;
            this.date = date;
            this.week = week;
        }

        public static MonthlyMode date(ZonedDateTime value) {
            return new MonthlyMode(Kind.date, value, null);
        }

        public static MonthlyMode week(Week value) {
            return new MonthlyMode(Kind.week, null, value);
        }
    }

    /** When a task stops repeating: after a count of completions, or on a date. */
    public static final class End {
        public enum Kind {
            count,
            date
        }

        private final Kind kind;
        private final int count;
        private final ZonedDateTime date;

        private End(Kind kind, int count, ZonedDateTime date) {
            this.kind = kind;
            this.count = count;
            this.date = date;
        }

        public static End count(int value) {
            return new End(Kind.count, value, null);
        }

        public static End date(ZonedDateTime info) {
            return new End(Kind.date, 0, info);
        }
    }

    private int id;
    private String name;
    private String desc;
    private boolean is_active;
    private ZonedDateTime start;
    private ZonedDateTime next_occurrence;
    private ZonedDateTime expiry;
    private int complete_count;
    private int scheduled_count;
    private int interval;
    private Frequency frequency;
    private List<DayOfWeek> weekdays;
    private MonthlyMode monthly_mode;
    private End end;

    private Task() {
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

    // ------------------------------------------------------------------
    // Schedule logic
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

    private DayOfWeek get_next_weekday(DayOfWeek current) {
        for (DayOfWeek day : weekdays) {
            if (day.getValue() > current.getValue()) {
                return day;
            }
        }
        return weekdays.get(0);
    }

    /** Puts 28/29/30 if the start day is absent in the given month. */
    private ZonedDateTime safe_replace_month(ZonedDateTime from_time, int year, int month) {
        int start_day = start.getDayOfMonth();

        int next_month = month == 12 ? 1 : month + 1;
        int next_year = month == 12 ? year + 1 : year;
        int last_day = LocalDate.of(next_year, next_month, 1).minusDays(1).getDayOfMonth();

        int day = Math.min(start_day, last_day);

        // Keep the original time of day and zone.
        return ZonedDateTime.of(LocalDate.of(year, month, day), from_time.toLocalTime(), from_time.getZone());
    }

    /** Keeps Feb 29 recurrences valid by falling back to Feb 28 on non-leap years. */
    private ZonedDateTime safe_replace_year(ZonedDateTime dt, int year) {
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

    private ZonedDateTime handle_monthly_repeat(ZonedDateTime from_time) {
        if (monthly_mode.kind == MonthlyMode.Kind.date) {
            int year = from_time.getYear();
            int month = from_time.getMonthValue() + interval;
            year += (month - 1) / 12;
            month = (month - 1) % 12 + 1;
            return safe_replace_month(from_time, year, month);
        }

        if (monthly_mode.kind == MonthlyMode.Kind.week) {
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

        throw new IllegalStateException("Monthly tasks always require a monthly_mode");
    }

    /** Calculates the next time this task should run after `from_time`. */
    ZonedDateTime generate_next_time(ZonedDateTime from_time) {
        switch (frequency) {
            case day:
                return from_time.plusDays(interval);

            case week: {
                DayOfWeek current = from_time.getDayOfWeek();
                int next_day = get_next_weekday(current).getValue();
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

            case month:
                return handle_monthly_repeat(from_time);

            case year:
                return safe_replace_year(from_time, from_time.getYear() + interval);

            default:
                throw new IllegalStateException("Unknown frequency: " + frequency);
        }
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    public static String to_str(List<Task> tasks) {
        try {
            JSONArray array = new JSONArray();
            for (Task task : tasks) {
                array.put(task.to_json());
            }
            return array.toString(2);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    public static List<Task> from_str(String data) {
        try {
            JSONArray array = new JSONArray(data);
            List<Task> tasks = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                tasks.add(from_json(array.getJSONObject(i)));
            }
            return tasks;
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    private JSONObject to_json() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("name", name);
        json.put("desc", desc == null ? JSONObject.NULL : desc);
        json.put("is_active", is_active);
        json.put("start", start.toString());
        json.put("next_occurrence", next_occurrence.toString());
        json.put("expiry", expiry.toString());
        json.put("complete_count", complete_count);
        json.put("scheduled_count", scheduled_count);
        json.put("interval", interval);
        json.put("frequency", frequency.name());

        if (weekdays == null) {
            json.put("weekdays", JSONObject.NULL);
        } else {
            JSONArray days = new JSONArray();
            for (DayOfWeek day : weekdays) {
                days.put(day.name());
            }
            json.put("weekdays", days);
        }

        json.put("monthly_mode", monthly_mode == null ? JSONObject.NULL : monthly_mode_to_json());
        json.put("end", end == null ? JSONObject.NULL : end_to_json());
        return json;
    }

    private JSONObject monthly_mode_to_json() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("kind", monthly_mode.kind.name());
        if (monthly_mode.kind == MonthlyMode.Kind.date) {
            json.put("value", monthly_mode.date.toString());
        } else {
            json.put("week", monthly_mode.week.name());
        }
        return json;
    }

    private JSONObject end_to_json() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("kind", end.kind.name());
        if (end.kind == End.Kind.count) {
            json.put("value", end.count);
        } else {
            json.put("info", end.date.toString());
        }
        return json;
    }

    private static Task from_json(JSONObject json) throws JSONException {
        Task task = new Task();
        task.id = json.getInt("id");
        task.name = json.getString("name");
        task.desc = json.isNull("desc") ? null : json.getString("desc");
        task.is_active = json.getBoolean("is_active");
        task.start = ZonedDateTime.parse(json.getString("start"));
        task.next_occurrence = ZonedDateTime.parse(json.getString("next_occurrence"));
        task.expiry = ZonedDateTime.parse(json.getString("expiry"));
        task.complete_count = json.getInt("complete_count");
        task.scheduled_count = json.optInt("scheduled_count", 1);
        task.interval = json.getInt("interval");
        task.frequency = Frequency.valueOf(json.getString("frequency"));

        if (json.isNull("weekdays")) {
            task.weekdays = null;
        } else {
            JSONArray days = json.getJSONArray("weekdays");
            List<DayOfWeek> weekdays = new ArrayList<>();
            for (int i = 0; i < days.length(); i++) {
                weekdays.add(DayOfWeek.valueOf(days.getString(i)));
            }
            task.weekdays = weekdays;
        }

        if (json.isNull("monthly_mode")) {
            task.monthly_mode = null;
        } else {
            JSONObject mode = json.getJSONObject("monthly_mode");
            MonthlyMode.Kind kind = MonthlyMode.Kind.valueOf(mode.getString("kind"));
            if (kind == MonthlyMode.Kind.date) {
                task.monthly_mode = MonthlyMode.date(ZonedDateTime.parse(mode.getString("value")));
            } else {
                task.monthly_mode = MonthlyMode.week(Week.valueOf(mode.getString("week")));
            }
        }

        if (json.isNull("end")) {
            task.end = null;
        } else {
            JSONObject end = json.getJSONObject("end");
            End.Kind kind = End.Kind.valueOf(end.getString("kind"));
            if (kind == End.Kind.count) {
                task.end = End.count(end.getInt("value"));
            } else {
                task.end = End.date(ZonedDateTime.parse(end.getString("info")));
            }
        }

        return task;
    }
}
