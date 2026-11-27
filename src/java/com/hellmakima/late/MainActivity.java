package com.hellmakima.late;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    static {
        System.loadLibrary("late_app");
    }

    private native String greeting();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        TextView text = new TextView(this);
        text.setText(greeting());
        root.addView(text);

        Button button = new Button(this);
        button.setText("Tap");
        button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                text.setText("Tapped");
            }
        });
        root.addView(button);

        setContentView(root);
    }
}
