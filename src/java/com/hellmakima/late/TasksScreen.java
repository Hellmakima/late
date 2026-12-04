package com.hellmakima.late;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The task tab: one row per task with a toggle button.
 *
 * <p>The shell ({@link MainActivity}) owns the task list and the import/export
 * actions. This screen only renders the list and reports changes.
 */
public final class TasksScreen {

    private final Context context;
    private final TaskManager tasks;
    private final Runnable on_change;
    private final LinearLayout root;
    private final LinearLayout task_list;
    private final List<Button> buttons = new ArrayList<>();
    private final List<Integer> indices = new ArrayList<>();

    public TasksScreen(Context context, TaskManager tasks, Runnable on_change) {
        this.context = context;
        this.tasks = tasks;
        this.on_change = on_change;

        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.BOTTOM);

        task_list = new LinearLayout(context);
        task_list.setOrientation(LinearLayout.VERTICAL);
        root.addView(task_list, row_params(ViewGroup.LayoutParams.MATCH_PARENT));

        reload();
    }

    public View get_view() {
        return root;
    }

    /** Rebuild the rows, e.g. after an import changed the task list. */
    public void reload() {
        task_list.removeAllViews();
        buttons.clear();
        indices.clear();

        List<Task> current = tasks.get_tasks();
        // Bottom-up: first task sits at the bottom, later ones stack above it.
        for (int i = current.size() - 1; i >= 0; i--) {
            final int index = i;

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);

            TextView name = new TextView(context);
            name.setText(current.get(i).get_name());
            name.setTextColor(Color.WHITE);
            Fonts.apply(name, context);

            Button toggle = new Button(context);
            Fonts.apply(toggle, context);
            toggle.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tasks.toggle(index);
                    refresh();
                    on_change.run();
                }
            });
            buttons.add(toggle);
            indices.add(index);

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
            int index = indices.get(i);
            buttons.get(i).setText(tasks.is_done(index) ? "Done" : "Todo");
        }
    }

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
