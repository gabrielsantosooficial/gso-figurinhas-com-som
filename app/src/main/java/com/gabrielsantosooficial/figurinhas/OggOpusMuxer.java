package com.gabrielsantosooficial.figurinhas;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Mux manual Ogg Opus (v10), no mesmo formato dos .opus oficiais que o
 * WhatsApp aceita: OpusHead (pre-skip, 48 kHz), OpusTags, páginas com
 * granule = amostras acumuladas dos pacotes, CRC correto, BOS/EOS e
 * granule final = pre-skip + duração exata pedida.
 *
 * Não dependemos mais do MediaMuxer OGG do Android, cujos timestamps/
 * granules variam por aparelho e foram o suspeito do som rejeitado.
 */
final class OggOpusMuxer {

    private static final int SERIAL = 0x47534F31; // "GSO1"

    private OggOpusMuxer() {
    }

    static byte[] opusHead(int channels, int preSkip) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "OpusHead");
        out.write(1);                 // versão
        out.write(channels);
        writeLe16(out, preSkip);
        writeLe32(out, 48000);        // taxa de entrada
        writeLe16(out, 0);            // ganho
        out.write(0);                 // mapeamento família 0 (mono/estéreo)
        return out.toByteArray();
    }

    static byte[] opusTags() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeAscii(out, "OpusTags");
        byte[] vendor = "Gabriel Santos Oficial".getBytes(StandardCharsets.UTF_8);
        writeLe32(out, vendor.length);
        out.write(vendor, 0, vendor.length);
        writeLe32(out, 0);            // sem comentários
        return out.toByteArray();
    }

    /**
     * Escreve os pacotes de áudio Opus num Ogg válido.
     *
     * @param exactSamples duração exata em amostras a 48 kHz (granule
     *                     final = preSkip + exactSamples). Pacotes além
     *                     disso são cortados; padding do último pacote é
     *                     truncado pelo granule, como nos oficiais.
     */
    static void write(List<byte[]> audioPackets, int channels, int preSkip,
                      long exactSamples, File outFile) throws IOException {
        List<byte[]> packets = new ArrayList<>();
        long cumulative = 0;
        for (byte[] packet : audioPackets) {
            long samples = SoundValidator.opusPacketSamples(packet);
            if (samples < 0) continue;
            if (cumulative >= exactSamples + preSkip) break; // inclui o pacote de padding
            packets.add(packet);
            cumulative += samples;
        }
        if (packets.isEmpty()) throw new IOException("sem pacotes Opus para gravar");
        long finalGranule = preSkip + Math.min(exactSamples, cumulative);

        try (FileOutputStream out = new FileOutputStream(outFile)) {
            int sequence = 0;
            writePage(out, sequence++, 0x02, 0,
                    java.util.Collections.singletonList(opusHead(channels, preSkip)));
            writePage(out, sequence++, 0x00, 0,
                    java.util.Collections.singletonList(opusTags()));

            List<byte[]> pagePackets = new ArrayList<>();
            int pageBytes = 0;
            long pageCumulative = 0;
            long running = 0;
            for (int i = 0; i < packets.size(); i++) {
                byte[] packet = packets.get(i);
                pagePackets.add(packet);
                pageBytes += packet.length;
                running += SoundValidator.opusPacketSamples(packet);
                pageCumulative = running;
                boolean last = i == packets.size() - 1;
                if (last || pageBytes >= 8000 || pagePackets.size() >= 50) {
                    long granule = Math.min(pageCumulative, finalGranule);
                    writePage(out, sequence++, last ? 0x04 : 0x00, granule, pagePackets);
                    pagePackets = new ArrayList<>();
                    pageBytes = 0;
                }
            }
        }
    }

    private static void writePage(FileOutputStream out, int sequence, int headerType,
                                  long granule, List<byte[]> packets) throws IOException {
        // tabela de segmentos: 255 continua o pacote, <255 termina
        List<Integer> segments = new ArrayList<>();
        int payload = 0;
        for (byte[] packet : packets) {
            payload += packet.length;
            int remaining = packet.length;
            while (remaining >= 255) {
                segments.add(255);
                remaining -= 255;
            }
            segments.add(remaining);
        }
        ByteArrayOutputStream page = new ByteArrayOutputStream();
        writeAscii(page, "OggS");
        page.write(0); // versão
        page.write(headerType);
        writeLe64(page, granule);
        writeLe32(page, SERIAL);
        writeLe32(page, sequence);
        writeLe32(page, 0); // CRC, preenchido depois
        page.write(segments.size());
        for (int seg : segments) page.write(seg);
        for (byte[] packet : packets) page.write(packet, 0, packet.length);
        byte[] bytes = page.toByteArray();
        long crc = SoundValidator.oggCrc(bytes);
        bytes[22] = (byte) crc;
        bytes[23] = (byte) (crc >> 8);
        bytes[24] = (byte) (crc >> 16);
        bytes[25] = (byte) (crc >> 24);
        out.write(bytes);
    }

    /**
     * Repara um .opus existente: relê os pacotes (ignorando CRC/granule
     * ruins) e remonta o Ogg no formato oficial, cortando para
     * maxDurationMs se pedido. Retorna true se o resultado passa na
     * validação rígida.
     */
    static boolean repair(File file, long maxDurationMs) {
        try {
            byte[] bytes = SoundValidator.readAll(file);
            SoundValidator.OggParsed parsed = SoundValidator.parseOgg(bytes, true);
            if (parsed.packets.size() < 3) return false;
            byte[] head = parsed.packets.get(0);
            if (head.length < 19 || !SoundValidator.startsWith(head, 0, "OpusHead")) {
                return false;
            }
            int channels = head[9] & 0xFF;
            int preSkip = SoundValidator.uint16Le(head, 10);
            if (channels < 1 || channels > 2) channels = 1;
            if (preSkip <= 0 || preSkip > 48000) preSkip = 312;
            List<byte[]> audio = new ArrayList<>();
            long total = 0;
            for (int i = 2; i < parsed.packets.size(); i++) {
                long samples = SoundValidator.opusPacketSamples(parsed.packets.get(i));
                if (samples < 0) continue;
                audio.add(parsed.packets.get(i));
                total += samples;
            }
            if (audio.isEmpty() || total == 0) return false;
            long exact = total;
            // duração original pelo granule final, se legível e menor
            long lastGranule = parsed.pages.isEmpty() ? -1
                    : parsed.pages.get(parsed.pages.size() - 1).granule;
            if (lastGranule > preSkip && lastGranule - preSkip < exact) {
                exact = lastGranule - preSkip;
            }
            if (maxDurationMs > 0) {
                exact = Math.min(exact, maxDurationMs * 48);
            }
            exact = Math.min(exact, 10000L * 48);
            File tmp = new File(file.getParentFile(), file.getName() + ".reparo.opus");
            write(audio, channels, preSkip, exact, tmp);
            SoundValidator.Result result = SoundValidator.validate(tmp, maxDurationMs);
            if (!result.ok) {
                PackStore.deleteQuietly(tmp);
                return false;
            }
            PackStore.copyFile(tmp, file);
            PackStore.deleteQuietly(tmp);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ---------------- primitivas ----------------

    private static void writeAscii(ByteArrayOutputStream out, String s) {
        byte[] b = s.getBytes(StandardCharsets.US_ASCII);
        out.write(b, 0, b.length);
    }

    private static void writeLe16(ByteArrayOutputStream out, int v) {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
    }

    private static void writeLe32(ByteArrayOutputStream out, long v) {
        for (int i = 0; i < 4; i++) out.write((int) (v >> (8 * i)) & 0xFF);
    }

    private static void writeLe64(ByteArrayOutputStream out, long v) {
        for (int i = 0; i < 8; i++) out.write((int) (v >> (8 * i)) & 0xFF);
    }
}
