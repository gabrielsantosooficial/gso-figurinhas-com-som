package com.gabrielsantosooficial.figurinhas;

import android.app.Activity;
import android.animation.ObjectAnimator;
import android.view.animation.LinearInterpolator;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Cartões/folhas personalizados do app (v10): nenhum popup nativo do
 * Android — nada de diálogo padrão, progresso padrão ou toast. Tudo é
 * cartão próprio, arredondado, com botão de fechar quando faz sentido.
 */
final class Sheets {

    private Sheets() {
    }

    private static Dialog baseDialog(Activity activity) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new ColorDrawable(Color.TRANSPARENT));
        }
        return dialog;
    }

    private static LinearLayout card(Activity activity) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.rounded(Color.WHITE, 28, activity));
        card.setElevation(Ui.dp(activity, 12));
        int pad = Ui.dp(activity, 22);
        card.setPadding(pad, pad, pad, pad);
        int margin = Ui.dp(activity, 22);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(margin, margin, margin, margin);
        params.gravity = Gravity.CENTER;
        card.setLayoutParams(params);
        return card;
    }

    private static View closeButton(Activity activity, Dialog dialog) {
        TextView close = new TextView(activity);
        int size = Ui.dp(activity, 38);
        close.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        close.setBackground(Ui.rounded(Ui.MINT, 999, activity));
        close.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_close, 0, 0, 0);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Fechar");
        close.setOnClickListener(v -> dialog.dismiss());
        return close;
    }

    private static LinearLayout titleRow(Activity activity, Dialog dialog,
                                         String title, int titleColor) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = Ui.text(activity, title, 19, titleColor, true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(t);
        row.addView(closeButton(activity, dialog));
        return row;
    }

    /** Mensagem em cartão próprio, com fechar e botão principal. */
    static void message(Activity activity, String title, String body) {
        message(activity, title, body, "Entendi", null);
    }

    static void message(Activity activity, String title, String body,
                        String buttonLabel, Runnable onButton) {
        if (activity == null || activity.isFinishing()) return;
        Dialog dialog = baseDialog(activity);
        LinearLayout card = card(activity);
        card.addView(titleRow(activity, dialog, title, Ui.INK));
        TextView text = Ui.text(activity, body, 15, Ui.MUTED, false);
        text.setPadding(0, Ui.dp(activity, 12), 0, 0);
        card.addView(text);
        Button button = Ui.primary(activity, buttonLabel);
        button.setLayoutParams(Ui.matchWrap(activity, 20));
        button.setOnClickListener(v -> {
            dialog.dismiss();
            if (onButton != null) onButton.run();
        });
        card.addView(button);
        dialog.setContentView(card);
        dialog.show();
        animateIn(card, activity);
    }

    /** Confirmação em cartão próprio (excluir, zerar etc.). */
    static void confirm(Activity activity, String title, String body,
                        String confirmLabel, Runnable onConfirm) {
        if (activity == null || activity.isFinishing()) return;
        Dialog dialog = baseDialog(activity);
        LinearLayout card = card(activity);
        card.addView(titleRow(activity, dialog, title, Ui.INK));
        TextView text = Ui.text(activity, body, 15, Ui.MUTED, false);
        text.setPadding(0, Ui.dp(activity, 12), 0, 0);
        card.addView(text);

        Button confirm = Ui.primary(activity, confirmLabel);
        confirm.setLayoutParams(Ui.matchWrap(activity, 20));
        confirm.setOnClickListener(v -> {
            dialog.dismiss();
            if (onConfirm != null) onConfirm.run();
        });
        card.addView(confirm);

        Button cancel = Ui.outline(activity, "Cancelar");
        cancel.setLayoutParams(Ui.matchWrap(activity, 10));
        cancel.setOnClickListener(v -> dialog.dismiss());
        card.addView(cancel);

        dialog.setContentView(card);
        dialog.show();
        animateIn(card, activity);
    }

    /** Progresso em cartão próprio, com mensagem atualizável. */
    static final class Progress {
        private final Dialog dialog;
        private final TextView messageView;
        private final ProgressBar bar;

        private Progress(Dialog dialog, TextView messageView, ProgressBar bar) {
            this.dialog = dialog;
            this.messageView = messageView;
            this.bar = bar;
        }

        void setMessage(String message) {
            if (messageView != null) messageView.setText(message);
        }

        void setProgress(int percent) {
            if (bar != null) {
                bar.setIndeterminate(false);
                bar.setProgress(Math.max(0, Math.min(100, percent)));
            }
        }

        void dismiss() {
            try {
                dialog.dismiss();
            } catch (Exception ignored) {
            }
        }
    }

    static Progress progress(Activity activity, String title, String message) {
        Dialog dialog = baseDialog(activity);
        dialog.setCancelable(false);
        LinearLayout card = card(activity);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = Ui.text(activity, title, 19, Ui.INK, true);
        t.setGravity(Gravity.CENTER);
        card.addView(t);

        // Indicador circular animado, com pulso suave durante a conversão.
        FrameLayout animation = new FrameLayout(activity);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                Ui.dp(activity, 76), Ui.dp(activity, 76));
        ap.gravity = Gravity.CENTER_HORIZONTAL;
        ap.topMargin = Ui.dp(activity, 18);
        ap.bottomMargin = Ui.dp(activity, 8);
        animation.setLayoutParams(ap);
        ProgressBar spinner = new ProgressBar(activity);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(
                Ui.dp(activity, 64), Ui.dp(activity, 64), Gravity.CENTER);
        spinner.setLayoutParams(sp);
        spinner.setIndeterminate(true);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            spinner.setIndeterminateTintList(
                    android.content.res.ColorStateList.valueOf(Ui.GREEN));
        }
        animation.addView(spinner);
        TextView mark = Ui.text(activity, "G", 18, Ui.GREEN_DARK, true);
        mark.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(
                Ui.dp(activity, 34), Ui.dp(activity, 34), Gravity.CENTER);
        mark.setLayoutParams(mp);
        animation.addView(mark);
        card.addView(animation);
        ObjectAnimator pulse = ObjectAnimator.ofFloat(animation, "scaleX", 1f, 1.08f, 1f);
        pulse.setDuration(1100);
        pulse.setRepeatCount(ObjectAnimator.INFINITE);
        pulse.setInterpolator(new LinearInterpolator());
        pulse.start();
        ObjectAnimator pulseY = ObjectAnimator.ofFloat(animation, "scaleY", 1f, 1.08f, 1f);
        pulseY.setDuration(1100);
        pulseY.setRepeatCount(ObjectAnimator.INFINITE);
        pulseY.setInterpolator(new LinearInterpolator());
        pulseY.start();

        TextView stage = Ui.text(activity, "PROCESSANDO SUA FIGURINHA", 11,
                Ui.GREEN_DARK, true);
        stage.setGravity(Gravity.CENTER);
        stage.setLetterSpacing(0.08f);
        card.addView(stage);

        ProgressBar bar = new ProgressBar(activity, null,
                android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        bar.setMax(100);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 7));
        bp.topMargin = Ui.dp(activity, 16);
        bar.setLayoutParams(bp);
        card.addView(bar);
        TextView text = Ui.text(activity, message, 14, Ui.MUTED, false);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, Ui.dp(activity, 12), 0, 0);
        card.addView(text);
        dialog.setContentView(card);
        dialog.show();
        animateIn(card, activity);
        return new Progress(dialog, text, bar);
    }

    /**
     * Aviso rápido dentro do próprio app (substitui o toast nativo):
     * cartão escuro arredondado embaixo, some sozinho, com ação opcional
     * (ex.: Desfazer).
     */
    static void banner(Activity activity, String message) {
        banner(activity, message, null, null);
    }

    static void banner(Activity activity, String message,
                       String actionLabel, Runnable onAction) {
        if (activity == null || activity.isFinishing()) return;
        try {
            ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
            LinearLayout bar = new LinearLayout(activity);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setBackground(Ui.rounded(Ui.DARK, 20, activity));
            bar.setElevation(Ui.dp(activity, 12));
            int pad = Ui.dp(activity, 16);
            bar.setPadding(pad, Ui.dp(activity, 12), pad, Ui.dp(activity, 12));
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            int margin = Ui.dp(activity, 16);
            params.setMargins(margin, margin, margin, Ui.dp(activity, 96));
            params.gravity = Gravity.BOTTOM;
            bar.setLayoutParams(params);

            TextView text = Ui.text(activity, message, 14, Color.WHITE, false);
            text.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            bar.addView(text);

            if (actionLabel != null && onAction != null) {
                TextView action = Ui.text(activity, actionLabel, 14,
                        Ui.GREEN_BRIGHT, true);
                action.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 6),
                        Ui.dp(activity, 4), Ui.dp(activity, 6));
                action.setOnClickListener(v -> {
                    decor.removeView(bar);
                    onAction.run();
                });
                bar.addView(action);
            }
            decor.addView(bar);
            bar.setAlpha(0f);
            bar.setTranslationY(Ui.dp(activity, 24));
            bar.animate().alpha(1f).translationY(0f).setDuration(240).start();
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    bar.animate().alpha(0f).setDuration(220)
                            .withEndAction(() -> decor.removeView(bar)).start();
                } catch (Exception ignored) {
                }
            }, actionLabel != null ? 8000 : 3600);
        } catch (Exception ignored) {
        }
    }

    private static void animateIn(View card, Activity activity) {
        card.setAlpha(0f);
        card.setTranslationY(Ui.dp(activity, 28));
        card.animate().alpha(1f).translationY(0f).setDuration(260).start();
    }
}
