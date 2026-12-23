package com.gabrielsantosooficial.figurinhas;

import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.facebook.drawee.view.SimpleDraweeView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ProfileActivity extends AddStickerPackActivity {
    private LinearLayout content;
    private TextView status;
    private Button refresh;
    private final List<JSONObject> publications = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 18);
        content.setPadding(p, p, p, Ui.dp(this, 30));
        scroll.addView(content);
        setContentView(scroll);
        render();
        load();
    }

    private void render() {
        content.removeAllViews();
        LinearLayout header = Ui.card(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.addView(Ui.circlePhoto(this, 62));
        LinearLayout identity = new LinearLayout(this);
        identity.setOrientation(LinearLayout.VERTICAL);
        identity.setPadding(Ui.dp(this, 14), 0, 0, 0);
        identity.addView(Ui.text(this, "Meu perfil", 24, Ui.INK, true));
        identity.addView(Ui.text(this, "Gabriel Santos Oficial", 14, Ui.MUTED, false));
        identity.addView(Ui.text(this, "@gabriel_santosooficial", 12, Ui.GREEN_DARK, true));
        header.addView(identity);
        content.addView(header);

        int localCount = 0;
        for (PackStore.PackRef pack : PackStore.allPacks(this)) {
            if (pack.source != PackStore.Source.USER || pack.pack.getStickers() == null) continue;
            for (Sticker sticker : pack.pack.getStickers()) {
                if (!PackStore.isSeedSticker(sticker) && !sticker.hiddenInApp) localCount++;
            }
        }
        LinearLayout stats = Ui.card(this);
        stats.setLayoutParams(Ui.matchWrap(this, 12));
        stats.addView(Ui.text(this, "Suas figurinhas", 17, Ui.INK, true));
        stats.addView(Ui.text(this, localCount + " criadas neste aparelho · "
                + publications.size() + " publicações na nuvem", 13, Ui.MUTED, false));
        content.addView(stats);

        TextView title = Ui.text(this, "Publicações e privacidade", 20, Ui.INK, true);
        title.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 6));
        content.addView(title);
        TextView description = Ui.text(this,
                "Controle quem pode ver cada figurinha que você publicou na comunidade.",
                13, Ui.MUTED, false);
        content.addView(description);
        LinearLayout state = Ui.card(this);
        state.setLayoutParams(Ui.matchWrap(this, 12));
        status = Ui.text(this, "Carregando suas publicações…", 13, Ui.MUTED, false);
        state.addView(status);
        refresh = Ui.outline(this, "Atualizar publicações");
        refresh.setLayoutParams(Ui.matchWrap(this, 8));
        refresh.setOnClickListener(v -> load());
        state.addView(refresh);
        content.addView(state);

        if (publications.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.setLayoutParams(Ui.matchWrap(this, 10));
            empty.addView(Ui.text(this, "Nenhuma publicação na nuvem", 15, Ui.INK, true));
            TextView hint = Ui.text(this,
                    "Depois de publicar uma figurinha, ela aparecerá aqui. Você poderá deixá-la pública ou privada sem apagar a cópia local.",
                    13, Ui.MUTED, false);
            hint.setPadding(0, Ui.dp(this, 5), 0, 0);
            empty.addView(hint);
            content.addView(empty);
        } else {
            for (JSONObject item : publications) addPublication(item);
        }
    }

    private void addPublication(JSONObject item) {
        String mediaUrl = item.optString("mediaUrl", "");
        if (!mediaUrl.startsWith("https://")) return;
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 12));
        SimpleDraweeView image = new SimpleDraweeView(this);
        image.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 190)));
        image.setBackground(Ui.rounded(Ui.MINT, 16, this));
        image.setImageURI(Uri.parse(mediaUrl));
        card.addView(image);
        TextView name = Ui.text(this, item.optString("title", "Minha figurinha"),
                16, Ui.INK, true);
        name.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        card.addView(name);
        boolean isPublic = item.optBoolean("isPublished", true);
        boolean hasAudio = !item.optString("audioUrl", "").isEmpty()
                && !"null".equals(item.optString("audioUrl"));
        card.addView(Ui.chip(this, isPublic ? "PÚBLICA" : "PRIVADA · SÓ VOCÊ",
                isPublic ? Ui.MINT : Color.parseColor("#EEF1F0"), isPublic ? Ui.GREEN_DARK : Ui.MUTED));
        if (hasAudio) {
            TextView sound = Ui.text(this, "Inclui áudio", 12, Ui.MUTED, false);
            sound.setPadding(0, Ui.dp(this, 5), 0, 0);
            card.addView(sound);
        }
        Button toggle = Ui.primary(this, isPublic ? "Tornar privada" : "Publicar para todos");
        toggle.setLayoutParams(Ui.matchWrap(this, 10));
        toggle.setOnClickListener(v -> {
            toggle.setEnabled(false);
            toggle.setText("Salvando…");
            CloudStickerClient.setVisibility(this, item.optString("id", ""), !isPublic,
                    (ok, result, error) -> runOnUiThread(() -> {
                        if (isFinishing()) return;
                        if (ok) {
                            Sheets.banner(this, !isPublic
                                    ? "Sua figurinha agora está pública."
                                    : "Sua figurinha agora está privada.");
                            load();
                        } else {
                            toggle.setEnabled(true);
                            toggle.setText(isPublic ? "Tornar privada" : "Publicar para todos");
                            Sheets.banner(this, error == null ? "Não foi possível alterar a privacidade." : error);
                        }
                    }));
        });
        card.addView(toggle);
        content.addView(card);
    }

    private void load() {
        if (refresh != null) refresh.setEnabled(false);
        if (status != null) status.setText("Sincronizando seu perfil com a nuvem…");
        new Thread(() -> {
            try {
                JSONArray data = CloudStickerClient.listMine(this);
                List<JSONObject> fresh = new ArrayList<>();
                for (int i = 0; i < data.length(); i++) {
                    JSONObject item = data.optJSONObject(i);
                    if (item != null) fresh.add(item);
                }
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    publications.clear();
                    publications.addAll(fresh);
                    render();
                    status.setText(publications.size() + " publicação(ões) sincronizada(s).");
                    refresh.setEnabled(true);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    if (status != null) status.setText("Não foi possível carregar. Verifique a conexão e tente novamente.");
                    if (refresh != null) refresh.setEnabled(true);
                });
            }
        }, "gso-profile-load").start();
    }
}
