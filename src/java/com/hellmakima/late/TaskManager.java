package com.hellmakima.late;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * In-memory task state. Port of the logic that used to live in the Rust
 * `lib.rs` JNI bridge.
 *
 * The Rust version needed a Mutex because JNI calls could arrive from any
 * thread. Here the state is plain Java and is only touched from the UI thread.
 */
public final class TaskManager {

    private static final String[] NAMES = { "Buy milk", "Call mom" };

    private final List<Task> tasks = new ArrayList<>();

    /** Rebuilds the starter tasks. `mask` has one bit per task: set means done. */
    public void init(int mask) {
        ZonedDateTime now = ZonedDateTime.now();
        tasks.clear();
        for (int i = 0; i < NAMES.length; i++) {
            int count = (mask & (1 << i)) != 0 ? 1 : 0;
            tasks.add(Task.create(
                    NAMES[i],
                    null,
                    null,
                    now,
                    count,
                    1,
                    Frequency.day,
                    null,
                    null,
                    null));
        }
    }

    public List<Task> get_tasks() {
        return new ArrayList<>(tasks);
    }

    public void replace_tasks(List<Task> new_tasks) {
        tasks.clear();
        tasks.addAll(new_tasks);
    }

    public void catch_up(ZonedDateTime now) {
        for (Task task : tasks) {
            task.catch_up(now);
        }
    }

    public String task_name(int i) {
        if (i < 0 || i >= tasks.size()) {
            return "";
        }
        return tasks.get(i).get_name();
    }

    public boolean is_done(int i) {
        return i >= 0 && i < tasks.size() && tasks.get(i).is_done();
    }

    public void toggle(int i) {
        if (i >= 0 && i < tasks.size()) {
            tasks.get(i).mark_done();
        }
    }

    public void skip(int i) {
        if (i >= 0 && i < tasks.size()) {
            tasks.get(i).advance_schedule();
        }
    }

    /** One done bit per task, for the SharedPreferences mask. */
    public int dump() {
        int out = 0;
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).is_done()) {
                out |= 1 << i;
            }
        }
        return out;
    }
}
