package com.minephone.server;

import com.minephone.MinePhone;
import com.minephone.network.Net;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * « Caster » une vidéo du téléphone vers un écran CinemaTV proche (comme YouTube vers une télé).
 * Tout passe par réflexion : sans CinemaTV, la liste est simplement vide.
 */
public final class ServerCast {
    private ServerCast() {}

    static final int RANGE = 32;

    private static boolean isScreen(BlockEntity be) {
        return be != null && be.getClass().getName().equals("com.cinematv.block.ScreenBlockEntity");
    }

    private static Object call(Object o, String m) {
        try {
            Method x = o.getClass().getMethod(m);
            return x.invoke(o);
        } catch (Exception e) {
            return null;
        }
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        var level = p.serverLevel();
        switch (t.getString("a")) {
            case "cast_list" -> {
                ListTag l = new ListTag();
                BlockPos c = p.blockPosition();
                int cr = (RANGE >> 4) + 1;
                for (int cx = (c.getX() >> 4) - cr; cx <= (c.getX() >> 4) + cr; cx++)
                    for (int cz = (c.getZ() >> 4) - cr; cz <= (c.getZ() >> 4) + cr; cz++) {
                        if (!level.hasChunk(cx, cz)) continue;
                        for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                            if (!isScreen(be) || be.getBlockPos().distSqr(c) > RANGE * RANGE) continue;
                            CompoundTag s = new CompoundTag();
                            s.putLong("pos", be.getBlockPos().asLong());
                            Object n = call(be, "getDeviceName");
                            s.putString("name", n == null || n.toString().isBlank() ? "Écran" : n.toString());
                            Object u = call(be, "getUrl");
                            s.putString("url", u == null ? "" : u.toString());
                            Object on = call(be, "isPowered");
                            s.putBoolean("on", Boolean.TRUE.equals(on));
                            s.putInt("d", (int) Math.sqrt(be.getBlockPos().distSqr(c)));
                            l.add(s);
                        }
                    }
                CompoundTag r = new CompoundTag();
                r.putString("a", "cast_list");
                r.put("l", l);
                Net.toPlayer(p, r);
            }
            case "cast" -> {
                BlockPos pos = BlockPos.of(t.getLong("pos"));
                if (!level.isLoaded(pos) || pos.distSqr(p.blockPosition()) > (RANGE + 8) * (RANGE + 8)) return;
                BlockEntity be = level.getBlockEntity(pos);
                if (!isScreen(be)) return;
                String url = t.getString("url");
                if (url.length() > 2000) return;
                if (!url.isEmpty() && !url.matches("^https://(www[.]|m[.]|music[.])?youtube[.]com/.*|^https://youtu[.]be/.*")) return;
                try {
                    int w = (Integer) call(be, "getWidth"), h = (Integer) call(be, "getHeight"), v = (Integer) call(be, "getVolume");
                    Method ap = be.getClass().getMethod("apply", String.class, int.class, int.class, int.class, boolean.class, UUID.class);
                    ap.invoke(be, url, w, h, v, true, p.getUUID());
                    p.displayClientMessage(Component.literal(url.isEmpty() ? "§7Diffusion arrêtée" : "§aVidéo envoyée sur l'écran"), true);
                } catch (Exception e) {
                    MinePhone.LOGGER.warn("Cast vers l'écran {} impossible : {}", pos, e.toString());
                }
            }
            default -> {}
        }
    }
}
