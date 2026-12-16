package com.hellmakima.late;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.widget.RemoteViews;

import java.io.File;
import java.io.InputStream;
import java.time.ZonedDateTime;
import java.util.List;

public class MascotWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_REFRESH = "com.hellmakima.late.WIDGET_REFRESH";
    private static final String TASKS_FILE = "tasks.json";
    private static final String PREFS = "mascot_widget";
    private static final String KEY_NEXT_AT = "next_at";
    private static final long HOUR_MS = 60L * 60L * 1000L;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] app_widget_ids) {
        render(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_REFRESH.equals(action)
                || Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            render(context);
        }
    }

    @Override
    public void onDisabled(Context context) {
        cancel(context);
    }

    public static void request_refresh(Context context) {
        render(context);
    }

    private static void render(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, MascotWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            cancel(context);
            return;
        }

        Bitmap bmp = draw(context, count_pending_tasks(context));
        PendingIntent open_app = PendingIntent.getActivity(
                context,
                0,
                new Intent(context, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.mascot_widget);
            rv.setImageViewBitmap(R.id.mascot_image, bmp);
            rv.setOnClickPendingIntent(R.id.mascot_image, open_app);
            mgr.updateAppWidget(id, rv);
        }
        schedule_next(context);
    }

    private static void schedule_next(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, MascotWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            cancel(context);
            return;
        }

        long now = System.currentTimeMillis();
        long desired = compute_next_time(context, now);
        long scheduled = get_scheduled(context);

        // One alarm only: replace when missing/expired, or when new time is earlier.
        if (scheduled > now && scheduled <= desired) {
            return;
        }
        if (desired <= now) {
            desired = next_hour(now);
        }

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = pending(context);
        am.cancel(pi);
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, desired, pi);
        } catch (Exception e) {
            am.set(AlarmManager.RTC_WAKEUP, desired, pi);
        }
        set_scheduled(context, desired);
    }

    private static long compute_next_time(Context context, long now_ms) {
        long next = next_hour(now_ms);
        long best = Long.MAX_VALUE;

        try {
            File file = new File(context.getFilesDir(), TASKS_FILE);
            if (file.exists()) {
                List<Task> tasks = Storage.load_tasks(file);
                TaskManager tm = new TaskManager();
                tm.replace_tasks(tasks);
                tm.catch_up(ZonedDateTime.now());

                for (Task t : tm.get_tasks()) {
                    if (t == null || !t.is_active || t.next_occurrence == null) {
                        continue;
                    }
                    long at = t.next_occurrence.toInstant().toEpochMilli();
                    if (at > now_ms && at < best) {
                        best = at;
                    }
                }
            }
        } catch (Exception ignored) {
            // No tasks / bad data: fall back to next hour.
        }

        if (best != Long.MAX_VALUE) {
            return best;
        }
        return next;
    }

    private static long next_hour(long now_ms) {
        return now_ms - (now_ms % HOUR_MS) + HOUR_MS;
    }

    private static int count_pending_tasks(Context context) {
        try {
            File file = new File(context.getFilesDir(), TASKS_FILE);
            if (!file.exists()) {
                return 0;
            }
            List<Task> tasks = Storage.load_tasks(file);
            TaskManager tm = new TaskManager();
            tm.replace_tasks(tasks);
            ZonedDateTime now = ZonedDateTime.now();
            tm.catch_up(now);

            int count = 0;
            for (Task t : tm.get_tasks()) {
                if (t.is_due(now)) {
                    count++;
                }
            }
            return count;
        } catch (Exception e) {
            return 0;
        }
    }

    private static Bitmap draw(Context context, int count) {
        Bitmap src = load_mascot(context);
        int size = 512;
        Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.TRANSPARENT);

        if (src != null) {
            float scale = Math.min((float) size / src.getWidth(), (float) size / src.getHeight());
            float w = src.getWidth() * scale;
            float h = src.getHeight() * scale;
            float left = (size - w) / 2f;
            float top = (size - h) / 2f;
            c.drawBitmap(src, null, new RectF(left, top, left + w, top + h), null);
        }

        draw_count(c, size, count);
        return out;
    }

    private static Bitmap load_mascot(Context context) {
        try {
            InputStream in = context.getAssets().open("mascot.png");
            Bitmap bmp = BitmapFactory.decodeStream(in);
            in.close();
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private static void draw_count(Canvas c, int size, int count) {
        String text = String.valueOf(count);
        float pad = size * 0.03f;
        float badge_h = size * 0.13f;
        float badge_w = Math.max(badge_h, badge_h * (0.55f + 0.22f * text.length()));
        float left = size - badge_w - pad;
        float top = pad;
        RectF badge = new RectF(left, top, left + badge_w, top + badge_h);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(0xB3000000);
        c.drawRoundRect(badge, badge_h / 2f, badge_h / 2f, bg);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(size * 0.006f);
        stroke.setColor(Color.WHITE);
        c.drawRoundRect(badge, badge_h / 2f, badge_h / 2f, stroke);

        Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
        fg.setColor(Color.WHITE);
        fg.setTextAlign(Paint.Align.CENTER);
        fg.setTypeface(Typeface.MONOSPACE);
        fg.setTextSize(badge_h * 0.58f);
        Paint.FontMetrics fm = fg.getFontMetrics();
        float text_y = badge.centerY() - (fm.ascent + fm.descent) / 2f;
        c.drawText(text, badge.centerX(), text_y, fg);
    }

    private static void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(pending(context));
        }
        set_scheduled(context, 0);
    }

    private static PendingIntent pending(Context context) {
        Intent i = new Intent(context, MascotWidgetProvider.class);
        i.setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(context, 2, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static long get_scheduled(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_NEXT_AT, 0);
    }

    private static void set_scheduled(Context context, long at) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_NEXT_AT, at).apply();
    }
}
