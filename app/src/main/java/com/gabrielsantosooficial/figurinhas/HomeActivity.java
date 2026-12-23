package com.gabrielsantosooficial.figurinhas;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;


import java.io.File;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Casa do app v7: Início (pacotes + minhas figurinhas), Votar, Criar, ADM.
 * A lista é recarregada do PackStore a cada retorno (bug v6: dados velhos
 * faziam a figurinha criada não aparecer).
 */
public class HomeActivity extends AddStickerPackActivity {
    static final String EXTRA_TAB = "tab";
    private static final int TAB_HOME = 0;
    private static final int TAB_VOTE = 1;
    private static final int TAB_ADMIN = 2;
    private static final int TAB_SETTINGS = 3;
    private static final int TAB_PROFILE = 4;

    private LinearLayout content;
    private ScrollView scroll;
    private LinearLayout bottomBar;
    private LinearLayout bottomBarInner;
    private LinearLayout updateBanner;
    private boolean adminStickersExpanded = false;
    private UpdateManager.UpdateInfo pendingUpdate;
    private int currentTab = TAB_HOME;
    private boolean adminUnlocked;
    private String adminPassword = "";
    private MediaPlayer player;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) getSupportActionBar().hide();
        PackStore.migratePersonalPacks(this);
        currentTab = getIntent().getIntExtra(EXTRA_TAB, TAB_HOME);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 18);
        content.setPadding(pad, Ui.dp(this, 18), pad, Ui.dp(this, 24));
        scroll.addView(content);
        root.addView(scroll);

        updateBanner = new LinearLayout(this);
        updateBanner.setOrientation(LinearLayout.VERTICAL);
        updateBanner.setVisibility(View.GONE);
        root.addView(updateBanner);

        bottomBar = buildBottomBar();
        root.addView(bottomBar);
        setContentView(root);
        render();
        // Sincronização Telegram: primeira carga ao abrir e verificações periódicas em segundo plano.
        try {
            TelegramSyncWorker.schedule(this);
            TelegramCatalog.syncAsync(this, null);
        } catch (Throwable ignored) {
        }
        // Atualização: checa em segundo plano, sem travar a abertura.
        try {
            UpdateManager.checkIfDue(this, (info, error) -> {
                if (info != null) showUpdateBanner(info);
            });
        } catch (Throwable ignored) {
        }
    }

    /** Cartão bonito de atualização, acima da barra inferior. */
    private void showUpdateBanner(UpdateManager.UpdateInfo info) {
        pendingUpdate = info;
        updateBanner.removeAllViews();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.gradient(Ui.GREEN_DARK, Ui.GREEN, 24, this));
        card.setElevation(Ui.dp(this, 8));
        int pad = Ui.dp(this, 18);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.setMargins(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 10));
        card.setLayoutParams(cp);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView icon = new TextView(this);
        int is = Ui.dp(this, 44);
        icon.setLayoutParams(new LinearLayout.LayoutParams(is, is));
        icon.setBackground(Ui.rounded(Color.WHITE, 14, this));
        icon.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_download, 0, 0, 0);
        icon.setGravity(Gravity.CENTER);
        titleRow.addView(icon);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(Ui.text(this, "Nova atualização disponível",
                17, Color.WHITE, true));
        TextView sub = Ui.text(this,
                "Versão " + (info.versionName == null || info.versionName.isEmpty()
                        ? info.versionCode : info.versionName)
                        + " — clique aqui para atualizar",
                13, Color.parseColor("#D9F2E3"), false);
        texts.addView(sub);
        titleRow.addView(texts);
        card.addView(titleRow);

        if (info.notes != null && !info.notes.trim().isEmpty()) {
            TextView notes = Ui.text(this, info.notes.trim(), 14, Color.WHITE, false);
            notes.setPadding(0, Ui.dp(this, 10), 0, 0);
            card.addView(notes);
        }

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, Ui.dp(this, 14), 0, 0);
        Button update = Ui.gold(this, "Atualizar agora");
        update.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f));
        update.setOnClickListener(v -> UpdateManager.downloadAndInstall(this, info));
        buttons.addView(update);
        Button later = Ui.outline(this, "Depois");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = Ui.dp(this, 10);
        later.setLayoutParams(lp);
        later.setOnClickListener(v -> {
            UpdateManager.dismiss(this, info.versionCode);
            updateBanner.setVisibility(View.GONE);
        });
        buttons.addView(later);
        card.addView(buttons);

        card.setOnClickListener(v -> UpdateManager.downloadAndInstall(this, info));
        updateBanner.addView(card);
        updateBanner.setVisibility(View.VISIBLE);
        updateBanner.setAlpha(0f);
        updateBanner.setTranslationY(Ui.dp(this, 24));
        updateBanner.animate().alpha(1f).translationY(0f).setDuration(320).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 401) {
            boolean granted = grantResults.length > 0
                    && grantResults[0]
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
            Sheets.banner(this, granted
                    ? "Notificações ativadas neste aparelho."
                    : "Sem permissão, o Android não mostra as notificações.");
            render();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Atualiza os totais globais ao voltar para a aba de votação.
        if (content != null) {
            if (currentTab == TAB_VOTE) VoteClient.invalidate();
            render();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopSound();
    }

    // ---------- barra inferior ----------

    private LinearLayout buildBottomBar() {
        // Barra inferior limpa: faixa branca alinhada, divisória fina,
        // 4 itens iguais (ícone + rótulo), criar em círculo verde no
        // mesmo alinhamento, sem flutuar nem cobrir conteúdo.
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(Ui.BG);
        View divider = new View(this);
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 1)));
        divider.setBackgroundColor(Ui.LINE);
        wrap.addView(divider);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 7),
                Ui.dp(this, 12), Ui.dp(this, 10));
        bar.setBackground(Ui.rounded(Color.WHITE, 24, this));
        bar.setElevation(Ui.dp(this, 5));
        wrap.addView(bar);
        // paintTabs percorre os filhos da barra: guarda referência nela
        bottomBarInner = bar;

        bar.addView(tabButton(R.drawable.ic_home, "Início", TAB_HOME));
        bar.addView(tabButton(R.drawable.ic_heart, "Votar", TAB_VOTE));

        // Ação principal em formato de botão integrado à navegação:
        // substitui o antigo círculo "+" por um CTA claro e acessível.
        Button create = Ui.primary(this, "Criar");
        create.setTextSize(12);
        create.setMinHeight(Ui.dp(this, 54));
        create.setGravity(Gravity.CENTER);
        create.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        create.setCompoundDrawablesWithIntrinsicBounds(
                0, R.drawable.ic_create_sticker, 0, 0);
        create.setCompoundDrawablePadding(Ui.dp(this, 2));
        create.setStateListAnimator(null);
        LinearLayout.LayoutParams createParams = new LinearLayout.LayoutParams(0,
                Ui.dp(this, 54), 1.15f);
        createParams.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        create.setLayoutParams(createParams);
        create.setContentDescription("Criar nova figurinha");
        create.setOnClickListener(v ->
                startActivity(new Intent(this, EditorActivity.class)));
        bar.addView(create);

        bar.addView(tabButton(R.drawable.ic_shield, "ADM", TAB_ADMIN));
        bar.addView(tabButton(R.drawable.ic_bell, "Ajustes", TAB_SETTINGS));
        bar.addView(tabButton(R.drawable.ic_profile, "Meu perfil", TAB_PROFILE));
        return wrap;
    }

    private TextView tabButton(int icon, String label, int tab) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11);
        t.setGravity(Gravity.CENTER);
        t.setCompoundDrawablePadding(Ui.dp(this, 3));
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 7), Ui.dp(this, 4), Ui.dp(this, 7));
        t.setMinHeight(Ui.dp(this, 56));
        t.setBackground(Ui.rounded(Color.TRANSPARENT, 16, this));
        t.setStateListAnimator(null);
        t.setTag(tab);
        t.setOnClickListener(v -> {
            if (tab == TAB_PROFILE) {
                startActivity(new Intent(this, ProfileActivity.class));
                return;
            }
            currentTab = tab;
            if (tab == TAB_VOTE) VoteClient.invalidate();
            render();
            scroll.scrollTo(0, 0);
        });
        return t;
    }

    private void paintTabs() {
        if (bottomBarInner == null) return;
        for (int i = 0; i < bottomBarInner.getChildCount(); i++) {
            View child = bottomBarInner.getChildAt(i);
            if (child instanceof TextView && child.getTag() instanceof Integer) {
                boolean active = (Integer) child.getTag() == currentTab;
                TextView t = (TextView) child;
                int color = active ? Ui.GREEN_DARK : Ui.MUTED;
                t.setTextColor(color);
                t.setTypeface(Typeface.create("sans-serif",
                        active ? Typeface.BOLD : Typeface.NORMAL));
                t.setBackground(Ui.rounded(active ? Ui.MINT : Color.TRANSPARENT, 16, this));
                t.setCompoundDrawablePadding(Ui.dp(this, 4));
                int iconRes = (Integer) child.getTag() == TAB_VOTE
                        ? R.drawable.ic_heart
                        : (Integer) child.getTag() == TAB_ADMIN
                        ? R.drawable.ic_shield
                        : (Integer) child.getTag() == TAB_SETTINGS
                        ? R.drawable.ic_bell
                        : (Integer) child.getTag() == TAB_PROFILE
                        ? R.drawable.ic_profile : R.drawable.ic_home;
                {
                    android.graphics.drawable.Drawable icon = getDrawable(iconRes);
                    if (icon != null) {
                        icon = icon.mutate();
                        icon.setTint(color);
                        t.setCompoundDrawablesWithIntrinsicBounds(0, 0, 0, 0);
                        t.setCompoundDrawablesWithIntrinsicBounds(
                                null, icon, null, null);
                    }
                }
            }
        }
    }

    private void render() {
        paintTabs();
        content.removeAllViews();
        if (currentTab == TAB_VOTE) renderVote();
        else if (currentTab == TAB_ADMIN) renderAdmin();
        else if (currentTab == TAB_SETTINGS) renderSettings();
        else renderHome();
    }

    // ---------- cabeçalho ----------

    private void addHeader(String title, String subtitle) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(Ui.circlePhoto(this, 56));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 14), 0, 0, 0);
        texts.addView(Ui.text(this, title, 21, Ui.INK, true));
        TextView sub = Ui.text(this, subtitle, 13, Ui.MUTED, false);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        texts.addView(sub);
        header.addView(texts);
        content.addView(header);
    }

    // ---------- Início ----------

    private void renderHome() {
        addHeader("Gabriel Santos Oficial", "@gabriel_santosooficial");

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(Ui.gradient(Ui.GREEN_DARK, Ui.GREEN, 28, this));
        hero.setElevation(Ui.dp(this, 4));
        int p = Ui.dp(this, 20);
        hero.setPadding(p, p, p, p);
        hero.setLayoutParams(Ui.matchWrap(this, 18));
        hero.addView(Ui.text(this, "Figurinhas com som", 24, Color.WHITE, true));
        TextView heroBody = Ui.text(this,
                "Crie a sua a partir de um vídeo e mande no WhatsApp com o "
                        + "som tocando na própria figurinha.",
                15, Color.parseColor("#D9F2E3"), false);
        heroBody.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 16));
        hero.addView(heroBody);
        Button create = Ui.gold(this, "Criar minha figurinha");
        create.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_plus, 0, 0, 0);
        create.setCompoundDrawablePadding(Ui.dp(this, 8));
        create.setOnClickListener(v ->
                startActivity(new Intent(this, EditorActivity.class)));
        hero.addView(create);
        content.addView(hero);

        LinearLayout telegramCard = Ui.card(this);
        telegramCard.setLayoutParams(Ui.matchWrap(this, 14));
        telegramCard.addView(Ui.text(this, "Novidades do Telegram", 18, Ui.INK, true));
        TextView telegramBody = Ui.text(this,
                "As fotos e os vídeos enviados ao @GSOFigurinhasBot chegam aqui automaticamente.",
                14, Ui.MUTED, false);
        telegramBody.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 10));
        telegramCard.addView(telegramBody);
        Button telegramOpen = Ui.primary(this, "Abrir catálogo do Telegram");
        telegramOpen.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_download, 0, 0, 0);
        telegramOpen.setCompoundDrawablePadding(Ui.dp(this, 8));
        telegramOpen.setOnClickListener(v ->
                startActivity(new Intent(this, TelegramMediaActivity.class)));
        telegramCard.addView(telegramOpen);
        content.addView(telegramCard);

        LinearLayout communityCard = Ui.card(this);
        communityCard.setLayoutParams(Ui.matchWrap(this, 14));
        communityCard.addView(Ui.text(this, "Comunidade GSO", 18, Ui.INK, true));
        TextView communityBody = Ui.text(this,
                "Descubra figurinhas públicas enviadas pela comunidade. O conteúdo só é baixado quando você decide usar.",
                14, Ui.MUTED, false);
        communityBody.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 10));
        communityCard.addView(communityBody);
        Button communityOpen = Ui.primary(this, "Explorar figurinhas públicas");
        communityOpen.setOnClickListener(v ->
                startActivity(new Intent(this, CommunityActivity.class)));
        communityCard.addView(communityOpen);
        content.addView(communityCard);

        List<PackStore.PackRef> packs = PackStore.allPacks(this);
        List<PackStore.PackRef> personal = new ArrayList<>();
        for (PackStore.PackRef ref : packs) {
            if (ref.source == PackStore.Source.USER) personal.add(ref);
        }

        // Minhas figurinhas primeiro: é o que ele criou e quer ver.
        List<Object[]> mine = new ArrayList<>();
        for (PackStore.PackRef ref : personal) {
            for (Sticker sticker : ref.pack.getStickers()) {
                if (!PackStore.isSeedSticker(sticker) && !sticker.hiddenInApp) {
                    mine.add(new Object[]{ref, sticker});
                }
            }
        }
        TextView mineTitle = Ui.text(this, "Minhas figurinhas", 19, Ui.INK, true);
        mineTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 4));
        content.addView(mineTitle);
        if (mine.isEmpty()) {
            LinearLayout empty = Ui.card(this);
            empty.setLayoutParams(Ui.matchWrap(this, 8));
            empty.addView(Ui.text(this, "Nenhuma ainda", 16, Ui.INK, true));
            TextView body = Ui.text(this,
                    "Toque no botão verde de criar, escolha um vídeo e sua "
                            + "figurinha com som aparece aqui na hora.",
                    14, Ui.MUTED, false);
            body.setPadding(0, Ui.dp(this, 4), 0, 0);
            empty.addView(body);
            content.addView(empty);
        } else {
            content.addView(stickerGrid(mine, true));
        }

        TextView packsTitle = Ui.text(this, "Pacotes para o WhatsApp", 19, Ui.INK, true);
        packsTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 4));
        content.addView(packsTitle);
        for (PackStore.PackRef ref : packs) {
            content.addView(packCard(ref));
        }

        Button channel = Ui.outline(this, "Seguir o canal no WhatsApp");
        channel.setLayoutParams(Ui.matchWrap(this, 20));
        channel.setOnClickListener(v -> openUrl(AppState.CHANNEL_URL));
        content.addView(channel);
    }

    /** Preferências e inscrição push em uma tela própria, sem cartão fixo no início. */
    private void renderSettings() {
        addHeader("Configurações", "Seu aplicativo GSO");
        LinearLayout pushCard = Ui.card(this);
        pushCard.setLayoutParams(Ui.matchWrap(this, 18));
        pushCard.addView(Ui.text(this, "Notificações do GSO", 19, Ui.INK, true));

        boolean permission = OneSignalManager.hasPermission();
        boolean subscribed = OneSignalManager.isSubscribed();
        TextView status = Ui.text(this,
                subscribed
                        ? "Este aparelho está inscrito para receber novidades."
                        : permission
                            ? "A permissão do Android está ativa. Conclua a inscrição para receber novidades."
                            : "Ative as notificações para receber avisos mesmo com o aplicativo fechado.",
                14, Ui.MUTED, false);
        status.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 14));
        pushCard.addView(status);

        Button toggle = subscribed
                ? Ui.outline(this, "Pausar notificações neste aparelho")
                : Ui.primary(this, "Ativar notificações");
        toggle.setLayoutParams(Ui.matchWrap(this, 4));
        toggle.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_bell, 0, 0, 0);
        toggle.setCompoundDrawablePadding(Ui.dp(this, 8));
        toggle.setOnClickListener(v -> {
            try {
                if (OneSignalManager.isSubscribed()) {
                    OneSignalManager.disablePush();
                    Sheets.banner(this, "Notificações pausadas neste aparelho.");
                } else {
                    OneSignalManager.requestPermission();
                    Sheets.banner(this, "Solicitação enviada ao Android e ao OneSignal.");
                }
                content.postDelayed(() -> render(), 1400);
            } catch (Throwable error) {
                Sheets.banner(this, "Não foi possível atualizar a inscrição.");
            }
        });
        pushCard.addView(toggle);

        Button systemSettings = Ui.outline(this, "Abrir configurações do Android");
        systemSettings.setLayoutParams(Ui.matchWrap(this, 10));
        systemSettings.setOnClickListener(v -> {
            try {
                Intent intent;
                if (Build.VERSION.SDK_INT >= 26) {
                    intent = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                    intent.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
                } else {
                    intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                }
                startActivity(intent);
            } catch (Exception error) {
                Sheets.banner(this, "Não consegui abrir as configurações do sistema.");
            }
        });
        pushCard.addView(systemSettings);

        TextView sound = Ui.text(this,
                "Som exclusivo GSO: canal de alta prioridade com vibração. "
                        + "O Android permite ajustar o som ou silenciar este canal nas configurações do sistema.",
                13, Ui.MUTED, false);
        sound.setPadding(0, Ui.dp(this, 14), 0, 0);
        pushCard.addView(sound);

        Button testSound = Ui.outline(this, "Testar som da notificação");
        testSound.setLayoutParams(Ui.matchWrap(this, 12));
        testSound.setOnClickListener(v -> {
            boolean ok = AppState.postNotification(this, "GSO Figurinhas",
                    "Este é o som de notificações do GSO.");
            Sheets.banner(this, ok ? "Teste local enviado. Confira o som."
                    : "Permita notificações nas configurações do Android.");
        });
        pushCard.addView(testSound);
        content.addView(pushCard);

        LinearLayout about = Ui.card(this);
        about.setLayoutParams(Ui.matchWrap(this, 14));
        about.addView(Ui.text(this, "Sobre a publicação", 16, Ui.INK, true));
        TextView aboutText = Ui.text(this,
                "As figurinhas criadas nesta versão continuam salvas neste aparelho. "
                        + "A publicação compartilhada para todos os usuários precisa de um catálogo remoto seguro; "
                        + "ela não é simulada por uma notificação local.",
                13, Ui.MUTED, false);
        aboutText.setPadding(0, Ui.dp(this, 6), 0, 0);
        about.addView(aboutText);
        content.addView(about);
    }

    private View packCard(PackStore.PackRef ref) {
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 12));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        String name = ref.source == PackStore.Source.BUILTIN
                ? "Gabriel Santos Oficial" : "Meu pacote com som";
        texts.addView(Ui.text(this, name, 17, Ui.INK, true));
        int count = ref.pack.getStickers() == null ? 0 : ref.pack.getStickers().size();
        TextView sub = Ui.text(this, count + " figurinhas · "
                + (ref.pack.animatedStickerPack ? "animado" : "estático"),
                13, Ui.MUTED, false);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        texts.addView(sub);
        top.addView(texts);
        top.addView(Ui.chip(this,
                ref.source == PackStore.Source.BUILTIN ? "OFICIAL" : "SEU",
                Ui.MINT, Ui.GREEN_DARK));
        card.addView(top);

        String reason = PackStore.validationReason(ref);
        if (reason != null) {
            TextView warn = Ui.text(this,
                    "Este pacote ainda não sobe ao WhatsApp: " + reason + ".",
                    13, Ui.RED, true);
            warn.setPadding(0, Ui.dp(this, 8), 0, 0);
            card.addView(warn);
        }

        List<Object[]> items = new ArrayList<>();
        if (ref.pack.getStickers() != null) {
            for (Sticker sticker : ref.pack.getStickers()) {
                if (!sticker.hiddenInApp) {
                    items.add(new Object[]{ref, sticker});
                }
            }
        }
        card.addView(stickerGrid(items, false));

        Button add = Ui.primary(this, "Adicionar ao WhatsApp");
        add.setLayoutParams(Ui.matchWrap(this, 14));
        add.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_check, 0, 0, 0);
        add.setCompoundDrawablePadding(Ui.dp(this, 8));
        add.setOnClickListener(v -> addStickerPackToWhatsApp(
                ref.pack.identifier, ref.pack.name));
        card.addView(add);
        return card;
    }

    /** Grade de figurinhas; tocar toca o som (quando tem arquivo local). */
    private View stickerGrid(List<Object[]> items, boolean labels) {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, Ui.dp(this, 10), 0, 0);
        int columns = 3;
        for (int row = 0; row < items.size(); row += columns) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < columns; col++) {
                int index = row + col;
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setLayoutParams(new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                cell.setPadding(Ui.dp(this, 3), Ui.dp(this, 3),
                        Ui.dp(this, 3), Ui.dp(this, 3));
                if (index < items.size()) {
                    PackStore.PackRef ref = (PackStore.PackRef) items.get(index)[0];
                    Sticker sticker = (Sticker) items.get(index)[1];
                    View thumb = Ui.thumb(this, ref, sticker, 88);
                    thumb.setOnClickListener(v -> playSound(ref, sticker));
                    if (labels && ref.source == PackStore.Source.USER
                            && !PackStore.isSeedSticker(sticker)) {
                        // botão de excluir visível na própria figurinha
                        FrameLayout frame = new FrameLayout(this);
                        frame.addView(thumb);
                        TextView trash = new TextView(this);
                        int ts = Ui.dp(this, 30);
                        FrameLayout.LayoutParams tp =
                                new FrameLayout.LayoutParams(ts, ts);
                        tp.gravity = Gravity.TOP | Gravity.END;
                        trash.setLayoutParams(tp);
                        trash.setBackground(Ui.rounded(Color.WHITE, 999, this));
                        trash.setElevation(Ui.dp(this, 4));
                        trash.setCompoundDrawablesWithIntrinsicBounds(
                                R.drawable.ic_trash, 0, 0, 0);
                        trash.setGravity(Gravity.CENTER);
                        trash.setContentDescription("Excluir figurinha");
                        trash.setOnClickListener(v -> confirmDelete(ref, sticker));
                        frame.addView(trash);
                        cell.addView(frame);
                    } else {
                        cell.addView(thumb);
                    }
                    if (sticker.hasSound()) {
                        cell.addView(Ui.chip(this, "COM SOM", Ui.MINT, Ui.GREEN_DARK));
                    }
                    if (labels) {
                        TextView label = Ui.text(this, Ui.stickerLabel(sticker),
                                11, Ui.MUTED, false);
                        label.setGravity(Gravity.CENTER);
                        label.setMaxLines(2);
                        cell.addView(label);
                    }
                }
                line.addView(cell);
            }
            grid.addView(line);
        }
        return grid;
    }

    private void playSound(PackStore.PackRef ref, Sticker sticker) {
        if (!sticker.hasSound()) {
            Sheets.banner(this, Ui.stickerLabel(sticker));
            return;
        }
        try {
            stopSound();
            player = new MediaPlayer();
            if (ref.source == PackStore.Source.USER && ref.dir != null) {
                player.setDataSource(new File(ref.dir, sticker.soundFileName)
                        .getAbsolutePath());
            } else {
                android.content.res.AssetFileDescriptor fd = getAssets()
                        .openFd(ref.pack.identifier + "/" + sticker.soundFileName);
                player.setDataSource(fd.getFileDescriptor(),
                        fd.getStartOffset(), fd.getLength());
                fd.close();
            }
            player.setOnCompletionListener(mp -> stopSound());
            player.prepare();
            player.start();
        } catch (Exception e) {
            Sheets.banner(this, "Não consegui tocar o som aqui.");
        }
    }

    private void stopSound() {
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
            }
            player.release();
            player = null;
        }
    }

    // ---------- Votar ----------

    private void renderVote() {
        addHeader("Central de votação", "As melhores vão para o canal");

        LinearLayout info = Ui.card(this);
        info.setLayoutParams(Ui.matchWrap(this, 16));
        info.addView(Ui.text(this, "Como funciona", 16, Ui.INK, true));
        TextView body = Ui.text(this,
                "Seus votos são registrados no servidor GSO e somados com os "
                        + "votos de todos os usuários. O ranking é compartilhado "
                        + "entre os aparelhos; é necessário estar conectado à internet.",
                14, Ui.MUTED, false);
        body.setPadding(0, Ui.dp(this, 4), 0, 0);
        info.addView(body);
        content.addView(info);

        List<Object[]> all = new ArrayList<>();
        for (PackStore.PackRef ref : PackStore.allPacks(this)) {
            if (ref.pack.getStickers() == null) continue;
            for (Sticker sticker : ref.pack.getStickers()) {
                if (sticker.hiddenInApp) continue;
                if (ref.source == PackStore.Source.USER
                        && PackStore.isSeedSticker(sticker)) continue;
                all.add(new Object[]{ref, sticker});
            }
        }
        List<String> voteKeys = new ArrayList<>();
        for (Object[] item : all) {
            voteKeys.add(AppState.voteKey((PackStore.PackRef) item[0], (Sticker) item[1]));
        }
        if (!VoteClient.isLoaded(voteKeys)) {
            content.addView(Ui.text(this, "Carregando votação global do servidor…",
                    14, Ui.MUTED, false));
            Button retry = Ui.outline(this, "Atualizar votação");
            retry.setLayoutParams(Ui.matchWrap(this, 12));
            retry.setOnClickListener(v -> VoteClient.load(this, voteKeys, (success, message) ->
                    runOnUiThread(() -> {
                        if (success && currentTab == TAB_VOTE) render();
                        else if (!success) Sheets.banner(this, message);
                    })));
            content.addView(retry);
            VoteClient.load(this, voteKeys, (success, message) ->
                    runOnUiThread(() -> {
                        if (success && currentTab == TAB_VOTE) render();
                        else if (!success) Sheets.banner(this, message);
                    }));
            return;
        }

        Collections.sort(all, (a, b) -> {
            int va = VoteClient.count(AppState.voteKey(
                    (PackStore.PackRef) a[0], (Sticker) a[1]));
            int vb = VoteClient.count(AppState.voteKey(
                    (PackStore.PackRef) b[0], (Sticker) b[1]));
            return Integer.compare(vb, va);
        });

        int position = 1;
        for (Object[] item : all) {
            PackStore.PackRef ref = (PackStore.PackRef) item[0];
            Sticker sticker = (Sticker) item[1];
            String key = AppState.voteKey(ref, sticker);
            int votes = VoteClient.count(key);
            boolean voted = VoteClient.hasVoted(key);

            LinearLayout card = Ui.card(this);
            card.setLayoutParams(Ui.matchWrap(this, 12));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            TextView pos = Ui.text(this, position + "º", 18,
                    position == 1 && votes > 0 ? Color.parseColor("#B8860B") : Ui.MUTED,
                    true);
            pos.setPadding(0, 0, Ui.dp(this, 10), 0);
            row.addView(pos);

            View thumb = Ui.thumb(this, ref, sticker, 68);
            thumb.setOnClickListener(v -> playSound(ref, sticker));
            row.addView(thumb);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
            texts.addView(Ui.text(this, Ui.stickerLabel(sticker), 15, Ui.INK, true));
            TextView sub = Ui.text(this, votes + (votes == 1 ? " voto" : " votos")
                    + (sticker.hasSound() ? " · com som" : ""), 13, Ui.MUTED, false);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            texts.addView(sub);
            row.addView(texts);

            Button vote = voted ? Ui.primary(this, "Votado") : Ui.outline(this, "Votar");
            vote.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_heart, 0, 0, 0);
            vote.setCompoundDrawablePadding(Ui.dp(this, 6));
            vote.setOnClickListener(v -> {
                vote.setEnabled(false);
                VoteClient.toggle(this, key, (success, message) -> runOnUiThread(() -> {
                    if (success) render();
                    else {
                        vote.setEnabled(true);
                        Sheets.banner(this, message);
                    }
                }));
            });
            row.addView(vote);
            card.addView(row);
            content.addView(card);
            position++;
        }

        Button send = Ui.gold(this, "Enviar meu ranking pelo WhatsApp");
        send.setLayoutParams(Ui.matchWrap(this, 20));
        send.setOnClickListener(v -> sendRanking(all));
        content.addView(send);
    }

    private void sendRanking(List<Object[]> all) {
        StringBuilder text = new StringBuilder();
        text.append("Meu voto nas figurinhas do app Gabriel Santos Oficial:\n");
        int shown = 0;
        for (Object[] item : all) {
            PackStore.PackRef ref = (PackStore.PackRef) item[0];
            Sticker sticker = (Sticker) item[1];
            if (VoteClient.hasVoted(AppState.voteKey(ref, sticker))) {
                text.append("- ").append(Ui.stickerLabel(sticker)).append("\n");
                shown++;
            }
        }
        if (shown == 0) {
            Sheets.banner(this, "Vote em pelo menos uma figurinha primeiro.");
            return;
        }
        text.append("As melhores vão para o canal!");
        try {
            String url = "https://wa.me/" + AppState.ROBOT_WHATSAPP
                    + "?text=" + URLEncoder.encode(text.toString(), "UTF-8");
            openUrl(url);
        } catch (UnsupportedEncodingException ignored) {
        }
    }

    // ---------- ADM ----------

    private void renderAdmin() {
        addHeader("Administração", "Área do Gabriel Santos Oficial");
        if (!adminUnlocked) {
            renderAdminLock();
            return;
        }
        renderAdminPanel();
    }

    private void renderAdminLock() {
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 18));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lock = new TextView(this);
        int s = Ui.dp(this, 64);
        lock.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        lock.setBackground(Ui.rounded(Ui.MINT, 20, this));
        lock.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_lock, 0, 0, 0);
        lock.setGravity(Gravity.CENTER);
        card.addView(lock);
        TextView title = Ui.text(this, "Digite a senha do ADM", 18, Ui.INK, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(this, 14), 0, 0);
        card.addView(title);

        EditText password = new EditText(this);
        password.setHint("Senha");
        password.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        password.setGravity(Gravity.CENTER);
        password.setTextSize(20);
        password.setLayoutParams(Ui.matchWrap(this, 16));
        card.addView(password);

        Button enter = Ui.primary(this, "Entrar");
        enter.setLayoutParams(Ui.matchWrap(this, 14));
        enter.setOnClickListener(v -> {
            long lockSeconds = AppState.adminLockSeconds(this);
            if (lockSeconds > 0) {
                Sheets.banner(this, "Muitas tentativas. Aguarde "
                        + lockSeconds + "s.");
                return;
            }
            if (AppState.checkAdminPassword(password.getText().toString())) {
                adminPassword = password.getText().toString().trim();
                AppState.adminSuccess(this);
                adminUnlocked = true;
                render();
            } else {
                AppState.adminFailedAttempt(this);
                password.setText("");
                Sheets.banner(this, "Senha incorreta.");
            }
        });
        card.addView(enter);
        content.addView(card);
    }

    private void renderAdminPanel() {
        List<PackStore.PackRef> packs = PackStore.allPacks(this);
        int created = 0;
        int totalVotes = VoteClient.totalVotes();
        for (PackStore.PackRef ref : packs) {
            if (ref.source != PackStore.Source.USER) continue;
            for (Sticker sticker : ref.pack.getStickers()) {
                if (!PackStore.isSeedSticker(sticker)) created++;
            }
        }

        LinearLayout stats = Ui.card(this);
        stats.setLayoutParams(Ui.matchWrap(this, 16));
        stats.addView(Ui.text(this, "Neste aparelho", 16, Ui.INK, true));
        TextView statsBody = Ui.text(this,
                created + " figurinhas criadas · " + totalVotes
                        + " votos registrados",
                14, Ui.MUTED, false);
        statsBody.setPadding(0, Ui.dp(this, 4), 0, 0);
        stats.addView(statsBody);
        content.addView(stats);

        TextView notifyTitle = Ui.text(this, "Notificações",
                18, Ui.INK, true);
        notifyTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 2));
        content.addView(notifyTitle);
        LinearLayout notifyCard = Ui.card(this);
        notifyCard.setLayoutParams(Ui.matchWrap(this, 10));
        boolean granted = AppState.notificationsGranted(this);
        boolean oneSignalSubscribed = OneSignalManager.isSubscribed();
        TextView notifyInfo = Ui.text(this,
                "Canal nativo do Android + OneSignal.\n\n"
                        + (granted ? "Permissão Android: ativada." : "Permissão Android: não ativada.")
                        + "\n"
                        + (oneSignalSubscribed ? "OneSignal: aparelho inscrito." : "OneSignal: aguardando inscrição.")
                        + "\n\nOs botões de teste e agendamento abaixo geram avisos somente neste aparelho. "
                        + "O envio automático para todos exige integração com o serviço remoto de publicação.",
                14, Ui.MUTED, false);
        notifyCard.addView(notifyInfo);
        Button managePush = Ui.outline(this, "Gerenciar na aba Ajustes");
        managePush.setLayoutParams(Ui.matchWrap(this, 14));
        managePush.setOnClickListener(v -> {
            currentTab = TAB_SETTINGS;
            render();
            scroll.scrollTo(0, 0);
        });
        notifyCard.addView(managePush);
        EditText notifTitle = new EditText(this);
        notifTitle.setHint("Título da notificação");
        notifTitle.setText("Figurinha nova no app!");
        notifTitle.setLayoutParams(Ui.matchWrap(this, 14));
        notifyCard.addView(notifTitle);
        EditText notifBody = new EditText(this);
        notifBody.setHint("Texto da notificação");
        notifBody.setText("Abra o app, crie a sua e vote nas melhores.");
        notifBody.setLayoutParams(Ui.matchWrap(this, 8));
        notifyCard.addView(notifBody);
        TextView globalHint = Ui.text(this,
                "Envio global pelo OneSignal para todos os inscritos no GSO. A confirmação mostrará o resultado retornado pelo servidor.",
                13, Ui.GREEN_DARK, true);
        globalHint.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        notifyCard.addView(globalHint);
        Button sendNow = Ui.primary(this, "Enviar para TODOS agora");
        sendNow.setLayoutParams(Ui.matchWrap(this, 12));
        sendNow.setOnClickListener(v -> confirm("Disparar notificação global?",
                "A mensagem será enviada a todos os inscritos no OneSignal. Confira o título e o texto antes de continuar.",
                () -> {
                    sendNow.setEnabled(false);
                    CloudStickerClient.broadcast(this, adminPassword,
                            notifTitle.getText().toString(), notifBody.getText().toString(),
                            (ok, result, error) -> runOnUiThread(() -> {
                                sendNow.setEnabled(true);
                                if (ok) Sheets.message(this, "Notificação enviada",
                                        "OneSignal aceitou o disparo. ID: "
                                        + result.optString("notificationId", "confirmado")
                                        + "\nDestinatários: "
                                        + result.optString("recipients", "processando"));
                                else Sheets.message(this, "Falha no envio",
                                        error == null ? "O servidor não confirmou o disparo." : error);
                            }));
                }));
        notifyCard.addView(sendNow);

        LinearLayout scheduleRow = new LinearLayout(this);
        scheduleRow.setOrientation(LinearLayout.HORIZONTAL);
        scheduleRow.setGravity(Gravity.CENTER_VERTICAL);
        scheduleRow.setPadding(0, Ui.dp(this, 12), 0, 0);
        EditText minutes = new EditText(this);
        minutes.setHint("Minutos");
        minutes.setText("60");
        minutes.setInputType(InputType.TYPE_CLASS_NUMBER);
        minutes.setGravity(Gravity.CENTER);
        minutes.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(this, 96), LinearLayout.LayoutParams.WRAP_CONTENT));
        scheduleRow.addView(minutes);
        Button schedule = Ui.outline(this, "Programar aviso local");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        sp.leftMargin = Ui.dp(this, 10);
        schedule.setLayoutParams(sp);
        schedule.setOnClickListener(v -> {
            long mins;
            try {
                mins = Math.max(1, Long.parseLong(minutes.getText().toString().trim()));
            } catch (Exception e) {
                mins = 60;
            }
            boolean ok = AppState.scheduleNotificationAt(this,
                    notifTitle.getText().toString(),
                    notifBody.getText().toString(),
                    System.currentTimeMillis() + mins * 60000L);
            Sheets.banner(this, ok
                    ? "Notificação programada para daqui a " + mins + " min."
                    : "Não consegui programar.");
        });
        scheduleRow.addView(schedule);
        notifyCard.addView(scheduleRow);

        Button newStickersToggle = Ui.outline(this,
                "Avisar figurinhas novas: "
                        + (AppState.notifyNewStickersEnabled(this)
                        ? "ligado" : "desligado"));
        newStickersToggle.setLayoutParams(Ui.matchWrap(this, 12));
        newStickersToggle.setOnClickListener(v -> {
            boolean now = !AppState.notifyNewStickersEnabled(this);
            AppState.setNotifyNewStickersEnabled(this, now);
            Sheets.banner(this, now
                    ? "Aviso de figurinhas novas ligado."
                    : "Aviso de figurinhas novas desligado.");
            render();
        });
        notifyCard.addView(newStickersToggle);

        TextView oneSignalLabel = Ui.text(this,
                "OneSignal integrado ao aplicativo. Este aparelho será "
                        + "registrado automaticamente após a permissão "
                        + "de notificações.",
                13, Ui.GREEN_DARK, true);
        oneSignalLabel.setPadding(0, Ui.dp(this, 18), 0, 0);
        notifyCard.addView(oneSignalLabel);
        content.addView(notifyCard);

        TextView updateTitle = Ui.text(this, "Atualização do app",
                18, Ui.INK, true);
        updateTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 2));
        content.addView(updateTitle);
        LinearLayout updateCard = Ui.card(this);
        updateCard.setLayoutParams(Ui.matchWrap(this, 10));
        TextView updateInfo = Ui.text(this,
                "Versão instalada: " + UpdateManager.currentVersionName(this)
                        + " (" + UpdateManager.currentVersionCode(this) + ").\n"
                        + "Para o app avisar \"Nova atualização disponível\" "
                        + "sozinho, publique o manifesto e o APK sempre no "
                        + "mesmo link fixo e cole o link do manifesto aqui. "
                        + "Manifesto (JSON): {\"versionCode\":10,"
                        + "\"versionName\":\"10.0\",\"apkUrl\":\"https://.../app.apk\","
                        + "\"notes\":\"o que mudou\",\"sha256\":\"...\"}. "
                        + "Sem esse link, nenhuma atualização é consultada.",
                14, Ui.MUTED, false);
        updateCard.addView(updateInfo);
        EditText updateUrl = new EditText(this);
        updateUrl.setHint("Link fixo do manifesto (https://…/versao.json)");
        updateUrl.setText(UpdateManager.manifestUrl(this));
        updateUrl.setSingleLine(true);
        updateUrl.setLayoutParams(Ui.matchWrap(this, 12));
        updateCard.addView(updateUrl);
        Button saveUrl = Ui.primary(this, "Salvar link de atualização");
        saveUrl.setLayoutParams(Ui.matchWrap(this, 10));
        saveUrl.setOnClickListener(v -> {
            UpdateManager.setManifestUrl(this, updateUrl.getText().toString());
            Sheets.banner(this, "Link salvo. Vou conferir agora.");
            UpdateManager.check(this, true, (info, error) -> {
                if (info != null) {
                    showUpdateBanner(info);
                    Sheets.banner(this, "Nova versão encontrada!");
                } else if ("sem-url".equals(error)) {
                    Sheets.banner(this, "Cole o link do manifesto primeiro.");
                } else if (error != null) {
                    Sheets.banner(this, "Não consegui conferir: " + error);
                } else {
                    Sheets.banner(this, "Você já está na versão mais nova.");
                }
            });
        });
        updateCard.addView(saveUrl);
        Button checkNow = Ui.outline(this, "Verificar atualização agora");
        checkNow.setLayoutParams(Ui.matchWrap(this, 10));
        checkNow.setOnClickListener(v ->
                UpdateManager.check(this, true, (info, error) -> {
                    if (info != null) {
                        showUpdateBanner(info);
                    } else if ("sem-url".equals(error)) {
                        Sheets.banner(this, "Falta o link fixo do manifesto (acima).");
                    } else if (error != null) {
                        Sheets.banner(this, "Não consegui conferir: " + error);
                    } else {
                        Sheets.banner(this, "Você já está na versão mais nova.");
                    }
                }));
        updateCard.addView(checkNow);
        content.addView(updateCard);

        TextView diagTitle = Ui.text(this, "Diagnóstico de som",
                18, Ui.INK, true);
        diagTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 2));
        content.addView(diagTitle);
        LinearLayout diagCard = Ui.card(this);
        diagCard.setLayoutParams(Ui.matchWrap(this, 10));
        diagCard.addView(Ui.text(this,
                "Última geração:\n" + AppState.lastSoundDiagnostic(this)
                        + "\n\nSaneamento do pacote:\n"
                        + PackStore.lastSanitizeReport(this),
                13, Ui.MUTED, false));
        Button resanitize = Ui.outline(this, "Conferir sons do pacote agora");
        resanitize.setLayoutParams(Ui.matchWrap(this, 14));
        resanitize.setOnClickListener(v -> {
            String report = PackStore.sanitizePersonalPacks(this);
            Sheets.message(this, "Conferência de sons", report);
            render();
        });
        diagCard.addView(resanitize);
        content.addView(diagCard);

        TextView toolsTitle = Ui.text(this, "Ferramentas", 18, Ui.INK, true);
        toolsTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 6));
        content.addView(toolsTitle);

        Button openingSound = Ui.outline(this, "Som de abertura: "
                + (AppState.openingSoundEnabled(this) ? "ligado" : "desligado"));
        openingSound.setLayoutParams(Ui.matchWrap(this, 8));
        openingSound.setOnClickListener(v -> {
            boolean now = !AppState.openingSoundEnabled(this);
            AppState.setOpeningSoundEnabled(this, now);
            Sheets.banner(this, now ? "Som de abertura ligado."
                    : "Som de abertura desligado.");
            render();
        });
        content.addView(openingSound);

        Button rewelcome = Ui.outline(this, "Rever boas-vindas e convite do canal");
        rewelcome.setLayoutParams(Ui.matchWrap(this, 8));
        rewelcome.setOnClickListener(v -> {
            AppState.resetWelcome(this);
            startActivity(new Intent(this, WelcomeActivity.class));
        });
        content.addView(rewelcome);

        Button resetVotes = Ui.outline(this, "Zerar votos deste aparelho");
        resetVotes.setLayoutParams(Ui.matchWrap(this, 10));
        resetVotes.setOnClickListener(v -> confirm("Zerar votos?",
                "Os votos registrados neste aparelho serão apagados.",
                () -> {
                    AppState.resetVotes(this);
                    render();
                }));
        content.addView(resetVotes);

        // Figurinhas por último e recolhíveis: não empurram o essencial.
        TextView manageTitle = Ui.text(this, "Minhas figurinhas (organizar)",
                18, Ui.INK, true);
        manageTitle.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 2));
        content.addView(manageTitle);
        LinearLayout manageCard = Ui.card(this);
        manageCard.setLayoutParams(Ui.matchWrap(this, 10));
        TextView manageSub = Ui.text(this,
                created + " figurinhas criadas neste aparelho. Excluir ou "
                        + "mudar a ordem aqui. O pacote oficial nunca é "
                        + "tocado e o pacote pessoal continua válido para "
                        + "o WhatsApp.",
                13, Ui.MUTED, false);
        manageCard.addView(manageSub);
        Button toggleStickers = Ui.outline(this, adminStickersExpanded
                ? "Ocultar figurinhas" : "Mostrar figurinhas");
        toggleStickers.setLayoutParams(Ui.matchWrap(this, 12));
        toggleStickers.setOnClickListener(v -> {
            adminStickersExpanded = !adminStickersExpanded;
            render();
        });
        manageCard.addView(toggleStickers);
        content.addView(manageCard);
        if (!adminStickersExpanded) {
            // recolhido: só o cartão acima, nada empurrando a tela
        } else {

        boolean any = false;
        for (PackStore.PackRef ref : packs) {
            if (ref.source != PackStore.Source.USER) continue;
            for (Sticker sticker : ref.pack.getStickers()) {
                if (PackStore.isSeedSticker(sticker)) continue;
                any = true;
                content.addView(adminStickerRow(ref, sticker));
            }
        }
        if (!any) {
            TextView none = Ui.text(this, "Nenhuma figurinha criada ainda.",
                    14, Ui.MUTED, false);
            none.setPadding(0, Ui.dp(this, 12), 0, 0);
            content.addView(none);
        }
        }

        Button lock = Ui.outline(this, "Sair do ADM");
        lock.setLayoutParams(Ui.matchWrap(this, 10));
        lock.setOnClickListener(v -> {
            adminUnlocked = false;
            render();
        });
        content.addView(lock);
    }

    private View adminStickerRow(PackStore.PackRef ref, Sticker sticker) {
        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 10));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View thumb = Ui.thumb(this, ref, sticker, 60);
        thumb.setOnClickListener(v -> playSound(ref, sticker));
        row.addView(thumb);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        texts.addView(Ui.text(this, Ui.stickerLabel(sticker), 14, Ui.INK, true));
        TextView sub = Ui.text(this,
                (sticker.hasSound() ? "Com som" : "Sem som")
                        + (sticker.hiddenInApp ? " · só no WhatsApp" : ""),
                12, Ui.MUTED, false);
        texts.addView(sub);
        row.addView(texts);

        if (sticker.hiddenInApp) {
            Button show = smallButton("Mostrar no app");
            show.setOnClickListener(v -> {
                try {
                    PackStore.setStickerHidden(ref, sticker.imageFileName, false);
                    Sheets.banner(this, "Figurinha de volta ao app.");
                    render();
                } catch (Exception e) {
                    Sheets.banner(this, "Não consegui mostrar.");
                }
            });
            row.addView(show);
        }
        Button up = smallButton("↑");
        up.setOnClickListener(v -> move(ref, sticker, -1));
        row.addView(up);
        Button down = smallButton("↓");
        down.setOnClickListener(v -> move(ref, sticker, 1));
        row.addView(down);
        Button delete = smallButton("Excluir");
        delete.setTextColor(Ui.RED);
        delete.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_trash, 0, 0, 0);
        delete.setCompoundDrawablePadding(Ui.dp(this, 4));
        delete.setOnClickListener(v -> confirmDelete(ref, sticker));
        row.addView(delete);
        card.addView(row);
        return card;
    }

    private Button smallButton(String label) {
        Button b = Ui.outline(this, label);
        b.setMinHeight(Ui.dp(this, 44));
        b.setTextSize(13);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.leftMargin = Ui.dp(this, 6);
        b.setLayoutParams(p);
        return b;
    }

    private void move(PackStore.PackRef ref, Sticker sticker, int delta) {
        try {
            PackStore.moveSticker(ref, sticker.imageFileName, delta);
            render();
        } catch (Exception e) {
            Sheets.banner(this, "Não consegui mover.");
        }
    }

    private void confirmDelete(PackStore.PackRef ref, Sticker sticker) {
        Sheets.confirm(this, "Excluir esta figurinha?",
                "Ela sai do app e do seu pacote no WhatsApp na próxima "
                        + "atualização do pacote. O pacote oficial não é "
                        + "tocado. Você pode desfazer logo depois.",
                "Excluir", () -> delete(ref, sticker));
    }

    private void delete(PackStore.PackRef ref, Sticker sticker) {
        try {
            if (ref.pack.getStickers().size() <= 3) {
                Sheets.banner(this,
                        "O pacote precisa de pelo menos 3 figurinhas.");
                return;
            }
            String backupId = PackStore.deleteStickerWithBackup(
                    this, ref, sticker.imageFileName);
            if (backupId == null) {
                Sheets.banner(this, "Não consegui excluir esta figurinha.");
                return;
            }
            render();
            Sheets.banner(this, "Figurinha excluída.", "Desfazer", () -> {
                if (PackStore.restoreDeletedSticker(this, backupId)) {
                    Sheets.banner(this, "Figurinha restaurada.");
                    render();
                } else {
                    Sheets.banner(this, "Não consegui desfazer.");
                }
            });
        } catch (Exception e) {
            Sheets.banner(this, "Não consegui excluir: " + e.getMessage());
        }
    }

    private void confirm(String title, String message, Runnable action) {
        Sheets.confirm(this, title, message, "Sim, confirmar", action);
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Sheets.banner(this, "Não consegui abrir o link.");
        }
    }
}
