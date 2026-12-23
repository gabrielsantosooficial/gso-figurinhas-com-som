package com.gabrielsantosooficial.figurinhas;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;


import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Editor em etapas (v7), inspirado na referência enviada pelo Gabriel e
 * mais profissional: 1 formato, 2 mídia + enquadramento, 3 trecho,
 * 4 gerar e subir ao WhatsApp. Só oferece formatos que realmente sobem:
 * com som (vídeo), animada sem som (vídeo) e estática (foto).
 */
public class EditorActivity extends AddStickerPackActivity {
    public static final String EXTRA_TELEGRAM_MEDIA_PATH = "gso_telegram_media_path";
    public static final String EXTRA_TELEGRAM_MEDIA_KIND = "gso_telegram_media_kind";
    private static final int REQUEST_VIDEO = 301;
    private static final int REQUEST_PHOTO = 302;

    private static final int FORMAT_SOUND = 0;
    private static final int FORMAT_ANIMATED = 1;
    private static final int FORMAT_STATIC = 2;

    private LinearLayout content;
    private ScrollView scroll;
    private int step = 1;
    private int format = FORMAT_SOUND;

    private Uri mediaUri;
    private Bitmap previewBitmap;
    private long durationMs;
    private List<Bitmap> thumbs = new ArrayList<>();
    private CropView cropView;
    private Matrix savedMatrix;
    private TrimView trimView;
    private TextView trimInfo;
    private boolean generated;
    private PackStore.PackRef generatedRef;
    private boolean generatedHasSound;
    private String generatedStickerName;
    private boolean saveOnlyWhatsApp;
    private boolean generatedSoundMissing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getSupportActionBar() != null) getSupportActionBar().hide();
        PackStore.migratePersonalPacks(this);

        scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 18);
        content.setPadding(pad, Ui.dp(this, 18), pad, Ui.dp(this, 28));
        scroll.addView(content);
        setContentView(scroll);
        render();
        // Abre diretamente a mídia baixada do catálogo Telegram, sem pedir nova seleção.
        String importedPath = getIntent().getStringExtra(EXTRA_TELEGRAM_MEDIA_PATH);
        String importedKind = getIntent().getStringExtra(EXTRA_TELEGRAM_MEDIA_KIND);
        if (importedPath != null && !importedPath.trim().isEmpty()) {
            File imported = new File(importedPath);
            if (imported.isFile()) {
                if ("video".equalsIgnoreCase(importedKind)) {
                    format = FORMAT_SOUND;
                    loadVideo(Uri.fromFile(imported));
                } else {
                    format = FORMAT_STATIC;
                    loadPhoto(Uri.fromFile(imported));
                }
            }
        }
    }

    @Override
    public void onBackPressed() {
        if (step > 1 && !generated) {
            step--;
            render();
        } else {
            super.onBackPressed();
        }
    }

    // ---------- moldura das etapas ----------

    private void render() {
        content.removeAllViews();
        scroll.scrollTo(0, 0);

        LinearLayout header = Ui.card(this);
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.addView(Ui.circlePhoto(this, 46));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(Ui.text(this, "Criar figurinha", 19, Ui.INK, true));
        String[] stepNames = {"formato", "mídia", "trecho", "pronta"};
        TextView sub = Ui.text(this, step + " de 4 · " + stepNames[step - 1],
                13, Ui.MUTED, false);
        texts.addView(sub);
        headerRow.addView(texts);
        header.addView(headerRow);
        content.addView(header);

        LinearLayout progress = new LinearLayout(this);
        progress.setOrientation(LinearLayout.HORIZONTAL);
        progress.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
        for (int i = 1; i <= 4; i++) {
            View bar = new View(this);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dp(this, 6), 1f);
            p.leftMargin = Ui.dp(this, 3);
            p.rightMargin = Ui.dp(this, 3);
            bar.setLayoutParams(p);
            bar.setBackground(Ui.rounded(i <= step ? Ui.GREEN : Ui.LINE, 999, this));
            progress.addView(bar);
        }
        content.addView(progress);

        if (step == 1) renderFormat();
        else if (step == 2) renderMedia();
        else if (step == 3) renderTrim();
        else renderDone();
    }

    private void addTitle(String title, String subtitle) {
        TextView t = Ui.text(this, title, 27, Ui.INK, true);
        t.setPadding(0, Ui.dp(this, 14), 0, 0);
        content.addView(t);
        TextView s = Ui.text(this, subtitle, 15, Ui.MUTED, false);
        s.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        content.addView(s);
    }

    // ---------- etapa 1: formato ----------

    private void renderFormat() {
        addTitle("Que figurinha vamos criar?",
                "Escolha o formato. Todos sobem ao WhatsApp pelo seu pacote.");

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(Ui.matchWrap(this, 10));
        row.addView(formatCard(FORMAT_STATIC, R.drawable.ic_image,
                "Estática", "Foto ou ilustração"));
        row.addView(formatCard(FORMAT_ANIMATED, R.drawable.ic_play,
                "Animada", "Vídeo sem som · até 10s"));
        row.addView(formatCard(FORMAT_SOUND, R.drawable.ic_sound,
                "Com som", "Vídeo com som · até 10s"));
        content.addView(row);

        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 18));
        TextView label = Ui.text(this, format == FORMAT_STATIC
                        ? "Da sua galeria" : "No seu pacote · até 10 s",
                14, Ui.MUTED, true);
        card.addView(label);

        Button main = Ui.primary(this, format == FORMAT_SOUND
                ? "Vídeo com som" : format == FORMAT_ANIMATED
                ? "Vídeo animado" : "Escolher foto");
        main.setLayoutParams(Ui.matchWrap(this, 12));
        main.setCompoundDrawablesWithIntrinsicBounds(
                format == FORMAT_STATIC ? R.drawable.ic_image : R.drawable.ic_video,
                0, 0, 0);
        main.setCompoundDrawablePadding(Ui.dp(this, 8));
        main.setOnClickListener(v -> pickMedia());
        card.addView(main);

        TextView note = Ui.text(this,
                "Sua figurinha entra no pacote \"" + PackStore.PACK_NAME
                        + "\", que já nasce com as oficiais — uma só já sobe "
                        + "ao WhatsApp.",
                13, Ui.MUTED, false);
        note.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(note);
        content.addView(card);
    }

    private View formatCard(int value, int icon, String title, String body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        p.leftMargin = Ui.dp(this, 4);
        p.rightMargin = Ui.dp(this, 4);
        card.setLayoutParams(p);
        boolean selected = format == value;
        android.graphics.drawable.GradientDrawable bg =
                Ui.rounded(Ui.MINT, 24, this);
        if (selected) bg.setStroke(Ui.dp(this, 2), Ui.GREEN);
        card.setBackground(bg);
        card.setElevation(Ui.dp(this, 2));
        int pad = Ui.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);
        card.setMinimumHeight(Ui.dp(this, 150));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView badge = new TextView(this);
        int s = Ui.dp(this, 44);
        badge.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        badge.setBackground(Ui.rounded(Color.WHITE, 14, this));
        badge.setCompoundDrawablesWithIntrinsicBounds(icon, 0, 0, 0);
        badge.setGravity(Gravity.CENTER);
        top.addView(badge);
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        top.addView(spacer);
        TextView radio = new TextView(this);
        int r = Ui.dp(this, 24);
        radio.setLayoutParams(new LinearLayout.LayoutParams(r, r));
        android.graphics.drawable.GradientDrawable circle =
                Ui.rounded(selected ? Ui.GREEN : Color.TRANSPARENT, 999, this);
        circle.setStroke(Ui.dp(this, 2), selected ? Ui.GREEN : Ui.MUTED);
        radio.setBackground(circle);
        top.addView(radio);
        card.addView(top);

        TextView t = Ui.text(this, title, 17, Ui.INK, true);
        t.setPadding(0, Ui.dp(this, 16), 0, 0);
        card.addView(t);
        TextView b = Ui.text(this, body, 13, Ui.MUTED, false);
        b.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(b);

        card.setOnClickListener(v -> {
            format = value;
            render();
        });
        return card;
    }

    // ---------- etapa 2: mídia + enquadramento ----------

    private void pickMedia() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(format == FORMAT_STATIC ? "image/*" : "video/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(intent,
                    format == FORMAT_STATIC ? REQUEST_PHOTO : REQUEST_VIDEO);
        } catch (Exception e) {
            Sheets.banner(this, "Não consegui abrir a galeria.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (requestCode == REQUEST_VIDEO) loadVideo(data.getData());
        else if (requestCode == REQUEST_PHOTO) loadPhoto(data.getData());
    }

    private void loadVideo(Uri uri) {
        Sheets.Progress dialog = Sheets.progress(this, "Abrindo vídeo", "Aguarde…");
        new Thread(() -> {
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(this, uri);
                String duration = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_DURATION);
                long parsed = duration == null ? 0 : Long.parseLong(duration);
                Bitmap frame = retriever.getFrameAtTime(0,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                List<Bitmap> loadedThumbs = new ArrayList<>();
                if (parsed > 0) {
                    for (int i = 0; i < 10; i++) {
                        long timeUs = parsed * 1000L * i / 10;
                        Bitmap thumb = retriever.getFrameAtTime(timeUs,
                                MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                        if (thumb != null) {
                            loadedThumbs.add(Bitmap.createScaledBitmap(thumb, 180, 180, true));
                            thumb.recycle();
                        }
                    }
                }
                retriever.release();
                if (frame == null || parsed <= 0) {
                    throw new IllegalStateException("não consegui ler esse vídeo");
                }
                runOnUiThread(() -> {
                    dialog.dismiss();
                    mediaUri = uri;
                    durationMs = parsed;
                    previewBitmap = frame;
                    thumbs = loadedThumbs;
                    step = 2;
                    render();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dialog.dismiss();
                    Sheets.banner(this, "Erro ao abrir o vídeo: " + e.getMessage());
                });
            }
        }).start();
    }

    private void loadPhoto(Uri uri) {
        Sheets.Progress dialog = Sheets.progress(this, "Abrindo foto", "Aguarde…");
        new Thread(() -> {
            try {
                Bitmap bitmap;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    bitmap = BitmapFactory.decodeStream(in);
                }
                if (bitmap == null) throw new IllegalStateException("foto inválida");
                runOnUiThread(() -> {
                    dialog.dismiss();
                    mediaUri = uri;
                    previewBitmap = bitmap;
                    durationMs = 0;
                    step = 2;
                    render();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dialog.dismiss();
                    Sheets.banner(this, "Erro ao abrir a foto: " + e.getMessage());
                });
            }
        }).start();
    }

    private void renderMedia() {
        addTitle("Enquadre no quadrado",
                "Arraste para mover e use a pinça para dar zoom. "
                        + "É esse quadrado que vira a figurinha.");

        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 10));
        cropView = new CropView(this);
        cropView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(cropView);
        content.addView(card);
        if (previewBitmap != null) {
            cropView.post(() -> cropView.setBitmap(previewBitmap, false));
        }

        Button change = Ui.outline(this, format == FORMAT_STATIC
                ? "Trocar foto" : "Trocar vídeo");
        change.setLayoutParams(Ui.matchWrap(this, 16));
        change.setOnClickListener(v -> pickMedia());
        content.addView(change);

        Button next = Ui.primary(this, format == FORMAT_STATIC
                ? "Continuar" : "Escolher o trecho");
        next.setLayoutParams(Ui.matchWrap(this, 12));
        next.setOnClickListener(v -> {
            if (cropView != null) savedMatrix = cropView.getMatrixFor512();
            if (format == FORMAT_STATIC) {
                generate();
            } else {
                step = 3;
                render();
            }
        });
        content.addView(next);
    }

    // ---------- etapa 3: trecho ----------

    private void renderTrim() {
        addTitle("Escolha o trecho",
                "Arraste as alças verdes para o começo e o fim. "
                        + "Arraste o meio para mover o trecho.");

        LinearLayout dark = new LinearLayout(this);
        dark.setOrientation(LinearLayout.VERTICAL);
        dark.setBackground(Ui.rounded(Ui.DARK, 28, this));
        dark.setElevation(Ui.dp(this, 4));
        int p = Ui.dp(this, 18);
        dark.setPadding(p, p, p, p);
        dark.setLayoutParams(Ui.matchWrap(this, 10));

        trimInfo = Ui.text(this, "", 15, Color.parseColor("#C8E6D5"), true);
        trimInfo.setGravity(Gravity.CENTER);
        dark.addView(trimInfo);

        trimView = new TrimView(this);
        trimView.setLayoutParams(Ui.matchWrap(this, 14));
        trimView.setListener((startMs, endMs, finished) -> {
            updateTrimInfo(startMs, endMs);
            if (finished) updatePreviewFrame(startMs);
        });
        dark.addView(trimView);

        LinearLayout durations = new LinearLayout(this);
        durations.setOrientation(LinearLayout.HORIZONTAL);
        durations.setPadding(0, Ui.dp(this, 16), 0, 0);
        for (long seconds : new long[]{3, 5, 10}) {
            Button b = Ui.outline(this, seconds + " s");
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            bp.leftMargin = Ui.dp(this, 4);
            bp.rightMargin = Ui.dp(this, 4);
            b.setLayoutParams(bp);
            b.setOnClickListener(v -> trimView.setWindowLength(seconds * 1000L));
            durations.addView(b);
        }
        dark.addView(durations);

        LinearLayout fine = new LinearLayout(this);
        fine.setOrientation(LinearLayout.HORIZONTAL);
        fine.setGravity(Gravity.CENTER_VERTICAL);
        fine.setPadding(0, Ui.dp(this, 12), 0, 0);
        fine.addView(fineButton("−", () ->
                trimView.setRange(trimView.getStartMs() - 100, trimView.getEndMs())));
        TextView startLabel = Ui.text(this, "Início", 14, Color.WHITE, true);
        startLabel.setGravity(Gravity.CENTER);
        startLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        fine.addView(startLabel);
        fine.addView(fineButton("+", () ->
                trimView.setRange(trimView.getStartMs() + 100, trimView.getEndMs())));
        fine.addView(fineButton("−", () ->
                trimView.setRange(trimView.getStartMs(), trimView.getEndMs() - 100)));
        TextView endLabel = Ui.text(this, "Fim", 14, Color.WHITE, true);
        endLabel.setGravity(Gravity.CENTER);
        endLabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        fine.addView(endLabel);
        fine.addView(fineButton("+", () ->
                trimView.setRange(trimView.getStartMs(), trimView.getEndMs() + 100)));
        dark.addView(fine);
        content.addView(dark);

        trimView.post(() -> trimView.setVideo(durationMs, thumbs));

        LinearLayout soundCard = Ui.card(this);
        soundCard.setLayoutParams(Ui.matchWrap(this, 16));
        LinearLayout soundRow = new LinearLayout(this);
        soundRow.setOrientation(LinearLayout.HORIZONTAL);
        soundRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = new TextView(this);
        int s = Ui.dp(this, 48);
        badge.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        badge.setBackground(Ui.rounded(Ui.MINT, 16, this));
        badge.setCompoundDrawablesWithIntrinsicBounds(
                format == FORMAT_SOUND ? R.drawable.ic_sound : R.drawable.ic_play,
                0, 0, 0);
        badge.setGravity(Gravity.CENTER);
        soundRow.addView(badge);
        LinearLayout soundTexts = new LinearLayout(this);
        soundTexts.setOrientation(LinearLayout.VERTICAL);
        soundTexts.setPadding(Ui.dp(this, 14), 0, 0, 0);
        soundTexts.addView(Ui.text(this,
                format == FORMAT_SOUND ? "Com som" : "Sem som", 16, Ui.INK, true));
        TextView soundBody = Ui.text(this, format == FORMAT_SOUND
                        ? "O som deste trecho vai junto da figurinha. O vídeo precisa ter som."
                        : "A figurinha anima, mas não toca som.",
                14, Ui.MUTED, false);
        soundBody.setPadding(0, Ui.dp(this, 2), 0, 0);
        soundTexts.addView(soundBody);
        soundRow.addView(soundTexts);
        soundCard.addView(soundRow);
        content.addView(soundCard);

        Button use = Ui.primary(this, "Usar este trecho");
        use.setLayoutParams(Ui.matchWrap(this, 18));
        use.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_check, 0, 0, 0);
        use.setCompoundDrawablePadding(Ui.dp(this, 8));
        use.setOnClickListener(v -> generate());
        content.addView(use);
    }

    private Button fineButton(String label, Runnable action) {
        Button b = Ui.outline(this, label);
        b.setMinHeight(Ui.dp(this, 48));
        b.setTextSize(18);
        b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 54),
                LinearLayout.LayoutParams.WRAP_CONTENT));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void updateTrimInfo(long startMs, long endMs) {
        if (trimInfo == null) return;
        trimInfo.setText(String.format(Locale.US,
                "Início %s · %.1f s · Fim %s",
                clock(startMs), (endMs - startMs) / 1000f, clock(endMs)));
    }

    private static String clock(long ms) {
        long totalSeconds = ms / 1000;
        return String.format(Locale.US, "%d:%02d,%d",
                totalSeconds / 60, totalSeconds % 60, (ms % 1000) / 100);
    }

    private void updatePreviewFrame(long startMs) {
        if (mediaUri == null || format == FORMAT_STATIC) return;
        final Uri uri = mediaUri;
        new Thread(() -> {
            try {
                MediaMetadataRetriever retriever = new MediaMetadataRetriever();
                retriever.setDataSource(this, uri);
                Bitmap frame = retriever.getFrameAtTime(startMs * 1000,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                retriever.release();
                if (frame != null) {
                    runOnUiThread(() -> previewBitmap = frame);
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    // ---------- gerar ----------

    private void generate() {
        if (mediaUri == null || previewBitmap == null) {
            Sheets.banner(this, "Escolha a mídia primeiro.");
            return;
        }
        final Matrix matrix = savedMatrix != null ? savedMatrix
                : cropView != null ? cropView.getMatrixFor512() : new Matrix();
        final long startMs = trimView != null ? trimView.getStartMs() : 0;
        final long endMs = trimView != null ? trimView.getEndMs()
                : Math.min(durationMs, 5000);
        final boolean withSound = format == FORMAT_SOUND;
        final boolean animated = format != FORMAT_STATIC;
        final Uri uri = mediaUri;
        final Bitmap photo = previewBitmap;

        GsoStudioProgress dialog = new GsoStudioProgress(this, "Gerando sua figurinha", "Preparando…", photo, uri);
        new Thread(() -> {
            try {
                File tmpDir = new File(getCacheDir(), "gerando");
                if (!tmpDir.mkdirs() && !tmpDir.isDirectory()) {
                    throw new IllegalStateException("sem espaço para gerar");
                }
                File webp = new File(tmpDir, "figurinha.webp");
                File sound = null;
                if (animated) {
                    sound = MediaConverter.createAnimatedSticker(this, uri,
                            startMs, endMs, matrix, webp,
                            new File(tmpDir, "som"),
                            message -> runOnUiThread(() -> dialog.setMessage(message)));
                    if (!withSound) sound = null;
                } else {
                    runOnUiThread(() -> dialog.setMessage("Gerando a figurinha…"));
                    MediaConverter.createStaticSticker(photo, matrix, webp);
                }
                boolean soundMissing = withSound && sound == null;

                PackStore.PackRef ref = PackStore.ensurePersonalPack(this, animated);
                Sticker added = PackStore.addSticker(this, ref, webp, sound, null);
                PackStore.PackRef updated =
                        PackStore.findUserPack(this, ref.pack.identifier);
                if (updated == null || !PackStore.isValidForWhatsApp(updated)) {
                    PackStore.deleteSticker(updated != null ? updated : ref,
                            added.imageFileName);
                    if (sound != null) {
                        PackStore.PackRef retryRef =
                                PackStore.findUserPack(this, ref.pack.identifier);
                        PackStore.addSticker(this, retryRef, webp, null, null);
                        updated = PackStore.findUserPack(this, ref.pack.identifier);
                        soundMissing = withSound;
                        sound = null;
                    }
                    if (updated == null || !PackStore.isValidForWhatsApp(updated)) {
                        String reason = updated == null ? "pacote não encontrado"
                                : PackStore.validationReason(updated);
                        throw new IllegalStateException(
                                "a figurinha ficou fora das regras do WhatsApp ("
                                        + reason + "); tente um trecho mais curto");
                    }
                }
                PackStore.migratePersonalPacks(this);
                generatedRef = PackStore.findUserPack(this, ref.pack.identifier);
                if (generatedRef != null && generatedRef.pack.getStickers() != null
                        && !generatedRef.pack.getStickers().isEmpty()) {
                    List<Sticker> all = generatedRef.pack.getStickers();
                    generatedStickerName = all.get(all.size() - 1).imageFileName;
                }
                saveOnlyWhatsApp = false;
                AppState.saveSoundDiagnostic(this,
                        MediaConverter.lastSoundDiagnostic);
                generatedHasSound = sound != null;
                generatedSoundMissing = soundMissing;
                generated = true;
                // Notificação local do próprio GSO ao concluir a conversão.
                // O canal usa o som personalizado configurado no aplicativo.
                if (AppState.notifyNewStickersEnabled(this)
                        && AppState.notificationsGranted(this)) {
                    AppState.postNotification(this, "Sua figurinha está pronta!",
                            "A criação terminou. Toque para abrir o GSO Figurinhas e compartilhar no WhatsApp.");
                }
                runOnUiThread(() -> {
                    dialog.dismiss();
                    step = 4;
                    render();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dialog.dismiss();
                    Sheets.message(this, "Não consegui gerar",
                            String.valueOf(e.getMessage()));
                });
            }
        }).start();
    }

    /** Cartão de escolha "onde salvar", com estado selecionado claro. */
    private LinearLayout choiceCard(boolean onlyWhatsApp, String title, String body) {
        boolean selected = saveOnlyWhatsApp == onlyWhatsApp;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable bg =
                Ui.rounded(selected ? Ui.MINT : android.graphics.Color.WHITE, 20, this);
        bg.setStroke(Ui.dp(this, selected ? 2 : 1),
                selected ? Ui.GREEN : Ui.LINE);
        card.setBackground(bg);
        card.setElevation(Ui.dp(this, 1));
        int pad = Ui.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        card.setLayoutParams(Ui.matchWrap(this, 10));

        TextView radio = new TextView(this);
        int s = Ui.dp(this, 26);
        radio.setLayoutParams(new LinearLayout.LayoutParams(s, s));
        android.graphics.drawable.GradientDrawable circle =
                Ui.rounded(selected ? Ui.GREEN : android.graphics.Color.WHITE, 999, this);
        circle.setStroke(Ui.dp(this, 2), selected ? Ui.GREEN : Ui.MUTED);
        radio.setBackground(circle);
        if (selected) {
            radio.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_check, 0, 0, 0);
            radio.setGravity(Gravity.CENTER);
        }
        card.addView(radio);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 14), 0, 0, 0);
        texts.addView(Ui.text(this, title, 16, Ui.INK, true));
        TextView b = Ui.text(this, body, 13, Ui.MUTED, false);
        b.setPadding(0, Ui.dp(this, 3), 0, 0);
        texts.addView(b);
        card.addView(texts);

        card.setOnClickListener(v -> {
            saveOnlyWhatsApp = onlyWhatsApp;
            render();
        });
        return card;
    }

    // ---------- etapa 4: pronta ----------

    private void renderDone() {
        addTitle("Sua figurinha está pronta!",
                "Escolha onde ela fica e adicione ao WhatsApp.");

        LinearLayout card = Ui.card(this);
        card.setLayoutParams(Ui.matchWrap(this, 10));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        if (generatedRef != null && generatedRef.pack.getStickers() != null
                && !generatedRef.pack.getStickers().isEmpty()) {
            List<Sticker> stickers = generatedRef.pack.getStickers();
            Sticker last = stickers.get(stickers.size() - 1);
            card.addView(Ui.thumb(this, generatedRef, last, 180));
            TextView label = Ui.text(this, Ui.stickerLabel(last), 15, Ui.INK, true);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, Ui.dp(this, 12), 0, 0);
            card.addView(label);
            if (generatedHasSound) {
                TextView chip = Ui.chip(this, "COM SOM", Ui.MINT, Ui.GREEN_DARK);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                cp.topMargin = Ui.dp(this, 8);
                cp.gravity = Gravity.CENTER_HORIZONTAL;
                chip.setLayoutParams(cp);
                card.addView(chip);
            }
        }
        if (generatedSoundMissing) {
            TextView warn = Ui.text(this,
                    "Atenção: desta vez o som NÃO foi junto. Motivo: "
                            + MediaConverter.lastSoundDiagnostic
                            + " A figurinha entrou sem som, e o pacote "
                            + "continua válido para o WhatsApp.",
                    14, Ui.RED, true);
            warn.setGravity(Gravity.CENTER);
            warn.setPadding(0, Ui.dp(this, 12), 0, 0);
            card.addView(warn);
        }
        TextView pack = Ui.text(this, "Pacote: " + PackStore.PACK_NAME,
                13, Ui.MUTED, false);
        pack.setGravity(Gravity.CENTER);
        pack.setPadding(0, Ui.dp(this, 12), 0, 0);
        card.addView(pack);
        content.addView(card);

        // Escolha dele: no app também, ou só no WhatsApp.
        TextView choiceTitle = Ui.text(this, "Onde salvar esta figurinha?",
                16, Ui.INK, true);
        choiceTitle.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 4));
        content.addView(choiceTitle);
        content.addView(choiceCard(false, "No app e no WhatsApp",
                "Fica em \"Minhas figurinhas\", entra na votação e vai "
                        + "para o WhatsApp."));
        content.addView(choiceCard(true, "Só no WhatsApp",
                "Vai para o WhatsApp e não aparece nas listas do app. "
                        + "Ela continua no pacote, então não some do WhatsApp."));

        Button add = Ui.primary(this, "Salvar e adicionar ao WhatsApp");
        add.setLayoutParams(Ui.matchWrap(this, 18));
        add.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_check, 0, 0, 0);
        add.setCompoundDrawablePadding(Ui.dp(this, 8));
        add.setOnClickListener(v -> {
            if (generatedRef == null) return;
            try {
                if (generatedStickerName != null) {
                    PackStore.setStickerHidden(generatedRef,
                            generatedStickerName, saveOnlyWhatsApp);
                    generatedRef = PackStore.findUserPack(this,
                            generatedRef.pack.identifier);
                }
            } catch (Exception e) {
                Sheets.banner(this, "Não consegui guardar a escolha.");
            }
            if (generatedRef != null) {
                addStickerPackToWhatsApp(generatedRef.pack.identifier,
                        PackStore.PACK_NAME);
            }
        });
        content.addView(add);

        Button seeList = Ui.outline(this,
                saveOnlyWhatsApp ? "Voltar ao início" : "Ver na minha lista");
        seeList.setLayoutParams(Ui.matchWrap(this, 12));
        seeList.setOnClickListener(v -> {
            Intent home = new Intent(this, HomeActivity.class);
            home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(home);
            finish();
        });
        content.addView(seeList);

        Button another = Ui.outline(this, "Criar outra");
        another.setLayoutParams(Ui.matchWrap(this, 12));
        another.setOnClickListener(v -> {
            generated = false;
            generatedRef = null;
            mediaUri = null;
            previewBitmap = null;
            step = 1;
            render();
        });
        content.addView(another);
    }
}
