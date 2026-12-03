package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import com.minephone.video.Mp4Reader;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.*;

/**
 * Vidéos MP4 : téléchargées depuis le serveur dans un cache local, puis lues avec JCodec (image) et Java Sound (son).
 * Une seule vidéo est lue à la fois ; les miniatures sont des photos ordinaires (même identifiant).
 */
public final class VideoCache {
    public static final long BASE = 10_000_000_000_000L;

    private static final Map<Long, Float> DUR = new HashMap<>();
    private static final Set<Long> READY = new HashSet<>(), ASKED = new HashSet<>(), MISSING = new HashSet<>();
    private static final Map<Long, long[]> PROGRESS = new HashMap<>(); // {reçu, total}
    private static Player player;
    private static long lastUse;

    private VideoCache() {}

    public static boolean isVideo(long pid) {
        return pid >= BASE;
    }

    private static File cacheDir() {
        var mc = Minecraft.getInstance();
        String srv = mc.getCurrentServer() != null ? mc.getCurrentServer().ip
                : mc.getSingleplayerServer() != null ? mc.getSingleplayerServer().getWorldData().getLevelName() : "monde";
        File d = new File(mc.gameDirectory, "minephone/cache/" + srv.replaceAll("[^A-Za-z0-9._-]", "_"));
        d.mkdirs();
        return d;
    }

    private static File file(long pid) {
        return new File(cacheDir(), pid + ".mp4");
    }

    private static boolean ready(long pid) {
        if (READY.contains(pid)) return true;
        if (file(pid).exists()) {
            READY.add(pid);
            return true;
        }
        if (ASKED.add(pid)) {
            CompoundTag t = new CompoundTag();
            t.putString("a", "vid_get");
            t.putLong("pid", pid);
            Net.toServer(t);
        }
        return false;
    }

    /** Morceau de vidéo reçu du serveur. */
    static void receive(CompoundTag t) {
        long pid = t.getLong("pid");
        if (t.getBoolean("missing")) {
            MISSING.add(pid);
            return;
        }
        if (t.contains("dur")) DUR.put(pid, t.getFloat("dur"));
        long size = t.getLong("size");
        int off = t.getInt("off");
        byte[] b = t.getByteArray("data");
        File part = new File(cacheDir(), pid + ".part");
        try (RandomAccessFile f = new RandomAccessFile(part, "rw")) {
            f.seek(off);
            f.write(b);
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Vidéo {} : écriture impossible", pid);
            return;
        }
        long got = PROGRESS.computeIfAbsent(pid, k -> new long[2])[0] += b.length;
        PROGRESS.get(pid)[1] = size;
        if (got >= size) {
            PROGRESS.remove(pid);
            File dst = file(pid);
            dst.delete();
            if (part.renameTo(dst)) READY.add(pid);
        }
    }

    /** Progression du téléchargement (0..1), 1 si prête. */
    public static float progress(long pid) {
        if (READY.contains(pid)) return 1;
        long[] p = PROGRESS.get(pid);
        return p == null || p[1] == 0 ? 0 : p[0] / (float) p[1];
    }

    public static boolean missing(long pid) {
        return MISSING.contains(pid);
    }

    /** Image courante de la vidéo (lue en boucle, sans son tant que {@link #play} n'est pas appelé), ou sa miniature. */
    public static PhotoCache.Photo frame(long pid) {
        lastUse = System.currentTimeMillis();
        if (ready(pid)) {
            if (player == null || player.pid != pid) {
                if (player != null) player.stop();
                player = new Player(pid, file(pid));
            }
            PhotoCache.Photo f = player.frame();
            if (f != null) return f;
        }
        return PhotoCache.thumb(pid);
    }

    public static float seconds(long pid) {
        Float d = DUR.get(pid);
        if (d == null && READY.contains(pid)) {
            d = (float) Math.max(0.5, Mp4Reader.durationOf(file(pid)));
            DUR.put(pid, d);
        }
        return d == null ? 5 : Math.max(0.5f, d);
    }

    /** Lance la vidéo depuis le début, avec le son (une fois par ouverture). */
    public static void play(long pid) {
        frame(pid);
        if (player != null && player.pid == pid && !player.sound) player.restart(true);
    }

    public static boolean isPlaying() {
        return player != null && player.sound && player.audioOn;
    }

    /** Coupe la lecture quand plus personne n'affiche la vidéo. */
    public static void tick() {
        if (player != null && System.currentTimeMillis() - lastUse > 400) {
            player.stop();
            player = null;
        }
    }

    // ------------------------------------------------------------ lecteur

    private static final class Player {
        final long pid;
        final File f;
        volatile boolean alive = true, sound, audioOn;
        volatile long t0;
        volatile int[] pending;
        volatile int pw, ph;
        private DynamicTexture tex;
        private ResourceLocation rl;
        private PhotoCache.Photo photo;
        private Thread video, audio;
        private volatile int gen;

        Player(long pid, File f) {
            this.pid = pid;
            this.f = f;
            restart(false);
        }

        void restart(boolean withSound) {
            int g = ++gen;
            sound = withSound;
            t0 = System.nanoTime();
            video = new Thread(() -> videoLoop(g), "MinePhone-VideoPlay");
            video.setDaemon(true);
            video.start();
            if (withSound) {
                audio = new Thread(() -> audioLoop(g), "MinePhone-VideoSound");
                audio.setDaemon(true);
                audio.start();
            }
        }

        private void videoLoop(int g) {
            while (alive && gen == g) {
                try (Mp4Reader r = new Mp4Reader(f)) {
                    Mp4Reader.Frame fr = new Mp4Reader.Frame();
                    double ts;
                    while (alive && gen == g && (ts = r.next(fr)) >= 0) {
                        double now = (System.nanoTime() - t0) / 1e9;
                        if (ts > now) Thread.sleep((long) ((ts - now) * 1000));
                        else if (now - ts > 0.25) continue; // en retard : on saute l'affichage
                        pw = fr.w;
                        ph = fr.h;
                        pending = fr.argb.clone();
                    }
                } catch (Exception e) {
                    MinePhone.LOGGER.warn("Lecture vidéo {} : {}", pid, e.toString());
                    return;
                }
                if (!alive || gen != g) return;
                // Boucle (muette) une fois la vidéo finie
                t0 = System.nanoTime();
            }
        }

        private void audioLoop(int g) {
            short[] pcm = Mp4Reader.audio(f);
            if (pcm.length == 0) return;
            float vol = ClientPhone.setting("mediaVol", 80) / 100f;
            try {
                AudioFormat fmt = new AudioFormat(48000f, 16, 1, true, false);
                SourceDataLine line = AudioSystem.getSourceDataLine(fmt);
                line.open(fmt, 48000);
                line.start();
                audioOn = true;
                byte[] b = new byte[4800 * 2];
                for (int o = 0; o < pcm.length && alive && gen == g; o += 4800) {
                    int n = Math.min(4800, pcm.length - o);
                    for (int i = 0; i < n; i++) {
                        int s = Math.max(-32768, Math.min(32767, (int) (pcm[o + i] * vol)));
                        b[i * 2] = (byte) s;
                        b[i * 2 + 1] = (byte) (s >> 8);
                    }
                    line.write(b, 0, n * 2);
                }
                if (alive && gen == g) line.drain();
                else line.flush();
                line.close();
            } catch (Exception e) {
                MinePhone.LOGGER.debug("Son vidéo impossible", e);
            } finally {
                if (gen == g) audioOn = false;
            }
        }

        /** Envoie la dernière image décodée à la carte graphique (thread de rendu). */
        PhotoCache.Photo frame() {
            int[] px = pending;
            if (px != null) {
                pending = null;
                int w = pw, h = ph;
                if (tex == null || tex.getPixels() == null || tex.getPixels().getWidth() != w || tex.getPixels().getHeight() != h) {
                    if (tex != null) tex.close();
                    tex = new DynamicTexture(w, h, false);
                    rl = new ResourceLocation(MinePhone.MODID, "videoplay/" + pid);
                    Minecraft.getInstance().getTextureManager().register(rl, tex);
                    photo = new PhotoCache.Photo(rl, w, h);
                }
                NativeImage img = tex.getPixels();
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++) {
                        int c = px[y * w + x];
                        img.setPixelRGBA(x, y, 0xFF000000 | (c & 0xFF) << 16 | (c & 0xFF00) | (c >> 16 & 0xFF));
                    }
                tex.upload();
            }
            return photo;
        }

        void stop() {
            alive = false;
            gen++;
            audioOn = false;
            if (rl != null) Minecraft.getInstance().getTextureManager().release(rl);
        }
    }
}
