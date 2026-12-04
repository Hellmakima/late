package com.hellmakima.late;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * File persistence for tasks. Port of the original Rust `utils.rs`.
 *
 * Rust hardcoded "Tasks.json" in the working directory. On Android the caller
 * passes `getFilesDir()` instead, so the location is explicit.
 */
public final class Storage {

    private Storage() {
    }

    public static List<Task> load_tasks(File file) {
        try {
            String contents = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            return TaskJson.from_str(contents);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        }
    }

    public static void unload_tasks(File file, List<Task> tasks) {
        try {
            String json = TaskJson.to_str(tasks);
            Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write " + file, e);
        }
    }

    public static List<Todo> load_todos(File file) {
        try {
            String contents = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            return TodoJson.from_str(contents);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        }
    }

    public static void unload_todos(File file, List<Todo> todos) {
        try {
            String json = TodoJson.to_str(todos);
            Files.write(file.toPath(), json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write " + file, e);
        }
    }
}
