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
                array.put(to_json(todo));
            }
            return array.toString(2);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    public static JSONObject to_json(Todo todo) throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", todo.id);
        json.put("text", todo.text);
        json.put("done", todo.done);
        json.put("created_at", todo.created_at);
        json.put("planned_date", todo.planned_date == null
                ? JSONObject.NULL
                : todo.planned_date.toString());
        return json;
    }

    public static List<Todo> from_str(String data) {
        try {
            JSONArray array = new JSONArray(data);
            List<Todo> todos = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                todos.add(from_json(array.getJSONObject(i)));
            }
            return todos;
        } catch (JSONException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }
    }

    public static Todo from_json(JSONObject json) throws JSONException {
        Todo todo = new Todo(json.getString("text"), json.getLong("created_at"));
        if (json.has("id")) {
            todo.id = json.getInt("id");
        }
        todo.done = json.optBoolean("done", false);
        if (json.has("planned_date") && !json.isNull("planned_date")) {
            todo.planned_date = LocalDate.parse(json.getString("planned_date"));
        }
        return todo;
    }
}
