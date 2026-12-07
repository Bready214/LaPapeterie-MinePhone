package com.minephone.server;

import com.minephone.item.PhoneItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Écran du téléphone tenu en main (petite image JPEG) relayé aux joueurs proches. */
public final class ServerHeldScreen {
    private static final int MAX_BYTES = 30_000, MIN_DELAY_MS = 500;
    private static final double RANGE = 64;
    // shortcut: une entrée par joueur jamais retirée, négligeable ; à nettoyer à la déconnexion si le serveur a des milliers de joueurs
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    private ServerHeldScreen() {}

    public static void relay(ServerPlayer p, byte[] img) {
        long now = System.currentTimeMillis();
        if (img.length == 0 || img.length > MAX_BYTES || now - LAST.getOrDefault(p.getUUID(), 0L) < MIN_DELAY_MS) return;
        if (!(p.getMainHandItem().getItem() instanceof PhoneItem) && !(p.getOffhandItem().getItem() instanceof PhoneItem)) return;
        LAST.put(p.getUUID(), now);
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o == p || o.distanceToSqr(p) > RANGE * RANGE) continue;
            CompoundTag t = new CompoundTag();
            t.putUUID("p", p.getUUID());
            t.putByteArray("img", img);
            ServerPhone.send(o, "held_screen", t);
        }
    }
}
