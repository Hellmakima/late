package com.hellmakima.late;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;

/** Cached app fonts. Loaded from assets; falls back to system font. */
public final class Fonts {

    private static Typeface poppins;

    private Fonts() {
    }

    /** Applies Poppins to any TextView subclass (Button, EditText included). */
    public static void apply(View view, Context context) {
        if (!(view instanceof TextView)) {
            return;
        }
        if (poppins == null) {
            try {
                poppins = Typeface.createFromAsset(context.getAssets(), "fonts/Poppins-Regular.ttf");
            } catch (Exception ignored) {
                // Keep system font if the asset is missing.
            }
        }
        if (poppins != null) {
            ((TextView) view).setTypeface(poppins);
        }
    }
}
