package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.facebook.drawee.view.SimpleDraweeView;

import java.io.File;

/** Design system da v7: verde refinado, cartões, tipografia forte. */
final class Ui {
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

    private Ui() {
    }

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

    static TextView text(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(rounded(Color.WHITE, 24, c));
        l.setElevation(dp(c, 2));
        int p = dp(c, 18);
        l.setPadding(p, p, p, p);
        return l;
    }

    static Button primary(Context c, String label) {
        Button b = new Button(c);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(16);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setAllCaps(false);
        b.setBackground(gradient(GREEN, Color.parseColor("#1DA851"), 999, c));
        b.setMinHeight(dp(c, 56));
        b.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 12));
        return b;
    }

    static Button outline(Context c, String label) {
        Button b = new Button(c);
        b.setText(label);
        b.setTextColor(GREEN_DARK);
        b.setTextSize(15);
        b.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        b.setAllCaps(false);
        GradientDrawable d = rounded(Color.WHITE, 999, c);
        d.setStroke(dp(c, 2), GREEN);
        b.setBackground(d);
        b.setMinHeight(dp(c, 52));
        b.setPadding(dp(c, 18), dp(c, 10), dp(c, 18), dp(c, 10));
        return b;
    }

    static Button gold(Context c, String label) {
        Button b = primary(c, label);
        b.setTextColor(Color.parseColor("#4A3200"));
        b.setBackground(gradient(Color.parseColor("#FFE082"), GOLD, 999, c));
        return b;
    }

    static TextView chip(Context c, String label, int bg, int fg) {
        TextView t = text(c, label, 12, fg, true);
        t.setBackground(rounded(bg, 999, c));
        t.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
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

    static View spacer(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, hDp)));
        return v;
    }

    /** Foto circular com anel verde. */
    static ImageView circlePhoto(Context c, int sizeDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(R.drawable.foto_gabriel);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            iv.setClipToOutline(true);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
        }
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            GradientDrawable ring = new GradientDrawable();
            ring.setShape(GradientDrawable.OVAL);
            ring.setStroke(dp(c, 3), GREEN_BRIGHT);
            iv.setForeground(ring);
        }
        return iv;
    }

    /** Miniatura animada da figurinha (Fresco), arquivo local ou provider. */
    static SimpleDraweeView thumb(Context c, PackStore.PackRef ref, Sticker sticker, int sizeDp) {
        SimpleDraweeView v = new SimpleDraweeView(c);
        int size = dp(c, sizeDp);
        v.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        v.setBackground(rounded(MINT, 18, c));
        Uri uri;
        if (ref.source == PackStore.Source.USER && ref.dir != null) {
            uri = Uri.fromFile(new File(ref.dir, sticker.imageFileName));
        } else {
            uri = StickerPackLoader.getStickerAssetUri(ref.pack.identifier, sticker.imageFileName);
        }
        v.setImageURI(uri);
        return v;
    }

    static String stickerLabel(Sticker sticker) {
        if (PackStore.isSeedSticker(sticker)) {
            return officialLabel(sticker.imageFileName);
        }
        String a = sticker.accessibilityText;
        if (a != null && !a.trim().isEmpty()
                && !"Figurinha criada no app.".equals(a.trim())) {
            return a.trim();
        }
        return "Figurinha criada por você";
    }

    static String officialLabel(String imageFileName) {
        if (imageFileName.contains("coringa")) return "Coringa rindo";
        if (imageFileName.contains("acordar2")) return "Acordar do seu lado 2";
        if (imageFileName.contains("acordar")) return "Acordar do seu lado";
        if (imageFileName.contains("cebola")) return "Por que a cebola faz chorar";
        if (imageFileName.contains("bocejo")) return "Por que bocejamos";
        if (imageFileName.contains("soluco")) return "Por que temos soluço";
        return "Figurinha oficial";
    }
}
