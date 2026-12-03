package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Les comptes d'applis (MineChats, MineGram, MineMail…) sont liés au téléphone, pas au joueur : si quelqu'un
 * prend ton téléphone, il y trouve tes comptes. On retient le téléphone utilisé par chaque joueur.
 */
public final class Devices {
    private static final Map<UUID, UUID> ACTIVE = new ConcurrentHashMap<>();

    private Devices() {}

    /** Le joueur se sert de ce téléphone (identifiant « id » des actions). */
    public static void use(ServerPlayer p, UUID phone) {
        ACTIVE.put(p.getUUID(), phone);
    }

    /** Téléphone actuellement utilisé (s'il est toujours dans l'inventaire), ou null. */
    public static UUID phone(ServerPlayer p) {
        UUID id = ACTIVE.get(p.getUUID());
        if (id == null || ServerPhone.findPhone(p, id).isEmpty()) return null;
        return id;
    }

    /** Clé des sessions : « ph:&lt;téléphone&gt; », ou l'UUID du joueur sans téléphone (ordinateur). */
    public static String key(ServerPlayer p) {
        UUID id = phone(p);
        return id == null ? p.getUUID().toString() : "ph:" + id;
    }

    /**
     * Sessions d'un appareil. Reprise des anciennes sessions (rangées par joueur) pour le téléphone de leur
     * propriétaire : on ne perd pas sa connexion en passant à cette version.
     */
    public static CompoundTag of(CompoundTag all, ServerPlayer p) {
        String k = key(p);
        CompoundTag m = all.getCompound(k);
        if (!k.startsWith("ph:")) return m;
        String mig = "migrated";
        if (!m.getBoolean(mig)) {
            var ph = ServerPhone.findPhone(p, phone(p));
            var pt = ph.getTag();
            boolean mine = pt == null || !pt.hasUUID("ownerId") || pt.getUUID("ownerId").equals(p.getUUID());
            if (mine) {
                CompoundTag old = all.getCompound(p.getUUID().toString());
                for (String app : old.getAllKeys()) if (!m.contains(app)) m.put(app, old.get(app).copy());
            }
            m.putBoolean(mig, true);
            all.put(k, m);
        }
        return m;
    }
}
