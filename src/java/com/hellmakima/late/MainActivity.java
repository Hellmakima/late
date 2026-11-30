package com.hellmakima.late;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

public class MainActivity extends Activity {
    static {
        System.loadLibrary("late_app");
    }

    private native String taskName(int i);
    private native boolean isDone(int i);
    private native void toggle(int i);
    private native void restore(int mask);
    private native int dump();

    private static final String PREFS = "late_state";
    private static final String KEY = "done_mask";

    private final TextView[] names = new TextView[2];
    private final Button[] buttons = new Button[2];
    private Button writeData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        names[0] = findViewById(R.id.name_one);
        names[1] = findViewById(R.id.name_two);
        buttons[0] = findViewById(R.id.button_one);
        buttons[1] = findViewById(R.id.button_two);
        writeData = findViewById(R.id.write_data);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        restore(prefs.getInt(KEY, 0));

        for (int i = 0; i < 2; i++) {
            final int index = i;
            names[i].setText(taskName(i));
            buttons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    toggle(index);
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

    private void refresh() {
        for (int i = 0; i < 2; i++) {
            buttons[i].setText(isDone(i) ? "Done" : "Todo");
        }
    }

    private void save() {
        getSharedPreferences(PREFS, MODE_PRIVATE)
            .edit()
            .putInt(KEY, dump())
            .apply();
    }
}
