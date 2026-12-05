package com.hellmakima.late;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Combined JSON backup for tasks and todos. */
public final class BackupJson {

    public static final class Backup {
        public final List<Task> tasks;
        public final List<Todo> todos;

        public Backup(List<Task> tasks, List<Todo> todos) {
            this.tasks = tasks;
            this.todos = todos;
        }
    }

    private BackupJson() {
    }

    public static String to_str(List<Task> tasks, List<Todo> todos) {
        try {
            JSONObject root = new JSONObject();
            JSONArray task_array = new JSONArray();
            for (Task task : tasks) {
                task_array.put(TaskJson.to_json(task));
            }
            JSONArray todo_array = new JSONArray();
            for (Todo todo : todos) {
                todo_array.put(TodoJson.to_json(todo));
            }
            root.put("tasks", task_array);
            root.put("todos", todo_array);
            return root.toString(2);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    public static Backup from_str(String data) {
        try {
            String trimmed = data == null ? "" : data.trim();
            if (trimmed.isEmpty()) {
                return new Backup(new ArrayList<Task>(), new ArrayList<Todo>());
            }
            if (trimmed.startsWith("[")) {
                // Old format: bare task array.
                return new Backup(TaskJson.from_str(trimmed), null);
            }
            JSONObject root = new JSONObject(trimmed);
            List<Task> tasks = null;
            List<Todo> todos = null;
            if (root.has("tasks") && !root.isNull("tasks")) {
                tasks = new ArrayList<>();
                JSONArray task_array = root.getJSONArray("tasks");
                for (int i = 0; i < task_array.length(); i++) {
                    tasks.add(TaskJson.from_json(task_array.getJSONObject(i)));
                }
            }
            if (root.has("todos") && !root.isNull("todos")) {
                todos = new ArrayList<>();
                JSONArray todo_array = root.getJSONArray("todos");
                for (int i = 0; i < todo_array.length(); i++) {
                    todos.add(TodoJson.from_json(todo_array.getJSONObject(i)));
                }
            }
            if (tasks == null) {
                tasks = new ArrayList<Task>();
            }
            return new Backup(tasks, todos);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }
}
