package com.hellmakima.late;

import java.time.DayOfWeek;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The on-disk task format: the same JSON the CLI reads and writes.
 *
 * <p>Lives beside {@link Task} and reads its package-private fields, so the
 * model stays free of persistence code. The package is the module.
 */
public final class TaskJson {

    private TaskJson() {
    }

    /** Serializes a task list as pretty-printed JSON. */
    public static String to_str(List<Task> tasks) {
        try {
            JSONArray array = new JSONArray();
            for (Task task : tasks) {
                array.put(to_json(task));
            }
            return array.toString(2);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    /** Parses the JSON produced by {@link #to_str}. */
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

    static JSONObject to_json(Task task) throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", task.id);
        json.put("name", task.name);
        json.put("desc", task.desc == null ? JSONObject.NULL : task.desc);
        json.put("is_active", task.is_active);
        json.put("start", task.start.toString());
        json.put("next_occurrence", task.next_occurrence.toString());
        json.put("expiry", task.expiry.toString());
        json.put("complete_count", task.complete_count);
        json.put("scheduled_count", task.scheduled_count);
        json.put("interval", task.interval);
        json.put("frequency", task.frequency.name());

        if (task.weekdays == null) {
            json.put("weekdays", JSONObject.NULL);
        } else {
            JSONArray days = new JSONArray();
            for (DayOfWeek day : task.weekdays) {
                days.put(day.name());
            }
            json.put("weekdays", days);
        }

        json.put("monthly_mode", task.monthly_mode == null
                ? JSONObject.NULL
                : monthly_mode_to_json(task.monthly_mode));
        json.put("end", task.end == null ? JSONObject.NULL : end_to_json(task.end));
        return json;
    }

    private static JSONObject monthly_mode_to_json(MonthlyMode mode) throws JSONException {
        JSONObject json = new JSONObject();
        json.put("kind", mode.kind.name());
        if (mode.kind == MonthlyMode.Kind.date) {
            json.put("value", mode.date.toString());
        } else {
            json.put("week", mode.week.name());
        }
        return json;
    }

    private static JSONObject end_to_json(End end) throws JSONException {
        JSONObject json = new JSONObject();
        json.put("kind", end.kind.name());
        if (end.kind == End.Kind.count) {
            json.put("value", end.count);
        } else {
            json.put("info", end.date.toString());
        }
        return json;
    }

    static Task from_json(JSONObject json) throws JSONException {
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

        task.validate();
        return task;
    }
}
