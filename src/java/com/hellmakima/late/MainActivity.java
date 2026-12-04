package com.hellmakima.late;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Activity and UI glue. No JNI and no resources: the screen is built in code,
 * because this branch builds without aapt2.
 */
public class MainActivity extends Activity {

    private static final String TASKS_FILE = "tasks.json";
    private static final int REQ_IMPORT = 1;
    private static final int REQ_EXPORT = 2;

    private final TaskManager tasks = new TaskManager();
    private final List<TextView> names = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private LinearLayout task_list;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(build_ui());

        File file = task_file();
        if (file.exists()) {
            try {
                tasks.replace_tasks(Storage.load_tasks(file));
            } catch (Exception e) {
                tasks.init(0);
                Toast.makeText(this, "load failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        } else {
            tasks.init(0);
        }
        rebuild_rows();
    }

    private File task_file() {
        return new File(getFilesDir(), TASKS_FILE);
    }

    private View build_ui() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        Button import_button = new Button(this);
        import_button.setText("import json");
        import_button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open_import();
            }
        });

        Button export_button = new Button(this);
        export_button.setText("export json");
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

        task_list = new LinearLayout(this);
        task_list.setOrientation(LinearLayout.VERTICAL);
        root.addView(task_list, row_params(ViewGroup.LayoutParams.MATCH_PARENT));

        return root;
    }

    private void rebuild_rows() {
        task_list.removeAllViews();
        names.clear();
        buttons.clear();

        List<Task> current = tasks.get_tasks();
        for (int i = 0; i < current.size(); i++) {
            final int index = i;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);

            TextView name = new TextView(this);
            name.setText(current.get(i).get_name());
            name.setTextColor(Color.WHITE);
            names.add(name);

            Button toggle = new Button(this);
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tasks.toggle(index);
                    refresh();
                    save();
                }
            });
            buttons.add(toggle);

            row.addView(name, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(toggle, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            task_list.addView(row, row_params(ViewGroup.LayoutParams.MATCH_PARENT));
        }
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).setText(tasks.is_done(i) ? "Done" : "Todo");
        }
    }

    private void save() {
        try {
            Storage.unload_tasks(task_file(), tasks.get_tasks());
        } catch (Exception e) {
            Toast.makeText(this, "save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void open_import() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "application/json", "text/plain", "*/*" });
        startActivityForResult(intent, REQ_IMPORT);
    }

    private void open_export() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "tasks.json");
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
            List<Task> loaded = TaskJson.from_str(json);
            tasks.replace_tasks(loaded);
            rebuild_rows();
            save();
            Toast.makeText(this, "imported " + loaded.size() + " tasks", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "import failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void export_json(Uri uri) {
        try {
            String json = TaskJson.to_str(tasks.get_tasks());
            write_uri(uri, json);
            Toast.makeText(this, "exported " + tasks.get_tasks().size() + " tasks", Toast.LENGTH_SHORT).show();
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
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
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

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
