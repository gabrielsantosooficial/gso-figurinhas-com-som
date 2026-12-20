package com.gabrielsantosooficial.figurinhas;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Intent;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Abertura animada com a foto dele e som curto de abertura.
 *
 * Defensiva por desenho: qualquer falha de recurso, animação ou áudio
 * cai direto na tela seguinte. A abertura nunca pode derrubar o app.
 */
public class SplashActivity extends BaseActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer openingSound;
    private boolean navigated;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            if (getSupportActionBar() != null) getSupportActionBar().hide();
        } catch (Throwable ignored) {
        }
        try {
            PackStore.migratePersonalPacks(this);
        } catch (Throwable ignored) {
            // Migração é oportunista; nunca bloqueia a abertura.
        }
        try {
            buildSplash();
            playOpeningSound();
            handler.postDelayed(this::goNext, 1750);
        } catch (Throwable t) {
            goNext();
        }
    }

    private void buildSplash() {
        FrameLayout root = new FrameLayout(this);
        root.setBackground(Ui.gradient(Ui.DARK, Ui.GREEN_DARK, 0, this));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        root.addView(center, centerParams);

        ImageView photo = Ui.circlePhoto(this, 168);
        photo.setElevation(Ui.dp(this, 12));
        center.addView(photo);

        TextView name = Ui.text(this, "Gabriel Santos", 34, Color.WHITE, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, Ui.dp(this, 22), 0, 0);
        center.addView(name);

        TextView official = Ui.text(this, "O F I C I A L", 16, Ui.GREEN_BRIGHT, true);
        official.setGravity(Gravity.CENTER);
        official.setPadding(0, Ui.dp(this, 4), 0, 0);
        center.addView(official);

        TextView tagline = Ui.text(this, "Figurinhas com som para o seu WhatsApp",
                15, Color.parseColor("#C8E6D5"), false);
        tagline.setGravity(Gravity.CENTER);
        tagline.setPadding(Ui.dp(this, 32), Ui.dp(this, 12), Ui.dp(this, 32), 0);
        center.addView(tagline);

        LinearLayout dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER);
        dots.setPadding(0, Ui.dp(this, 30), 0, 0);
        final View[] dotViews = new View[3];
        for (int i = 0; i < 3; i++) {
            View dot = new View(this);
            int s = Ui.dp(this, 9);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(s, s);
            p.leftMargin = Ui.dp(this, 5);
            p.rightMargin = Ui.dp(this, 5);
            dot.setLayoutParams(p);
            dot.setBackground(Ui.rounded(Ui.GREEN_BRIGHT, 999, this));
            dots.addView(dot);
            dotViews[i] = dot;
        }
        center.addView(dots);

        TextView handle = Ui.text(this, "@gabriel_santosooficial", 13,
                Color.parseColor("#8FB8A8"), false);
        handle.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams handleParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        handleParams.bottomMargin = Ui.dp(this, 36);
        root.addView(handle, handleParams);

        setContentView(root);

        photo.setScaleX(0.55f);
        photo.setScaleY(0.55f);
        photo.setAlpha(0f);
        AnimatorSet photoAnim = new AnimatorSet();
        photoAnim.playTogether(
                ObjectAnimator.ofFloat(photo, "scaleX", 0.55f, 1f),
                ObjectAnimator.ofFloat(photo, "scaleY", 0.55f, 1f),
                ObjectAnimator.ofFloat(photo, "alpha", 0f, 1f));
        photoAnim.setDuration(750);
        photoAnim.setInterpolator(new OvershootInterpolator(1.4f));
        photoAnim.start();

        for (View v : new View[]{name, official, tagline}) {
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(this, 26));
            v.animate().alpha(1f).translationY(0f).setStartDelay(320)
                    .setDuration(560)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        for (int i = 0; i < dotViews.length; i++) {
            ObjectAnimator pulse = ObjectAnimator.ofFloat(
                    dotViews[i], "alpha", 0.25f, 1f);
            pulse.setDuration(420);
            pulse.setStartDelay(i * 160L);
            pulse.setRepeatCount(3);
            pulse.setRepeatMode(ObjectAnimator.REVERSE);
            pulse.start();
        }
    }

    /** Jingle curto de abertura; falha de áudio nunca atrasa a abertura. */
    private void playOpeningSound() {
        try {
            if (!AppState.openingSoundEnabled(this)) return;
            openingSound = MediaPlayer.create(this, R.raw.abertura);
            if (openingSound == null) return;
            openingSound.setVolume(0.8f, 0.8f);
            openingSound.setOnCompletionListener(mp -> releaseSound());
            openingSound.setOnErrorListener((mp, what, extra) -> {
                releaseSound();
                return true;
            });
            openingSound.start();
        } catch (Throwable t) {
            releaseSound();
        }
    }

    private void releaseSound() {
        try {
            if (openingSound != null) {
                openingSound.release();
            }
        } catch (Throwable ignored) {
        }
        openingSound = null;
    }

    private void goNext() {
        if (navigated || isFinishing()) return;
        navigated = true;
        handler.removeCallbacksAndMessages(null);
        try {
            boolean firstRun;
            try {
                firstRun = AppState.isFirstRun(this);
            } catch (Throwable t) {
                firstRun = false;
            }
            startActivity(new Intent(this, firstRun
                    ? WelcomeActivity.class : HomeActivity.class));
            overridePendingTransition(android.R.anim.fade_in,
                    android.R.anim.fade_out);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(this, HomeActivity.class));
            } catch (Throwable ignored) {
            }
        }
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        releaseSound();
        super.onDestroy();
    }
}
