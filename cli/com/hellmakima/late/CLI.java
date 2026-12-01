package com.hellmakima.late;

import java.io.File;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Host-side CLI for testing Task and for making JSON backups.
 *
 * This class is not part of the APK. Run it with ./cli.sh, which puts the
 * org.json jar on the classpath (the JDK does not ship org.json).
 *
 *   ./cli.sh list [file]
 *   ./cli.sh toggle <index> [file]
 *   ./cli.sh add <name> [file]
 */
public final class CLI {

    private static final String DEFAULT_FILE = "Tasks.json";
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private CLI() {
    }

    public static void main(String[] args) {
        String command = args.length > 0 ? args[0] : "help";

        try {
            switch (command) {
                case "list":
                    list(file_arg(args, 1));
                    break;
                case "toggle":
                    toggle(index_arg(args), file_arg(args, 2));
                    break;
                case "add":
                    add(name_arg(args), file_arg(args, 2));
                    break;
                case "help":
                    usage();
                    break;
                default:
                    usage();
                    System.exit(1);
            }
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }

    private static void list(File file) {
        List<Task> tasks = load(file);
        if (tasks.isEmpty()) {
            System.out.println("no tasks in " + file);
            return;
        }
        for (int i = 0; i < tasks.size(); i++) {
            Task task = tasks.get(i);
            System.out.printf(
                    "%2d  %-4s  %-12s  next %s%n",
                    i,
                    task.is_done() ? "done" : "todo",
                    task.get_name(),
                    WHEN.format(task.get_valid_next_time()));
        }
    }

    private static void toggle(int index, File file) {
        List<Task> tasks = load(file);
        if (index < 0 || index >= tasks.size()) {
            throw new IllegalArgumentException("no task at index " + index);
        }
        tasks.get(index).mark_done();
        Storage.unload_tasks(file, tasks);
        System.out.println("marked done: " + tasks.get(index).get_name());
    }

    private static void add(String name, File file) {
        List<Task> tasks = load(file);
        tasks.add(Task.create(
                name,
                null,
                null,
                ZonedDateTime.now(),
                null,
                1,
                Task.Frequency.day,
                null,
                null,
                null));
        Storage.unload_tasks(file, tasks);
        System.out.println("added: " + name + " (" + file + ")");
    }

    private static List<Task> load(File file) {
        if (!file.exists()) {
            return new ArrayList<>();
        }
        return Storage.load_tasks(file);
    }

    private static File file_arg(String[] args, int position) {
        return new File(args.length > position ? args[position] : DEFAULT_FILE);
    }

    private static int index_arg(String[] args) {
        if (args.length < 2) {
            throw new IllegalArgumentException("usage: toggle <index> [file]");
        }
        return Integer.parseInt(args[1]);
    }

    private static String name_arg(String[] args) {
        if (args.length < 2) {
            throw new IllegalArgumentException("usage: add <name> [file]");
        }
        return args[1];
    }

    private static void usage() {
        System.out.println("usage:");
        System.out.println("  ./cli.sh list [file]");
        System.out.println("  ./cli.sh toggle <index> [file]");
        System.out.println("  ./cli.sh add <name> [file]");
        System.out.println("default file: " + DEFAULT_FILE);
    }
}
