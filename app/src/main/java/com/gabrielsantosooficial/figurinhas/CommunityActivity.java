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

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class CommunityActivity extends AddStickerPackActivity {
    private LinearLayout content;
    private Button refresh;
    private TextView status;
    private final List<JSONObject> items = new ArrayList<>();
    private final List<JSONObject> myItems = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 18);
        content.setPadding(p, p, p, Ui.dp(this, 28));
        scroll.addView(content);
        setContentView(scroll);
        render();
        load();
    }

    private void render() {
        content.removeAllViews();
        content.addView(Ui.text(this, "Comunidade GSO", 26, Ui.INK, true));
        TextView intro = Ui.text(this,
                "Figurinhas públicas publicadas pelos usuários. As mídias ficam na nuvem; só baixamos o arquivo quando você escolhe adicionar ao WhatsApp.",
                14, Ui.MUTED, false);
        intro.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 14));
        content.addView(intro);
        LinearLayout top = Ui.card(this);
        top.setLayoutParams(Ui.matchWrap(this, 8));
        status = Ui.text(this, "Carregando publicações…", 13, Ui.MUTED, false);
        top.addView(status);
        refresh = Ui.primary(this, "Atualizar comunidade");
        refresh.setLayoutParams(Ui.matchWrap(this, 10));
        refresh.setOnClickListener(v -> load());
        top.addView(refresh);
        content.addView(top);
        TextView count = Ui.text(this, items.size() + (items.size() == 1 ? " figurinha pública" : " figurinhas públicas"), 18, Ui.INK, true);
        count.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 8));
        content.addView(count);
        if (items.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.addView(Ui.text(this, "A comunidade está começando", 16, Ui.INK, true));
            TextView t = Ui.text(this, "Quando alguém publicar uma figurinha no modo Público, ela aparecerá aqui para todos.", 14, Ui.MUTED, false);
            t.setPadding(0, Ui.dp(this, 5), 0, 0);
            empty.addView(t);
            content.addView(empty);
        } else {
            for (JSONObject item : items) addItem(item, false);
        }
        TextView mineTitle = Ui.text(this, "Minhas publicações", 19, Ui.INK, true);
        mineTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 8));
        content.addView(mineTitle);
        if (myItems.isEmpty()) {
            TextView emptyMine = Ui.text(this,
                    "As figurinhas que você publicar como públicas aparecerão aqui. Você poderá ocultá-las sem apagar o arquivo.",
                    13, Ui.MUTED, false);
            content.addView(emptyMine);
        } else {
            for (JSONObject item : myItems) addItem(item, true);
        }
    }

    private void addItem(JSONObject item, boolean mine) {
        String mediaUrl = item.optString("mediaUrl", "");
        if (!mediaUrl.startsWith("https://")) return;
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 10));
        SimpleDraweeView image = new SimpleDraweeView(this);
        image.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 210)));
        image.setBackground(Ui.rounded(Ui.MINT, 18, this));
        image.setImageURI(Uri.parse(mediaUrl));
        card.addView(image);
        TextView title = Ui.text(this, item.optString("title", "Figurinha da comunidade"), 16, Ui.INK, true);
        title.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 3));
        card.addView(title);
        boolean sound = !item.optString("audioUrl", "").isEmpty() && !"null".equals(item.optString("audioUrl"));
        boolean isPublic = item.optBoolean("isPublished", true);
        String stateLabel = isPublic ? "PÚBLICA" : "PRIVADA · SÓ VOCÊ";
        TextView meta = Ui.text(this, stateLabel + (sound ? " · COM SOM" : ""),
                11, isPublic ? Ui.GREEN_DARK : Ui.MUTED, true);
        card.addView(meta);
        if (mine) {
            Button visibility = Ui.outline(this, isPublic ? "Tornar privada" : "Publicar para todos");
            visibility.setLayoutParams(Ui.matchWrap(this, 10));
            visibility.setOnClickListener(v -> {
                visibility.setEnabled(false);
                visibility.setText("Salvando…");
                CloudStickerClient.setVisibility(this, item.optString("id", ""), !isPublic,
                        (ok, result, error) -> runOnUiThread(() -> {
                            if (isFinishing()) return;
                            if (ok) {
                                Sheets.banner(this, !isPublic
                                        ? "Figurinha publicada para todos."
                                        : "Figurinha ocultada da comunidade.");
                                load();
                            } else {
                                visibility.setEnabled(true);
                                visibility.setText(isPublic ? "Tornar privada" : "Publicar para todos");
                                Sheets.banner(this, error);
                            }
                        }));
            });
            card.addView(visibility);
        }
        String stickerId = item.optString("id", "");
        boolean votesLoaded = isPublic && VoteClient.isLoaded(java.util.Collections.singletonList(stickerId));
        Button vote = Ui.outline(this, isPublic ? (votesLoaded
                ? (VoteClient.hasVoted(stickerId) ? "Você votou · " : "Votar · ") + VoteClient.count(stickerId)
                : "Carregando votos globais…") : "Votação indisponível em publicação privada");
        vote.setLayoutParams(Ui.matchWrap(this, 10));
        vote.setEnabled(votesLoaded);
        vote.setOnClickListener(v -> {
            vote.setEnabled(false);
            VoteClient.toggle(this, stickerId, (success, message) -> runOnUiThread(() -> {
                if (isFinishing()) return;
                if (success) {
                    vote.setText((VoteClient.hasVoted(stickerId) ? "Você votou · " : "Votar · ") + VoteClient.count(stickerId));
                    vote.setEnabled(true);
                } else {
                    vote.setText("Tentar votar novamente");
                    vote.setEnabled(true);
                    Sheets.banner(this, message);
                }
            }));
        });
        card.addView(vote);

        if (isPublic || mine) {
            Button add = Ui.primary(this, "Baixar e adicionar ao WhatsApp");
            add.setLayoutParams(Ui.matchWrap(this, 12));
            add.setOnClickListener(v -> addToWhatsApp(item, add));
            card.addView(add);
        }
        content.addView(card);
    }

    private void load() {
        if (refresh != null) refresh.setEnabled(false);
        if (status != null) status.setText("Buscando figurinhas públicas no servidor…");
        new Thread(() -> {
            try {
                JSONArray result = CloudStickerClient.list(this);
                JSONArray owned = CloudStickerClient.listMine(this);
                List<JSONObject> fresh = new ArrayList<>();
                List<JSONObject> mineFresh = new ArrayList<>();
                java.util.HashSet<String> ownedIds = new java.util.HashSet<>();
                for (int i = 0; i < owned.length(); i++) {
                    JSONObject item = owned.optJSONObject(i);
                    if (item != null) {
                        item.put("owned", true);
                        mineFresh.add(item);
                        ownedIds.add(item.optString("id", ""));
                    }
                }
                for (int i = 0; i < result.length(); i++) {
                    JSONObject item = result.optJSONObject(i);
                    if (item != null && "app".equalsIgnoreCase(item.optString("source"))
                            && !ownedIds.contains(item.optString("id", ""))) fresh.add(item);
                }
                List<String> voteKeys = new ArrayList<>();
                for (JSONObject item : fresh) {
                    String id = item.optString("id", "");
                    if (!id.isEmpty()) voteKeys.add(id);
                }
                VoteClient.invalidate();
                VoteClient.load(this, voteKeys, (votesOk, voteError) -> runOnUiThread(() -> {
                    if (isFinishing()) return;
                    items.clear();
                    items.addAll(fresh);
                    myItems.clear();
                    myItems.addAll(mineFresh);
                    render();
                    status.setText(votesOk
                            ? "Comunidade e votação global sincronizadas."
                            : "Figurinhas carregadas; votação global indisponível no momento.");
                }));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (status != null) status.setText("Não foi possível atualizar. Verifique sua conexão e tente novamente.");
                    if (refresh != null) refresh.setEnabled(true);
                });
            }
        }, "gso-community-load").start();
    }

    private void addToWhatsApp(JSONObject item, Button button) {
        button.setEnabled(false);
        button.setText("Baixando mídia…");
        new Thread(() -> {
            try {
                String id = item.optString("id", "");
                String mediaUrl = item.optString("mediaUrl", "");
                String audioUrl = item.optString("audioUrl", "");
                boolean animated = item.optBoolean("animated", true);
                File dir = new File(getCacheDir(), "community_import");
                File webp = CloudStickerClient.download(mediaUrl, new File(dir, id + ".webp"), 2L * 1024L * 1024L);
                File audio = null;
                if (!audioUrl.isEmpty() && !"null".equals(audioUrl)) {
                    audio = CloudStickerClient.download(audioUrl, new File(dir, id + ".opus"), 512L * 1024L);
                }
                PackStore.PackRef ref = PackStore.ensurePersonalPack(this, animated);
                Sticker added = PackStore.addSticker(this, ref, webp, audio, null);
                PackStore.PackRef updated = PackStore.findUserPack(this, ref.pack.identifier);
                if (updated == null || !PackStore.isValidForWhatsApp(updated)) {
                    if (updated != null) PackStore.deleteSticker(updated, added.imageFileName);
                    throw new IllegalStateException("Esta mídia não atende às regras do pacote do WhatsApp.");
                }
                PackStore.migratePersonalPacks(this);
                PackStore.PackRef finalRef = PackStore.findUserPack(this, ref.pack.identifier);
                runOnUiThread(() -> {
                    button.setEnabled(true);
                    button.setText("Adicionada ao pacote");
                    if (finalRef != null) addStickerPackToWhatsApp(finalRef.pack.identifier, PackStore.PACK_NAME);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    button.setEnabled(true);
                    button.setText("Tentar novamente");
                    Sheets.banner(this, e.getMessage() == null ? "Não consegui adicionar." : e.getMessage());
                });
            }
        }, "gso-community-import").start();
    }
}
