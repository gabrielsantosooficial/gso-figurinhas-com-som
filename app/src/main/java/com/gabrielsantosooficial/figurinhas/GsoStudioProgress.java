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

/** GSO Studio: anima a passagem do quadro completo para a moldura de figurinha. */
final class GsoStudioProgress {
    private static final int BG = Color.rgb(9, 8, 18);
    private static final int PANEL = Color.rgb(22, 17, 35);
    private static final int MUTED = Color.rgb(181, 171, 202);
    private static final int VIOLET = Color.rgb(174, 91, 255);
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
        rootBg.setStroke(dp(activity, 1), Color.rgb(67, 43, 103));
        root.setBackground(rootBg);
        root.setElevation(dp(activity, 18));

        TextView brand = text(activity, "GSO  /  STUDIO", 11, VIOLET, true);
        brand.setLetterSpacing(.18f);
        root.addView(brand);

        TextView heading = text(activity, "Seu conteúdo está virando\nfigurinha", 21,
                Color.WHITE, true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, dp(activity, 9), 0, dp(activity, 5));
        root.addView(heading);

        TextView subtitle = text(activity, "A imagem inteira. Em um novo formato.",
                12, MUTED, false);
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle);

        FrameLayout stageFrame = new FrameLayout(activity);
        LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                -1, dp(activity, 218));
        frameParams.topMargin = dp(activity, 18);
        frameParams.bottomMargin = dp(activity, 14);
        stageFrame.setLayoutParams(frameParams);
        stageFrame.setBackground(round(PANEL, dp(activity, 22)));

        LinearLayout flow = new LinearLayout(activity);
        flow.setGravity(Gravity.CENTER);
        flow.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams flowParams = new FrameLayout.LayoutParams(
                -1, dp(activity, 154), Gravity.CENTER);
        stageFrame.addView(flow, flowParams);

        FrameLayout sourceTile = makeTile(activity, preview, false);
        LinearLayout.LayoutParams sourceParams = new LinearLayout.LayoutParams(
                dp(activity, 116), dp(activity, 116));
        sourceTile.setLayoutParams(sourceParams);
        flow.addView(sourceTile);

        TextView arrow = text(activity, "›", 42, VIOLET, true);
        arrow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(
                dp(activity, 34), dp(activity, 54));
        arrowParams.leftMargin = dp(activity, 3);
        arrowParams.rightMargin = dp(activity, 3);
        flow.addView(arrow, arrowParams);

        FrameLayout stickerTile = makeTile(activity, preview, true);
        LinearLayout.LayoutParams stickerParams = new LinearLayout.LayoutParams(
                dp(activity, 108), dp(activity, 108));
        stickerTile.setLayoutParams(stickerParams);
        flow.addView(stickerTile);

        TextView sourceLabel = text(activity, "QUADRO ORIGINAL", 9, MUTED, true);
        FrameLayout.LayoutParams sourceLabelParams = new FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.LEFT);
        sourceLabelParams.leftMargin = dp(activity, 18);
        sourceLabelParams.bottomMargin = dp(activity, 12);
        stageFrame.addView(sourceLabel, sourceLabelParams);

        TextView outputLabel = text(activity, "FORMATO FIGURINHA", 9, VIOLET, true);
        FrameLayout.LayoutParams outputLabelParams = new FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.RIGHT);
        outputLabelParams.rightMargin = dp(activity, 18);
        outputLabelParams.bottomMargin = dp(activity, 12);
        stageFrame.addView(outputLabel, outputLabelParams);
        root.addView(stageFrame);

        // O quadro de saída pulsa como uma peça pronta, sem simular recorte de personagem.
        stickerTile.setScaleX(.86f);
        stickerTile.setScaleY(.86f);
        stickerTile.animate().scaleX(1f).scaleY(1f).setDuration(850)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> stickerTile.animate().scaleX(.94f).scaleY(.94f)
                        .setDuration(1100).setInterpolator(
                                new AccelerateDecelerateInterpolator())
                        .withEndAction(() -> stickerTile.animate().scaleX(1f).scaleY(1f)
                                .setDuration(1100).start()).start()).start();
        sourceTile.animate().translationY(-dp(activity, 4)).setDuration(900)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> sourceTile.animate().translationY(0)
                        .setDuration(900).start()).start();
        arrow.animate().alpha(.45f).setDuration(650)
                .withEndAction(() -> arrow.animate().alpha(1f).setDuration(650).start()).start();

        soundButton = text(activity, "▶   Ouvir áudio original", 12, VIOLET, true);
        soundButton.setGravity(Gravity.CENTER);
        soundButton.setPadding(dp(activity, 14), dp(activity, 10),
                dp(activity, 14), dp(activity, 10));
        soundButton.setBackground(round(Color.rgb(31, 22, 49), dp(activity, 99)));
        LinearLayout.LayoutParams soundParams = new LinearLayout.LayoutParams(-2, -2);
        soundParams.bottomMargin = dp(activity, 14);
        root.addView(soundButton, soundParams);
        soundButton.setOnClickListener(v -> toggleAudio(activity, sourceVideo));

        stage = text(activity, "TRANSFORMANDO O QUADRO INTEIRO", 10, VIOLET, true);
        stage.setGravity(Gravity.CENTER);
        stage.setLetterSpacing(.10f);
        root.addView(stage);

        ProgressBar bar = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(VIOLET));
        }
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(-1, dp(activity, 6));
        barParams.topMargin = dp(activity, 12);
        root.addView(bar, barParams);

        detail = text(activity, message, 12, MUTED, false);
        detail.setGravity(Gravity.CENTER);
        detail.setPadding(0, dp(activity, 11), 0, 0);
        root.addView(detail);

        TextView footer = text(activity, "GABRIEL SANTOS OFICIAL", 9,
                Color.rgb(111, 94, 143), true);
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
            lp.dimAmount = .78f;
            window.setAttributes(lp);
        }
        root.setAlpha(0f);
        root.setScaleX(.96f);
        root.setScaleY(.96f);
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(280).start();
    }

    private FrameLayout makeTile(Activity activity, Bitmap preview, boolean sticker) {
        FrameLayout tile = new FrameLayout(activity);
        tile.setElevation(dp(activity, sticker ? 10 : 5));
        if (sticker) {
            tile.setBackground(round(Color.WHITE, dp(activity, 18)));
            View checker = new View(activity);
            checker.setBackground(new CheckerboardDrawable());
            FrameLayout.LayoutParams checkerParams = new FrameLayout.LayoutParams(-1, -1);
            checkerParams.setMargins(dp(activity, 3), dp(activity, 3),
                    dp(activity, 3), dp(activity, 3));
            tile.addView(checker, checkerParams);
        } else {
            GradientDrawable border = round(Color.rgb(35, 25, 56), dp(activity, 16));
            border.setStroke(dp(activity, 2), VIOLET);
            tile.setBackground(border);
        }
        ImageView image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (preview != null) image.setImageBitmap(preview);
        else image.setImageResource(R.drawable.ic_video);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
        int inset = dp(activity, sticker ? 5 : 4);
        p.setMargins(inset, inset, inset, inset);
        tile.addView(image, p);
        if (sticker) {
            View border = new View(activity);
            GradientDrawable stroke = round(Color.TRANSPARENT, dp(activity, 18));
            stroke.setStroke(dp(activity, 3), Color.WHITE);
            border.setBackground(stroke);
            tile.addView(border, new FrameLayout.LayoutParams(-1, -1));
        }
        return tile;
    }

    void setMessage(String message) {
        if (detail == null) return;
        detail.setText(message);
        String lower = message == null ? "" : message.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("quadro") || lower.contains("gerando")) {
            stage.setText("TRANSFORMANDO O QUADRO INTEIRO");
        } else if (lower.contains("som") || lower.contains("áudio")) {
            stage.setText("PREPARANDO ÁUDIO ORIGINAL");
        } else if (lower.contains("figurinha") || lower.contains("final")) {
            stage.setText("FINALIZANDO SUA FIGURINHA");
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

    /** Xadrez leve para indicar a área externa da figurinha quadrada. */
    private static final class CheckerboardDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            int cell = Math.max(8, b.width() / 8);
            for (int y = b.top; y < b.bottom; y += cell) {
                for (int x = b.left; x < b.right; x += cell) {
                    paint.setColor((((x - b.left) / cell + (y - b.top) / cell) % 2 == 0)
                            ? Color.rgb(236, 232, 244) : Color.rgb(196, 188, 210));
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
