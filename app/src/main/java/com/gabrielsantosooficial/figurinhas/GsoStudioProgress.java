package com.gabrielsantosooficial.figurinhas;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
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

import android.graphics.Bitmap;

/**
 * GSO Studio: apresentação animada do processamento. Não altera o arquivo
 * WebP/Opus nem o fluxo de publicação do pacote compatível com WhatsApp.
 */
final class GsoStudioProgress {
    private static final int BG = Color.rgb(12, 17, 29);
    private static final int PANEL = Color.rgb(23, 31, 49);
    private static final int MUTED = Color.rgb(174, 187, 211);
    private static final int MINT = Color.rgb(93, 231, 184);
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
        root.setPadding(dp(activity, 22), dp(activity, 24),
                dp(activity, 22), dp(activity, 22));
        root.setBackground(round(BG, dp(activity, 28)));
        root.setElevation(dp(activity, 18));

        TextView brand = text(activity, "GSO  /  STUDIO", 11, MINT, true);
        brand.setLetterSpacing(.16f);
        root.addView(brand);

        TextView heading = text(activity, "Seu vídeo está virando\nfigurinha", 21,
                Color.WHITE, true);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, dp(activity, 9), 0, dp(activity, 5));
        root.addView(heading);

        TextView subtitle = text(activity, "Acompanhe a transformação em tempo real",
                12, MUTED, false);
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle);

        FrameLayout stageFrame = new FrameLayout(activity);
        LinearLayout.LayoutParams frameParams = new LinearLayout.LayoutParams(
                -1, dp(activity, 206));
        frameParams.topMargin = dp(activity, 20);
        frameParams.bottomMargin = dp(activity, 15);
        stageFrame.setLayoutParams(frameParams);
        stageFrame.setBackground(round(PANEL, dp(activity, 22)));

        // Linha de transformação: vídeo -> partículas -> figurinha.
        LinearLayout flow = new LinearLayout(activity);
        flow.setGravity(Gravity.CENTER);
        flow.setOrientation(LinearLayout.HORIZONTAL);
        FrameLayout.LayoutParams flowParams = new FrameLayout.LayoutParams(
                -1, dp(activity, 150), Gravity.CENTER);
        stageFrame.addView(flow, flowParams);

        FrameLayout mediaTile = new FrameLayout(activity);
        mediaTile.setBackground(round(Color.WHITE, dp(activity, 18)));
        mediaTile.setElevation(dp(activity, 7));
        LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(
                dp(activity, 116), dp(activity, 116));
        mediaTile.setLayoutParams(tileParams);
        ImageView image = new ImageView(activity);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackground(round(Color.WHITE, dp(activity, 16)));
        if (preview != null) image.setImageBitmap(preview);
        else image.setImageResource(R.drawable.ic_video);
        FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(
                -1, -1);
        int inset = dp(activity, 5);
        imageParams.setMargins(inset, inset, inset, inset);
        mediaTile.addView(image, imageParams);
        flow.addView(mediaTile);

        TextView transform = text(activity, "✦", 25, MINT, true);
        transform.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams transformParams = new LinearLayout.LayoutParams(
                dp(activity, 42), dp(activity, 42));
        transformParams.leftMargin = dp(activity, 4);
        transformParams.rightMargin = dp(activity, 4);
        flow.addView(transform, transformParams);

        FrameLayout stickerTile = new FrameLayout(activity);
        GradientDrawable stickerBg = round(Color.WHITE, dp(activity, 22));
        stickerBg.setStroke(dp(activity, 3), Color.WHITE);
        stickerTile.setBackground(stickerBg);
        stickerTile.setElevation(dp(activity, 9));
        LinearLayout.LayoutParams stickerParams = new LinearLayout.LayoutParams(
                dp(activity, 104), dp(activity, 104));
        stickerTile.setLayoutParams(stickerParams);
        ImageView stickerImage = new ImageView(activity);
        stickerImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (preview != null) stickerImage.setImageBitmap(preview);
        else stickerImage.setImageResource(R.drawable.ic_image);
        FrameLayout.LayoutParams stickerImageParams = new FrameLayout.LayoutParams(
                -1, -1);
        stickerImageParams.setMargins(dp(activity, 7), dp(activity, 7),
                dp(activity, 7), dp(activity, 7));
        stickerTile.addView(stickerImage, stickerImageParams);
        flow.addView(stickerTile);

        // O selo de áudio representa a faixa associada à figurinha.
        TextView audioPill = text(activity, "◖))  ÁUDIO ORIGINAL", 10,
                Color.WHITE, true);
        audioPill.setGravity(Gravity.CENTER);
        audioPill.setPadding(dp(activity, 11), dp(activity, 8),
                dp(activity, 11), dp(activity, 8));
        audioPill.setBackground(round(Color.rgb(39, 91, 78), dp(activity, 99)));
        FrameLayout.LayoutParams audioParams = new FrameLayout.LayoutParams(
                -2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        audioParams.bottomMargin = dp(activity, 12);
        stageFrame.addView(audioPill, audioParams);
        root.addView(stageFrame);

        // Movimento discreto contínuo, sem interferir na conversão.
        mediaTile.setRotation(-3f);
        mediaTile.animate().rotation(2f).setDuration(1500)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> mediaTile.animate().rotation(-3f).setDuration(1500)
                        .setInterpolator(new AccelerateDecelerateInterpolator()).start())
                .start();
        stickerTile.setScaleX(.92f);
        stickerTile.setScaleY(.92f);
        stickerTile.animate().scaleX(1f).scaleY(1f).setDuration(900)
                .setInterpolator(new AccelerateDecelerateInterpolator()).start();
        stickerTile.animate().rotation(3f).setDuration(1800)
                .setInterpolator(new AccelerateDecelerateInterpolator()).start();

        soundButton = text(activity, "▶  Ouvir áudio original", 12, MINT, true);
        soundButton.setGravity(Gravity.CENTER);
        soundButton.setPadding(dp(activity, 14), dp(activity, 10),
                dp(activity, 14), dp(activity, 10));
        soundButton.setBackground(round(Color.rgb(32, 48, 64), dp(activity, 99)));
        LinearLayout.LayoutParams soundParams = new LinearLayout.LayoutParams(-2, -2);
        soundParams.bottomMargin = dp(activity, 16);
        root.addView(soundButton, soundParams);
        soundButton.setOnClickListener(v -> toggleAudio(activity, sourceVideo));

        stage = text(activity, "PREPARANDO SUA CRIAÇÃO", 10, MINT, true);
        stage.setGravity(Gravity.CENTER);
        stage.setLetterSpacing(.12f);
        root.addView(stage);

        ProgressBar bar = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(MINT));
        }
        LinearLayout.LayoutParams barParams = new LinearLayout.LayoutParams(-1, dp(activity, 6));
        barParams.topMargin = dp(activity, 12);
        root.addView(bar, barParams);

        detail = text(activity, message, 12, MUTED, false);
        detail.setGravity(Gravity.CENTER);
        detail.setPadding(0, dp(activity, 12), 0, 0);
        root.addView(detail);

        TextView footer = text(activity, "GABRIEL SANTOS OFICIAL", 9,
                Color.rgb(105, 124, 153), true);
        footer.setGravity(Gravity.CENTER);
        footer.setLetterSpacing(.18f);
        footer.setPadding(0, dp(activity, 18), 0, 0);
        root.addView(footer);

        dialog.setContentView(root);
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
        root.setScaleX(.94f);
        root.setScaleY(.94f);
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).start();
    }

    void setMessage(String message) {
        if (detail == null) return;
        detail.setText(message);
        String lower = message == null ? "" : message.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("quadro") || lower.contains("gerando")) {
            stage.setText("TRANSFORMANDO VÍDEO");
        } else if (lower.contains("som") || lower.contains("áudio")) {
            stage.setText("PREPARANDO ÁUDIO");
        } else if (lower.contains("figurinha") || lower.contains("final")) {
            stage.setText("MONTANDO SUA FIGURINHA");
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
            soundButton.setText("▶  Ouvir áudio original");
            return;
        }
        if (uri == null) return;
        try {
            player = new MediaPlayer();
            player.setDataSource(activity, uri);
            player.setOnCompletionListener(mp -> {
                stopAudio();
                soundButton.setText("▶  Ouvir áudio original");
            });
            player.prepare();
            player.start();
            playing = true;
            soundButton.setText("Ⅱ  Pausar áudio");
        } catch (Exception e) {
            stopAudio();
            soundButton.setText("Áudio indisponível na prévia");
        }
    }

    private void stopAudio() {
        try {
            if (player != null) {
                player.stop();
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
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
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
}
