package com.gabrielsantosooficial.figurinhas;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

/**
 * Monta um WebP animado (VP8X + ANIM + ANMF) a partir de quadros WebP
 * estáticos já codificados (VP8 ou VP8L), em Java puro.
 * Estrutura validada contra o pacote oficial que já funciona no WhatsApp.
 */
final class AnimatedWebPWriter {

    private AnimatedWebPWriter() {
    }

    /**
     * Extrai os chunks do quadro (ALPH + VP8 /VP8L) de um WebP estático.
     *
     * BUG v8 (vídeo dava erro ao salvar no WhatsApp, foto funcionava):
     * só o chunk VP8 era copiado e o ALPH (canal alfa) era descartado.
     * A especificação do WhatsApp exige fundo transparente; sem alfa o
     * WhatsApp recusava a figurinha animada. A foto estática mantinha o
     * alfa do arquivo inteiro, por isso ela subia. Agora ALPH vai junto,
     * na mesma ordem do arquivo original.
     */
    static byte[] extractImageChunk(byte[] webp) throws IOException {
        if (webp.length < 20 || !startsWith(webp, 0, "RIFF") || !startsWith(webp, 8, "WEBP")) {
            throw new IOException("quadro não é WebP");
        }
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        boolean foundImage = false;
        int i = 12;
        while (i + 8 <= webp.length) {
            String tag = new String(webp, i, 4, "US-ASCII");
            long size = readUint32Le(webp, i + 4);
            if (i + 8 + size > webp.length) break;
            if ("ALPH".equals(tag) || "VP8 ".equals(tag) || "VP8L".equals(tag)) {
                int total = 8 + (int) size + (int) (size % 2);
                frame.write(webp, i, Math.min(total, webp.length - i));
                if (!"ALPH".equals(tag)) foundImage = true;
            }
            i += 8 + size + (size % 2);
        }
        if (!foundImage) {
            throw new IOException("chunk VP8 não encontrado no quadro");
        }
        return frame.toByteArray();
    }

    /** O quadro extraído tem canal alfa (chunk ALPH ou VP8L)? */
    static boolean frameHasAlpha(byte[] frameChunks) {
        int i = 0;
        while (i + 8 <= frameChunks.length) {
            String tag;
            try {
                tag = new String(frameChunks, i, 4, "US-ASCII");
            } catch (Exception e) {
                return false;
            }
            long size = readUint32Le(frameChunks, i + 4);
            if ("ALPH".equals(tag) || "VP8L".equals(tag)) return true;
            i += 8 + size + (size % 2);
        }
        return false;
    }

    /**
     * Escreve o WebP animado.
     *
     * @param frameChunks chunks VP8/VP8L completos (com cabeçalho), um por quadro
     * @param frameDurationMs duração de cada quadro em ms (>= 8)
     */
    static void write(OutputStream out, int width, int height,
                      List<byte[]> frameChunks, int frameDurationMs) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write("WEBP".getBytes("US-ASCII"));

        // VP8X: flags animação (0x02) + alfa (0x10) = 0x12, igual às
        // figurinhas oficiais que já funcionam; + canvas (w-1, h-1)
        ByteArrayOutputStream vp8x = new ByteArrayOutputStream();
        vp8x.write(0x12);
        vp8x.write(0);
        vp8x.write(0);
        vp8x.write(0);
        writeUint24Le(vp8x, width - 1);
        writeUint24Le(vp8x, height - 1);
        writeChunk(body, "VP8X", vp8x.toByteArray());

        // ANIM: cor de fundo (BGRA) + loop count (0 = infinito)
        ByteArrayOutputStream anim = new ByteArrayOutputStream();
        anim.write(new byte[]{(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF});
        anim.write(0);
        anim.write(0);
        writeChunk(body, "ANIM", anim.toByteArray());

        for (byte[] frameChunk : frameChunks) {
            ByteArrayOutputStream anmf = new ByteArrayOutputStream();
            writeUint24Le(anmf, 0);            // x / 2
            writeUint24Le(anmf, 0);            // y / 2
            writeUint24Le(anmf, width - 1);
            writeUint24Le(anmf, height - 1);
            writeUint24Le(anmf, Math.max(8, frameDurationMs));
            anmf.write(2);                     // flags: sem blend (quadro cheio substitui)
            anmf.write(frameChunk);
            writeChunk(body, "ANMF", anmf.toByteArray());
        }

        byte[] bodyBytes = body.toByteArray();
        out.write("RIFF".getBytes("US-ASCII"));
        writeUint32Le(out, bodyBytes.length);
        out.write(bodyBytes);
        out.flush();
    }

    private static void writeChunk(ByteArrayOutputStream out, String tag, byte[] data) throws IOException {
        out.write(tag.getBytes("US-ASCII"));
        writeUint32Le(out, data.length);
        out.write(data);
        if (data.length % 2 == 1) {
            out.write(0);
        }
    }

    private static void writeUint24Le(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
        out.write((value >> 16) & 0xFF);
    }

    private static void writeUint32Le(OutputStream out, long value) throws IOException {
        out.write((int) (value & 0xFF));
        out.write((int) ((value >> 8) & 0xFF));
        out.write((int) ((value >> 16) & 0xFF));
        out.write((int) ((value >> 24) & 0xFF));
    }

    private static long readUint32Le(byte[] data, int offset) {
        return (data[offset] & 0xFFL)
                | ((data[offset + 1] & 0xFFL) << 8)
                | ((data[offset + 2] & 0xFFL) << 16)
                | ((data[offset + 3] & 0xFFL) << 24);
    }

    private static boolean startsWith(byte[] data, int offset, String text) {
        if (data.length < offset + text.length()) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (data[offset + i] != (byte) text.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
