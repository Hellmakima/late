package com.hellmakima.late;

import android.app.DatePickerDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Plain todo tab. No dates, titles, emojis, menus or popups.
 *
 * <p>Tap shows full text, double tap edits, checkmark marks done. Done items
 * stay struck through until the screen is shown again.
 */
public final class TodoScreen {

    private static final int[] GROUP_COLORS = {
            Color.WHITE,
            Color.rgb(180, 220, 255),
            Color.rgb(180, 255, 200),
            Color.rgb(255, 220, 180),
            Color.rgb(220, 180, 255),
            Color.rgb(255, 255, 180),
    };

    private final Context context;
    private final Runnable on_change;
    private final List<Todo> todos = new ArrayList<>();
    private final LinearLayout root;
    private final ScrollView scroll;
    private final LinearLayout list;
    private final EditText input;
    private final Button date_button;
    private final Button send;
    private int editing_index = -1;
    private LocalDate planned_date;

    public TodoScreen(Context context, Runnable on_change) {
        this.context = context;
        this.on_change = on_change;

        root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setGravity(Gravity.BOTTOM);
        scroll.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(context);
        bottom.setOrientation(LinearLayout.HORIZONTAL);

        input = new EditText(context);
        Fonts.apply(input, context);
        input.setHint("Enter text");
        input.setHintTextColor(Color.GRAY);
        input.setTextColor(Color.WHITE);
        input.setBackgroundColor(Color.rgb(30, 30, 30));
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setSingleLine(true);

        date_button = new Button(context);
        date_button.setText("date");
        Fonts.apply(date_button, context);
        date_button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open_date_picker();
            }
        });

        send = new Button(context);
        send.setText("->");
        Fonts.apply(send, context);
        send.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submit();
            }
        });

        bottom.addView(input, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bottom.addView(date_button, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bottom.addView(send, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(bottom, row_params(ViewGroup.LayoutParams.MATCH_PARENT));
    }

    public View get_view() {
        return root;
    }

    public List<Todo> get_todos() {
        return new ArrayList<>(todos);
    }

    public void load(List<Todo> saved) {
        todos.clear();
        todos.addAll(saved);
        rebuild();
    }

    /** Called when the tab becomes visible: done items no longer need to linger. */
    public void on_show() {
        boolean changed = false;
        for (int i = todos.size() - 1; i >= 0; i--) {
            if (todos.get(i).done) {
                if (editing_index == i) {
                    cancel_edit();
                } else if (editing_index > i) {
                    editing_index -= 1;
                }
                todos.remove(i);
                changed = true;
            }
        }
        if (changed) {
            rebuild();
            on_change.run();
        }
    }

    private void submit() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        if (editing_index >= 0 && editing_index < todos.size()) {
            Todo todo = todos.get(editing_index);
            todo.text = text;
            todo.planned_date = planned_date;
            editing_index = -1;
        } else {
            Todo todo = new Todo(text, System.currentTimeMillis());
            todo.planned_date = planned_date;
            todos.add(todo);
        }
        input.setText("");
        clear_planned_date();
        rebuild();
        on_change.run();
        scroll.post(new Runnable() {
            @Override
            public void run() {
                scroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void cancel_edit() {
        editing_index = -1;
        input.setText("");
        clear_planned_date();
    }

    private void open_date_picker() {
        LocalDate base = planned_date != null ? planned_date : LocalDate.now();
        DatePickerDialog dialog = new DatePickerDialog(
                context,
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int day) {
                        planned_date = LocalDate.of(year, month + 1, day);
                        date_button.setText(planned_date.toString());
                    }
                },
                base.getYear(),
                base.getMonthValue() - 1,
                base.getDayOfMonth());
        dialog.show();
    }

    private void clear_planned_date() {
        planned_date = null;
        date_button.setText("date");
    }

    private void start_edit(int index) {
        if (index < 0 || index >= todos.size()) {
            return;
        }
        Todo todo = todos.get(index);
        if (todo.done) {
            return;
        }
        editing_index = index;
        input.setText(todo.text);
        input.setSelection(input.getText().length());
        planned_date = todo.planned_date;
        date_button.setText(planned_date == null ? "date" : planned_date.toString());
        input.requestFocus();
        InputMethodManager imm = (InputMethodManager)
                context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void rebuild() {
        list.removeAllViews();
        for (int i = 0; i < todos.size(); i++) {
            list.addView(build_row(i));
        }
    }

    private View build_row(final int index) {
        final Todo todo = todos.get(index);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int pad = dp(8);
        int gap = dp(4);
        row.setPadding(pad, pad, pad, pad);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(30, 30, 30));
        bg.setCornerRadius(dp(12));
        row.setBackground(bg);
        LinearLayout.LayoutParams row_lp = row_params(ViewGroup.LayoutParams.MATCH_PARENT);
        row_lp.setMargins(0, gap, 0, gap);
        row.setLayoutParams(row_lp);

        final TextView name = new TextView(context);
        Fonts.apply(name, context);
        name.setText(todo.text);
        name.setTextColor(group_color(todo));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        apply_done_style(name, todo.done);

        final GestureDetector detector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onSingleTapConfirmed(MotionEvent e) {
                        if (name.getMaxLines() == 1) {
                            name.setSingleLine(false);
                            name.setMaxLines(Integer.MAX_VALUE);
                            name.setEllipsize(null);
                        } else {
                            name.setSingleLine(true);
                            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                        }
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        start_edit(index);
                        return true;
                    }
                });
        name.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                detector.onTouchEvent(event);
                return true;
            }
        });

        Button check = new Button(context);
        check.setText(todo.done ? "x" : "v");
        Fonts.apply(check, context);
        check.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                todo.done = !todo.done;
                if (todo.done && editing_index == index) {
                    cancel_edit();
                }
                rebuild();
                on_change.run();
            }
        });

        row.addView(name, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(check, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void apply_done_style(TextView view, boolean done) {
        int flags = view.getPaintFlags();
        if (done) {
            view.setPaintFlags(flags | Paint.STRIKE_THRU_TEXT_FLAG);
            view.setTextColor(Color.GRAY);
        } else {
            view.setPaintFlags(flags & ~Paint.STRIKE_THRU_TEXT_FLAG);
        }
    }

    /** Same creation-minute bucket => same color. */
    private int group_color(Todo todo) {
        if (todo.done) {
            return Color.GRAY;
        }
        long bucket = todo.created_at / 60000L;
        int idx = (int) Math.abs(bucket % GROUP_COLORS.length);
        return GROUP_COLORS[idx];
    }

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
