package com.hellmakima.late;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.view.Gravity;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * App shell: shared import/export actions, the task tab and the todo tab.
 *
 * <p>No JNI and no resources: the screen is built in code.
 */
public class MainActivity extends Activity {

    private static final String TASKS_FILE = "tasks.json";
    private static final String TODOS_FILE = "todos.json";
    private static final int REQ_IMPORT = 1;
    private static final int REQ_EXPORT = 2;

    private final TaskManager tasks = new TaskManager();
    private LinearLayout content;
    private Button task_tab;
    private Button todo_tab;
    private TasksScreen tasks_screen;
    private TodoScreen todo_screen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(build_ui());

        File file = task_file();
        if (file.exists()) {
            try {
                tasks.replace_tasks(Storage.load_tasks(file));
                tasks.catch_up(java.time.ZonedDateTime.now());
                Storage.unload_tasks(file, tasks.get_tasks());
            } catch (Exception e) {
                Toast.makeText(this, "load failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }

        File todo_file = todo_file();
        if (todo_file.exists()) {
            try {
                todo_screen.load(Storage.load_todos(todo_file));
            } catch (Exception e) {
                Toast.makeText(this, "todo load failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }

        tasks_screen = new TasksScreen(this, tasks, new Runnable() {
            @Override
            public void run() {
                save_tasks();
            }
        });
        show_tasks();
    }

    private File task_file() {
        return new File(getFilesDir(), TASKS_FILE);
    }

    private File todo_file() {
        return new File(getFilesDir(), TODOS_FILE);
    }

    private View build_ui() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        root.addView(gif_view(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(120)));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        Button import_button = new Button(this);
        import_button.setText("import json");
        Fonts.apply(import_button, this);
        import_button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open_import();
            }
        });

        Button export_button = new Button(this);
        export_button.setText("export json");
        Fonts.apply(export_button, this);
        export_button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open_export();
            }
        });

        actions.addView(import_button, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions.addView(export_button, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(actions, row_params(ViewGroup.LayoutParams.MATCH_PARENT));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.BOTTOM);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        todo_screen = new TodoScreen(this, new Runnable() {
            @Override
            public void run() {
                save_todos();
            }
        });

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);

        task_tab = new Button(this);
        task_tab.setText("task");
        Fonts.apply(task_tab, this);
        task_tab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show_tasks();
            }
        });

        todo_tab = new Button(this);
        todo_tab.setText("todo");
        Fonts.apply(todo_tab, this);
        todo_tab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show_todos();
            }
        });

        tabs.addView(task_tab, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tabs.addView(todo_tab, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(tabs, row_params(ViewGroup.LayoutParams.MATCH_PARENT));

        return root;
    }

    private void show_tasks() {
        content.removeAllViews();
        content.addView(tasks_screen.get_view());
        set_tab_active(task_tab, true);
        set_tab_active(todo_tab, false);
    }

    private void show_todos() {
        todo_screen.on_show();
        content.removeAllViews();
        content.addView(todo_screen.get_view());
        set_tab_active(task_tab, false);
        set_tab_active(todo_tab, true);
    }

    private void set_tab_active(Button tab, boolean active) {
        tab.setTextColor(active ? Color.WHITE : Color.GRAY);
        tab.setBackgroundColor(active ? Color.rgb(50, 50, 50) : Color.BLACK);
    }

    private void save_tasks() {
        try {
            Storage.unload_tasks(task_file(), tasks.get_tasks());
        } catch (Exception e) {
            Toast.makeText(this, "save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void save_todos() {
        try {
            Storage.unload_todos(todo_file(), todo_screen.get_todos());
        } catch (Exception e) {
            Toast.makeText(this, "todo save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void open_import() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {
                "application/json", "text/plain", "*/*"
        });
        startActivityForResult(intent, REQ_IMPORT);
    }

    private void open_export() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "late.json");
        startActivityForResult(intent, REQ_EXPORT);
    }

    @Override
    protected void onActivityResult(int request_code, int result_code, Intent data) {
        super.onActivityResult(request_code, result_code, data);
        if (result_code != RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        if (request_code == REQ_IMPORT) {
            import_json(uri);
        } else if (request_code == REQ_EXPORT) {
            export_json(uri);
        }
    }

    private void import_json(Uri uri) {
        try {
            String json = read_uri(uri);
            BackupJson.Backup backup = BackupJson.from_str(json);
            if (backup.tasks != null) {
                tasks.replace_tasks(backup.tasks);
                tasks_screen.reload();
                save_tasks();
            }
            if (backup.todos != null) {
                todo_screen.load(backup.todos);
                save_todos();
            }
            int task_count = backup.tasks == null ? 0 : backup.tasks.size();
            int todo_count = backup.todos == null ? 0 : backup.todos.size();
            Toast.makeText(this, "imported " + task_count + " tasks, " + todo_count + " todos", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void export_json(Uri uri) {
        try {
            String json = BackupJson.to_str(tasks.get_tasks(), todo_screen.get_todos());
            write_uri(uri, json);
            Toast.makeText(this, "exported " + tasks.get_tasks().size() + " tasks, " + todo_screen.get_todos().size() + " todos", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "export failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String read_uri(Uri uri) throws IOException {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) {
            throw new IOException("cannot open " + uri);
        }
        try {
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            char[] buf = new char[4096];
            int n;
            while ((n = reader.read(buf)) != -1) {
                out.append(buf, 0, n);
            }
            return out.toString();
        } finally {
            in.close();
        }
    }

    private void write_uri(Uri uri, String data) throws IOException {
        OutputStream out = getContentResolver().openOutputStream(uri, "wt");
        if (out == null) {
            throw new IOException("cannot open " + uri);
        }
        try {
            out.write(data.getBytes(StandardCharsets.UTF_8));
            out.flush();
        } finally {
            out.close();
        }
    }

    private View gif_view() {
        ImageView view = new ImageView(this);
        view.setAdjustViewBounds(true);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.Source src = ImageDecoder.createSource(getAssets(), "test.gif");
                Drawable d = ImageDecoder.decodeDrawable(src);
                view.setImageDrawable(d);
                if (d instanceof android.graphics.drawable.AnimatedImageDrawable) {
                    ((android.graphics.drawable.AnimatedImageDrawable) d).start();
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "gif failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
        return view;
    }

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
