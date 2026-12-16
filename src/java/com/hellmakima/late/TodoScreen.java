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
    private final android.widget.ImageButton date_button;
    private final android.widget.ImageButton send;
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
        bottom.setBaselineAligned(false);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        int bp = dp(6);
        bottom.setPadding(bp, dp(6), bp, dp(8));

        input = new EditText(context);
        Fonts.apply(input, context);
        input.setHint("Enter text");
        input.setHintTextColor(Color.GRAY);
        input.setTextColor(Color.WHITE);
        input.setBackgroundColor(Color.rgb(30, 30, 30));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setSingleLine(false);
        input.setMinLines(1);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setVerticalScrollBarEnabled(true);
        input.post(new Runnable() {
            @Override
            public void run() {
                int line_h = input.getLineHeight();
                input.setMaxHeight(Math.round(line_h * 3.5f)
                        + input.getPaddingTop() + input.getPaddingBottom());
            }
        });

        date_button = new android.widget.ImageButton(context);
        date_button.setImageDrawable(new BookmarkDrawable(Color.WHITE));
        date_button.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        style_icon_button(date_button);
        date_button.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                open_date_picker();
            }
        });

        send = new android.widget.ImageButton(context);
        send.setImageDrawable(new SendDrawable(Color.WHITE));
        send.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        style_icon_button(send);
        send.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submit();
            }
        });

        LinearLayout.LayoutParams input_lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        input_lp.setMarginEnd(dp(6));
        bottom.addView(input, input_lp);
        LinearLayout.LayoutParams date_lp = new LinearLayout.LayoutParams(dp(40), dp(40));
        date_lp.setMarginEnd(dp(6));
        bottom.addView(date_button, date_lp);
        bottom.addView(send, new LinearLayout.LayoutParams(dp(40), dp(40)));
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
        focus_input();
    }

    private void focus_input() {
        input.post(new Runnable() {
            @Override
            public void run() {
                input.requestFocus();
                InputMethodManager imm = (InputMethodManager)
                        context.getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) {
                    imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
                }
            }
        });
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
                    }
                },
                base.getYear(),
                base.getMonthValue() - 1,
                base.getDayOfMonth());
        dialog.show();
    }

    private void clear_planned_date() {
        planned_date = null;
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
        name.setTextColor(group_color(index));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        apply_done_style(name, todo.done);

        final GestureDetector detector = new GestureDetector(context,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onSingleTapConfirmed(MotionEvent e) {
                        if (name.getMaxLines() == 1) {
                            name.setSingleLine(false);
                            name.setHorizontallyScrolling(false);
                            name.setMaxLines(Integer.MAX_VALUE);
                            name.setEllipsize(null);
                            name.setPadding(0, 0, dp(6), name.getLineHeight());
                        } else {
                            name.setMaxLines(1);
                            name.setSingleLine(true);
                            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                            name.setPadding(0, 0, 0, 0);
                        }
                        name.requestLayout();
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
        check.setText(todo.done ? "undo" : "done");
        Fonts.apply(check, context);
        check.setMinWidth(0);
        check.setMinimumWidth(0);
        check.setPadding(dp(8), dp(6), dp(8), dp(6));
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

    /** Same color when within 10 minutes of previous todo; edits keep created_at. */
    private int group_color(int index) {
        Todo todo = todos.get(index);
        if (todo.done) {
            return Color.GRAY;
        }
        int group = 0;
        for (int i = 1; i <= index; i++) {
            long diff = Math.abs(todos.get(i).created_at - todos.get(i - 1).created_at);
            if (diff > 10L * 60L * 1000L) {
                group++;
            }
        }
        return GROUP_COLORS[group % GROUP_COLORS.length];
    }

    private static LinearLayout.LayoutParams row_params(int width) {
        return new LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static class BookmarkDrawable extends android.graphics.drawable.Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        BookmarkDrawable(int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
            paint.setStrokeJoin(Paint.Join.MITER);
            paint.setStrokeCap(Paint.Cap.SQUARE);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float bw = b.width();
            float bh = b.height();
            // SVG viewBox 120x140: M25 15 H95 V125 L60 95 L25 125 Z
            float s = Math.min(bw / 120f, bh / 140f);
            float ox = b.left + (bw - 120f * s) / 2f;
            float oy = b.top + (bh - 140f * s) / 2f;
            paint.setStrokeWidth(6f * s);
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(ox + 25f * s, oy + 15f * s);
            p.lineTo(ox + 95f * s, oy + 15f * s);
            p.lineTo(ox + 95f * s, oy + 125f * s);
            p.lineTo(ox + 60f * s, oy + 95f * s);
            p.lineTo(ox + 25f * s, oy + 125f * s);
            p.close();
            canvas.drawPath(p, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private static class SendDrawable extends android.graphics.drawable.Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        SendDrawable(int color) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float bw = b.width();
            float bh = b.height();
            // SVG viewBox 120x120
            float s = Math.min(bw / 120f, bh / 120f);
            float ox = b.left + (bw - 120f * s) / 2f;
            float oy = b.top + (bh - 120f * s) / 2f;
            paint.setStrokeWidth(6f * s);
            android.graphics.Path p = new android.graphics.Path();
            p.moveTo(ox + 15f * s, oy + 55f * s);
            p.lineTo(ox + 105f * s, oy + 15f * s);
            p.lineTo(ox + 75f * s, oy + 105f * s);
            p.lineTo(ox + 57f * s, oy + 65f * s);
            p.close();
            canvas.drawPath(p, paint);
            canvas.drawLine(ox + 57f * s, oy + 65f * s, ox + 105f * s, oy + 15f * s, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private void style_icon_button(android.widget.ImageButton b) {
        b.setMinimumWidth(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(45, 45, 45));
        bg.setCornerRadius(dp(4));
        b.setBackground(bg);
        b.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
