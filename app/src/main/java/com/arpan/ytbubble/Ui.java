package com.arpan.ytbubble;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tiny helpers for building screens in code (keeps the project free of extra libraries). */
public final class Ui {

    private Ui() {}

    public static final int ORANGE = 0xFFF57C00;
    public static final int TEXT = 0xFF212121;
    public static final int MUTED = 0xFF757575;

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static LinearLayout column(Context c, int padDp) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p = dp(c, padDp);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static TextView title(Context c, String s) {
        TextView t = text(c, s, 20, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView heading(Context c, String s) {
        TextView t = text(c, s, 16, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(c, 18), 0, dp(c, 4));
        return t;
    }

    public static TextView body(Context c, String s) {
        return text(c, s, 14, TEXT);
    }

    public static TextView muted(Context c, String s) {
        return text(c, s, 13, MUTED);
    }

    public static TextView text(Context c, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    /** Filled orange button. */
    public static Button primary(Context c, String label, View.OnClickListener l) {
        Button b = button(c, label, l);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ORANGE);
        bg.setCornerRadius(dp(c, 10));
        b.setBackground(bg);
        b.setTextColor(Color.WHITE);
        return b;
    }

    /** Outlined button. */
    public static Button secondary(Context c, String label, View.OnClickListener l) {
        Button b = button(c, label, l);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setStroke(dp(c, 1.5f), ORANGE);
        bg.setCornerRadius(dp(c, 10));
        b.setBackground(bg);
        b.setTextColor(ORANGE);
        return b;
    }

    private static Button button(Context c, String label, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setOnClickListener(l);
        b.setStateListAnimator(null);
        b.setBackgroundTintList((ColorStateList) null);
        return b;
    }

    /** Adds a view with a top margin, full width. */
    public static void add(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(parent.getContext(), topDp);
        parent.addView(v, lp);
    }
}
