package com.hellmakima.late;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
    private final ScrollView scroll;
    private final LinearLayout task_list;

    public TasksScreen(Context context, TaskManager tasks, Runnable on_change) {
        this.context = context;
        this.tasks = tasks;
        this.on_change = on_change;

        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.BOTTOM);

        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        task_list = new LinearLayout(context);
        task_list.setOrientation(LinearLayout.VERTICAL);
        task_list.setGravity(Gravity.BOTTOM);
        scroll.addView(task_list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        reload();
    }

    public View get_view() {
        return root;
    }

    /** Rebuild the rows, e.g. after an import changed the task list. */
    public void reload() {
        reload(true);
    }

    /** Rebuild rows; optionally keep bottom-anchored scroll. */
    public void reload(boolean scroll_to_bottom) {
        ZonedDateTime now = ZonedDateTime.now();
        tasks.catch_up(now);

        final int old_y = scroll.getScrollY();
        task_list.removeAllViews();
        List<Task> current = tasks.get_tasks();
        for (int i = 0; i < current.size(); i++) {
            final int index = i;
            Task task = current.get(i);
            if (!task.is_due(now)) {
                continue;
            }

            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (task.is_late(now)) {
                row.setBackgroundColor(LATE_BG);
            }

            TextView name = new TextView(context);
            name.setText(task.get_name());
            name.setTextColor(Color.WHITE);
            Fonts.apply(name, context);

            Button skip = new Button(context);
            skip.setText("skip");
            Fonts.apply(skip, context);
            skip.setMinWidth(0);
            skip.setMinimumWidth(0);
            skip.setPadding(dp(8), dp(6), dp(8), dp(6));
            skip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tasks.skip(index);
                    reload(false);
                    on_change.run();
                }
            });

            Button done = new Button(context);
            done.setText("done");
            Fonts.apply(done, context);
            done.setMinWidth(0);
            done.setMinimumWidth(0);
            done.setPadding(dp(8), dp(6), dp(8), dp(6));
            done.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tasks.toggle(index);
                    reload(false);
                    on_change.run();
                }
            });

            row.addView(name, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(skip, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(done, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            task_list.addView(row, row_params(ViewGroup.LayoutParams.MATCH_PARENT));
        }
        scroll.post(new Runnable() {
            @Override
            public void run() {
                if (scroll_to_bottom) {
                    scroll.fullScroll(View.FOCUS_DOWN);
                } else {
                    scroll.scrollTo(0, old_y);
                }
            }
        });
    }

    private int dp(int value) {
        return (int) (value * context.getResources().getDisplayMetrics().density);
    }

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
