package com.gabrielsantosooficial.figurinhas;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Mux manual M4A (AAC em MP4) sem edit list (v10).
 *
 * O MediaMuxer do Android pode gerar edts/timestamps que o WhatsApp
 * recusa; aqui escrevemos as caixas na mão: ftyp M4A, moov completo
 * (mvhd/tkhd/mdhd/hdlr/minf/stbl com mp4a+esds, stts, stsc, stsz,
 * stco) e mdat, sem edts em lugar nenhum.
 */
final class Mp4AudioMuxer {

    private Mp4AudioMuxer() {
    }

    /**
     * @param samples       quadros AAC crus (sem ADTS), 1024 amostras cada
     * @param asc           AudioSpecificConfig (csd-0 do extrator/codec)
     * @param exactSamples  duração exata em amostras (mdhd/stts)
     */
    static void write(List<byte[]> samples, int sampleRate, int channels,
                      byte[] asc, long exactSamples, File outFile) throws IOException {
        if (samples.isEmpty()) throw new IOException("sem quadros AAC");
        if (asc == null || asc.length < 2) asc = buildAsc(sampleRate, channels);
        long totalUnits = Math.min(exactSamples, (long) samples.size() * 1024L);
        int neededFrames = (int) Math.max(1, (totalUnits + 1023) / 1024);
        if (samples.size() > neededFrames) {
            samples = samples.subList(0, neededFrames);
        }

        byte[] ftyp = box("ftyp", concat(
                ascii("M4A "), be32(0), ascii("M4A "), ascii("mp42"), ascii("isom")));
        // moov montado com stco provisório para medir o tamanho
        byte[] moov = buildMoov(samples, sampleRate, channels, asc, totalUnits, 0);
        long mdatPayloadOffset = ftyp.length + moov.length + 8L;
        moov = buildMoov(samples, sampleRate, channels, asc, totalUnits, mdatPayloadOffset);

        try (FileOutputStream out = new FileOutputStream(outFile)) {
            out.write(ftyp);
            out.write(moov);
            int mdatSize = 8;
            for (byte[] s : samples) mdatSize += s.length;
            out.write(be32(mdatSize));
            out.write(ascii("mdat"));
            for (byte[] s : samples) out.write(s);
        }
    }

    private static byte[] buildMoov(List<byte[]> samples, int sampleRate, int channels,
                                    byte[] asc, long totalUnits, long chunkOffset) {
        long durationMs = totalUnits * 1000 / sampleRate;
        byte[] mvhd = box("mvhd", concat(
                be32(0), be32(0), be32(0), be32(1000), be32(durationMs),
                be32(0x00010000), be16(0x0100), be16(0),
                be32(0), be32(0),
                be32(0x00010000), be32(0), be32(0),
                be32(0), be32(0x00010000), be32(0),
                be32(0), be32(0), be32(0x40000000),
                new byte[24], be32(2)));
        byte[] tkhd = box("tkhd", concat(
                be32(0x00000007), be32(0), be32(0), be32(1), be32(0),
                be32(durationMs), be32(0), be32(0),
                be16(0), be16(0), be16(0x0100), be16(0),
                be32(0x00010000), be32(0), be32(0),
                be32(0), be32(0x00010000), be32(0),
                be32(0), be32(0), be32(0x40000000),
                be32(0), be32(0)));
        byte[] mdhd = box("mdhd", concat(
                be32(0), be32(0), be32(0), be32(sampleRate), be32(totalUnits),
                be16(0x55C4), be16(0))); // idioma "und"
        byte[] hdlr = box("hdlr", concat(
                be32(0), be32(0), ascii("soun"), be32(0), be32(0), be32(0),
                "SoundHandler\0".getBytes(StandardCharsets.US_ASCII)));
        byte[] smhd = box("smhd", concat(be32(0), be16(0), be16(0)));
        byte[] url = box("url ", be32(1));
        byte[] dref = box("dref", concat(be32(0), be32(1), url));
        byte[] dinf = box("dinf", dref);

        byte[] esds = box("esds", esdsPayload(asc, sampleRate));
        ByteArrayOutputStream mp4aBody = new ByteArrayOutputStream();
        write(mp4aBody, new byte[6]);       // reservado
        write(mp4aBody, be16(1));           // data reference index
        write(mp4aBody, be32(0));
        write(mp4aBody, be32(0));
        write(mp4aBody, be16(channels));
        write(mp4aBody, be16(16));          // bits por amostra
        write(mp4aBody, be16(0));
        write(mp4aBody, be16(0));
        write(mp4aBody, be32((long) sampleRate << 16));
        write(mp4aBody, esds);
        byte[] mp4a = box("mp4a", mp4aBody.toByteArray());
        byte[] stsd = box("stsd", concat(be32(0), be32(1), mp4a));

        // stts: quadros cheios de 1024 + último parcial se a duração corta
        long lastDelta = totalUnits - (long) (samples.size() - 1) * 1024L;
        ByteArrayOutputStream sttsBody = new ByteArrayOutputStream();
        write(sttsBody, be32(0));
        if (lastDelta == 1024 || samples.size() == 1) {
            write(sttsBody, be32(1));
            write(sttsBody, be32(samples.size()));
            write(sttsBody, be32(samples.size() == 1 ? totalUnits : 1024));
        } else {
            write(sttsBody, be32(2));
            write(sttsBody, be32(samples.size() - 1));
            write(sttsBody, be32(1024));
            write(sttsBody, be32(1));
            write(sttsBody, be32(lastDelta));
        }
        byte[] stts = box("stts", sttsBody.toByteArray());
        byte[] stsc = box("stsc", concat(be32(0), be32(1),
                be32(1), be32(samples.size()), be32(1)));
        ByteArrayOutputStream stszBody = new ByteArrayOutputStream();
        write(stszBody, be32(0));
        write(stszBody, be32(0));
        write(stszBody, be32(samples.size()));
        for (byte[] s : samples) write(stszBody, be32(s.length));
        byte[] stsz = box("stsz", stszBody.toByteArray());
        byte[] stco = box("stco", concat(be32(0), be32(1), be32(chunkOffset)));
        byte[] stbl = box("stbl", concat(stsd, stts, stsc, stsz, stco));
        byte[] minf = box("minf", concat(smhd, dinf, stbl));
        byte[] mdia = box("mdia", concat(mdhd, hdlr, minf));
        byte[] trak = box("trak", concat(tkhd, mdia));
        return box("moov", concat(mvhd, trak));
    }

    /** esds com DecoderConfig AAC-LC e o AudioSpecificConfig real. */
    private static byte[] esdsPayload(byte[] asc, int sampleRate) {
        ByteArrayOutputStream decSpecific = new ByteArrayOutputStream();
        decSpecific.write(0x05);
        writeDescriptorLength(decSpecific, asc.length);
        decSpecific.write(asc, 0, asc.length);

        ByteArrayOutputStream decConfig = new ByteArrayOutputStream();
        decConfig.write(0x04);
        writeDescriptorLength(decConfig, 13 + decSpecific.size());
        decConfig.write(0x40); // objectType AAC
        decConfig.write(0x15); // streamType áudio
        decConfig.write(0);
        decConfig.write(0);
        decConfig.write(0);    // bufferSizeDB
        writeBe32(decConfig, 64000); // max bitrate
        writeBe32(decConfig, 64000); // avg bitrate
        decConfig.write(decSpecific.toByteArray(), 0, decSpecific.size());

        ByteArrayOutputStream slConfig = new ByteArrayOutputStream();
        slConfig.write(0x06);
        slConfig.write(1);
        slConfig.write(0x02);

        ByteArrayOutputStream es = new ByteArrayOutputStream();
        es.write(0x03);
        writeDescriptorLength(es, 3 + decConfig.size() + slConfig.size());
        es.write(0);
        es.write(1); // ES_ID
        es.write(0); // flags
        es.write(decConfig.toByteArray(), 0, decConfig.size());
        es.write(slConfig.toByteArray(), 0, slConfig.size());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, be32(0)); // version/flags
        out.write(es.toByteArray(), 0, es.size());
        return out.toByteArray();
    }

    private static void writeDescriptorLength(ByteArrayOutputStream out, int length) {
        if (length < 128) {
            out.write(length);
        } else {
            out.write(0x80 | (length >> 7));
            out.write(length & 0x7F);
        }
    }

    /** AudioSpecificConfig AAC-LC para taxa/canais. */
    static byte[] buildAsc(int sampleRate, int channels) {
        int[] rates = {96000, 88200, 64000, 48000, 44100, 32000,
                24000, 22050, 16000, 12000, 11025, 8000, 7350};
        int index = 4;
        for (int i = 0; i < rates.length; i++) {
            if (rates[i] == sampleRate) index = i;
        }
        int value = (2 << 11) | (index << 7) | (channels << 3);
        return new byte[]{(byte) (value >> 8), (byte) value};
    }

    /**
     * Repara um .m4a removendo caixas edts (edit list) de dentro dos
     * trak, ajustando os tamanhos dos ancestrais. Retorna true se o
     * resultado passa na validação rígida.
     */
    static boolean repair(File file, long maxDurationMs) {
        try {
            byte[] bytes = SoundValidator.readAll(file);
            if (!SoundValidator.containsBox(bytes, 0, bytes.length, "edts")) {
                return SoundValidator.validate(file, maxDurationMs).ok;
            }
            byte[] fixed = stripBox(bytes, 0, bytes.length, "edts");
            if (fixed == null) return false;
            // se o edts removido ficava antes do mdat, os offsets stco
            // deslocaram junto: corrige pela diferença de tamanho
            int removed = bytes.length - fixed.length;
            if (removed > 0) patchChunkOffsets(fixed, removed);
            File tmp = new File(file.getParentFile(), file.getName() + ".reparo.m4a");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(fixed);
            }
            // stco pode ter deslocado se o edts vinha antes do mdat:
            // só aceita se validar por inteiro.
            boolean ok = SoundValidator.validate(tmp, maxDurationMs).ok;
            if (ok) PackStore.copyFile(tmp, file);
            PackStore.deleteQuietly(tmp);
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] stripBox(byte[] b, int start, int end, String type) {
        java.util.List<int[]> children = SoundValidator.boxes(b, start, end);
        if (children == null) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int[] child : children) {
            String childType = SoundValidator.ascii(b, child[2] + 4, 4);
            if (type.equals(childType)) continue;
            if (isContainer(childType)) {
                byte[] inner = stripBox(b, child[0], child[1], type);
                if (inner == null) return null;
                write(out, be32(8 + inner.length));
                write(out, ascii(childType));
                out.write(inner, 0, inner.length);
            } else {
                out.write(b, child[2], child[1] - child[2]);
            }
        }
        return out.toByteArray();
    }

    /** Subtrai o deslocamento dos offsets stco que apontam além do início. */
    private static void patchChunkOffsets(byte[] b, int removed) {
        java.util.List<int[]> top = SoundValidator.boxes(b, 0, b.length);
        if (top == null) return;
        int[] moov = SoundValidator.find(top, b, "moov");
        int[] mdat = SoundValidator.find(top, b, "mdat");
        if (moov == null || mdat == null) return;
        // só desloca se o moov (onde estava o edts) vem antes do mdat
        if (moov[2] > mdat[2]) return;
        int[] trak = SoundValidator.findIn(b, moov, "trak");
        int[] mdia = trak == null ? null : SoundValidator.findIn(b, trak, "mdia");
        int[] minf = mdia == null ? null : SoundValidator.findIn(b, mdia, "minf");
        int[] stbl = minf == null ? null : SoundValidator.findIn(b, minf, "stbl");
        int[] stco = stbl == null ? null : SoundValidator.findIn(b, stbl, "stco");
        if (stco == null) return;
        long entries = SoundValidator.uint32Be(b, stco[0] + 4);
        for (int i = 0; i < entries; i++) {
            int off = stco[0] + 8 + i * 4;
            long value = SoundValidator.uint32Be(b, off) - removed;
            byte[] v = be32(value);
            System.arraycopy(v, 0, b, off, 4);
        }
    }

    private static boolean isContainer(String type) {
        return type.equals("moov") || type.equals("trak") || type.equals("mdia")
                || type.equals("minf") || type.equals("stbl") || type.equals("edts")
                || type.equals("dinf") || type.equals("udta");
    }

    // ---------------- primitivas ----------------

    private static byte[] box(String type, byte[] payload) {
        return concat(be32(8 + payload.length), ascii(type), payload);
    }

    private static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] be16(int v) {
        return new byte[]{(byte) (v >> 8), (byte) v};
    }

    private static byte[] be32(long v) {
        return new byte[]{(byte) (v >> 24), (byte) (v >> 16),
                (byte) (v >> 8), (byte) v};
    }

    private static void writeBe32(ByteArrayOutputStream out, long v) {
        byte[] b = be32(v);
        out.write(b, 0, b.length);
    }

    private static void write(ByteArrayOutputStream out, byte[] b) {
        out.write(b, 0, b.length);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.write(part, 0, part.length);
        return out.toByteArray();
    }
}
