package com.minephone.server;

import com.minephone.api.BluetoothDevices;
import com.minephone.block.SpeakerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enceintes Bluetooth : un téléphone à moins de {@link #RANGE} blocs se connecte à une enceinte allumée et
 * y diffuse sa musique. Tous les joueurs proches l'entendent (chaque client rejoue la même page, synchronisée).
 */
public final class ServerSpeaker {
    public static final int RANGE = 50;
    /** Enceintes allumées. */
    public static final Set<GlobalPos> SPEAKERS = ConcurrentHashMap.newKeySet();
    private static final Map<GlobalPos, Session> SESSIONS = new ConcurrentHashMap<>();
    /** Appareils fournis par d'autres mods (autoradio...) : id → session. Ils peuvent se déplacer. */
    private static final Map<String, Ext> EXT = new ConcurrentHashMap<>();
    private static boolean loaded;
    private static int ticks;

    private static final class Session {
        UUID owner;
        String ownerName = "", url = "";
        double pos;
        boolean paused = true;
        /** Volume réglé sur le téléphone du propriétaire : il s'applique à tous les auditeurs. */
        float vol = 1f;
        long at = System.currentTimeMillis();

        double now() {
            return paused ? pos : pos + (System.currentTimeMillis() - at) / 1000.0;
        }
    }

    private static final class Ext {
        final Session ss = new Session();
        BluetoothDevices.Provider provider;
        CompoundTag where;
    }

    private ServerSpeaker() {}

    // ------------------------------------------------------------ persistance

    private static void load(MinecraftServer s) {
        if (loaded) return;
        loaded = true;
        for (Tag x : PhoneData.get(s).gram.getList("speakers", Tag.TAG_STRING)) {
            String[] p = x.getAsString().split("\\|");
            if (p.length != 4) continue;
            try {
                SPEAKERS.add(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(p[0])),
                        new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]))));
            } catch (Exception ignored) {}
        }
    }

    private static void save(MinecraftServer s) {
        ListTag l = new ListTag();
        for (GlobalPos g : SPEAKERS)
            l.add(StringTag.valueOf(g.dimension().location() + "|" + g.pos().getX() + "|" + g.pos().getY() + "|" + g.pos().getZ()));
        PhoneData d = PhoneData.get(s);
        d.gram.put("speakers", l);
        d.setDirty();
    }

    public static void on(MinecraftServer s, GlobalPos gp) {
        load(s);
        SPEAKERS.add(gp);
        save(s);
    }

    /** Enceinte éteinte ou cassée : la diffusion s'arrête. */
    public static void off(MinecraftServer s, GlobalPos gp) {
        load(s);
        SPEAKERS.remove(gp);
        save(s);
        Session ss = SESSIONS.remove(gp);
        stopFor(s, gp);
        if (ss != null) {
            ServerPlayer o = s.getPlayerList().getPlayer(ss.owner);
            if (o != null) state(o, null);
        }
    }

    private static boolean valid(MinecraftServer s, GlobalPos gp) {
        ServerLevel lv = s.getLevel(gp.dimension());
        if (lv == null || !lv.isLoaded(gp.pos())) return SPEAKERS.contains(gp);
        var st = lv.getBlockState(gp.pos());
        return st.getBlock() instanceof SpeakerBlock && st.getValue(SpeakerBlock.ON);
    }

    // ------------------------------------------------------------ réseau

    private static CompoundTag posTag(GlobalPos gp) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", gp.dimension().location().toString());
        t.putInt("x", gp.pos().getX());
        t.putInt("y", gp.pos().getY());
        t.putInt("z", gp.pos().getZ());
        return t;
    }

    private static GlobalPos read(ServerPlayer p, CompoundTag t) {
        return GlobalPos.of(p.level().dimension(), new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z")));
    }

    private static double dist(ServerPlayer p, GlobalPos gp) {
        if (!p.level().dimension().equals(gp.dimension())) return Double.MAX_VALUE;
        return Math.sqrt(p.distanceToSqr(gp.pos().getX() + 0.5, gp.pos().getY() + 0.5, gp.pos().getZ() + 0.5));
    }

    private static void state(ServerPlayer p, GlobalPos gp) {
        CompoundTag t = gp == null ? new CompoundTag() : posTag(gp);
        t.putBoolean("on", gp != null);
        ServerPhone.send(p, "bt_state", t);
    }

    private static CompoundTag playTag(GlobalPos gp, Session ss) {
        CompoundTag t = posTag(gp);
        t.putString("url", ss.url);
        t.putDouble("pos", ss.now());
        t.putBoolean("paused", ss.paused);
        t.putFloat("vol", ss.vol);
        t.putString("owner", ss.ownerName);
        t.putString("ownerId", ss.owner.toString());
        return t;
    }

    private static void broadcast(MinecraftServer s, GlobalPos gp, Session ss) {
        CompoundTag t = playTag(gp, ss);
        for (ServerPlayer o : s.getPlayerList().getPlayers()) if (o.level().dimension().equals(gp.dimension())) ServerPhone.send(o, "bt_play", t.copy());
    }

    private static void stopFor(MinecraftServer s, GlobalPos gp) {
        CompoundTag t = posTag(gp);
        for (ServerPlayer o : s.getPlayerList().getPlayers()) ServerPhone.send(o, "bt_stop", t.copy());
    }

    private static GlobalPos sessionOf(UUID id) {
        for (var e : SESSIONS.entrySet()) if (e.getValue().owner.equals(id)) return e.getKey();
        return null;
    }

    private static String extOf(UUID id) {
        for (var e : EXT.entrySet()) if (e.getValue().ss.owner.equals(id)) return e.getKey();
        return null;
    }

    private static double dist(ServerPlayer p, CompoundTag w) {
        if (!p.level().dimension().location().toString().equals(w.getString("dim"))) return Double.MAX_VALUE;
        return Math.sqrt(p.distanceToSqr(w.getInt("x") + 0.5, w.getInt("y") + 0.5, w.getInt("z") + 0.5));
    }

    /** Étiquette d'un appareil externe : sa position actuelle, sa portée et son volume. */
    private static CompoundTag extTag(String id, Ext x) {
        CompoundTag t = x.where.copy();
        t.putString("id", id);
        return t;
    }

    private static void disconnectExt(MinecraftServer s, String id) {
        Ext x = EXT.remove(id);
        if (x == null) return;
        CompoundTag t = extTag(id, x);
        for (ServerPlayer o : s.getPlayerList().getPlayers()) ServerPhone.send(o, "bt_stop", t.copy());
        ServerPlayer o = s.getPlayerList().getPlayer(x.ss.owner);
        if (o != null) state(o, null);
        try {
            x.provider.link().accept(id, false);
        } catch (RuntimeException ignored) {}
    }

    private static void disconnect(MinecraftServer s, UUID id) {
        String ext = extOf(id);
        if (ext != null) disconnectExt(s, ext);
        GlobalPos gp = sessionOf(id);
        if (gp == null) return;
        SESSIONS.remove(gp);
        stopFor(s, gp);
        ServerPlayer o = s.getPlayerList().getPlayer(id);
        if (o != null) state(o, null);
    }

    /** bt_scan, bt_connect, bt_disconnect, bt_media. */
    private static MinecraftServer server;
    private static boolean phoneReg;

    /**
     * Haut-parleur du téléphone : sans AirPods, la musique du joueur sort de son téléphone et les joueurs
     * proches l'entendent. C'est un appareil Bluetooth « phone:<uuid> » qui suit le joueur (jamais listé).
     */
    private static void regPhone(MinecraftServer s) {
        server = s;
        if (phoneReg) return;
        phoneReg = true;
        BluetoothDevices.register((pl, r) -> java.util.List.of(), id -> {
            if (!id.startsWith("phone:") || server == null) return null;
            ServerPlayer o;
            try {
                o = server.getPlayerList().getPlayer(java.util.UUID.fromString(id.substring(6)));
            } catch (IllegalArgumentException e) {
                return null;
            }
            if (o == null) return null;
            CompoundTag w = new CompoundTag();
            w.putString("id", id);
            w.putString("name", "Haut-parleur du téléphone");
            w.putString("dim", o.level().dimension().location().toString());
            w.putInt("x", o.getBlockX());
            w.putInt("y", o.getBlockY() + 1);
            w.putInt("z", o.getBlockZ());
            w.putDouble("hear", 14);
            w.putFloat("gain", 0.75f);
            return w;
        }, (id, on) -> {});
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        MinecraftServer s = p.server;
        regPhone(s);
        load(s);
        switch (t.getString("a")) {
            case "bt_scan" -> {
                ListTag l = new ListTag();
                for (GlobalPos gp : SPEAKERS.toArray(new GlobalPos[0])) {
                    double d = dist(p, gp);
                    if (d > RANGE) continue;
                    if (!valid(s, gp)) {
                        SPEAKERS.remove(gp);
                        continue;
                    }
                    CompoundTag e = posTag(gp);
                    e.putInt("d", (int) d);
                    Session ss = SESSIONS.get(gp);
                    if (ss != null && !ss.owner.equals(p.getUUID())) e.putString("busy", ss.ownerName);
                    l.add(e);
                }
                for (BluetoothDevices.Provider pr : BluetoothDevices.PROVIDERS) {
                    try {
                        for (CompoundTag e : pr.scan().apply(p, RANGE)) {
                            double d = dist(p, e);
                            if (d > RANGE) continue;
                            e.putInt("d", (int) d);
                            Ext x = EXT.get(e.getString("id"));
                            if (x != null && !x.ss.owner.equals(p.getUUID())) e.putString("busy", x.ss.ownerName);
                            l.add(e);
                        }
                    } catch (RuntimeException ignored) {}
                }
                CompoundTag r = new CompoundTag();
                r.put("l", l);
                ServerPhone.send(p, "bt_list", r);
            }
            case "bt_connect" -> {
                if (t.contains("id")) {
                    connectExt(p, t.getString("id"));
                    return;
                }
                GlobalPos gp = read(p, t);
                if (!SPEAKERS.contains(gp) || !valid(s, gp) || dist(p, gp) > RANGE) {
                    ServerPhone.toast(p, "Enceinte hors de portée");
                    return;
                }
                Session cur = SESSIONS.get(gp);
                if (cur != null && !cur.owner.equals(p.getUUID())) {
                    ServerPhone.toast(p, "Enceinte déjà utilisée par " + cur.ownerName);
                    return;
                }
                disconnect(s, p.getUUID());
                Session ss = new Session();
                ss.owner = p.getUUID();
                ss.ownerName = p.getGameProfile().getName();
                SESSIONS.put(gp, ss);
                state(p, gp);
            }
            case "bt_disconnect" -> disconnect(s, p.getUUID());
            case "bt_media" -> {
                String url = t.getString("url");
                if (url.length() > 600) return;
                String ext = extOf(p.getUUID());
                if (ext != null) {
                    Ext x = EXT.get(ext);
                    x.ss.url = url;
                    x.ss.pos = t.getDouble("pos");
                    x.ss.paused = t.getBoolean("paused") || url.isEmpty();
                    x.ss.at = System.currentTimeMillis();
                    x.ss.vol = Math.max(0, Math.min(1, t.getFloat("vol")));
                    broadcastExt(s, ext, x);
                    return;
                }
                GlobalPos gp = sessionOf(p.getUUID());
                if (gp == null) return;
                Session ss = SESSIONS.get(gp);
                ss.url = url;
                ss.pos = t.getDouble("pos");
                ss.paused = t.getBoolean("paused") || url.isEmpty();
                ss.at = System.currentTimeMillis();
                ss.vol = Math.max(0, Math.min(1, t.getFloat("vol")));
                broadcast(s, gp, ss);
            }
            default -> {}
        }
    }

    /** Toutes les 2 s : portée du propriétaire, et resynchronisation des auditeurs (arrivées, changements de monde). */
    public static void tick(MinecraftServer s) {
        if (++ticks % 10 == 0 && !EXT.isEmpty()) tickExt(s);
        if (ticks % 40 != 0) return;
        load(s);
        for (var e : SESSIONS.entrySet().toArray(new Map.Entry[0])) {
            @SuppressWarnings("unchecked") var en = (Map.Entry<GlobalPos, Session>) e;
            ServerPlayer o = s.getPlayerList().getPlayer(en.getValue().owner);
            if (o == null || dist(o, en.getKey()) > RANGE + 4) {
                if (o != null) ServerPhone.toast(o, "Bluetooth : enceinte hors de portée, déconnecté");
                disconnect(s, en.getValue().owner);
                continue;
            }
            if (ticks % 100 == 0 && !en.getValue().url.isEmpty()) broadcast(s, en.getKey(), en.getValue());
        }
    }

    // ------------------------------------------------------------ appareils externes

    private static void connectExt(ServerPlayer p, String id) {
        MinecraftServer s = p.server;
        if (id.startsWith("phone:") && !id.equals("phone:" + p.getUUID())) return; // seulement son propre téléphone
        BluetoothDevices.Provider pr = BluetoothDevices.owner(id);
        CompoundTag w = pr == null ? null : pr.locate().apply(id);
        if (w == null || dist(p, w) > RANGE) {
            ServerPhone.toast(p, "Appareil hors de portée");
            return;
        }
        Ext cur = EXT.get(id);
        if (cur != null && !cur.ss.owner.equals(p.getUUID())) {
            ServerPhone.toast(p, "Appareil déjà utilisé par " + cur.ss.ownerName);
            return;
        }
        disconnect(s, p.getUUID());
        Ext x = new Ext();
        x.provider = pr;
        x.where = w;
        x.ss.owner = p.getUUID();
        x.ss.ownerName = p.getGameProfile().getName();
        EXT.put(id, x);
        try {
            pr.link().accept(id, true);
        } catch (RuntimeException ignored) {}
        CompoundTag st = extTag(id, x);
        st.putBoolean("on", true);
        ServerPhone.send(p, "bt_state", st);
    }

    private static void broadcastExt(MinecraftServer s, String id, Ext x) {
        CompoundTag t = extTag(id, x);
        t.putString("url", x.ss.url);
        t.putDouble("pos", x.ss.now());
        t.putBoolean("paused", x.ss.paused);
        t.putFloat("vol", x.ss.vol);
        t.putString("owner", x.ss.ownerName);
        t.putString("ownerId", x.ss.owner.toString());
        String dim = t.getString("dim");
        for (ServerPlayer o : s.getPlayerList().getPlayers())
            if (o.level().dimension().location().toString().equals(dim)) ServerPhone.send(o, "bt_play", t.copy());
    }

    /** Toutes les 1/2 s : les appareils externes bougent (véhicules) : position suivie, portée vérifiée. */
    private static void tickExt(MinecraftServer s) {
        for (String id : EXT.keySet().toArray(new String[0])) {
            Ext x = EXT.get(id);
            if (x == null) continue;
            CompoundTag w;
            try {
                w = x.provider.locate().apply(id);
            } catch (RuntimeException e) {
                w = null;
            }
            ServerPlayer o = s.getPlayerList().getPlayer(x.ss.owner);
            if (w == null || o == null || dist(o, w) > RANGE + 4) {
                if (o != null) ServerPhone.toast(o, w == null ? "Bluetooth : appareil déconnecté" : "Bluetooth : appareil hors de portée, déconnecté");
                disconnectExt(s, id);
                continue;
            }
            x.where = w;
            if (!x.ss.url.isEmpty()) broadcastExt(s, id, x);
        }
    }
}
