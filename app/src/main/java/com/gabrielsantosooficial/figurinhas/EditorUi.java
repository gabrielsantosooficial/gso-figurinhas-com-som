package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Sistema visual original do editor GSO Studio: carvão, violeta e superfícies profundas. */
final class EditorUi {
    static final int BG = Color.rgb(9, 8, 18);
    static final int INK = Color.rgb(247, 244, 255);
    static final int MUTED = Color.rgb(174, 166, 195);
    static final int GREEN = Color.rgb(160, 86, 255);
    static final int GREEN_DARK = Color.rgb(202, 169, 255);
    static final int GREEN_BRIGHT = Color.rgb(190, 125, 255);
    static final int DARK = Color.rgb(17, 13, 30);
    static final int MINT = Color.rgb(29, 21, 48);
    static final int GOLD = Color.rgb(255, 204, 112);
    static final int LINE = Color.rgb(62, 47, 88);
    static final int RED = Color.rgb(255, 112, 143);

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
                GradientDrawable.Orientation.LEFT_RIGHT, new int[]{c1, c2});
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
        GradientDrawable bg = rounded(Color.rgb(22, 17, 35), 22, c);
        bg.setStroke(dp(c, 1), LINE);
        l.setBackground(bg);
        l.setElevation(dp(c, 3));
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
        b.setBackground(gradient(Color.rgb(111, 43, 220),
                Color.rgb(173, 75, 255), 999, c));
        b.setMinHeight(dp(c, 54));
        b.setPadding(dp(c, 18), dp(c, 10), dp(c, 18), dp(c, 10));
        return b;
    }

    static Button outline(Context c, String label) {
        Button b = new Button(c);
        b.setText(label);
        b.setTextColor(GREEN_DARK);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setAllCaps(false);
        GradientDrawable d = rounded(Color.rgb(25, 19, 40), 999, c);
        d.setStroke(dp(c, 1), LINE);
        b.setBackground(d);
        b.setMinHeight(dp(c, 50));
        b.setPadding(dp(c, 15), dp(c, 9), dp(c, 15), dp(c, 9));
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
