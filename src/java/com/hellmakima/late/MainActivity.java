package com.hellmakima.late;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Activity and UI glue. No JNI and no resources: the screen is built in code,
 * because this branch builds without aapt2.
 */
public class MainActivity extends Activity {

    private static final String PREFS = "late_state";
    private static final String KEY = "done_mask";

    private final TaskManager tasks = new TaskManager();
    private final TextView[] names = new TextView[2];
    private final Button[] buttons = new Button[2];
    private Button writeData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(build_ui());

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        tasks.init(prefs.getInt(KEY, 0));

        for (int i = 0; i < names.length; i++) {
            final int index = i;
            names[i].setText(tasks.task_name(i));
            buttons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    tasks.toggle(index);
                    refresh();
                    save();
                }
            });
        }
        refresh();

        writeData.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
                writeData.setText("written");
            }
        });
    }

    private View build_ui() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        writeData = new Button(this);
        writeData.setText("write_data");
        root.addView(writeData, row_params(ViewGroup.LayoutParams.MATCH_PARENT));

        for (int i = 0; i < names.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);

            names[i] = new TextView(this);
            buttons[i] = new Button(this);

            row.addView(names[i], new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(buttons[i], new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            root.addView(row, row_params(ViewGroup.LayoutParams.MATCH_PARENT));
        }

        return root;
    }

    private void refresh() {
        for (int i = 0; i < buttons.length; i++) {
            buttons[i].setText(tasks.is_done(i) ? "Done" : "Todo");
        }
    }

    private void save() {
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putInt(KEY, tasks.dump())
                .apply();
    }

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
