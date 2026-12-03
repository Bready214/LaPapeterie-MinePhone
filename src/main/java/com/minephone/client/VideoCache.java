package com.minephone.client;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.*;

/** Vidéos téléchargées : images en textures (lecture en boucle) et son lu à la demande. */
public final class VideoCache {
    public static final long BASE = 10_000_000_000_000L;

    private record Video(List<PhotoCache.Photo> frames, int fps, short[] pcm) {}

    private static final Map<Long, Video> CACHE = new HashMap<>();
    private static final Set<Long> ASKED = new HashSet<>();
    private static volatile long playing;

    public static boolean isPlaying() {
        return playing != 0;
    }
    private static final Map<Long, Long> START = new HashMap<>();

    private VideoCache() {}

    public static boolean isVideo(long pid) {
        return pid >= BASE;
    }

    /** Image courante (la vidéo tourne en boucle), ou null tant qu'elle n'est pas chargée. */
    public static PhotoCache.Photo frame(long pid) {
        Video v = CACHE.get(pid);
        if (v == null) {
            if (ASKED.add(pid)) {
                CompoundTag t = new CompoundTag();
                t.putString("a", "vid_get");
                t.putLong("pid", pid);
                Net.toServer(t);
            }
            return null;
        }
        if (v.frames.isEmpty()) return null;
        long t0 = START.getOrDefault(pid, 0L);
        int i = (int) (((System.currentTimeMillis() - t0) * v.fps / 1000) % v.frames.size());
        return v.frames.get(i);
    }

    public static float seconds(long pid) {
        Video v = CACHE.get(pid);
        return v == null ? 5 : Math.max(1, v.frames.size() / (float) v.fps);
    }

    private static final Map<Long, CompoundTag> PARTIAL = new HashMap<>();

    /** Une vidéo arrive en un ou plusieurs paquets (« part » / « parts ») : on les assemble. */
    static void receive(CompoundTag t) {
        long pid = t.getLong("pid");
        int parts = Math.max(1, t.getInt("parts"));
        if (parts > 1) {
            CompoundTag acc = PARTIAL.computeIfAbsent(pid, k -> new CompoundTag());
            CompoundTag v = t.getCompound("v");
            acc.putInt("fps", v.getInt("fps"));
            for (String key : new String[]{"frames", "audio"}) {
                ListTag l = acc.getList(key, Tag.TAG_BYTE_ARRAY);
                l.addAll(v.getList(key, Tag.TAG_BYTE_ARRAY));
                acc.put(key, l);
            }
            acc.putInt("got", acc.getInt("got") + 1);
            if (acc.getInt("got") < parts) return;
            PARTIAL.remove(pid);
            build(pid, acc);
            return;
        }
        build(pid, t.getCompound("v"));
    }

    private static void build(long pid, CompoundTag v) {
        List<PhotoCache.Photo> frames = new ArrayList<>();
        ListTag fr = v.getList("frames", Tag.TAG_BYTE_ARRAY);
        for (int i = 0; i < fr.size(); i++) {
            try {
                byte[] b = ((net.minecraft.nbt.ByteArrayTag) fr.get(i)).getAsByteArray();
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(b));
                if (img == null) continue;
                NativeImage ni = new NativeImage(img.getWidth(), img.getHeight(), false);
                for (int y = 0; y < img.getHeight(); y++)
                    for (int x = 0; x < img.getWidth(); x++) {
                        int c = img.getRGB(x, y);
                        ni.setPixelRGBA(x, y, 0xFF000000 | (c & 0xFF) << 16 | (c & 0xFF00) | (c >> 16 & 0xFF));
                    }
                ResourceLocation rl = new ResourceLocation(MinePhone.MODID, "video/" + pid + "_" + i);
                Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(ni));
                frames.add(new PhotoCache.Photo(rl, img.getWidth(), img.getHeight()));
            } catch (Exception e) {
                MinePhone.LOGGER.debug("Image vidéo illisible", e);
            }
        }
        // Son : blocs ADPCM décodés à la suite
        List<short[]> parts = new ArrayList<>();
        int total = 0;
        for (Tag x : v.getList("audio", Tag.TAG_BYTE_ARRAY)) {
            byte[] all = ((net.minecraft.nbt.ByteArrayTag) x).getAsByteArray();
            // plusieurs blocs : [longueur u16][bloc]...
            int o = 0;
            while (o + 2 <= all.length) {
                int len = (all[o] & 0xFF) | (all[o + 1] & 0xFF) << 8;
                o += 2;
                if (o + len > all.length) break;
                byte[] blk = Arrays.copyOfRange(all, o, o + len);
                o += len;
                short[] pcm = new short[(len - 3) * 2];
                int n = VoiceClient.decode(blk, pcm);
                parts.add(Arrays.copyOf(pcm, n));
                total += n;
            }
        }
        short[] pcm = new short[total];
        int p = 0;
        for (short[] s : parts) {
            System.arraycopy(s, 0, pcm, p, s.length);
            p += s.length;
        }
        CACHE.put(pid, new Video(frames, Math.max(1, v.getInt("fps")), pcm));
    }

    /** Joue le son de la vidéo une fois (volume « Médias »). */
    public static void play(long pid) {
        Video v = CACHE.get(pid);
        if (v == null || v.pcm.length == 0 || playing == pid) return;
        playing = pid;
        START.put(pid, System.currentTimeMillis());
        float vol = ClientPhone.setting("mediaVol", 80) / 100f;
        Thread th = new Thread(() -> {
            try {
                AudioFormat f = new AudioFormat(16000f, 16, 1, true, false);
                SourceDataLine line = AudioSystem.getSourceDataLine(f);
                line.open(f);
                line.start();
                byte[] b = new byte[v.pcm.length * 2];
                for (int i = 0; i < v.pcm.length; i++) {
                    int s = Math.max(-32768, Math.min(32767, (int) (v.pcm[i] * vol)));
                    b[i * 2] = (byte) s;
                    b[i * 2 + 1] = (byte) (s >> 8);
                }
                line.write(b, 0, b.length);
                line.drain();
                line.close();
            } catch (Exception e) {
                MinePhone.LOGGER.debug("Son vidéo impossible", e);
            } finally {
                playing = 0;
            }
        }, "MinePhone-Video");
        th.setDaemon(true);
        th.start();
    }
}
