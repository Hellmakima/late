package com.hellmakima.late;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.os.SystemClock;
import android.widget.RemoteViews;

import java.io.InputStream;

public class GifWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_TICK = "com.hellmakima.late.GIF_TICK";
    private static Movie movie;
    private static Bitmap bitmap;
    private static Canvas canvas;
    private static long start_ms;

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] app_widget_ids) {
        tick(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TICK.equals(intent.getAction())) {
            tick(context);
        }
    }

    @Override
    public void onDisabled(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(pending(context));
        }
    }

    private static void tick(Context context) {
        ensure_movie(context);
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(context, GifWidgetProvider.class));
        if (ids == null || ids.length == 0) {
            return;
        }
        if (movie != null && bitmap != null) {
            draw_frame();
            for (int id : ids) {
                RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.gif_widget);
                rv.setImageViewBitmap(R.id.gif_image, bitmap);
                mgr.updateAppWidget(id, rv);
            }
        }
        schedule_next(context);
    }

    private static void ensure_movie(Context context) {
        if (movie != null) {
            return;
        }
        try {
            InputStream in = context.getAssets().open("test.gif");
            movie = Movie.decodeStream(in);
            in.close();
        } catch (Exception e) {
            movie = null;
            return;
        }
        if (movie == null || movie.width() <= 0 || movie.height() <= 0) {
            movie = null;
            return;
        }
        bitmap = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888);
        canvas = new Canvas(bitmap);
        start_ms = SystemClock.uptimeMillis();
    }

    private static void draw_frame() {
        int dur = movie.duration();
        if (dur <= 0) {
            dur = 1000;
        }
        int rel = (int) ((SystemClock.uptimeMillis() - start_ms) % dur);
        movie.setTime(rel);
        bitmap.eraseColor(0xFF000000);
        movie.draw(canvas, 0, 0);
    }

    private static void schedule_next(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        long next = SystemClock.elapsedRealtime() + 80;
        PendingIntent pi = pending(context);
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, next, pi);
        } catch (Exception e) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, next, pi);
            } catch (Exception ignored) {
            }
        }
    }

    private static PendingIntent pending(Context context) {
        Intent i = new Intent(context, GifWidgetProvider.class);
        i.setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(context, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
