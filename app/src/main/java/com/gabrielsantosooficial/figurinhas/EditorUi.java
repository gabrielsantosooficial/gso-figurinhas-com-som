package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Design system do editor GSO Studio alinhado ao app principal. */
final class EditorUi {
    static final int BG = Color.parseColor("#F4F7F5");
    static final int INK = Color.parseColor("#0E1F1A");
    static final int MUTED = Color.parseColor("#5C726C");
    static final int GREEN = Color.parseColor("#128C7E");
    static final int GREEN_DARK = Color.parseColor("#075E54");
    static final int GREEN_BRIGHT = Color.parseColor("#25D366");
    static final int DARK = Color.parseColor("#0B141A");
    static final int MINT = Color.parseColor("#E4F6EC");
    static final int GOLD = Color.parseColor("#FFC93C");
    static final int LINE = Color.parseColor("#DFE9E4");
    static final int RED = Color.parseColor("#C62828");

    private EditorUi() {}

    static int dp(Context c, int v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, (int) radiusDp));
        return d;
    }

    static GradientDrawable gradient(int c1, int c2, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        d.setCornerRadius(dp(c, (int) radiusDp));
        return d;
    }

    static TextView text(Context c, String value, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = rounded(Color.WHITE, 22, c);
        bg.setStroke(dp(c, 1), LINE);
        l.setBackground(bg);
        l.setElevation(dp(c, 2));
        int p = dp(c, 17);
        l.setPadding(p, p, p, p);
        return l;
    }

    static Button primary(Context c, String label) {
        Button b = new Button(c);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setAllCaps(false);
        b.setBackground(gradient(GREEN_DARK, GREEN, 999, c));
        b.setMinHeight(dp(c, 54));
        b.setPadding(dp(c, 18), dp(c, 10), dp(c, 18), dp(c, 10));
        b.setStateListAnimator(null);
        return b;
    }

    static Button outline(Context c, String label) {
        Button b = new Button(c);
        b.setText(label);
        b.setTextColor(GREEN_DARK);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setAllCaps(false);
        GradientDrawable d = rounded(Color.WHITE, 999, c);
        d.setStroke(dp(c, 1), LINE);
        b.setBackground(d);
        b.setMinHeight(dp(c, 48));
        b.setPadding(dp(c, 15), dp(c, 9), dp(c, 15), dp(c, 9));
        b.setStateListAnimator(null);
        return b;
    }

    static TextView chip(Context c, String label, int bg, int fg) {
        TextView t = text(c, label, 11, fg, true);
        t.setBackground(rounded(bg, 999, c));
        t.setPadding(dp(c, 11), dp(c, 6), dp(c, 11), dp(c, 6));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    static LinearLayout.LayoutParams matchWrap(Context c, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, topDp);
        return p;
    }

    static android.widget.ImageView circlePhoto(Context c, int sizeDp) {
        return Ui.circlePhoto(c, sizeDp);
    }

    static android.widget.ImageView thumb(Context c, PackStore.PackRef ref,
                                           Sticker sticker, int sizeDp) {
        return Ui.thumb(c, ref, sticker, sizeDp);
    }

    static String stickerLabel(Sticker sticker) {
        return Ui.stickerLabel(sticker);
    }
}
