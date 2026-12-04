package com.hellmakima.late;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** JSON persistence for plain todos. */
public final class TodoJson {

    private TodoJson() {
    }

    public static String to_str(List<Todo> todos) {
        try {
            JSONArray array = new JSONArray();
            for (Todo todo : todos) {
                JSONObject json = new JSONObject();
                json.put("text", todo.text);
                json.put("done", todo.done);
                json.put("created_at", todo.created_at);
                json.put("planned_date", todo.planned_date == null
                        ? JSONObject.NULL
                        : todo.planned_date.toString());
                array.put(json);
            }
            return array.toString(2);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    public static List<Todo> from_str(String data) {
        try {
            JSONArray array = new JSONArray(data);
            List<Todo> todos = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject json = array.getJSONObject(i);
                Todo todo = new Todo(json.getString("text"), json.getLong("created_at"));
                todo.done = json.optBoolean("done", false);
                if (!json.isNull("planned_date")) {
                    todo.planned_date = LocalDate.parse(json.getString("planned_date"));
                }
                todos.add(todo);
            }
            return todos;
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }
}
