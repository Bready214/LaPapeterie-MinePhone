package com.minephone.server;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Adresses du GPS (rues, lieux…) créées depuis l'appli « Gestion GPS » de l'ordinateur : nom + coordonnées,
 * partagées avec le GPS de tous les joueurs. Rangées dans PhoneData.eco (clé gpsPlaces).
 */
public final class ServerGps {
    private ServerGps() {}

    static ListTag places(PhoneData d) {
        if (!d.eco.contains("gpsPlaces")) d.eco.put("gpsPlaces", new ListTag());
        return d.eco.getList("gpsPlaces", Tag.TAG_COMPOUND);
    }

    public static void send(ServerPlayer p) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_places");
        t.put("places", places(PhoneData.get(p.server)).copy());
        t.putBoolean("admin", p.hasPermissions(2));
        Net.toPlayer(p, t);
        ServerRoads.send(p);
    }

    static void broadcast(MinecraftServer s) {
        for (ServerPlayer o : s.getPlayerList().getPlayers()) send(o);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        if (a.equals("gps_sync")) {
            send(p);
            return;
        }
        if (!p.hasPermissions(2)) {
            p.displayClientMessage(Component.literal("§cGestion du GPS réservée aux administrateurs"), true);
            return;
        }
        if (a.startsWith("gps_road_")) {
            ServerRoads.handle(p, t);
            return;
        }
        PhoneData d = PhoneData.get(p.server);
        ListTag l = places(d);
        switch (a) {
            case "gps_save" -> {
                String name = t.getString("name").trim();
                if (name.isEmpty()) return;
                CompoundTag pl = new CompoundTag();
                pl.putLong("id", t.getLong("id") > 0 ? t.getLong("id") : d.id());
                pl.putString("name", name.length() > 48 ? name.substring(0, 48) : name);
                String cat = t.getString("cat").trim();
                pl.putString("cat", cat.length() > 24 ? cat.substring(0, 24) : cat);
                pl.putInt("x", t.getInt("x"));
                pl.putInt("y", t.getInt("y"));
                pl.putInt("z", t.getInt("z"));
                pl.putString("dim", p.level().dimension().location().toString());
                if (t.getLong("way") != 0) {
                    pl.putLong("way", t.getLong("way"));
                    pl.putInt("num", Math.max(0, t.getInt("num")));
                    String bis = t.getString("bis").trim(), lab = t.getString("label").trim();
                    pl.putString("bis", bis.length() > 12 ? bis.substring(0, 12) : bis);
                    pl.putString("label", lab.length() > 40 ? lab.substring(0, 40) : lab);
                }
                long id = pl.getLong("id");
                l.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
                l.add(pl);
            }
            case "gps_del" -> {
                long id = t.getLong("id");
                l.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
            }
            default -> {
                return;
            }
        }
        d.setDirty();
        broadcast(p.server);
    }
}
