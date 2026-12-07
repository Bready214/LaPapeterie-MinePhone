package com.minephone.client;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** MineBusiness : entreprises du joueur, demandes, et demandes à valider (admin / mairie), reçues du serveur. */
public final class ClientBiz {
    public static final List<CompoundTag> mine = new ArrayList<>(), reqs = new ArrayList<>(), pending = new ArrayList<>();
    public static boolean loaded, mod, eco;

    private ClientBiz() {}

    public static void request() {
        send("biz_sync", new CompoundTag());
    }

    public static void send(String a, CompoundTag t) {
        t.putString("a", a);
        Net.toServer(t);
    }

    static void update(CompoundTag t) {
        mod = t.getBoolean("mod");
        eco = t.getBoolean("eco");
        fill(mine, t, "mine");
        fill(reqs, t, "reqs");
        fill(pending, t, "pending");
        loaded = true;
    }

    private static void fill(List<CompoundTag> l, CompoundTag t, String k) {
        l.clear();
        for (Tag x : t.getList(k, Tag.TAG_COMPOUND)) l.add((CompoundTag) x);
        l.sort((a, b) -> Long.compare(b.getLong("ts"), a.getLong("ts")));
    }

    static void message(String text) {
        Banners.push("minebusiness", "MineBusiness", text);
    }

    public static CompoundTag find(String id) {
        for (CompoundTag b : mine) if (b.getString("id").equals(id)) return b;
        return null;
    }
}
