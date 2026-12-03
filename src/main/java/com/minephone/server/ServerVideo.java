package com.minephone.server;

import com.minephone.MinePhone;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Vidéos du téléphone : images JPEG (5 par seconde) + son du micro (IMA-ADPCM), envoyées en morceaux
 * puis rangées dans minephone_photos/videos/. Leur identifiant est ≥ {@link #BASE} pour les distinguer des photos.
 */
public final class ServerVideo {
    public static final long BASE = 10_000_000_000_000L;
    private static final int MAX_FRAMES = 5 * 60 * 30, MAX_BYTES = 200_000_000;
    /** Taille d'un envoi vers le client (les paquets sont limités à 1 Mo). */
    private static final int CHUNK = 700_000;

    private static final class Upload {
        long uid;
        final TreeMap<Integer, byte[]> frames = new TreeMap<>(), audio = new TreeMap<>();
        int bytes;
    }

    private static final Map<UUID, Upload> UPLOADS = new HashMap<>();
    private static final Random RND = new Random();

    private ServerVideo() {}

    public static boolean isVideo(long pid) {
        return pid >= BASE;
    }

    private static Path dir(ServerPlayer p) {
        return p.server.getWorldPath(LevelResource.ROOT).resolve("minephone_photos").resolve("videos");
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        switch (a) {
            case "vid_part", "vid_audio" -> {
                Upload u = UPLOADS.get(p.getUUID());
                long uid = t.getLong("uid");
                if (u == null || u.uid != uid) {
                    u = new Upload();
                    u.uid = uid;
                    UPLOADS.put(p.getUUID(), u);
                }
                byte[] b = t.getByteArray("data");
                if (u.bytes + b.length > MAX_BYTES || (a.equals("vid_part") && u.frames.size() >= MAX_FRAMES)) return;
                u.bytes += b.length;
                (a.equals("vid_part") ? u.frames : u.audio).put(t.getInt("idx"), b);
            }
            case "vid_end" -> {
                Upload u = UPLOADS.remove(p.getUUID());
                if (u == null || u.uid != t.getLong("uid") || u.frames.isEmpty()) return;
                CompoundTag v = new CompoundTag();
                v.putInt("fps", Math.max(1, Math.min(10, t.getInt("fps"))));
                ListTag fr = new ListTag();
                for (byte[] b : u.frames.values()) fr.add(new ByteArrayTag(b));
                ListTag au = new ListTag();
                for (byte[] b : u.audio.values()) au.add(new ByteArrayTag(b));
                v.put("frames", fr);
                v.put("audio", au);
                long pid = BASE + Math.abs(RND.nextLong() % 1_000_000_000_000L);
                try {
                    Files.createDirectories(dir(p));
                    NbtIo.writeCompressed(v, dir(p).resolve(pid + ".dat").toFile());
                } catch (Exception e) {
                    MinePhone.LOGGER.error("Vidéo non enregistrée", e);
                    return;
                }
                CompoundTag ctx = t.getCompound("ctx");
                PhoneData d = PhoneData.get(p.server);
                var phone = t.hasUUID("id") ? ServerPhone.findPhone(p, t.getUUID("id")) : net.minecraft.world.item.ItemStack.EMPTY;
                if (!phone.isEmpty() && !ctx.getBoolean("nogal")) {
                    String gk = ServerPhone.galleryKey(phone);
                    d.addToGallery(gk, pid);
                    CompoundTag g = new CompoundTag();
                    g.putLongArray("gallery", d.galleryOf(gk));
                    ServerPhone.send(p, "gallery", g);
                }
                CompoundTag r = new CompoundTag();
                r.putLong("pid", pid);
                r.put("ctx", ctx);
                ServerPhone.send(p, "photo_saved", r);
            }
            case "vid_get" -> {
                long pid = t.getLong("pid");
                CompoundTag v = null;
                try {
                    Path f = dir(p).resolve(pid + ".dat");
                    if (Files.exists(f)) v = NbtIo.readCompressed(f.toFile());
                } catch (Exception e) {
                    MinePhone.LOGGER.warn("Vidéo illisible {}", pid);
                }
                if (v == null) {
                    CompoundTag r = new CompoundTag();
                    r.putLong("pid", pid);
                    ServerPhone.send(p, "vid", r);
                    return;
                }
                // Envoi en plusieurs paquets : images puis son, par morceaux de CHUNK octets.
                List<CompoundTag> parts = new ArrayList<>();
                for (String key : new String[]{"frames", "audio"}) {
                    ListTag cur = new ListTag();
                    int size = 0;
                    for (Tag x : v.getList(key, Tag.TAG_BYTE_ARRAY)) {
                        int n = ((ByteArrayTag) x).getAsByteArray().length;
                        if (size + n > CHUNK && !cur.isEmpty()) {
                            CompoundTag c = new CompoundTag();
                            c.put(key, cur);
                            parts.add(c);
                            cur = new ListTag();
                            size = 0;
                        }
                        cur.add(x);
                        size += n;
                    }
                    if (!cur.isEmpty()) {
                        CompoundTag c = new CompoundTag();
                        c.put(key, cur);
                        parts.add(c);
                    }
                }
                if (parts.isEmpty()) parts.add(new CompoundTag());
                for (int i = 0; i < parts.size(); i++) {
                    CompoundTag r = new CompoundTag();
                    r.putLong("pid", pid);
                    CompoundTag part = parts.get(i);
                    part.putInt("fps", v.getInt("fps"));
                    r.put("v", part);
                    r.putInt("part", i);
                    r.putInt("parts", parts.size());
                    ServerPhone.send(p, "vid", r);
                }
            }
            default -> {}
        }
    }

    public static void playerLeft(UUID id) {
        UPLOADS.remove(id);
    }
}
