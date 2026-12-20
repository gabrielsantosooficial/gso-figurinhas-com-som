package com.gabrielsantosooficial.figurinhas;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Validação RÍGIDA de som de figurinha (v10).
 *
 * O WhatsApp recusou o pacote inteiro com "sticker sound rejected" mesmo
 * com a figurinha nova sem som: havia um sound_file antigo no pacote
 * pessoal que passava na checagem rasa anterior (só "começa com OggS +
 * OpusHead e duração do último granule") mas não na do WhatsApp.
 *
 * Aqui conferimos o arquivo inteiro, pelo menos tão rígido quanto o
 * WhatsApp: páginas Ogg (sequência, serial, CRC, BOS/EOS), OpusHead,
 * OpusTags, estrutura de cada pacote Opus (TOC/durações), granule de
 * cada página batendo com as amostras, duração final; e no .m4a as
 * caixas MP4, mp4a/esds, stts/stsz/stco e ausência de edit list.
 * Som que não passa aqui NÃO é exposto ao WhatsApp.
 */
final class SoundValidator {

    static final long MAX_SOUND_BYTES = 256 * 1024;
    static final long MAX_DURATION_MS = 10000;

    static final class Result {
        boolean ok;
        String reason = "";
        long durationMs = -1;
        int channels;
        int sampleRate;
        int preSkip;
        long totalPacketSamples;

        static Result fail(String reason) {
            Result r = new Result();
            r.ok = false;
            r.reason = reason;
            return r;
        }
    }

    private SoundValidator() {
    }

    static byte[] readAll(File file) throws IOException {
        try (InputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }

    /**
     * @param maxDurationMs teto extra (ex.: duração da animação); 0 = só 10 s.
     *                      Tolera 500 ms acima (os oficiais têm som 5.006 s
     *                      para animação de 4.999 s e o WhatsApp aceita).
     */
    static Result validate(File file, long maxDurationMs) {
        if (file == null || !file.isFile()) return Result.fail("arquivo de som sumiu");
        if (file.length() == 0) return Result.fail("arquivo de som vazio");
        if (file.length() > MAX_SOUND_BYTES) {
            return Result.fail("som acima de 256 KB (" + (file.length() / 1024) + " KB)");
        }
        byte[] bytes;
        try {
            bytes = readAll(file);
        } catch (IOException e) {
            return Result.fail("não consegui ler o som: " + e.getMessage());
        }
        String name = file.getName().toLowerCase(java.util.Locale.US);
        Result r;
        if (name.endsWith(".opus")) {
            r = validateOggOpus(bytes);
        } else if (name.endsWith(".m4a")) {
            r = validateM4a(bytes);
        } else {
            return Result.fail("extensão de som não aceita: " + file.getName());
        }
        if (r.ok && maxDurationMs > 0 && r.durationMs > maxDurationMs + 500) {
            return Result.fail("som (" + r.durationMs + " ms) mais longo que a animação ("
                    + maxDurationMs + " ms)");
        }
        return r;
    }

    // ---------------- Ogg Opus ----------------

    static final class OggPage {
        int headerType;
        long granule;
        int serial;
        int sequence;
        List<byte[]> packetsCompleted = new ArrayList<>();
        long samplesCompleted; // amostras dos pacotes de áudio completados nesta página
    }

    static final class OggParsed {
        List<byte[]> packets = new ArrayList<>();
        List<OggPage> pages = new ArrayList<>();
        String error;
    }

    /** Parse completo das páginas Ogg. lenient=true ignora CRC/granule (reparo). */
    static OggParsed parseOgg(byte[] b, boolean lenient) {
        OggParsed parsed = new OggParsed();
        int pos = 0;
        int expectedSeq = 0;
        int serial = -1;
        ByteArrayOutputStream currentPacket = new ByteArrayOutputStream();
        boolean packetOpen = false;
        while (pos < b.length) {
            if (pos + 27 > b.length || !startsWith(b, pos, "OggS")) {
                parsed.error = "página Ogg quebrada na posição " + pos;
                return parsed;
            }
            int version = b[pos + 4] & 0xFF;
            int headerType = b[pos + 5] & 0xFF;
            long granule = int64Le(b, pos + 6);
            int pageSerial = (int) uint32Le(b, pos + 14);
            int sequence = (int) uint32Le(b, pos + 18);
            long crcStored = uint32Le(b, pos + 22);
            int segments = b[pos + 26] & 0xFF;
            if (pos + 27 + segments > b.length) {
                parsed.error = "tabela de segmentos Ogg truncada";
                return parsed;
            }
            int payloadSize = 0;
            for (int i = 0; i < segments; i++) payloadSize += b[pos + 27 + i] & 0xFF;
            int pageSize = 27 + segments + payloadSize;
            if (pos + pageSize > b.length) {
                parsed.error = "página Ogg truncada";
                return parsed;
            }
            if (!lenient) {
                if (version != 0) {
                    parsed.error = "versão Ogg inválida: " + version;
                    return parsed;
                }
                if (sequence != expectedSeq) {
                    parsed.error = "sequência de páginas Ogg fora de ordem ("
                            + sequence + ", esperado " + expectedSeq + ")";
                    return parsed;
                }
                if (serial == -1) serial = pageSerial;
                else if (pageSerial != serial) {
                    parsed.error = "serial Ogg mudou no meio do arquivo";
                    return parsed;
                }
                if (expectedSeq == 0 && (headerType & 0x02) == 0) {
                    parsed.error = "primeira página Ogg sem marca de início (BOS)";
                    return parsed;
                }
                if (expectedSeq > 0 && (headerType & 0x02) != 0) {
                    parsed.error = "marca de início (BOS) repetida no Ogg";
                    return parsed;
                }
                byte[] pageCopy = new byte[pageSize];
                System.arraycopy(b, pos, pageCopy, 0, pageSize);
                pageCopy[22] = pageCopy[23] = pageCopy[24] = pageCopy[25] = 0;
                if (oggCrc(pageCopy) != crcStored) {
                    parsed.error = "CRC da página Ogg " + sequence + " não confere";
                    return parsed;
                }
            }
            OggPage page = new OggPage();
            page.headerType = headerType;
            page.granule = granule;
            page.serial = pageSerial;
            page.sequence = sequence;
            int p = pos + 27 + segments;
            for (int i = 0; i < segments; i++) {
                int segLen = b[pos + 27 + i] & 0xFF;
                currentPacket.write(b, p, segLen);
                p += segLen;
                packetOpen = true;
                if (segLen < 255) {
                    byte[] packet = currentPacket.toByteArray();
                    parsed.packets.add(packet);
                    page.packetsCompleted.add(packet);
                    currentPacket.reset();
                    packetOpen = false;
                }
            }
            parsed.pages.add(page);
            expectedSeq++;
            pos += pageSize;
        }
        if (packetOpen && !lenient) {
            parsed.error = "último pacote Ogg ficou incompleto";
            return parsed;
        }
        if (!lenient && !parsed.pages.isEmpty()) {
            OggPage last = parsed.pages.get(parsed.pages.size() - 1);
            if ((last.headerType & 0x04) == 0) {
                parsed.error = "última página Ogg sem marca de fim (EOS)";
                return parsed;
            }
        }
        return parsed;
    }

    static Result validateOggOpus(byte[] b) {
        OggParsed parsed = parseOgg(b, false);
        if (parsed.error != null) return Result.fail(parsed.error);
        if (parsed.packets.size() < 3) {
            return Result.fail("Ogg Opus sem pacotes de áudio suficientes");
        }
        byte[] head = parsed.packets.get(0);
        if (head.length < 19 || !startsWith(head, 0, "OpusHead")) {
            return Result.fail("primeiro pacote não é OpusHead");
        }
        int version = head[8] & 0xFF;
        int channels = head[9] & 0xFF;
        int preSkip = uint16Le(head, 10);
        long inputRate = uint32Le(head, 12);
        int mapping = head[18] & 0xFF;
        if (version != 1) return Result.fail("versão OpusHead inválida: " + version);
        if (channels < 1 || channels > 2) {
            return Result.fail("canais Opus inválidos: " + channels);
        }
        if (mapping != 0) return Result.fail("mapeamento de canais Opus não suportado: " + mapping);
        if (preSkip > 48000) return Result.fail("pre-skip Opus absurdo: " + preSkip);
        byte[] tags = parsed.packets.get(1);
        if (tags.length < 16 || !startsWith(tags, 0, "OpusTags")) {
            return Result.fail("segundo pacote não é OpusTags");
        }
        // pacotes de áudio: estrutura TOC e soma de amostras
        long totalSamples = 0;
        for (int i = 2; i < parsed.packets.size(); i++) {
            long samples = opusPacketSamples(parsed.packets.get(i));
            if (samples < 0) {
                return Result.fail("pacote Opus " + i + " com estrutura inválida");
            }
            totalSamples += samples;
        }
        if (totalSamples == 0) return Result.fail("som Opus sem amostras");
        // granule de cada página tem que bater com as amostras completadas
        long cumulative = 0;
        int packetIndex = 0;
        for (OggPage page : parsed.pages) {
            for (byte[] packet : page.packetsCompleted) {
                if (packetIndex >= 2) {
                    cumulative += opusPacketSamples(packet);
                }
                packetIndex++;
            }
            if (page.granule == -1) continue; // pacote continua na próxima página
            // Granule = amostras acumuladas dos pacotes (o pre-skip já
            // está dentro dos primeiros pacotes), como nos .opus
            // oficiais do ffmpeg/WhatsApp. Cabeçalhos têm granule 0.
            long expected = cumulative;
            boolean isLast = page == parsed.pages.get(parsed.pages.size() - 1);
            if (isLast) {
                // última página pode truncar o padding final, nunca inventar
                if (page.granule > expected || page.granule <= preSkip) {
                    return Result.fail("granule final Ogg (" + page.granule
                            + ") não bate com as amostras (" + expected + ")");
                }
                if (expected - page.granule > 5760) {
                    return Result.fail("granule final Ogg corta áudio demais");
                }
            } else if (page.granule != expected) {
                return Result.fail("granule da página Ogg " + page.sequence
                        + " (" + page.granule + ") não bate com as amostras ("
                        + expected + ")");
            }
        }
        long finalGranule = parsed.pages.get(parsed.pages.size() - 1).granule;
        long durationMs = (finalGranule - preSkip) * 1000 / 48000;
        if (durationMs <= 0) return Result.fail("duração do som ilegível");
        if (durationMs > MAX_DURATION_MS) {
            return Result.fail("som acima de 10 s (" + durationMs + " ms)");
        }
        Result r = new Result();
        r.ok = true;
        r.durationMs = durationMs;
        r.channels = channels;
        r.sampleRate = inputRate > 0 ? (int) inputRate : 48000;
        r.preSkip = preSkip;
        r.totalPacketSamples = totalSamples;
        return r;
    }

    /**
     * Amostras (a 48 kHz) de um pacote Opus, validando a estrutura TOC.
     * Retorna -1 se o pacote é inválido.
     */
    static long opusPacketSamples(byte[] packet) {
        if (packet.length == 0) return -1;
        int toc = packet[0] & 0xFF;
        int config = toc >> 3;
        int code = toc & 0x03;
        int frameSamples;
        if (config < 12) {           // SILK: 10/20/40/60 ms
            frameSamples = new int[]{480, 960, 1920, 2880}[config % 4];
        } else if (config < 16) {    // híbrido: 10/20 ms
            frameSamples = (config % 2 == 0) ? 480 : 960;
        } else {                     // CELT: 2.5/5/10/20 ms
            frameSamples = new int[]{120, 240, 480, 960}[config % 4];
        }
        int frames;
        switch (code) {
            case 0:
                frames = 1;
                break;
            case 1:
                frames = 2;
                if ((packet.length - 1) % 2 != 0) return -1;
                break;
            case 2: {
                if (packet.length < 2) return -1;
                int first = packet[1] & 0xFF;
                int header = 2;
                if (first >= 252) {
                    if (packet.length < 3) return -1;
                    first = first + 4 * (packet[2] & 0xFF);
                    header = 3;
                }
                if (header + first > packet.length) return -1;
                frames = 2;
                break;
            }
            default: { // code 3: contagem no segundo byte
                if (packet.length < 2) return -1;
                frames = packet[1] & 0x3F;
                if (frames == 0 || frames > 48) return -1;
                boolean vbr = (packet[1] & 0x80) != 0;
                boolean padding = (packet[1] & 0x40) != 0;
                int pos = 2;
                int pad = 0;
                if (padding) {
                    while (true) {
                        if (pos >= packet.length) return -1;
                        int v = packet[pos++] & 0xFF;
                        pad += v == 255 ? 254 : v;
                        if (v != 255) break;
                    }
                }
                if (vbr) {
                    int used = 0;
                    for (int i = 0; i < frames - 1; i++) {
                        if (pos >= packet.length) return -1;
                        int v = packet[pos++] & 0xFF;
                        int size = v;
                        if (v >= 252) {
                            if (pos >= packet.length) return -1;
                            size = v + 4 * (packet[pos++] & 0xFF);
                        }
                        used += size;
                    }
                    if (pos + used + pad > packet.length) return -1;
                } else {
                    int payload = packet.length - pos - pad;
                    if (payload < 0 || payload % frames != 0) return -1;
                }
                break;
            }
        }
        long samples = (long) frames * frameSamples;
        if (samples > 5760) return -1; // pacote Opus máx. 120 ms
        return samples;
    }

    // ---------------- M4A (AAC em MP4) ----------------

    static Result validateM4a(byte[] b) {
        List<int[]> top = boxes(b, 0, b.length);
        if (top == null || top.isEmpty()) return Result.fail("MP4 ilegível");
        int[] ftyp = find(top, b, "ftyp");
        int[] moov = find(top, b, "moov");
        int[] mdat = find(top, b, "mdat");
        if (ftyp == null) return Result.fail("M4A sem caixa ftyp");
        if (moov == null) return Result.fail("M4A sem caixa moov");
        if (mdat == null || mdat[1] - mdat[0] == 0) return Result.fail("M4A sem áudio (mdat)");
        String brand = ascii(b, ftyp[0], 4);
        if (!brand.startsWith("M4A") && !brand.equals("isom") && !brand.equals("mp42")
                && !brand.equals("mp41") && !brand.equals("dash")) {
            return Result.fail("marca MP4 não aceita: " + brand);
        }
        if (containsBox(b, moov[0], moov[1], "edts")) {
            return Result.fail("M4A com edit list (o WhatsApp recusa)");
        }
        int[] trak = findIn(b, moov, "trak");
        if (trak == null) return Result.fail("M4A sem faixa (trak)");
        int[] mdia = findIn(b, trak, "mdia");
        if (mdia == null) return Result.fail("M4A sem mdia");
        int[] mdhd = findIn(b, mdia, "mdhd");
        int[] minf = findIn(b, mdia, "minf");
        if (mdhd == null || minf == null) return Result.fail("M4A incompleto (mdhd/minf)");
        int version = b[mdhd[0]] & 0xFF;
        long timescale;
        long durationUnits;
        if (version == 1) {
            timescale = uint32Be(b, mdhd[0] + 20);
            durationUnits = int64Be(b, mdhd[0] + 24);
        } else {
            timescale = uint32Be(b, mdhd[0] + 12);
            durationUnits = uint32Be(b, mdhd[0] + 16);
        }
        if (timescale <= 0 || durationUnits <= 0) {
            return Result.fail("duração do M4A ilegível");
        }
        long durationMs = durationUnits * 1000 / timescale;
        if (durationMs > MAX_DURATION_MS) {
            return Result.fail("som acima de 10 s (" + durationMs + " ms)");
        }
        int[] stbl = findIn(b, minf, "stbl");
        if (stbl == null) return Result.fail("M4A sem tabela de amostras");
        int[] stsd = findIn(b, stbl, "stsd");
        int[] stts = findIn(b, stbl, "stts");
        int[] stsz = findIn(b, stbl, "stsz");
        int[] stco = findIn(b, stbl, "stco");
        int[] co64 = findIn(b, stbl, "co64");
        if (stsd == null || stts == null || stsz == null || (stco == null && co64 == null)) {
            return Result.fail("M4A sem stsd/stts/stsz/stco completos");
        }
        // entrada mp4a dentro do stsd
        List<int[]> entries = boxes(b, stsd[0] + 8, stsd[1]);
        int[] mp4a = entries == null ? null : find(entries, b, "mp4a");
        if (mp4a == null) return Result.fail("M4A sem entrada mp4a (AAC)");
        if (mp4a[1] - mp4a[0] < 28) return Result.fail("entrada mp4a truncada");
        int channels = uint16Be(b, mp4a[0] + 16);
        int sampleRate = (int) (uint32Be(b, mp4a[0] + 24) >> 16);
        if (channels < 1 || channels > 2) return Result.fail("canais AAC inválidos: " + channels);
        if (sampleRate < 8000 || sampleRate > 48000) {
            return Result.fail("taxa AAC inválida: " + sampleRate);
        }
        // esds fica depois dos 28 bytes fixos da entrada mp4a
        java.util.List<int[]> mp4aChildren = boxes(b, mp4a[0] + 28, mp4a[1]);
        if (mp4aChildren == null || find(mp4aChildren, b, "esds") == null) {
            return Result.fail("M4A sem esds (configuração AAC)");
        }
        // stts: soma das durações bate com mdhd (tolerância de 1 quadro AAC)
        long sttsUnits = 0;
        long sampleCount = 0;
        int sttsEntries = (int) uint32Be(b, stts[0] + 4);
        for (int i = 0; i < sttsEntries; i++) {
            int off = stts[0] + 8 + i * 8;
            if (off + 8 > stts[1]) return Result.fail("stts truncado");
            long count = uint32Be(b, off);
            long delta = uint32Be(b, off + 4);
            sampleCount += count;
            sttsUnits += count * delta;
        }
        if (sampleCount == 0 || Math.abs(sttsUnits - durationUnits) > 2048) {
            return Result.fail("durações do M4A não batem (stts x mdhd)");
        }
        long declaredSize = uint32Be(b, stsz[0] + 4);
        long stszCount = uint32Be(b, stsz[0] + 8);
        if (stszCount != sampleCount) {
            return Result.fail("contagem de amostras do M4A não bate");
        }
        long totalSampleBytes = 0;
        if (declaredSize > 0) {
            totalSampleBytes = declaredSize * stszCount;
        } else {
            for (int i = 0; i < stszCount; i++) {
                int off = stsz[0] + 12 + i * 4;
                if (off + 4 > stsz[1]) return Result.fail("stsz truncado");
                totalSampleBytes += uint32Be(b, off);
            }
        }
        if (totalSampleBytes == 0 || totalSampleBytes > mdat[1] - mdat[0]) {
            return Result.fail("amostras AAC maiores que o mdat");
        }
        // offsets dos chunks têm que apontar para dentro do mdat
        int[] chunkBox = stco != null ? stco : co64;
        long chunkEntries = uint32Be(b, chunkBox[0] + 4);
        for (int i = 0; i < chunkEntries; i++) {
            long offset = stco != null
                    ? uint32Be(b, chunkBox[0] + 8 + i * 4)
                    : int64Be(b, chunkBox[0] + 8 + i * 8);
            if (offset < mdat[0] || offset + totalSampleBytes > mdat[1]) {
                return Result.fail("offset de áudio do M4A fora do mdat");
            }
        }
        Result r = new Result();
        r.ok = true;
        r.durationMs = durationMs;
        r.channels = channels;
        r.sampleRate = sampleRate;
        return r;
    }

    // ---------------- caixas MP4 ----------------

    /** Lista de caixas [payloadStart, boxEnd, boxStart] em [start,end). */
    static List<int[]> boxes(byte[] b, int start, int end) {
        List<int[]> result = new ArrayList<>();
        int pos = start;
        while (pos + 8 <= end) {
            long size = uint32Be(b, pos);
            int header = 8;
            if (size == 1) {
                if (pos + 16 > end) return null;
                size = int64Be(b, pos + 8);
                header = 16;
            } else if (size == 0) {
                size = end - pos;
            }
            if (size < header || pos + size > end) return null;
            result.add(new int[]{pos + header, (int) (pos + size), pos});
            pos += (int) size;
        }
        if (pos != end) return null;
        return result;
    }

    static int[] find(List<int[]> boxes, byte[] b, String type) {
        for (int[] box : boxes) {
            if (type.equals(ascii(b, box[2] + 4, 4))) return box;
        }
        return null;
    }

    static int[] findIn(byte[] b, int[] parent, String type) {
        List<int[]> children = boxes(b, parent[0], parent[1]);
        return children == null ? null : find(children, b, type);
    }

    static boolean containsBox(byte[] b, int start, int end, String type) {
        List<int[]> children = boxes(b, start, end);
        if (children == null) return false;
        for (int[] child : children) {
            if (type.equals(ascii(b, child[2] + 4, 4))) return true;
            if (containsBox(b, child[0], child[1], type)) return true;
        }
        return false;
    }

    // ---------------- primitivas ----------------

    static boolean startsWith(byte[] b, int offset, String ascii) {
        if (offset < 0 || b.length < offset + ascii.length()) return false;
        for (int i = 0; i < ascii.length(); i++) {
            if (b[offset + i] != (byte) ascii.charAt(i)) return false;
        }
        return true;
    }

    static String ascii(byte[] b, int offset, int length) {
        if (offset < 0 || offset + length > b.length) return "";
        return new String(b, offset, length, StandardCharsets.US_ASCII);
    }

    static int uint16Le(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8);
    }

    static long uint32Le(byte[] b, int o) {
        return (b[o] & 0xFFL) | ((b[o + 1] & 0xFFL) << 8)
                | ((b[o + 2] & 0xFFL) << 16) | ((b[o + 3] & 0xFFL) << 24);
    }

    static long int64Le(byte[] b, int o) {
        long v = 0;
        for (int i = 7; i >= 0; i--) v = (v << 8) | (b[o + i] & 0xFFL);
        return v;
    }

    static int uint16Be(byte[] b, int o) {
        return ((b[o] & 0xFF) << 8) | (b[o + 1] & 0xFF);
    }

    static long uint32Be(byte[] b, int o) {
        return ((b[o] & 0xFFL) << 24) | ((b[o + 1] & 0xFFL) << 16)
                | ((b[o + 2] & 0xFFL) << 8) | (b[o + 3] & 0xFFL);
    }

    static long int64Be(byte[] b, int o) {
        long v = 0;
        for (int i = 0; i < 8; i++) v = (v << 8) | (b[o + i] & 0xFFL);
        return v;
    }

    private static final int[] CRC_TABLE = buildCrcTable();

    private static int[] buildCrcTable() {
        int[] table = new int[256];
        for (int i = 0; i < 256; i++) {
            int r = i << 24;
            for (int j = 0; j < 8; j++) {
                r = (r & 0x80000000) != 0 ? (r << 1) ^ 0x04c11db7 : (r << 1);
            }
            table[i] = r;
        }
        return table;
    }

    static long oggCrc(byte[] pageWithZeroCrc) {
        int crc = 0;
        for (byte value : pageWithZeroCrc) {
            crc = (crc << 8) ^ CRC_TABLE[((crc >>> 24) ^ value) & 0xFF];
        }
        return crc & 0xFFFFFFFFL;
    }
}
