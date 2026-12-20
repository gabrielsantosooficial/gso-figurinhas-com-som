package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Armazenamento dos pacotes de figurinhas.
 *
 * Fontes:
 * - BUILTIN: pacote oficial dentro do APK (assets), exatamente como na v1.
 * - USER: pacote pessoal criado no aparelho pelo editor
 *   (filesDir/userpacks), sempre com o nome fixo oficial.
 */
final class PackStore {

    /** Nome fixo de TODOS os pacotes, para nunca aparecer outro nome no WhatsApp. */
    static final String PACK_NAME =
            "Gabriel Santos Oficial | Figurinhas com Som. @gabriel_santosooficial";
    static final String PUBLISHER = "Gabriel Santos Oficial";
    static final String PERSONAL_ANIMATED_ID = "gabriel_oficial_animado";
    static final String PERSONAL_STATIC_ID = "gabriel_oficial_parado";

    enum Source {BUILTIN, USER}

    static final class PackRef {
        final StickerPack pack;
        final Source source;
        final File dir; // null para BUILTIN (assets)

        PackRef(StickerPack pack, Source source, File dir) {
            this.pack = pack;
            this.source = source;
            this.dir = dir;
        }

        String sourceLabel() {
            switch (source) {
                case BUILTIN:
                    return "Oficial (do app)";
                default:
                    return "Meu pacote";
            }
        }
    }

    private PackStore() {
    }

    private static File userRoot(Context context) {
        return new File(context.getFilesDir(), "userpacks");
    }

    static List<PackRef> builtinPacks(Context context) {
        List<PackRef> result = new ArrayList<>();
        try (InputStream in = context.getAssets().open("contents.json")) {
            for (StickerPack pack : ContentFileParser.parseStickerPacks(in)) {
                result.add(new PackRef(pack, Source.BUILTIN, null));
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    static List<PackRef> dynamicPacks(Context context, Source source) {
        List<PackRef> result = new ArrayList<>();
        File root = userRoot(context);
        File[] dirs = root.listFiles();
        if (dirs == null) {
            return result;
        }
        List<File> sorted = new ArrayList<>();
        Collections.addAll(sorted, dirs);
        Collections.sort(sorted, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return a.getName().compareTo(b.getName());
            }
        });
        for (File dir : sorted) {
            if (!dir.isDirectory()) {
                continue;
            }
            try {
                StickerPack pack = readPackJson(new File(dir, "pack.json"));
                if (pack != null) {
                    result.add(new PackRef(pack, source, dir));
                }
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    /** Pacotes expostos ao WhatsApp: oficial (v1) + pessoal válido (3–30). */
    static List<PackRef> packsForWhatsApp(Context context) {
        List<PackRef> result = new ArrayList<>();
        result.addAll(builtinPacks(context));
        for (PackRef ref : dynamicPacks(context, Source.USER)) {
            if (isValidForWhatsApp(ref)) {
                result.add(ref);
            }
        }
        return result;
    }

    static List<PackRef> allPacks(Context context) {
        List<PackRef> result = new ArrayList<>();
        result.addAll(builtinPacks(context));
        result.addAll(dynamicPacks(context, Source.USER));
        return result;
    }

    static PackRef findUserPack(Context context, String identifier) {
        for (PackRef ref : dynamicPacks(context, Source.USER)) {
            if (ref.pack.identifier.equals(identifier)) {
                return ref;
            }
        }
        return null;
    }


    /**
     * image_data_version SEMPRE crescente de verdade (segundos desde epoch).
     * BUG v6: versao pequena (1,2,3...) resetava a cada reinstalacao; o
     * WhatsApp, que ja tinha o pacote pessoal em cache com versao maior de
     * versoes anteriores do app, ignorava o conteudo novo e a figurinha
     * criada nunca subia. Com epoch, toda alteracao supera qualquer cache.
     */
    private static String nextDataVersion(StickerPack pack) {
        long current = 0;
        try {
            current = Long.parseLong(pack.imageDataVersion);
        } catch (Exception ignored) {
            current = 0;
        }
        long now = System.currentTimeMillis() / 1000L;
        return String.valueOf(Math.max(current + 1, now));
    }

    /**
     * Migra pacotes pessoais criados por versoes antigas: avoid_cache=true
     * (WhatsApp rele o pacote em vez de usar cache) e versao epoch.
     * Chamado na abertura do app e antes de adicionar ao WhatsApp.
     */
    private static boolean sanitizedThisProcess;

    /**
     * Saneamento v10: nenhum pacote é exposto ao WhatsApp com som
     * duvidoso. Cada sound_file do pacote pessoal passa pela validação
     * rígida; som inválido é reparado (remux) ou quarentenado — a
     * figurinha fica sem som, o pacote nunca mais é rejeitado por som
     * de figurinha antiga. Relatório legível fica no ADM.
     */
    static String sanitizePersonalPacks(Context context) {
        StringBuilder report = new StringBuilder();
        for (PackRef ref : dynamicPacks(context, Source.USER)) {
            if (ref.pack.getStickers() == null) continue;
            List<Sticker> stickers = new ArrayList<>(ref.pack.getStickers());
            boolean changed = false;
            for (int i = 0; i < stickers.size(); i++) {
                Sticker sticker = stickers.get(i);
                if (sticker.soundFileName == null) continue;
                File sound = new File(ref.dir, sticker.soundFileName);
                WebPInfo info = readWebPInfo(new File(ref.dir, sticker.imageFileName));
                long animMs = info == null ? 0 : info.totalDurationMs;
                SoundValidator.Result r = SoundValidator.validate(sound, animMs);
                if (r.ok) continue;
                boolean repaired = sticker.soundFileName.endsWith(".opus")
                        ? OggOpusMuxer.repair(sound, animMs)
                        : Mp4AudioMuxer.repair(sound, animMs);
                if (repaired && SoundValidator.validate(sound, animMs).ok) {
                    report.append("Som reparado: ").append(sticker.soundFileName)
                            .append(" (").append(r.reason).append(")\n");
                    changed = true;
                    continue;
                }
                // quarentena: figurinha fica, som sai do pacote
                File quarantine = new File(ref.dir, "quarentena");
                //noinspection ResultOfMethodCallIgnored
                quarantine.mkdirs();
                if (sound.isFile()) {
                    try {
                        copyFile(sound, new File(quarantine, sticker.soundFileName));
                    } catch (Exception ignored) {
                    }
                    deleteQuietly(sound);
                }
                Sticker copy = new Sticker(sticker.imageFileName, sticker.emojis,
                        sticker.accessibilityText, null);
                copy.setSize(sticker.size);
                copy.hiddenInApp = sticker.hiddenInApp;
                stickers.set(i, copy);
                changed = true;
                report.append("Som removido (quarentena): ")
                        .append(sticker.soundFileName).append(" — ")
                        .append(r.reason).append("\n");
            }
            if (changed) {
                try {
                    writePackJson(ref.dir, withStickers(ref.pack, stickers));
                } catch (Exception ignored) {
                }
            }
        }
        String text = report.length() == 0
                ? "Nenhum som inválido encontrado nos pacotes pessoais."
                : report.toString().trim();
        try {
            context.getSharedPreferences("gabriel_oficial_v7", Context.MODE_PRIVATE)
                    .edit().putString("sound_sanitize_report", text).apply();
        } catch (Exception ignored) {
        }
        return text;
    }

    static String lastSanitizeReport(Context context) {
        return context.getSharedPreferences("gabriel_oficial_v7", Context.MODE_PRIVATE)
                .getString("sound_sanitize_report", "Ainda não conferido nesta versão.");
    }

    static void migratePersonalPacks(Context context) {
        if (!sanitizedThisProcess) {
            sanitizedThisProcess = true;
            try {
                sanitizePersonalPacks(context);
            } catch (Exception ignored) {
            }
        }
        for (PackRef ref : dynamicPacks(context, Source.USER)) {
            // Reparo v9: figurinha de vídeo criada na v7/v8 saiu sem o
            // flag de alfa no VP8X e o WhatsApp recusava. Corrige o byte
            // no lugar, sem perder a figurinha já criada.
            if (ref.pack.animatedStickerPack && ref.pack.getStickers() != null) {
                for (Sticker sticker : ref.pack.getStickers()) {
                    repairAlphaFlag(new File(ref.dir, sticker.imageFileName));
                }
            }
            long version = 0;
            try {
                version = Long.parseLong(ref.pack.imageDataVersion);
            } catch (Exception ignored) {
            }
            if (!ref.pack.avoidCache || version < 1700000000L) {
                try {
                    StickerPack migrated = new StickerPack(ref.pack.identifier,
                            PACK_NAME, PUBLISHER, ref.pack.trayImageFile,
                            ref.pack.publisherEmail, ref.pack.publisherWebsite,
                            ref.pack.privacyPolicyWebsite,
                            ref.pack.licenseAgreementWebsite,
                            nextDataVersion(ref.pack), true,
                            ref.pack.animatedStickerPack);
                    migrated.setStickers(ref.pack.getStickers());
                    writePackJson(ref.dir, migrated);
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** Motivo legivel de um pacote pessoal nao estar pronto p/ WhatsApp. */
    static String validationReason(PackRef ref) {
        if (ref.source == Source.BUILTIN) return null;
        if (isValidForWhatsApp(ref)) return null;
        List<Sticker> stickers = ref.pack.getStickers();
        if (stickers == null || stickers.size() < 3) {
            return "pacote com menos de 3 figurinhas";
        }
        if (stickers.size() > 30) return "pacote com mais de 30 figurinhas";
        File tray = new File(ref.dir, ref.pack.trayImageFile);
        if (!tray.isFile() || tray.length() == 0 || tray.length() > 50 * 1024) {
            return "ícone do pacote fora da regra";
        }
        for (Sticker sticker : stickers) {
            File image = new File(ref.dir, sticker.imageFileName);
            if (!image.isFile()) return "arquivo sumiu: " + sticker.imageFileName;
            long max = ref.pack.animatedStickerPack ? 500 * 1024 : 100 * 1024;
            if (image.length() > max) {
                return "figurinha acima do tamanho (" + (image.length() / 1024)
                        + " KB): " + sticker.imageFileName;
            }
            WebPInfo info = readWebPInfo(image);
            if (info == null) return "figurinha ilegível: " + sticker.imageFileName;
            if (info.width != 512 || info.height != 512) {
                return "figurinha não é 512x512 (" + info.width + "x" + info.height
                        + "): " + sticker.imageFileName;
            }
            if (info.animated != ref.pack.animatedStickerPack) {
                return "mistura de figurinha parada e animada no mesmo pacote";
            }
            if (ref.pack.animatedStickerPack && !info.hasAlpha) {
                return "figurinha animada sem fundo transparente: "
                        + sticker.imageFileName;
            }
            if (ref.pack.animatedStickerPack
                    && (info.frameCount < 2 || info.totalDurationMs > 10000
                    || info.minFrameDurationMs < 8)) {
                return "animação fora da regra (quadros/duração): "
                        + sticker.imageFileName;
            }
            if (sticker.soundFileName != null) {
                File sound = new File(ref.dir, sticker.soundFileName);
                SoundValidator.Result r =
                        SoundValidator.validate(sound, info.totalDurationMs);
                if (!r.ok) {
                    return "som fora da regra (" + r.reason + "): "
                            + sticker.soundFileName;
                }
            }
        }
        return "algum arquivo fora das regras do WhatsApp";
    }

    /** Reordena figurinha dentro do pacote pessoal (ADM organizar). */
    static void moveSticker(PackRef ref, String imageFileName, int delta)
            throws IOException, JSONException {
        List<Sticker> stickers = new ArrayList<>(ref.pack.getStickers());
        int index = -1;
        for (int i = 0; i < stickers.size(); i++) {
            if (stickers.get(i).imageFileName.equals(imageFileName)) index = i;
        }
        int target = index + delta;
        if (index < 0 || target < 0 || target >= stickers.size()) return;
        Collections.swap(stickers, index, target);
        writePackJson(ref.dir, withStickers(ref.pack, stickers));
    }

    /**
     * Validação rígida antes de expor um pacote dinâmico ao WhatsApp.
     * Um único arquivo fora da spec faz o WhatsApp recusar a importação,
     * então pacote inválido simplesmente não aparece para ele — o pacote
     * oficial (assets, validado) nunca é prejudicado por um pacote pessoal.
     */
    static boolean isValidForWhatsApp(PackRef ref) {
        try {
            StickerPack pack = ref.pack;
            if (pack == null || ref.dir == null || !ref.dir.isDirectory()) return false;
            if (pack.identifier == null || pack.identifier.isEmpty()
                    || pack.identifier.length() >= 128) return false;
            if (PACK_NAME.length() > 128) return false;
            List<Sticker> stickers = pack.getStickers();
            if (stickers == null || stickers.size() < 3 || stickers.size() > 30) return false;
            File tray = new File(ref.dir, pack.trayImageFile);
            if (!tray.isFile() || tray.length() == 0 || tray.length() > 50 * 1024) return false;
            android.graphics.BitmapFactory.Options trayOpts =
                    new android.graphics.BitmapFactory.Options();
            trayOpts.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(tray.getAbsolutePath(), trayOpts);
            if (trayOpts.outWidth != 96 || trayOpts.outHeight != 96) return false;
            for (Sticker sticker : stickers) {
                File image = new File(ref.dir, sticker.imageFileName);
                if (!image.isFile() || image.length() == 0) return false;
                long maxImage = pack.animatedStickerPack ? 500 * 1024 : 100 * 1024;
                if (image.length() > maxImage) return false;
                // Estrutura lida do próprio WebP (canvas, alfa, quadros,
                // durações) — é o que o WhatsApp confere na importação.
                WebPInfo info = readWebPInfo(image);
                if (info == null || info.width != 512 || info.height != 512) return false;
                if (info.animated != pack.animatedStickerPack) return false;
                if (pack.animatedStickerPack) {
                    // Fundo transparente é exigência do WhatsApp; sem alfa
                    // ele recusa a figurinha animada (bug do vídeo na v8).
                    if (!info.hasAlpha) return false;
                    if (info.frameCount < 2 || info.totalDurationMs > 10000
                            || info.minFrameDurationMs < 8) return false;
                }
                if (sticker.emojis == null || sticker.emojis.isEmpty()
                        || sticker.emojis.size() > 3) return false;
                if (sticker.soundFileName != null) {
                    if (!StickerPackValidator.isSupportedSoundFileName(sticker.soundFileName)
                            || sticker.soundFileName.contains("/")
                            || sticker.soundFileName.contains("..")) return false;
                    // Validação rígida completa (páginas/CRC/granule no
                    // Opus, caixas/edit list no M4A, duração x animação):
                    // som duvidoso nunca é exposto ao WhatsApp.
                    File sound = new File(ref.dir, sticker.soundFileName);
                    if (!SoundValidator.validate(sound, info.totalDurationMs).ok) {
                        return false;
                    }
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Estrutura de um WebP lida dos chunks, sem decodificar pixels. */
    static final class WebPInfo {
        int width;
        int height;
        boolean animated;
        boolean hasAlpha;
        int frameCount;
        long totalDurationMs;
        int minFrameDurationMs = Integer.MAX_VALUE;
    }

    static WebPInfo readWebPInfo(File file) {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            copyStream(in, buffer);
            return parseWebPInfo(buffer.toByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    static WebPInfo parseWebPInfo(byte[] d) {
        try {
            if (d.length < 21 || !"RIFF".equals(new String(d, 0, 4, StandardCharsets.US_ASCII))
                    || !"WEBP".equals(new String(d, 8, 4, StandardCharsets.US_ASCII))) {
                return null;
            }
            WebPInfo info = new WebPInfo();
            int i = 12;
            while (i + 8 <= d.length) {
                String tag = new String(d, i, 4, StandardCharsets.US_ASCII);
                long size = uint32Le(d, i + 4);
                if (size < 0 || i + 8 + size > d.length) return null;
                int body = i + 8;
                if ("VP8X".equals(tag) && size >= 10) {
                    int flags = d[body] & 0xFF;
                    info.animated = (flags & 0x02) != 0;
                    info.hasAlpha = (flags & 0x10) != 0;
                    info.width = uint24Le(d, body + 4) + 1;
                    info.height = uint24Le(d, body + 7) + 1;
                } else if ("ANMF".equals(tag) && size >= 16) {
                    info.frameCount++;
                    int duration = uint24Le(d, body + 12);
                    info.totalDurationMs += duration;
                    info.minFrameDurationMs = Math.min(info.minFrameDurationMs, duration);
                    // subchunks do quadro: ALPH/VP8L indicam alfa real
                    int j = body + 16;
                    int end = (int) (body + size);
                    while (j + 8 <= end) {
                        String sub = new String(d, j, 4, StandardCharsets.US_ASCII);
                        long subSize = uint32Le(d, j + 4);
                        if ("ALPH".equals(sub) || "VP8L".equals(sub)) info.hasAlpha = true;
                        if (subSize < 0) break;
                        j += 8 + subSize + (subSize % 2);
                    }
                } else if ("VP8 ".equals(tag) && size >= 10) {
                    // VP8 lossy: assinatura 9d 01 2a e dimensões com escala
                    if ((d[body + 3] & 0xFF) == 0x9D && (d[body + 4] & 0xFF) == 0x01
                            && (d[body + 5] & 0xFF) == 0x2A) {
                        info.width = ((d[body + 6] & 0xFF) | ((d[body + 7] & 0xFF) << 8)) & 0x3FFF;
                        info.height = ((d[body + 8] & 0xFF) | ((d[body + 9] & 0xFF) << 8)) & 0x3FFF;
                    }
                } else if ("VP8L".equals(tag) && size >= 5) {
                    int bits = (d[body + 1] & 0xFF) | ((d[body + 2] & 0xFF) << 8)
                            | ((d[body + 3] & 0xFF) << 16) | ((d[body + 4] & 0xFF) << 24);
                    info.width = (bits & 0x3FFF) + 1;
                    info.height = ((bits >> 14) & 0x3FFF) + 1;
                    info.hasAlpha = true;
                } else if ("ALPH".equals(tag)) {
                    info.hasAlpha = true;
                }
                i += 8 + size + (size % 2);
            }
            if (info.width <= 0 || info.height <= 0) return null;
            if (info.frameCount == 0) info.minFrameDurationMs = 0;
            return info;
        } catch (Exception e) {
            return null;
        }
    }

    private static long uint32Le(byte[] d, int offset) {
        return (d[offset] & 0xFFL) | ((d[offset + 1] & 0xFFL) << 8)
                | ((d[offset + 2] & 0xFFL) << 16) | ((d[offset + 3] & 0xFFL) << 24);
    }

    private static int uint24Le(byte[] d, int offset) {
        return (d[offset] & 0xFF) | ((d[offset + 1] & 0xFF) << 8)
                | ((d[offset + 2] & 0xFF) << 16);
    }

    /**
     * Reparo no lugar: figurinha animada antiga sem flag de alfa ganha o
     * flag (0x10) no VP8X. Mesmo tamanho de arquivo, nada se perde.
     */
    private static void repairAlphaFlag(File file) {
        try {
            if (!file.isFile() || file.length() < 21) return;
            byte[] head = new byte[21];
            try (InputStream in = new FileInputStream(file)) {
                if (in.read(head) < 21) return;
            }
            if (!"RIFF".equals(new String(head, 0, 4, StandardCharsets.US_ASCII))
                    || !"VP8X".equals(new String(head, 12, 4, StandardCharsets.US_ASCII))) {
                return;
            }
            int flags = head[20] & 0xFF;
            if ((flags & 0x02) == 0 || (flags & 0x10) != 0) return;
            try (java.io.RandomAccessFile raf =
                         new java.io.RandomAccessFile(file, "rw")) {
                raf.seek(20);
                raf.write(flags | 0x10);
            }
        } catch (Exception ignored) {
        }
    }

    /** "Só no WhatsApp": oculta das listas do app, mantém no pacote. */
    static void setStickerHidden(PackRef ref, String imageFileName, boolean hidden)
            throws IOException, JSONException {
        List<Sticker> stickers = new ArrayList<>();
        for (Sticker sticker : ref.pack.getStickers()) {
            if (sticker.imageFileName.equals(imageFileName)) {
                Sticker copy = new Sticker(sticker.imageFileName, sticker.emojis,
                        sticker.accessibilityText, sticker.soundFileName);
                copy.setSize(sticker.size);
                copy.hiddenInApp = hidden;
                stickers.add(copy);
            } else {
                stickers.add(sticker);
            }
        }
        writePackJson(ref.dir, withStickers(ref.pack, stickers));
    }

    // ---------- criação / edição de pacotes pessoais ----------


    /**
     * Pacote pessoal padrão, sempre com o nome oficial e já semeado com as
     * figurinhas oficiais. Assim UMA figurinha criada já pode ir ao
     * WhatsApp (o pacote nunca fica abaixo do mínimo de 3).
     * Se encher (30), cria o próximo pacote, também com o nome oficial.
     */
    static PackRef ensurePersonalPack(Context context, boolean animated)
            throws IOException, JSONException {
        String baseId = animated ? PERSONAL_ANIMATED_ID : PERSONAL_STATIC_ID;
        for (int suffix = 1; suffix <= 20; suffix++) {
            String identifier = suffix == 1 ? baseId : baseId + "_" + suffix;
            PackRef existing = findUserPack(context, identifier);
            if (existing == null) {
                return seedPersonalPack(context, identifier, animated);
            }
            int count = existing.pack.getStickers() == null
                    ? 0 : existing.pack.getStickers().size();
            if (count < 3) {
                // alguém apagou sementes: completa de novo
                deletePack(existing);
                return seedPersonalPack(context, identifier, animated);
            }
            if (count < 30) {
                return existing;
            }
        }
        throw new IOException("muitos pacotes cheios neste aparelho");
    }

    private static PackRef seedPersonalPack(Context context, String identifier, boolean animated)
            throws IOException, JSONException {
        File dir = new File(userRoot(context), identifier);
        if (!dir.mkdirs() && !dir.isDirectory()) {
            throw new IOException("não consegui criar a pasta do pacote");
        }
        // tray oficial
        try (InputStream in = context.getAssets().open("gso1/tray.png")) {
            try (FileOutputStream out = new FileOutputStream(new File(dir, "tray.png"))) {
                copyStream(in, out);
            }
        } catch (Exception e) {
            writeTrayIcon(new File(dir, "tray.png"), "G");
        }
        List<Sticker> stickers = new ArrayList<>();
        List<PackRef> builtin = builtinPacks(context);
        if (!builtin.isEmpty()) {
            for (Sticker official : builtin.get(0).pack.getStickers()) {
                String imageName = "oficial_" + official.imageFileName;
                if (animated) {
                    try (InputStream in = context.getAssets()
                            .open("gso1/" + official.imageFileName)) {
                        try (FileOutputStream out =
                                     new FileOutputStream(new File(dir, imageName))) {
                            copyStream(in, out);
                        }
                    }
                } else {
                    // versão parada: primeiro quadro da oficial
                    android.graphics.Bitmap frame;
                    try (InputStream in = context.getAssets()
                            .open("gso1/" + official.imageFileName)) {
                        frame = android.graphics.BitmapFactory.decodeStream(in);
                    }
                    if (frame == null) {
                        continue;
                    }
                    try {
                        MediaConverter.createStaticSticker(frame,
                                new android.graphics.Matrix(), new File(dir, imageName));
                    } catch (Exception e) {
                        frame.recycle();
                        continue;
                    }
                    frame.recycle();
                }
                String soundName = null;
                if (animated && official.soundFileName != null) {
                    soundName = "oficial_" + official.soundFileName;
                    try (InputStream in = context.getAssets()
                            .open("gso1/" + official.soundFileName)) {
                        try (FileOutputStream out =
                                     new FileOutputStream(new File(dir, soundName))) {
                            copyStream(in, out);
                        }
                    } catch (Exception e) {
                        soundName = null;
                    }
                }
                Sticker seed = new Sticker(imageName, official.emojis,
                        official.accessibilityText, soundName);
                seed.setSize(new File(dir, imageName).length());
                stickers.add(seed);
            }
        }
        StickerPack pack = new StickerPack(identifier, PACK_NAME, PUBLISHER,
                "tray.png", "", "https://gabrielsantosooficial.blogspot.com", "", "",
                String.valueOf(System.currentTimeMillis() / 1000L), true, animated);
        pack.setStickers(stickers);
        writePackJson(dir, pack);
        return new PackRef(pack, Source.USER, dir);
    }

    static boolean isSeedSticker(Sticker sticker) {
        return sticker.imageFileName.startsWith("oficial_");
    }

    /** Copia a figurinha (e som opcional) para dentro do pacote e atualiza o pack.json. */
    static Sticker addSticker(Context context, PackRef ref, File webpFile, File soundFileOrNull,
                              String emoji) throws IOException, JSONException {
        List<Sticker> stickers = new ArrayList<>(ref.pack.getStickers());
        if (stickers.size() >= 30) {
            throw new IOException("pacote cheio: o WhatsApp aceita no máximo 30 figurinhas por pacote");
        }
        String base = "fig_" + System.currentTimeMillis() + "_"
                + (System.nanoTime() % 100000);
        String imageName = base + ".webp";
        copyFile(webpFile, new File(ref.dir, imageName));
        String soundName = null;
        if (soundFileOrNull != null && soundFileOrNull.isFile()
                && SoundValidator.validate(soundFileOrNull, 0).ok) {
            String ext = soundFileOrNull.getName().endsWith(".opus") ? ".opus" : ".m4a";
            soundName = base + ext;
            copyFile(soundFileOrNull, new File(ref.dir, soundName));
        }
        List<String> emojis = new ArrayList<>();
        emojis.add(emoji == null || emoji.trim().isEmpty() ? "😂" : emoji.trim());
        Sticker sticker = new Sticker(imageName, emojis, "Figurinha criada no app.", soundName);
        sticker.setSize(new File(ref.dir, imageName).length());
        stickers.add(sticker);
        StickerPack updated = withStickers(ref.pack, stickers);
        writePackJson(ref.dir, updated);
        return sticker;
    }

    static void deleteSticker(PackRef ref, String imageFileName) throws IOException, JSONException {
        List<Sticker> stickers = new ArrayList<>();
        for (Sticker sticker : ref.pack.getStickers()) {
            if (sticker.imageFileName.equals(imageFileName)) {
                deleteQuietly(new File(ref.dir, sticker.imageFileName));
                if (sticker.soundFileName != null) {
                    deleteQuietly(new File(ref.dir, sticker.soundFileName));
                }
            } else {
                stickers.add(sticker);
            }
        }
        writePackJson(ref.dir, withStickers(ref.pack, stickers));
    }

    /**
     * Exclui guardando cópia para desfazer (lixeira local). Retorna o id
     * do backup ou null. Nunca apaga oficial nem abaixo do mínimo.
     */
    static String deleteStickerWithBackup(Context context, PackRef ref,
                                          String imageFileName)
            throws IOException, JSONException {
        List<Sticker> stickers = ref.pack.getStickers();
        if (stickers == null || stickers.size() <= 3) return null;
        int index = -1;
        Sticker target = null;
        for (int i = 0; i < stickers.size(); i++) {
            if (stickers.get(i).imageFileName.equals(imageFileName)) {
                index = i;
                target = stickers.get(i);
            }
        }
        if (target == null || isSeedSticker(target)) return null;
        String id = String.valueOf(System.currentTimeMillis());
        File trash = new File(new File(context.getFilesDir(), "lixeira"), id);
        if (!trash.mkdirs() && !trash.isDirectory()) return null;
        copyFile(new File(ref.dir, target.imageFileName),
                new File(trash, target.imageFileName));
        if (target.soundFileName != null
                && new File(ref.dir, target.soundFileName).isFile()) {
            copyFile(new File(ref.dir, target.soundFileName),
                    new File(trash, target.soundFileName));
        }
        JSONObject meta = new JSONObject();
        meta.put("identifier", ref.pack.identifier);
        meta.put("index", index);
        meta.put("image_file", target.imageFileName);
        meta.put("sound_file", target.soundFileName == null
                ? JSONObject.NULL : target.soundFileName);
        meta.put("accessibility_text", target.accessibilityText == null
                ? "" : target.accessibilityText);
        meta.put("hidden_in_app", target.hiddenInApp);
        JSONArray emojis = new JSONArray();
        for (String e : target.emojis) emojis.put(e);
        meta.put("emojis", emojis);
        try (FileOutputStream out = new FileOutputStream(new File(trash, "meta.json"))) {
            out.write(meta.toString().getBytes(StandardCharsets.UTF_8));
        }
        deleteSticker(ref, imageFileName);
        return id;
    }

    /** Desfaz a exclusão: figurinha volta ao pacote, na posição original. */
    static boolean restoreDeletedSticker(Context context, String backupId) {
        try {
            File trash = new File(new File(context.getFilesDir(), "lixeira"), backupId);
            File metaFile = new File(trash, "meta.json");
            if (!metaFile.isFile()) return false;
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (InputStream in = new FileInputStream(metaFile)) {
                copyStream(in, buffer);
            }
            JSONObject meta = new JSONObject(buffer.toString("UTF-8"));
            PackRef ref = findUserPack(context, meta.getString("identifier"));
            if (ref == null || ref.pack.getStickers() == null
                    || ref.pack.getStickers().size() >= 30) return false;
            String imageName = meta.getString("image_file");
            String soundName = meta.isNull("sound_file")
                    ? null : meta.optString("sound_file", null);
            if (new File(ref.dir, imageName).exists()) {
                imageName = "fig_" + System.currentTimeMillis() + ".webp";
            }
            copyFile(new File(trash, meta.getString("image_file")),
                    new File(ref.dir, imageName));
            String restoredSound = null;
            if (soundName != null && new File(trash, soundName).isFile()) {
                restoredSound = soundName;
                if (new File(ref.dir, restoredSound).exists()) {
                    restoredSound = "fig_" + System.currentTimeMillis()
                            + (soundName.endsWith(".opus") ? ".opus" : ".m4a");
                }
                copyFile(new File(trash, soundName),
                        new File(ref.dir, restoredSound));
                if (!SoundValidator.validate(
                        new File(ref.dir, restoredSound), 0).ok) {
                    deleteQuietly(new File(ref.dir, restoredSound));
                    restoredSound = null;
                }
            }
            List<String> emojis = new ArrayList<>();
            JSONArray array = meta.optJSONArray("emojis");
            if (array != null) {
                for (int i = 0; i < array.length(); i++) emojis.add(array.optString(i));
            }
            if (emojis.isEmpty()) emojis.add("😂");
            Sticker sticker = new Sticker(imageName, emojis,
                    meta.optString("accessibility_text", ""), restoredSound);
            sticker.hiddenInApp = meta.optBoolean("hidden_in_app", false);
            sticker.setSize(new File(ref.dir, imageName).length());
            List<Sticker> stickers = new ArrayList<>(ref.pack.getStickers());
            int index = Math.max(0, Math.min(meta.optInt("index", stickers.size()),
                    stickers.size()));
            stickers.add(index, sticker);
            writePackJson(ref.dir, withStickers(ref.pack, stickers));
            deleteRecursive(trash);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static void deletePack(PackRef ref) {
        if (ref.dir != null) {
            deleteRecursive(ref.dir);
        }
    }

    private static StickerPack withStickers(StickerPack pack, List<Sticker> stickers) {
        StickerPack updated = new StickerPack(pack.identifier, pack.name, pack.publisher,
                pack.trayImageFile, pack.publisherEmail, pack.publisherWebsite,
                pack.privacyPolicyWebsite, pack.licenseAgreementWebsite,
                nextDataVersion(pack), true, pack.animatedStickerPack);
        updated.setAndroidPlayStoreLink(pack.androidPlayStoreLink);
        updated.setIosAppStoreLink(pack.iosAppStoreLink);
        updated.setStickers(stickers);
        return updated;
    }

    // ---------- JSON ----------

    private static JSONObject packToJson(StickerPack pack) throws JSONException {
        JSONObject json = new JSONObject();
        json.put("identifier", pack.identifier);
        json.put("name", PACK_NAME);
        json.put("publisher", PUBLISHER);
        json.put("tray_image_file", pack.trayImageFile);
        json.put("image_data_version", pack.imageDataVersion);
        json.put("avoid_cache", pack.avoidCache);
        json.put("publisher_email", pack.publisherEmail == null ? "" : pack.publisherEmail);
        json.put("publisher_website", pack.publisherWebsite == null ? "" : pack.publisherWebsite);
        json.put("privacy_policy_website", pack.privacyPolicyWebsite == null ? "" : pack.privacyPolicyWebsite);
        json.put("license_agreement_website", pack.licenseAgreementWebsite == null ? "" : pack.licenseAgreementWebsite);
        json.put("animated_sticker_pack", pack.animatedStickerPack);
        JSONArray stickers = new JSONArray();
        if (pack.getStickers() != null) {
            for (Sticker sticker : pack.getStickers()) {
                JSONObject item = new JSONObject();
                item.put("image_file", sticker.imageFileName);
                JSONArray emojis = new JSONArray();
                for (String emoji : sticker.emojis) {
                    emojis.put(emoji);
                }
                item.put("emojis", emojis);
                item.put("accessibility_text", sticker.accessibilityText == null ? "" : sticker.accessibilityText);
                if (sticker.soundFileName != null) {
                    item.put("sound_file", sticker.soundFileName);
                }
                if (sticker.hiddenInApp) {
                    item.put("hidden_in_app", true);
                }
                stickers.put(item);
            }
        }
        json.put("stickers", stickers);
        return json;
    }

    private static void writePackJson(File dir, StickerPack pack) throws IOException, JSONException {
        try (FileOutputStream out = new FileOutputStream(new File(dir, "pack.json"))) {
            out.write(packToJson(pack).toString(2).getBytes(StandardCharsets.UTF_8));
        }
    }

    private static StickerPack readPackJson(File file) throws IOException, JSONException {
        if (!file.isFile()) {
            return null;
        }
        String text;
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            copyStream(in, buffer);
            text = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
        JSONObject json = new JSONObject(text);
        List<Sticker> stickers = new ArrayList<>();
        JSONArray array = json.optJSONArray("stickers");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                List<String> emojis = new ArrayList<>();
                JSONArray emojiArray = item.optJSONArray("emojis");
                if (emojiArray != null) {
                    for (int j = 0; j < emojiArray.length(); j++) {
                        emojis.add(emojiArray.optString(j));
                    }
                }
                if (emojis.isEmpty()) {
                    emojis.add("😂");
                }
                String sound = item.optString("sound_file", "");
                Sticker sticker = new Sticker(item.getString("image_file"), emojis,
                        item.optString("accessibility_text", ""), sound.isEmpty() ? null : sound);
                sticker.hiddenInApp = item.optBoolean("hidden_in_app", false);
                File imageFile = new File(file.getParentFile(), sticker.imageFileName);
                sticker.setSize(imageFile.length());
                stickers.add(sticker);
            }
        }
        StickerPack pack = new StickerPack(
                json.getString("identifier"),
                PACK_NAME,
                PUBLISHER,
                json.optString("tray_image_file", "tray.png"),
                json.optString("publisher_email", ""),
                json.optString("publisher_website", ""),
                json.optString("privacy_policy_website", ""),
                json.optString("license_agreement_website", ""),
                json.optString("image_data_version", "1"),
                true,
                json.optBoolean("animated_sticker_pack", false));
        pack.setStickers(stickers);
        return pack;
    }

    // ---------- utilidades ----------

    private static void writeTrayIcon(File file, String name) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(Color.parseColor("#128C7E"));
        canvas.drawCircle(48, 48, 48, paint);
        paint.setColor(Color.WHITE);
        paint.setTextSize(44f);
        paint.setTextAlign(Paint.Align.CENTER);
        String initial = name == null || name.trim().isEmpty() ? "G" : name.trim().substring(0, 1).toUpperCase();
        canvas.drawText(initial, 48, 63, paint);
        try (FileOutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        bitmap.recycle();
    }

    static void copyFile(File from, File to) throws IOException {
        try (InputStream in = new FileInputStream(from);
             FileOutputStream out = new FileOutputStream(to)) {
            copyStream(in, out);
        }
    }

    static void copyStream(InputStream in, java.io.OutputStream out) throws IOException {
        byte[] buffer = new byte[16384];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
    }

    static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    static void deleteRecursive(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteRecursive(child);
                }
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }
}
