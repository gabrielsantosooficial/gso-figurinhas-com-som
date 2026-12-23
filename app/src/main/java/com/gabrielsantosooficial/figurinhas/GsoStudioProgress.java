package com.gabrielsantosooficial.figurinhas;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** GSO Studio: visualização de vídeo que se transforma em figurinha. */
final class GsoStudioProgress {
    private static final int BG = Color.rgb(11, 20, 26);
    private static final int PANEL = Color.rgb(21, 36, 34);
    private static final int MUTED = Color.rgb(177, 198, 190);
    private static final int GREEN = Color.rgb(37, 211, 102);
    private static final int TEAL = Color.rgb(18, 140, 126);
    private final Dialog dialog;
    private final TextView stage;
    private final TextView detail;
    private final TextView soundButton;
    private MediaPlayer player;
    private boolean playing;

    GsoStudioProgress(Activity activity, String title, String message,
                      Bitmap preview, Uri sourceVideo) {
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(activity, 20), dp(activity, 22),
                dp(activity, 20), dp(activity, 20));
        GradientDrawable rootBg = round(BG, dp(activity, 26));
        rootBg.setStroke(dp(activity, 1), Color.rgb(48, 83, 75));
        root.setBackground(rootBg);
        root.setElevation(dp(activity, 18));

        TextView brand = text(activity, "GSO  /  STUDIO", 11, GREEN, true);
        brand.setLetterSpacing(.18f);
        root.addView(brand);

        TextView heading = text(activity, "Seu vídeo está virando\numa figurinha", 21,
                Color.WHITE, true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, dp(activity, 9), 0, dp(activity, 5));
        root.addView(heading);

        TextView subtitle = text(activity, "Do vídeo original ao formato pronto para compartilhar.",
                12, MUTED, false);
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle);

        FrameLayout stageFrame = new FrameLayout(activity);
        LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                -1, dp(activity, 224));
        frameParams.topMargin = dp(activity, 18);
        frameParams.bottomMargin = dp(activity, 14);
        stageFrame.setLayoutParams(frameParams);
        stageFrame.setBackground(round(PANEL, dp(activity, 22)));

        LinearLayout flow = new LinearLayout(activity);
        flow.setGravity(Gravity.CENTER);
        flow.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams flowParams = new FrameLayout.LayoutParams(
                -1, dp(activity, 166), Gravity.CENTER);
        stageFrame.addView(flow, flowParams);

        FrameLayout videoTile = makeVideoTile(activity, preview);
        LinearLayout.LayoutParams videoParams = new LinearLayout.LayoutParams(
                dp(activity, 124), dp(activity, 132));
        flow.addView(videoTile, videoParams);

        TextView arrow = text(activity, "›", 42, GREEN, true);
        arrow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(
                dp(activity, 30), dp(activity, 54));
        arrowParams.leftMargin = dp(activity, 2);
        arrowParams.rightMargin = dp(activity, 2);
        flow.addView(arrow, arrowParams);

        FrameLayout stickerTile = makeStickerTile(activity, preview);
        LinearLayout.LayoutParams stickerParams = new LinearLayout.LayoutParams(
                dp(activity, 108), dp(activity, 108));
        flow.addView(stickerTile, stickerParams);

        TextView sourceLabel = text(activity, "VÍDEO ORIGINAL", 9, MUTED, true);
        FrameLayout.LayoutParams sourceLabelParams = new FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.LEFT);
        sourceLabelParams.leftMargin = dp(activity, 18);
        sourceLabelParams.bottomMargin = dp(activity, 12);
        stageFrame.addView(sourceLabel, sourceLabelParams);

        TextView outputLabel = text(activity, "FIGURINHA", 9, GREEN, true);
        FrameLayout.LayoutParams outputLabelParams = new FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.RIGHT);
        outputLabelParams.rightMargin = dp(activity, 18);
        outputLabelParams.bottomMargin = dp(activity, 12);
        stageFrame.addView(outputLabel, outputLabelParams);
        root.addView(stageFrame);

        // A saída entra como figurinha, ganhando escala e alinhamento enquanto
        // o vídeo original permanece visível como origem da transformação.
        stickerTile.setScaleX(.72f);
        stickerTile.setScaleY(.72f);
        stickerTile.setRotation(-7f);
        stickerTile.setTranslationX(-dp(activity, 26));
        stickerTile.animate().scaleX(1f).scaleY(1f).rotation(0f)
                .translationX(0f).setDuration(720)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> stickerTile.animate().scaleX(.96f).scaleY(.96f)
                        .setDuration(950).setInterpolator(
                                new AccelerateDecelerateInterpolator())
                        .withEndAction(() -> stickerTile.animate().scaleX(1f).scaleY(1f)
                                .setDuration(950).start()).start()).start();
        videoTile.animate().translationY(-dp(activity, 3)).setDuration(850)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> videoTile.animate().translationY(0)
                        .setDuration(850).start()).start();
        arrow.animate().alpha(.35f).setDuration(500)
                .withEndAction(() -> arrow.animate().alpha(1f).setDuration(500).start()).start();

        soundButton = text(activity, "▶   Ouvir áudio original", 12, GREEN, true);
        soundButton.setGravity(Gravity.CENTER);
        soundButton.setPadding(dp(activity, 14), dp(activity, 10),
                dp(activity, 14), dp(activity, 10));
        soundButton.setBackground(round(Color.rgb(24, 48, 42), dp(activity, 99)));
        LinearLayout.LayoutParams soundParams = new LinearLayout.LayoutParams(-2, -2);
        soundParams.bottomMargin = dp(activity, 14);
        root.addView(soundButton, soundParams);
        soundButton.setOnClickListener(v -> toggleAudio(activity, sourceVideo));

        stage = text(activity, "LENDO O VÍDEO E SELECIONANDO O TRECHO", 10, GREEN, true);
        stage.setGravity(Gravity.CENTER);
        stage.setLetterSpacing(.08f);
        root.addView(stage);

        ProgressBar bar = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(GREEN));
        }
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(-1, dp(activity, 6));
        barParams.topMargin = dp(activity, 12);
        root.addView(bar, barParams);

        detail = text(activity, message, 12, MUTED, false);
        detail.setGravity(Gravity.CENTER);
        detail.setPadding(0, dp(activity, 11), 0, 0);
        root.addView(detail);

        TextView footer = text(activity, "GABRIEL SANTOS OFICIAL", 9,
                Color.rgb(128, 159, 148), true);
        footer.setGravity(Gravity.CENTER);
        footer.setLetterSpacing(.18f);
        footer.setPadding(0, dp(activity, 16), 0, 0);
        root.addView(footer);

        dialog.setContentView(root);
        dialog.setOnDismissListener(d -> stopAudio());
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            lp.gravity = Gravity.CENTER;
            lp.dimAmount = .72f;
            window.setAttributes(lp);
        }
        root.setAlpha(0f);
        root.setScaleX(.97f);
        root.setScaleY(.97f);
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).start();
    }

    private FrameLayout makeVideoTile(Activity activity, Bitmap preview) {
        FrameLayout tile = new FrameLayout(activity);
        GradientDrawable bg = round(Color.rgb(7, 14, 17), dp(activity, 15));
        bg.setStroke(dp(activity, 2), TEAL);
        tile.setBackground(bg);
        tile.setClipToOutline(true);

        ImageView image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (preview != null) image.setImageBitmap(preview);
        FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(-1, -1);
        imageParams.setMargins(dp(activity, 4), dp(activity, 4), dp(activity, 4), dp(activity, 20));
        tile.addView(image, imageParams);

        View shade = new View(activity);
        shade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.TRANSPARENT, Color.argb(190, 0, 0, 0)}));
        tile.addView(shade, imageParams);

        TextView play = text(activity, "▶", 20, Color.WHITE, true);
        play.setGravity(Gravity.CENTER);
        play.setBackground(round(Color.argb(165, 5, 20, 18), dp(activity, 99)));
        FrameLayout.LayoutParams playParams = new FrameLayout.LayoutParams(
                dp(activity, 42), dp(activity, 42), Gravity.CENTER);
        tile.addView(play, playParams);

        LinearLayout filmstrip = new LinearLayout(activity);
        filmstrip.setOrientation(LinearLayout.HORIZONTAL);
        filmstrip.setGravity(Gravity.CENTER_VERTICAL);
        filmstrip.setBackgroundColor(Color.rgb(4, 12, 14));
        FrameLayout.LayoutParams stripParams = new FrameLayout.LayoutParams(
                -1, dp(activity, 20), Gravity.BOTTOM);
        tile.addView(filmstrip, stripParams);
        for (int i = 0; i < 5; i++) {
            View frame = new View(activity);
            GradientDrawable frameBg = round(i == 2 ? GREEN : Color.rgb(93, 122, 112), dp(activity, 3));
            frame.setBackground(frameBg);
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, dp(activity, 5), 1f);
            fp.setMargins(dp(activity, 3), 0, dp(activity, 3), 0);
            filmstrip.addView(frame, fp);
        }
        return tile;
    }

    private FrameLayout makeStickerTile(Activity activity, Bitmap preview) {
        FrameLayout tile = new FrameLayout(activity);
        tile.setBackground(round(Color.WHITE, dp(activity, 18)));
        tile.setElevation(dp(activity, 10));
        View checker = new View(activity);
        checker.setBackground(new CheckerboardDrawable());
        FrameLayout.LayoutParams checkerParams = new FrameLayout.LayoutParams(-1, -1);
        checkerParams.setMargins(dp(activity, 4), dp(activity, 4), dp(activity, 4), dp(activity, 4));
        tile.addView(checker, checkerParams);

        ImageView image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (preview != null) image.setImageBitmap(preview);
        FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(-1, -1);
        int inset = dp(activity, 7);
        imageParams.setMargins(inset, inset, inset, inset);
        tile.addView(image, imageParams);

        View border = new View(activity);
        GradientDrawable stroke = round(Color.TRANSPARENT, dp(activity, 18));
        stroke.setStroke(dp(activity, 3), GREEN);
        border.setBackground(stroke);
        tile.addView(border, new FrameLayout.LayoutParams(-1, -1));
        return tile;
    }

    void setMessage(String message) {
        if (detail == null) return;
        detail.setText(message);
        String lower = message == null ? "" : message.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("quadro") || lower.contains("vídeo") || lower.contains("video")) {
            stage.setText("TRANSFORMANDO O VÍDEO EM QUADROS");
        } else if (lower.contains("som") || lower.contains("áudio")) {
            stage.setText("PREPARANDO O ÁUDIO ORIGINAL");
        } else if (lower.contains("figurinha") || lower.contains("final")) {
            stage.setText("FINALIZANDO A FIGURINHA");
        } else {
            stage.setText("PROCESSANDO SUA CRIAÇÃO");
        }
    }

    void dismiss() {
        stopAudio();
        try { dialog.dismiss(); } catch (Exception ignored) { }
    }

    private void toggleAudio(Activity activity, Uri uri) {
        if (playing) {
            stopAudio();
            soundButton.setText("▶   Ouvir áudio original");
            return;
        }
        if (uri == null) return;
        try {
            player = new MediaPlayer();
            player.setDataSource(activity, uri);
            player.setOnCompletionListener(mp -> {
                stopAudio();
                soundButton.setText("▶   Ouvir áudio original");
            });
            player.prepare();
            player.start();
            playing = true;
            soundButton.setText("Ⅱ   Pausar áudio");
        } catch (Exception e) {
            stopAudio();
            soundButton.setText("Áudio indisponível na prévia");
        }
    }

    private void stopAudio() {
        try {
            if (player != null) {
                if (player.isPlaying()) player.stop();
                player.release();
            }
        } catch (Exception ignored) { }
        player = null;
        playing = false;
    }

    private static TextView text(Activity a, String value, float size,
                                 int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setTypeface(android.graphics.Typeface.create("sans-serif",
                bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
        return t;
    }

    private static GradientDrawable round(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private static int dp(Activity a, int value) {
        return (int) (value * a.getResources().getDisplayMetrics().density + .5f);
    }

    private static final class CheckerboardDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            int cell = Math.max(8, b.width() / 8);
            for (int y = b.top; y < b.bottom; y += cell) {
                for (int x = b.left; x < b.right; x += cell) {
                    paint.setColor((((x - b.left) / cell + (y - b.top) / cell) % 2 == 0)
                            ? Color.rgb(236, 242, 239) : Color.rgb(203, 218, 211));
                    canvas.drawRect(x, y, Math.min(x + cell, b.right),
                            Math.min(y + cell, b.bottom), paint);
                }
            }
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) {
            paint.setColorFilter(filter);
        }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }
}
