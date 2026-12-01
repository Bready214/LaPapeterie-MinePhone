package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;

import javax.sound.sampled.*;

/**
 * Voix des appels : micro capturé en 16 kHz mono, compressé en IMA-ADPCM (4 bits/échantillon,
 * ~8 Ko/s), envoyé par paquets de 40 ms et relayé par le serveur au correspondant.
 */
public final class VoiceClient {
    private static final float RATE = 16000f;
    private static final int FRAME = 640; // 40 ms
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);

    public static volatile boolean muted, speaker;
    public static volatile String micError = "";
    public static volatile float level; // niveau du micro (0..1), pour l'écran d'appel
    private static volatile boolean running;
    private static Thread thread;
    private static SourceDataLine out;

    private VoiceClient() {}

    public static synchronized void start() {
        if (running) return;
        running = true;
        muted = false;
        micError = "";
        try {
            out = AudioSystem.getSourceDataLine(FORMAT);
            out.open(FORMAT, (int) RATE * 2 / 2); // 0,5 s de tampon
            out.start();
        } catch (Exception e) {
            out = null;
            MinePhone.LOGGER.warn("Sortie audio indisponible : {}", e.toString());
        }
        thread = new Thread(VoiceClient::capture, "MinePhone-Micro");
        thread.setDaemon(true);
        thread.start();
    }

    public static synchronized void stop() {
        running = false;
        if (out != null) {
            out.stop();
            out.close();
            out = null;
        }
    }

    private static void capture() {
        TargetDataLine mic;
        try {
            mic = AudioSystem.getTargetDataLine(FORMAT);
            mic.open(FORMAT, FRAME * 8);
            mic.start();
        } catch (Exception e) {
            micError = "Micro indisponible";
            MinePhone.LOGGER.warn("Micro indisponible : {}", e.toString());
            return;
        }
        byte[] buf = new byte[FRAME * 2];
        short[] pcm = new short[FRAME];
        while (running) {
            int n = 0;
            while (n < buf.length && running) n += mic.read(buf, n, buf.length - n);
            if (!running) break;
            float peak = 0;
            for (int i = 0; i < FRAME; i++) {
                pcm[i] = (short) ((buf[i * 2] & 0xFF) | (buf[i * 2 + 1] << 8));
                peak = Math.max(peak, Math.abs(pcm[i]) / 32768f);
            }
            level = peak;
            if (muted) continue;
            byte[] enc = encode(pcm, FRAME);
            Minecraft.getInstance().execute(() -> {
                if (Minecraft.getInstance().getConnection() != null) Net.CHANNEL.sendToServer(new Net.VoiceUp(enc));
            });
        }
        mic.stop();
        mic.close();
    }

    /** Voix du correspondant. */
    public static void receive(byte[] data) {
        SourceDataLine o = out;
        if (o == null || !running) return;
        short[] pcm = new short[FRAME * 2];
        int n = decode(data, pcm);
        float vol = ClientPhone.setting("callVol", 80) / 100f * (speaker ? 2.2f : 1.4f);
        byte[] b = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            int v = Math.max(-32768, Math.min(32767, (int) (pcm[i] * vol)));
            b[i * 2] = (byte) v;
            b[i * 2 + 1] = (byte) (v >> 8);
        }
        // Si le tampon est trop plein (retard), on jette pour rester en direct.
        if (o.available() >= b.length) o.write(b, 0, b.length);
    }

    // ---------- IMA-ADPCM mono ----------
    private static final int[] STEPS = {7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
            50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408,
            449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499,
            2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635,
            13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};
    private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8};

    public static byte[] encode(short[] pcm, int n) {
        byte[] out = new byte[3 + (n + 1) / 2];
        int pred = pcm[0], idx = 0;
        out[0] = (byte) pred;
        out[1] = (byte) (pred >> 8);
        out[2] = 0;
        for (int i = 0; i < n; i++) {
            int step = STEPS[idx], diff = pcm[i] - pred, nib = 0;
            if (diff < 0) { nib = 8; diff = -diff; }
            int delta = step >> 3;
            if (diff >= step) { nib |= 4; diff -= step; delta += step; }
            step >>= 1;
            if (diff >= step) { nib |= 2; diff -= step; delta += step; }
            step >>= 1;
            if (diff >= step) { nib |= 1; delta += step; }
            pred += (nib & 8) != 0 ? -delta : delta;
            pred = Math.max(-32768, Math.min(32767, pred));
            idx = Math.max(0, Math.min(88, idx + INDEX[nib]));
            if ((i & 1) == 0) out[3 + i / 2] = (byte) nib;
            else out[3 + i / 2] |= (byte) (nib << 4);
        }
        return out;
    }

    public static int decode(byte[] d, short[] out) {
        if (d.length < 4) return 0;
        int pred = (short) ((d[0] & 0xFF) | (d[1] << 8)), idx = 0;
        int n = Math.min((d.length - 3) * 2, out.length);
        for (int i = 0; i < n; i++) {
            int b = d[3 + i / 2] & 0xFF;
            int nib = (i & 1) == 0 ? b & 0xF : b >> 4;
            int step = STEPS[idx], delta = step >> 3;
            if ((nib & 4) != 0) delta += step;
            if ((nib & 2) != 0) delta += step >> 1;
            if ((nib & 1) != 0) delta += step >> 2;
            pred += (nib & 8) != 0 ? -delta : delta;
            pred = Math.max(-32768, Math.min(32767, pred));
            idx = Math.max(0, Math.min(88, idx + INDEX[nib]));
            out[i] = (short) pred;
        }
        return n;
    }
}
