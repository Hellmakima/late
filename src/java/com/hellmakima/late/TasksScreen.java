package com.hellmakima.late;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * The task tab: shows due/late tasks and lets the user mark them done.
 */
public final class TasksScreen {

    private static final int LATE_BG = Color.rgb(60, 20, 20);

    private final Context context;
    private final TaskManager tasks;
    private final Runnable on_change;
    private final LinearLayout root;
    private final LinearLayout task_list;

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
        ZonedDateTime now = ZonedDateTime.now();
        tasks.catch_up(now);

        task_list.removeAllViews();
        List<Task> current = tasks.get_tasks();
        // Bottom-up: first visible task sits at the bottom, later ones stack above it.
        for (int i = current.size() - 1; i >= 0; i--) {
            final int index = i;
            Task task = current.get(i);
            boolean due = task.is_due(now);
            boolean late = task.is_late(now);
            if (!due && !late) {
                continue;
            }

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (late) {
                row.setBackgroundColor(LATE_BG);
            }

            TextView name = new TextView(context);
            name.setText(task.get_name());
            name.setTextColor(Color.WHITE);
            Fonts.apply(name, context);

            Button done = new Button(context);
            done.setText("done");
            Fonts.apply(done, context);
            done.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tasks.toggle(index);
                    reload();
                    on_change.run();
                }
            });

            row.addView(name, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(done, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            task_list.addView(row, row_params(ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
