package com.minephone.server;

import com.minephone.MinePhone;
import com.minephone.video.Mp4Reader;
import com.minephone.video.Mp4Writer;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

/**
 * Vidéos du téléphone : vrais fichiers MP4 (H.264 + son) rangés dans minephone_photos/videos/&lt;id&gt;.mp4,
 * reçus et renvoyés par morceaux. La miniature est une photo ordinaire de même identifiant.
 * Chaque téléphone dispose de {@link #CAPACITY} octets pour ses applis, photos et vidéos.
 */
public final class ServerVideo {
    public static final long BASE = 10_000_000_000_000L;
    public static final long CAPACITY = 32L * 1024 * 1024 * 1024;
    private static final int CHUNK = 512 * 1024, CHUNKS_PER_TICK = 2;
    private static final long MAX_FILE = 2L * 1024 * 1024 * 1024;

    private static final class Upload {
        long uid, size, got;
        File tmp;
        String gk;
    }

    private static final class Download {
        long pid, off, size;
        File f;
        float dur;
    }

    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static final Map<UUID, Deque<Download>> DOWNLOADS = new HashMap<>();
    private static final Map<Long, Long> SIZES = new HashMap<>();
    private static final Set<Long> CONVERTING = Collections.synchronizedSet(new HashSet<>());
    private static final Random RND = new Random();

    private ServerVideo() {}

    public static boolean isVideo(long pid) {
        return pid >= BASE;
    }

    private static Path dir(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("minephone_photos").resolve("videos");
    }

    private static Path photos(MinecraftServer s) {
        return s.getWorldPath(LevelResource.ROOT).resolve("minephone_photos");
    }

    // ------------------------------------------------------------ stockage

    private static long size(MinecraftServer s, long pid) {
        return SIZES.computeIfAbsent(pid, k -> {
            try {
                Path f = isVideo(k) ? dir(s).resolve(k + ".mp4") : photos(s).resolve(k + ".jpg");
                if (isVideo(k) && !Files.exists(f)) f = dir(s).resolve(k + ".dat");
                return Files.exists(f) ? Files.size(f) : 0L;
            } catch (Exception e) {
                return 0L;
            }
        });
    }

    public static long mediaBytes(MinecraftServer s, long[] gallery) {
        long b = 0;
        for (long pid : gallery) b += size(s, pid);
        return b;
    }

    /** Ajoute au paquet « gallery » les octets occupés (total, photos, vidéos). */
    public static void storage(MinecraftServer s, long[] gallery, CompoundTag t) {
        long ph = 0, vi = 0;
        for (long pid : gallery) {
            if (isVideo(pid)) vi += size(s, pid);
            else ph += size(s, pid);
        }
        t.putLong("bytes", ph + vi);
        t.putLong("photoBytes", ph);
        t.putLong("videoBytes", vi);
    }

    // ------------------------------------------------------------ paquets

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        MinecraftServer s = p.server;
        switch (a) {
            case "vid_begin" -> {
                var phone = t.hasUUID("id") ? ServerPhone.findPhone(p, t.getUUID("id")) : net.minecraft.world.item.ItemStack.EMPTY;
                String gk = phone.isEmpty() ? "" : ServerPhone.galleryKey(phone);
                long size = t.getLong("size");
                PhoneData d = PhoneData.get(s);
                boolean ok = size > 0 && size < MAX_FILE
                        && (gk.isEmpty() || mediaBytes(s, d.galleryOf(gk)) + t.getLong("apps") + size <= CAPACITY);
                CompoundTag r = new CompoundTag();
                r.putLong("uid", t.getLong("uid"));
                r.putBoolean("ok", ok);
                if (ok) {
                    Upload u = new Upload();
                    u.uid = t.getLong("uid");
                    u.size = size;
                    u.gk = gk;
                    try {
                        Files.createDirectories(dir(s));
                        u.tmp = dir(s).resolve("up_" + p.getUUID() + ".part").toFile();
                        u.tmp.delete();
                    } catch (Exception e) {
                        r.putBoolean("ok", false);
                    }
                    if (r.getBoolean("ok")) UPLOADS.put(p.getUUID(), u);
                }
                ServerPhone.send(p, "vid_ack", r);
            }
            case "vid_chunk" -> {
                Upload u = UPLOADS.get(p.getUUID());
                if (u == null || u.uid != t.getLong("uid")) return;
                byte[] b = t.getByteArray("data");
                long off = t.getInt("off");
                if (off < 0 || off + b.length > u.size) return;
                try (RandomAccessFile f = new RandomAccessFile(u.tmp, "rw")) {
                    f.seek(off);
                    f.write(b);
                    u.got += b.length;
                } catch (Exception e) {
                    MinePhone.LOGGER.warn("Vidéo : morceau non écrit", e);
                }
            }
            case "vid_end" -> {
                Upload u = UPLOADS.remove(p.getUUID());
                if (u == null || u.uid != t.getLong("uid") || u.got < u.size) {
                    if (u != null) u.tmp.delete();
                    ServerPhone.toast(p, "Vidéo incomplète, réessaie");
                    return;
                }
                long pid = BASE + Math.abs(RND.nextLong() % 1_000_000_000_000L);
                try {
                    Files.move(u.tmp.toPath(), dir(s).resolve(pid + ".mp4"), StandardCopyOption.REPLACE_EXISTING);
                    byte[] th = t.getByteArray("thumb");
                    if (th.length > 0) {
                        Files.createDirectories(photos(s));
                        Files.write(photos(s).resolve(pid + ".jpg"), th);
                    }
                } catch (Exception e) {
                    MinePhone.LOGGER.error("Vidéo non enregistrée", e);
                    return;
                }
                SIZES.put(pid, u.size);
                PhoneData d = PhoneData.get(s);
                if (!d.gram.contains("vidDur")) d.gram.put("vidDur", new CompoundTag());
                d.gram.getCompound("vidDur").putFloat(Long.toString(pid), t.getFloat("dur"));
                d.setDirty();
                CompoundTag ctx = t.getCompound("ctx");
                if (!u.gk.isEmpty() && !ctx.getBoolean("nogal")) {
                    d.addToGallery(u.gk, pid);
                    CompoundTag g = new CompoundTag();
                    g.putLongArray("gallery", d.galleryOf(u.gk));
                    ServerPhone.send(p, "gallery", g);
                }
                CompoundTag r = new CompoundTag();
                r.putLong("pid", pid);
                r.put("ctx", ctx);
                ServerPhone.send(p, "photo_saved", r);
            }
            case "vid_get" -> {
                long pid = t.getLong("pid");
                File f = dir(s).resolve(pid + ".mp4").toFile();
                if (!f.exists()) {
                    if (Files.exists(dir(s).resolve(pid + ".dat"))) convertLegacy(s, pid, p.getUUID());
                    else {
                        CompoundTag r = new CompoundTag();
                        r.putLong("pid", pid);
                        r.putBoolean("missing", true);
                        ServerPhone.send(p, "vid", r);
                    }
                    return;
                }
                queue(s, p.getUUID(), pid, f);
            }
            default -> {}
        }
    }

    private static void queue(MinecraftServer s, UUID u, long pid, File f) {
        Download dl = new Download();
        dl.pid = pid;
        dl.f = f;
        dl.size = f.length();
        dl.dur = PhoneData.get(s).gram.getCompound("vidDur").getFloat(Long.toString(pid));
        Deque<Download> q = DOWNLOADS.computeIfAbsent(u, k -> new ArrayDeque<>());
        for (Download o : q) if (o.pid == pid) return;
        q.add(dl);
    }

    public static void tick(MinecraftServer s) {
        if (DOWNLOADS.isEmpty()) return;
        for (var it = DOWNLOADS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            Deque<Download> q = e.getValue();
            if (p == null || q.isEmpty()) {
                it.remove();
                continue;
            }
            for (int i = 0; i < CHUNKS_PER_TICK && !q.isEmpty(); i++) {
                Download dl = q.peek();
                int n = (int) Math.min(CHUNK, dl.size - dl.off);
                byte[] b = new byte[Math.max(0, n)];
                try (RandomAccessFile f = new RandomAccessFile(dl.f, "r")) {
                    f.seek(dl.off);
                    f.readFully(b);
                } catch (Exception ex) {
                    q.poll();
                    continue;
                }
                CompoundTag r = new CompoundTag();
                r.putLong("pid", dl.pid);
                r.putLong("size", dl.size);
                r.putInt("off", (int) dl.off);
                if (dl.dur > 0) r.putFloat("dur", dl.dur);
                r.putByteArray("data", b);
                ServerPhone.send(p, "vid", r);
                dl.off += n;
                if (dl.off >= dl.size) q.poll();
            }
        }
    }

    public static void playerLeft(UUID id) {
        Upload u = UPLOADS.remove(id);
        if (u != null && u.tmp != null) u.tmp.delete();
        DOWNLOADS.remove(id);
    }

    // ------------------------------------------------------------ anciennes vidéos (images JPEG + son ADPCM)

    /** Miniature d'une ancienne vidéo : sa première image. */
    public static byte[] legacyThumb(MinecraftServer s, long pid) {
        try {
            Path f = dir(s).resolve(pid + ".dat");
            if (!Files.exists(f)) return null;
            CompoundTag v = NbtIo.readCompressed(f.toFile());
            ListTag fr = v.getList("frames", Tag.TAG_BYTE_ARRAY);
            return fr.isEmpty() ? null : ((ByteArrayTag) fr.get(0)).getAsByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    /** Convertit une ancienne vidéo en MP4 (en arrière-plan), puis l'envoie au joueur qui l'a demandée. */
    private static void convertLegacy(MinecraftServer s, long pid, UUID who) {
        if (!CONVERTING.add(pid)) return;
        Path src = dir(s).resolve(pid + ".dat");
        File dst = dir(s).resolve(pid + ".mp4").toFile();
        new Thread(() -> {
            try {
                CompoundTag v = NbtIo.readCompressed(src.toFile());
                int fps = Math.max(1, v.getInt("fps"));
                List<BufferedImage> imgs = new ArrayList<>();
                for (Tag x : v.getList("frames", Tag.TAG_BYTE_ARRAY)) {
                    BufferedImage im = ImageIO.read(new ByteArrayInputStream(((ByteArrayTag) x).getAsByteArray()));
                    if (im != null) imgs.add(im);
                }
                if (imgs.isEmpty()) return;
                int w = Math.max(16, imgs.get(0).getWidth() / 16 * 16), h = Math.max(16, imgs.get(0).getHeight() / 16 * 16);
                File tmp = new File(dst.getPath() + ".tmp");
                Mp4Writer mw = new Mp4Writer(tmp, w, h, fps);
                int[] px = new int[w * h];
                for (BufferedImage im : imgs) {
                    for (int y = 0; y < h; y++)
                        for (int x = 0; x < w; x++) px[y * w + x] = im.getRGB(x * im.getWidth() / w, y * im.getHeight() / h);
                    mw.addFrame(px);
                }
                // Son : blocs ADPCM 16 kHz → 48 kHz
                List<Short> out = new ArrayList<>();
                for (Tag x : v.getList("audio", Tag.TAG_BYTE_ARRAY)) {
                    byte[] all = ((ByteArrayTag) x).getAsByteArray();
                    int o = 0;
                    while (o + 2 <= all.length) {
                        int len = (all[o] & 0xFF) | (all[o + 1] & 0xFF) << 8;
                        o += 2;
                        if (o + len > all.length) break;
                        short[] pcm = Adpcm.decode(Arrays.copyOfRange(all, o, o + len));
                        o += len;
                        for (short sm : pcm) for (int k = 0; k < 3; k++) out.add(sm);
                    }
                }
                int samples = (int) ((long) imgs.size() * Mp4Writer.RATE / fps);
                short[] pcm = new short[samples];
                for (int i = 0; i < Math.min(samples, out.size()); i++) pcm[i] = out.get(i);
                mw.finish(pcm);
                Files.move(tmp.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
                float dur = imgs.size() / (float) fps;
                s.execute(() -> {
                    PhoneData d = PhoneData.get(s);
                    if (!d.gram.contains("vidDur")) d.gram.put("vidDur", new CompoundTag());
                    d.gram.getCompound("vidDur").putFloat(Long.toString(pid), dur);
                    d.setDirty();
                    SIZES.remove(pid);
                    if (s.getPlayerList().getPlayer(who) != null) queue(s, who, pid, dst);
                });
            } catch (Exception e) {
                MinePhone.LOGGER.warn("Conversion de l'ancienne vidéo {} impossible", pid, e);
            } finally {
                CONVERTING.remove(pid);
            }
        }, "MinePhone-VideoConvert").start();
    }

    /** Décodeur IMA-ADPCM des anciennes vidéos (même format que la voix de MinePhone). */
    private static final class Adpcm {
        private static final int[] STEPS = {7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
                50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408,
                449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499,
                2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635,
                13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};
        private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8};

        static short[] decode(byte[] d) {
            if (d.length < 4) return new short[0];
            int pred = (short) ((d[0] & 0xFF) | (d[1] << 8)), idx = 0;
            short[] out = new short[(d.length - 3) * 2];
            for (int i = 0; i < out.length; i++) {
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
            return out;
        }
    }
}
