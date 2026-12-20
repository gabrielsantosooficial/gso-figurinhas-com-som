package com.gabrielsantosooficial.figurinhas;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/**
 * Converte foto/vídeo em figurinha no próprio aparelho, sem ffmpeg:
 * - foto -> WebP estático 512x512 (<= 100 KB)
 * - vídeo -> quadros via MediaMetadataRetriever + WebP animado montado
 *   manualmente (AnimatedWebPWriter), <= 500 KB
 * - som do vídeo -> .opus (decodifica e recodifica 32 kbps mono, API 29+)
 *   ou .m4a copiando a faixa AAC (aparelhos antigos)
 */
final class MediaConverter {

    interface Progress {
        void on(String message);
    }

    static final int SIZE = 512;
    static final long MAX_STATIC_BYTES = 100 * 1024;
    static final long MAX_ANIMATED_BYTES = 500 * 1024;
    static final long MAX_SOUND_BYTES = 256 * 1024;

    /** Diagnóstico legível da última extração de som (ADM/editor). */
    static volatile String lastSoundDiagnostic = "";

    private MediaConverter() {
    }

    // ---------- foto ----------

    static void createStaticSticker(Bitmap source, Matrix matrix, File outFile) throws IOException {
        createStaticSticker(source, matrix, null, outFile);
    }

    static void createStaticSticker(Bitmap source, Matrix matrix,
                                    java.util.List<Overlay> overlays,
                                    File outFile) throws IOException {
        Bitmap rendered = render(source, matrix, overlays);
        try {
            int[] qualities = {85, 75, 65, 55, 45, 35, 25, 15, 8, 4, 1};
            for (int quality : qualities) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                rendered.compress(webpFormat(), quality, buffer);
                if (buffer.size() <= MAX_STATIC_BYTES) {
                    try (FileOutputStream out = new FileOutputStream(outFile)) {
                        out.write(buffer.toByteArray());
                    }
                    return;
                }
            }
            throw new IOException("figurinha parada acima de 100 KB");
        } finally {
            rendered.recycle();
        }
    }

    // ---------- vídeo ----------

    /**
     * Gera a figurinha animada e o som. Retorna o arquivo de som ou null
     * se o vídeo não tiver áudio aproveitável.
     */
    static File createAnimatedSticker(Context context, Uri videoUri, long startMs, long endMs,
                                      Matrix matrix, File outWebp, File outSoundBase,
                                      Progress progress) throws Exception {
        return createAnimatedSticker(context, videoUri, startMs, endMs, matrix,
                null, outWebp, outSoundBase, progress);
    }

    static File createAnimatedSticker(Context context, Uri videoUri, long startMs, long endMs,
                                      Matrix matrix, java.util.List<Overlay> overlays,
                                      File outWebp, File outSoundBase,
                                      Progress progress) throws Exception {
        long durationMs = Math.max(500, Math.min(10000, endMs - startMs));
        // tentativas: fps e qualidade descendo até caber em 500 KB
        int[][] attempts = {{12, 60}, {10, 50}, {8, 42}, {6, 36}, {5, 30}, {4, 25}};
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, videoUri);
            boolean done = false;
            for (int[] attempt : attempts) {
                int fps = attempt[0];
                int quality = attempt[1];
                int frameCount = Math.max(2, (int) (durationMs * fps / 1000));
                int frameDuration = (int) (durationMs / frameCount);
                if (progress != null) {
                    progress.on("Gerando quadros da figurinha…");
                }
                List<byte[]> chunks = new ArrayList<>();
                // RIFF + VP8X + ANIM: sem contar esse overhead o arquivo
                // final podia passar de 500 KB por poucos bytes.
                long total = 64;
                for (int i = 0; i < frameCount; i++) {
                    long timeUs = (startMs + (durationMs * i / frameCount)) * 1000;
                    Bitmap frame = retriever.getFrameAtTime(timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST);
                    if (frame == null) {
                        frame = retriever.getFrameAtTime(timeUs,
                                MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                    }
                    if (frame == null) {
                        continue;
                    }
                    Bitmap rendered = render(frame, matrix, overlays);
                    frame.recycle();
                    // Margem transparente de 8 px: garante canal alfa de
                    // verdade no quadro (o WhatsApp exige fundo
                    // transparente e recusava o vídeo sem alfa).
                    clearBorder(rendered, 8);
                    ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                    rendered.compress(webpFormat(), quality, buffer);
                    rendered.recycle();
                    byte[] chunk = AnimatedWebPWriter.extractImageChunk(buffer.toByteArray());
                    chunks.add(chunk);
                    total += chunk.length + 24;
                    if (total > MAX_ANIMATED_BYTES) {
                        break;
                    }
                }
                if (chunks.size() >= 2 && total <= MAX_ANIMATED_BYTES) {
                    try (FileOutputStream out = new FileOutputStream(outWebp)) {
                        AnimatedWebPWriter.write(out, SIZE, SIZE, chunks, frameDuration);
                    }
                    // confere o arquivo real: estimativa nao basta, o
                    // WhatsApp recusa figurinha animada acima de 500 KB
                    if (outWebp.length() > 0 && outWebp.length() <= MAX_ANIMATED_BYTES) {
                        done = true;
                        break;
                    }
                }
            }
            if (!done) {
                throw new IOException("não consegui deixar a figurinha abaixo de 500 KB; tente um trecho mais curto");
            }
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }

        if (progress != null) {
            progress.on("Extraindo o som do vídeo…");
        }
        try {
            return extractSound(context, videoUri, startMs, startMs + durationMs,
                    durationMs, outSoundBase);
        } catch (Exception e) {
            lastSoundDiagnostic = "extração de som falhou: " + e.getMessage();
            return null; // figurinha sem som é melhor que falhar tudo
        }
    }

    /** Zera o alfa da borda, criando a margem transparente da figurinha. */
    private static void clearBorder(Bitmap bitmap, int border) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            if (y < border || y >= h - border) {
                bitmap.getPixels(row, 0, w, 0, y, w, 1);
                for (int x = 0; x < w; x++) row[x] = 0;
                bitmap.setPixels(row, 0, w, 0, y, w, 1);
            } else {
                for (int x = 0; x < border; x++) {
                    bitmap.setPixel(x, y, 0);
                    bitmap.setPixel(w - 1 - x, y, 0);
                }
            }
        }
    }

    private static Bitmap render(Bitmap source, Matrix matrix) {
        return render(source, matrix, null);
    }

    private static Bitmap render(Bitmap source, Matrix matrix,
                                 java.util.List<Overlay> overlays) {
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(source, matrix, paint);
        if (overlays != null) {
            for (Overlay overlay : overlays) {
                overlay.draw(canvas, SIZE);
            }
        }
        return out;
    }

    private static Bitmap.CompressFormat webpFormat() {
        if (Build.VERSION.SDK_INT >= 30) {
            return Bitmap.CompressFormat.WEBP_LOSSY;
        }
        return Bitmap.CompressFormat.WEBP;
    }

    // ---------- som ----------

    /**
     * Extrai o som do trecho com estratégias em ordem, cada resultado
     * validado pela validação rígida antes de aceitar:
     * 1) decodifica PCM mono 48 kHz e recodifica Opus com mux Ogg manual
     *    no formato dos oficiais;
     * 2) copia a faixa AAC com mux MP4 manual sem edit list;
     * 3) recodifica AAC a partir do PCM, mux manual sem edit list.
     * O diagnóstico de cada tentativa fica em lastSoundDiagnostic.
     */
    static File extractSound(Context context, Uri videoUri, long startMs, long endMs,
                             long animDurationMs, File outBase) {
        StringBuilder diag = new StringBuilder();
        short[] pcm = null;
        try {
            pcm = decodeAudioToMono48k(context, videoUri, startMs, endMs, diag);
        } catch (Exception e) {
            diag.append("decodificar áudio: ").append(e.getMessage()).append("; ");
        }
        if (pcm != null && pcm.length > 0) {
            for (int bitrate : new int[]{32000, 24000}) {
                try {
                    File opus = new File(outBase.getParentFile(),
                            outBase.getName() + ".opus");
                    encodeOpusManual(pcm, bitrate, animDurationMs, opus);
                    SoundValidator.Result r =
                            SoundValidator.validate(opus, animDurationMs);
                    if (r.ok) {
                        lastSoundDiagnostic = "som Opus gerado (" + bitrate / 1000
                                + " kbps, " + r.durationMs + " ms).";
                        return opus;
                    }
                    diag.append("Opus ").append(bitrate / 1000)
                            .append(" kbps recusado na validação: ")
                            .append(r.reason).append("; ");
                    PackStore.deleteQuietly(opus);
                } catch (Exception e) {
                    diag.append("Opus ").append(bitrate / 1000).append(" kbps: ")
                            .append(e.getMessage()).append("; ");
                }
            }
        }
        try {
            File m4a = new File(outBase.getParentFile(), outBase.getName() + ".m4a");
            String reason = copyAacTrackManual(context, videoUri, startMs, endMs,
                    animDurationMs, m4a);
            if (reason == null) {
                SoundValidator.Result r = SoundValidator.validate(m4a, animDurationMs);
                if (r.ok) {
                    lastSoundDiagnostic = "som AAC copiado do vídeo ("
                            + r.durationMs + " ms). " + diag;
                    return m4a;
                }
                reason = r.reason;
            }
            diag.append("cópia AAC: ").append(reason).append("; ");
            PackStore.deleteQuietly(m4a);
        } catch (Exception e) {
            diag.append("cópia AAC: ").append(e.getMessage()).append("; ");
        }
        if (pcm != null && pcm.length > 0) {
            try {
                File m4a = new File(outBase.getParentFile(),
                        outBase.getName() + ".m4a");
                encodeAacManual(pcm, animDurationMs, m4a);
                SoundValidator.Result r = SoundValidator.validate(m4a, animDurationMs);
                if (r.ok) {
                    lastSoundDiagnostic = "som AAC recodificado ("
                            + r.durationMs + " ms). " + diag;
                    return m4a;
                }
                diag.append("AAC recodificado recusado: ").append(r.reason).append("; ");
                PackStore.deleteQuietly(m4a);
            } catch (Exception e) {
                diag.append("AAC recodificado: ").append(e.getMessage()).append("; ");
            }
        }
        lastSoundDiagnostic = diag.length() == 0
                ? "vídeo sem áudio aproveitável" : diag.toString().trim();
        return null;
    }

    /** Decodifica a faixa de áudio para PCM mono 48 kHz, trecho exato. */
    static short[] decodeAudioToMono48k(Context context, Uri uri, long startMs,
                                        long endMs, StringBuilder diag) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(context, uri, null);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat candidate = extractor.getTrackFormat(i);
                String mime = candidate.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    format = candidate;
                    break;
                }
            }
            if (track < 0 || format == null) {
                diag.append("vídeo sem faixa de áudio; ");
                return null;
            }
            int sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            int pcmEncoding = android.media.AudioFormat.ENCODING_PCM_16BIT;
            extractor.selectTrack(track);
            extractor.seekTo(startMs * 1000, MediaExtractor.SEEK_TO_CLOSEST_SYNC);

            MediaCodec codec = MediaCodec.createDecoderByType(
                    format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();
            ByteArrayOutputStream pcmOut = new ByteArrayOutputStream();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            boolean outputDone = false;
            long firstPtsUs = -1;
            long deadline = System.currentTimeMillis() + 60000;
            try {
                while (!outputDone && System.currentTimeMillis() < deadline) {
                    if (!inputDone) {
                        int inputIndex = codec.dequeueInputBuffer(10000);
                        if (inputIndex >= 0) {
                            ByteBuffer input = codec.getInputBuffer(inputIndex);
                            long sampleTimeUs = extractor.getSampleTime();
                            if (sampleTimeUs < 0 || sampleTimeUs > endMs * 1000) {
                                codec.queueInputBuffer(inputIndex, 0, 0, 0,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                inputDone = true;
                            } else {
                                int size = extractor.readSampleData(input, 0);
                                if (size < 0) {
                                    codec.queueInputBuffer(inputIndex, 0, 0, 0,
                                            MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                    inputDone = true;
                                } else {
                                    codec.queueInputBuffer(inputIndex, 0, size,
                                            sampleTimeUs, 0);
                                    extractor.advance();
                                }
                            }
                        }
                    }
                    int outputIndex = codec.dequeueOutputBuffer(info, 10000);
                    if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        MediaFormat outFormat = codec.getOutputFormat();
                        if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFormat.getInteger(
                                    MediaFormat.KEY_SAMPLE_RATE);
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFormat.getInteger(
                                    MediaFormat.KEY_CHANNEL_COUNT);
                        }
                        if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFormat.getInteger(
                                    MediaFormat.KEY_PCM_ENCODING);
                        }
                    } else if (outputIndex >= 0) {
                        ByteBuffer output = codec.getOutputBuffer(outputIndex);
                        if (output != null && info.size > 0) {
                            if (firstPtsUs < 0) firstPtsUs = info.presentationTimeUs;
                            output.position(info.offset);
                            output.limit(info.offset + info.size);
                            byte[] bytes = new byte[info.size];
                            output.get(bytes);
                            pcmOut.write(bytes);
                        }
                        codec.releaseOutputBuffer(outputIndex, false);
                        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true;
                        }
                    }
                }
            } finally {
                try {
                    codec.stop();
                } catch (Exception ignored) {
                }
                codec.release();
            }
            byte[] pcmBytes = pcmOut.toByteArray();
            if (pcmBytes.length < 2) {
                diag.append("decodificador não entregou áudio; ");
                return null;
            }
            short[] mono = toMono16(pcmBytes, channels, pcmEncoding);
            short[] resampled = resample(mono, sampleRate, 48000);
            // alinha ao início do trecho (seek cai no quadro anterior)
            long exactSamples = Math.max(1, (endMs - startMs) * 48L);
            long skip = 0;
            if (firstPtsUs >= 0 && firstPtsUs < startMs * 1000) {
                skip = (startMs * 1000 - firstPtsUs) * 48 / 1000000;
            }
            short[] exact = new short[(int) exactSamples];
            int available = (int) Math.max(0,
                    Math.min(exactSamples, resampled.length - skip));
            if (available > 0) {
                System.arraycopy(resampled, (int) skip, exact, 0, available);
            }
            if (available < exactSamples / 4) {
                diag.append("áudio decodificado curto demais (")
                        .append(available / 48).append(" ms); ");
                return null;
            }
            return exact;
        } finally {
            extractor.release();
        }
    }

    private static short[] toMono16(byte[] pcmBytes, int channels, int encoding) {
        int ch = Math.max(1, channels);
        if (encoding == android.media.AudioFormat.ENCODING_PCM_FLOAT) {
            int frames = pcmBytes.length / (4 * ch);
            short[] mono = new short[frames];
            ByteBuffer buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < frames; i++) {
                float sum = 0;
                for (int c = 0; c < ch; c++) sum += buffer.getFloat();
                float v = Math.max(-1f, Math.min(1f, sum / ch));
                mono[i] = (short) (v * 32767);
            }
            return mono;
        }
        int frames = pcmBytes.length / (2 * ch);
        short[] mono = new short[frames];
        ByteBuffer buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < frames; i++) {
            int sum = 0;
            for (int c = 0; c < ch; c++) sum += buffer.getShort();
            mono[i] = (short) (sum / ch);
        }
        return mono;
    }

    private static short[] resample(short[] input, int fromRate, int toRate) {
        if (fromRate == toRate) return input;
        int outLength = (int) ((long) input.length * toRate / fromRate);
        short[] out = new short[outLength];
        for (int i = 0; i < outLength; i++) {
            double pos = (double) i * fromRate / toRate;
            int index = (int) pos;
            double frac = pos - index;
            short a = input[Math.min(index, input.length - 1)];
            short b = input[Math.min(index + 1, input.length - 1)];
            out[i] = (short) (a + (b - a) * frac);
        }
        return out;
    }

    /**
     * Codifica Opus com MediaCodec, coleta os pacotes e monta o Ogg na
     * mão (OggOpusMuxer), igual aos oficiais. Alimenta silêncio extra no
     * fim para o granule final truncar o padding, como o ffmpeg faz.
     */
    static void encodeOpusManual(short[] pcmMono48k, int bitrate,
                                 long animDurationMs, File outFile) throws Exception {
        MediaFormat format = MediaFormat.createAudioFormat("audio/opus", 48000, 1);
        format.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        MediaCodec codec = MediaCodec.createEncoderByType("audio/opus");
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        codec.start();
        List<byte[]> packets = new ArrayList<>();
        int preSkip = 312;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        int offset = 0;
        int totalFeed = pcmMono48k.length + 5760; // padding final
        boolean inputDone = false;
        boolean outputDone = false;
        long deadline = System.currentTimeMillis() + 60000;
        try {
            while (!outputDone && System.currentTimeMillis() < deadline) {
                if (!inputDone) {
                    int inputIndex = codec.dequeueInputBuffer(10000);
                    if (inputIndex >= 0) {
                        ByteBuffer input = codec.getInputBuffer(inputIndex);
                        int capacitySamples = input.capacity() / 2;
                        int remaining = totalFeed - offset;
                        if (remaining <= 0) {
                            codec.queueInputBuffer(inputIndex, 0, 0,
                                    (long) offset * 1000000 / 48000,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            int count = Math.min(capacitySamples, remaining);
                            input.clear();
                            input.order(ByteOrder.LITTLE_ENDIAN);
                            for (int i = 0; i < count; i++) {
                                int idx = offset + i;
                                input.putShort(idx < pcmMono48k.length
                                        ? pcmMono48k[idx] : 0);
                            }
                            codec.queueInputBuffer(inputIndex, 0, count * 2,
                                    (long) offset * 1000000 / 48000, 0);
                            offset += count;
                        }
                    }
                }
                int outputIndex = codec.dequeueOutputBuffer(info, 10000);
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat outFormat = codec.getOutputFormat();
                    ByteBuffer csd = outFormat.getByteBuffer("csd-0");
                    if (csd != null && csd.remaining() >= 12) {
                        byte[] head = new byte[csd.remaining()];
                        csd.get(head);
                        if (SoundValidator.startsWith(head, 0, "OpusHead")) {
                            int value = SoundValidator.uint16Le(head, 10);
                            if (value > 0 && value <= 48000) preSkip = value;
                        }
                    }
                } else if (outputIndex >= 0) {
                    ByteBuffer output = codec.getOutputBuffer(outputIndex);
                    if (output != null && info.size > 0
                            && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        byte[] packet = new byte[info.size];
                        output.position(info.offset);
                        output.limit(info.offset + info.size);
                        output.get(packet);
                        packets.add(packet);
                    }
                    codec.releaseOutputBuffer(outputIndex, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true;
                    }
                }
            }
        } finally {
            try {
                codec.stop();
            } catch (Exception ignored) {
            }
            codec.release();
        }
        if (packets.isEmpty()) throw new IOException("codificador Opus não entregou pacotes");
        long exactSamples = Math.min(pcmMono48k.length, animDurationMs * 48L);
        OggOpusMuxer.write(packets, 1, preSkip, exactSamples, outFile);
    }

    /**
     * Copia a faixa AAC do trecho com mux MP4 manual sem edit list.
     * Retorna null em sucesso, ou o motivo da falha.
     */
    private static String copyAacTrackManual(Context context, Uri uri, long startMs,
                                             long endMs, long animDurationMs,
                                             File outFile) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(context, uri, null);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat candidate = extractor.getTrackFormat(i);
                if ("audio/mp4a-latm".equals(candidate.getString(MediaFormat.KEY_MIME))) {
                    track = i;
                    format = candidate;
                    break;
                }
            }
            if (track < 0) return "vídeo sem faixa AAC para copiar";
            int sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            byte[] asc = null;
            ByteBuffer csd = format.getByteBuffer("csd-0");
            if (csd != null) {
                asc = new byte[csd.remaining()];
                csd.get(asc);
            }
            extractor.selectTrack(track);
            extractor.seekTo(startMs * 1000, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
            List<byte[]> samples = new ArrayList<>();
            ByteBuffer buffer = ByteBuffer.allocate(256 * 1024);
            while (true) {
                long sampleTimeUs = extractor.getSampleTime();
                if (sampleTimeUs < 0 || sampleTimeUs > endMs * 1000) break;
                int size = extractor.readSampleData(buffer, 0);
                if (size < 0) break;
                if (sampleTimeUs >= startMs * 1000 - 50000) {
                    byte[] sample = new byte[size];
                    buffer.position(0);
                    buffer.limit(size);
                    buffer.get(sample);
                    samples.add(sample);
                }
                extractor.advance();
            }
            if (samples.isEmpty()) return "nenhum quadro AAC no trecho";
            long exactSamples = animDurationMs * sampleRate / 1000;
            Mp4AudioMuxer.write(samples, sampleRate, channels, asc,
                    exactSamples, outFile);
            return null;
        } finally {
            extractor.release();
        }
    }

    /** Recodifica AAC-LC a partir do PCM e monta o M4A na mão, sem edts. */
    static void encodeAacManual(short[] pcmMono48k, long animDurationMs,
                                File outFile) throws Exception {
        int sampleRate = 44100;
        short[] pcm = resample(pcmMono48k, 48000, sampleRate);
        MediaFormat format = MediaFormat.createAudioFormat(
                "audio/mp4a-latm", sampleRate, 1);
        format.setInteger(MediaFormat.KEY_BIT_RATE, 64000);
        format.setInteger(MediaFormat.KEY_AAC_PROFILE,
                android.media.MediaCodecInfo.CodecProfileLevel.AACObjectLC);
        format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384);
        MediaCodec codec = MediaCodec.createEncoderByType("audio/mp4a-latm");
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
        codec.start();
        List<byte[]> samples = new ArrayList<>();
        byte[] asc = Mp4AudioMuxer.buildAsc(sampleRate, 1);
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        int offset = 0;
        int totalFeed = pcm.length + 2048;
        boolean inputDone = false;
        boolean outputDone = false;
        long deadline = System.currentTimeMillis() + 60000;
        try {
            while (!outputDone && System.currentTimeMillis() < deadline) {
                if (!inputDone) {
                    int inputIndex = codec.dequeueInputBuffer(10000);
                    if (inputIndex >= 0) {
                        ByteBuffer input = codec.getInputBuffer(inputIndex);
                        int capacitySamples = input.capacity() / 2;
                        int remaining = totalFeed - offset;
                        if (remaining <= 0) {
                            codec.queueInputBuffer(inputIndex, 0, 0,
                                    (long) offset * 1000000 / sampleRate,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            int count = Math.min(capacitySamples, remaining);
                            input.clear();
                            input.order(ByteOrder.LITTLE_ENDIAN);
                            for (int i = 0; i < count; i++) {
                                int idx = offset + i;
                                input.putShort(idx < pcm.length ? pcm[idx] : 0);
                            }
                            codec.queueInputBuffer(inputIndex, 0, count * 2,
                                    (long) offset * 1000000 / sampleRate, 0);
                            offset += count;
                        }
                    }
                }
                int outputIndex = codec.dequeueOutputBuffer(info, 10000);
                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    ByteBuffer csd = codec.getOutputFormat().getByteBuffer("csd-0");
                    if (csd != null && csd.remaining() >= 2) {
                        asc = new byte[csd.remaining()];
                        csd.get(asc);
                    }
                } else if (outputIndex >= 0) {
                    ByteBuffer output = codec.getOutputBuffer(outputIndex);
                    if (output != null && info.size > 0
                            && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        byte[] sample = new byte[info.size];
                        output.position(info.offset);
                        output.limit(info.offset + info.size);
                        output.get(sample);
                        samples.add(sample);
                    }
                    codec.releaseOutputBuffer(outputIndex, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true;
                    }
                }
            }
        } finally {
            try {
                codec.stop();
            } catch (Exception ignored) {
            }
            codec.release();
        }
        if (samples.isEmpty()) throw new IOException("codificador AAC não entregou quadros");
        long exactSamples = animDurationMs * sampleRate / 1000;
        Mp4AudioMuxer.write(samples, sampleRate, 1, asc, exactSamples, outFile);
    }
}
