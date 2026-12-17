package com.hellmakima.late;

import java.time.ZonedDateTime;
import java.util.List;

/** Pure widget scheduling/count logic. No Android types, so host tests can cover it. */
public final class WidgetLogic {

    static final long HOUR_MS = 60L * 60L * 1000L;

    private WidgetLogic() {
    }

    static long next_hour(long now_ms) {
        return now_ms - (now_ms % HOUR_MS) + HOUR_MS;
    }

    /** Next update time: earliest future task due time, else next hour. */
    static long next_update_at(List<Task> tasks, ZonedDateTime now) {
        long now_ms = now.toInstant().toEpochMilli();
        long best = Long.MAX_VALUE;

        if (tasks != null) {
            TaskManager tm = new TaskManager();
            tm.replace_tasks(tasks);
            tm.catch_up(now);

            for (Task t : tm.get_tasks()) {
                if (t == null || !t.is_active() || t.get_next_occurrence() == null) {
                    continue;
                }
                long at = t.get_next_occurrence().toInstant().toEpochMilli();
                if (at > now_ms && at < best) {
                    best = at;
                }
            }
        }

        if (best != Long.MAX_VALUE) {
            return best;
        }
        return next_hour(now_ms);
    }

    /** Count of tasks shown as due on the homepage. */
    static int count_pending_tasks(List<Task> tasks, ZonedDateTime now) {
        if (tasks == null) {
            return 0;
        }
        TaskManager tm = new TaskManager();
        tm.replace_tasks(tasks);
        tm.catch_up(now);

        int count = 0;
        for (Task t : tm.get_tasks()) {
            if (t.is_due(now)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Keep existing alarm only when it is still in the future and not later than desired.
     * Otherwise caller should replace it with desired (or next hour if desired is not future).
     */
    static boolean should_keep_existing(long now_ms, long scheduled_ms, long desired_ms) {
        return scheduled_ms > now_ms && scheduled_ms <= desired_ms;
    }

    static long normalize_desired(long now_ms, long desired_ms) {
        if (desired_ms > now_ms) {
            return desired_ms;
        }
        return next_hour(now_ms);
    }
}
