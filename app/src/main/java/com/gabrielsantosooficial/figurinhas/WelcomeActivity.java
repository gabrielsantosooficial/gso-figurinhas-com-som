package com.gabrielsantosooficial.figurinhas;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;


/**
 * Primeira abertura: boas-vindas e convite ao canal do WhatsApp,
 * nessa ordem e uma única vez. Sem pedido de permissão.
 */
public class WelcomeActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) getSupportActionBar().hide();

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Ui.dp(this, 22);
        content.setPadding(pad, Ui.dp(this, 40), pad, Ui.dp(this, 32));
        scroll.addView(content);

        content.addView(Ui.circlePhoto(this, 132));

        TextView title = Ui.text(this, "Bem-vindo ao\nGabriel Santos Oficial",
                30, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 20), 0, 0);
        content.addView(title);

        TextView sub = Ui.text(this,
                "O app oficial de figurinhas com som. Crie as suas a partir "
                        + "de vídeos, vote nas melhores e mande no WhatsApp "
                        + "com o som tocando na própria figurinha.",
                16, Ui.MUTED, false);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), 0);
        content.addView(sub);

        LinearLayout features = Ui.card(this);
        features.setLayoutParams(Ui.matchWrap(this, 26));
        addFeature(features, R.drawable.ic_sound, "Figurinha com som",
                "Vídeo vira figurinha animada e o som vai junto.");
        addFeature(features, R.drawable.ic_heart, "Central de votação",
                "Vote nas suas favoritas; as melhores vão para o canal.");
        addFeature(features, R.drawable.ic_video, "Editor profissional",
                "Estática, animada ou com som, direto do seu vídeo.");
        content.addView(features);

        Button start = Ui.primary(this, "Começar agora");
        start.setLayoutParams(Ui.matchWrap(this, 26));
        start.setOnClickListener(v -> showChannelInvite());
        content.addView(start);

        TextView handle = Ui.text(this, "@gabriel_santosooficial", 13, Ui.MUTED, false);
        handle.setGravity(Gravity.CENTER);
        handle.setPadding(0, Ui.dp(this, 16), 0, 0);
        content.addView(handle);

        setContentView(scroll);
    }

    private void addFeature(LinearLayout parent, int icon, String title, String body) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));

        TextView badge = new TextView(this);
        int s = Ui.dp(this, 48);
        badge.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        badge.setBackground(Ui.rounded(Ui.MINT, 16, this));
        badge.setCompoundDrawablesWithIntrinsicBounds(icon, 0, 0, 0);
        badge.setGravity(Gravity.CENTER);
        row.addView(badge);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 14), 0, 0, 0);
        texts.addView(Ui.text(this, title, 16, Ui.INK, true));
        TextView b = Ui.text(this, body, 14, Ui.MUTED, false);
        b.setPadding(0, Ui.dp(this, 2), 0, 0);
        texts.addView(b);
        row.addView(texts);
        parent.addView(row);
    }

    /**
     * Convite ao canal em pop-up PERSONALIZADO do app (não é o diálogo
     * nativo do Android): cartão arredondado, foto, botão de fechar (X),
     * seguir canal e "agora não".
     */
    private void showChannelInvite() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        FrameLayout frame = new FrameLayout(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.rounded(Color.WHITE, 28, this));
        int pad = Ui.dp(this, 24);
        card.setPadding(pad, Ui.dp(this, 26), pad, pad);
        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        int margin = Ui.dp(this, 22);
        cardParams.setMargins(margin, margin, margin, margin);
        frame.addView(card, cardParams);

        card.addView(Ui.circlePhoto(this, 92));

        TextView title = Ui.text(this, "Siga nosso canal no WhatsApp",
                21, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 16), 0, 0);
        card.addView(title);

        TextView body = Ui.text(this,
                "Figurinhas com som todo dia, enquetes e as vencedoras da "
                        + "votação do app, direto no canal \"Gabriel Santos "
                        + "Oficial | Figurinhas Com Som\".",
                15, Ui.MUTED, false);
        body.setGravity(Gravity.CENTER);
        body.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), 0);
        card.addView(body);

        Button follow = Ui.primary(this, "Seguir o canal");
        follow.setLayoutParams(Ui.matchWrap(this, 20));
        follow.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_heart, 0, 0, 0);
        follow.setCompoundDrawablePadding(Ui.dp(this, 8));
        follow.setOnClickListener(v -> {
            AppState.markChannelChoice(this, true);
            dialog.dismiss();
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(AppState.CHANNEL_URL)));
            } catch (Exception e) {
                Sheets.banner(this, "Não consegui abrir o WhatsApp.");
            }
            enterApp();
        });
        card.addView(follow);

        Button later = Ui.outline(this, "Agora não");
        later.setLayoutParams(Ui.matchWrap(this, 10));
        later.setOnClickListener(v -> {
            AppState.markChannelChoice(this, false);
            dialog.dismiss();
            enterApp();
        });
        card.addView(later);

        // Botão de fechar (X) no canto do cartão.
        TextView close = new TextView(this);
        int cs = Ui.dp(this, 38);
        FrameLayout.LayoutParams closeParams =
                new FrameLayout.LayoutParams(cs, cs, Gravity.TOP | Gravity.END);
        closeParams.setMargins(0, Ui.dp(this, 30), Ui.dp(this, 30), 0);
        close.setLayoutParams(closeParams);
        close.setBackground(Ui.rounded(Ui.MINT, 999, this));
        close.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_close, 0, 0, 0);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Fechar");
        close.setOnClickListener(v -> {
            AppState.markChannelChoice(this, false);
            dialog.dismiss();
            enterApp();
        });
        frame.addView(close);

        dialog.setContentView(frame);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setLayout(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
        frame.setAlpha(0f);
        frame.setScaleX(0.92f);
        frame.setScaleY(0.92f);
        frame.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(260).start();
    }

    private void enterApp() {
        AppState.markWelcomeDone(this);
        startActivity(new Intent(this, HomeActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
