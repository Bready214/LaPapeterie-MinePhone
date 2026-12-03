package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** AirPods visibles par tous : un joueur les porte quand son téléphone joue du son sans enceinte. */
public final class ServerAirPods {
    private static final Set<UUID> ON = ConcurrentHashMap.newKeySet();

    private ServerAirPods() {}

    public static void set(ServerPlayer p, boolean on) {
        if (on ? !ON.add(p.getUUID()) : !ON.remove(p.getUUID())) return;
        CompoundTag t = new CompoundTag();
        t.putUUID("p", p.getUUID());
        t.putBoolean("on", on);
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) ServerPhone.send(o, "airpods", t.copy());
    }

    public static void sendAll(ServerPlayer to) {
        ListTag l = new ListTag();
        for (UUID u : ON) l.add(StringTag.valueOf(u.toString()));
        CompoundTag t = new CompoundTag();
        t.put("all", l);
        ServerPhone.send(to, "airpods", t);
    }

    public static void left(ServerPlayer p) {
        set(p, false);
    }

    static void unused(MinecraftServer s) {}
}
