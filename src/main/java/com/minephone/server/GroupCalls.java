package com.minephone.server;

import com.minephone.compat.PhoneVoice;
import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

/**
 * Appels de groupe (iMessage, MineChats, MineGram) : tous les membres en ligne sont appelés, chacun décroche
 * quand il veut, l'appel dure tant qu'au moins deux personnes y sont. Voix par Simple Voice Chat si présent,
 * sinon par le relais audio de MinePhone.
 */
public final class GroupCalls {
    private static final int RING_TICKS = 30 * 20;

    private static final class GCall {
        String id, gid, label;
        final Set<UUID> invited = new LinkedHashSet<>(), joined = new LinkedHashSet<>();
        int started;
    }

    private static final List<GCall> CALLS = new ArrayList<>();
    private static int seq;

    private GroupCalls() {}

    private static GCall of(UUID u) {
        for (GCall c : CALLS) if (c.joined.contains(u) || c.invited.contains(u)) return c;
        return null;
    }

    public static boolean busy(UUID u) {
        return of(u) != null;
    }

    private static void state(ServerPlayer p, GCall c, String st) {
        CompoundTag t = new CompoundTag();
        t.putString("state", st);
        t.putString("num", c.gid);
        t.putString("label", c.label);
        t.putInt("since", c.started);
        t.putInt("people", c.joined.size());
        t.putBoolean("svc", PhoneVoice.available());
        ServerPhone.send(p, "call", t);
    }

    /** Joueurs en ligne derrière une clé de membre. */
    private static List<ServerPlayer> players(MinecraftServer s, String app, String key) {
        if (app.equals("msg")) return ServerPhone.owners(s, key);
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer o : s.getPlayerList().getPlayers()) if (key.equals(ServerApps.session(o, app))) out.add(o);
        return out;
    }

    public static void start(ServerPlayer p, String app, String gid, String me) {
        MinecraftServer s = p.server;
        PhoneData d = PhoneData.get(s);
        CompoundTag g = ServerGroups.get(d, app, gid);
        if (g == null || !ServerGroups.members(g).contains(me)) return;
        if (busy(p.getUUID())) return;
        // Appel de groupe déjà en cours : on le rejoint.
        for (GCall c : CALLS) {
            if (c.gid.equals(gid)) {
                c.invited.remove(p.getUUID());
                join(s, c, p);
                return;
            }
        }
        GCall c = new GCall();
        c.id = "g" + (++seq);
        c.gid = gid;
        c.label = g.getString("n");
        c.started = s.getTickCount();
        for (String m : ServerGroups.members(g)) {
            if (m.equals(me)) continue;
            for (ServerPlayer o : players(s, app, m)) {
                if (o == p || busy(o.getUUID()) || CallManager.inCallPlayer(o.getUUID())) continue;
                c.invited.add(o.getUUID());
            }
        }
        if (c.invited.isEmpty()) {
            ServerPhone.toast(p, "Aucun membre du groupe n'est joignable");
            return;
        }
        CALLS.add(c);
        join(s, c, p);
        for (UUID u : c.invited) {
            ServerPlayer o = s.getPlayerList().getPlayer(u);
            if (o != null) state(o, c, "in");
        }
    }

    private static void join(MinecraftServer s, GCall c, ServerPlayer p) {
        c.joined.add(p.getUUID());
        PhoneVoice.join(c.id, c.label, p.getUUID());
        for (UUID u : c.joined) {
            ServerPlayer o = s.getPlayerList().getPlayer(u);
            if (o != null) state(o, c, "active");
        }
    }

    /** Décroché : true si le joueur avait un appel de groupe entrant. */
    public static boolean answer(ServerPlayer p) {
        GCall c = of(p.getUUID());
        if (c == null || !c.invited.remove(p.getUUID())) return false;
        join(p.server, c, p);
        return true;
    }

    /** Raccroché ou refusé : true si le joueur était dans un appel de groupe. */
    public static boolean hangup(ServerPlayer p) {
        GCall c = of(p.getUUID());
        if (c == null) return false;
        leave(p.server, c, p.getUUID());
        return true;
    }

    private static void leave(MinecraftServer s, GCall c, UUID u) {
        c.invited.remove(u);
        boolean was = c.joined.remove(u);
        if (was) PhoneVoice.leave(u);
        ServerPlayer p = s.getPlayerList().getPlayer(u);
        if (p != null) state(p, c, "end");
        check(s, c);
    }

    private static void check(MinecraftServer s, GCall c) {
        boolean ringing = !c.invited.isEmpty() && s.getTickCount() - c.started < RING_TICKS;
        if (c.joined.size() >= 2 || (ringing && !c.joined.isEmpty())) {
            for (UUID u : c.joined) {
                ServerPlayer o = s.getPlayerList().getPlayer(u);
                if (o != null) state(o, c, "active");
            }
            return;
        }
        CALLS.remove(c);
        PhoneVoice.end(c.id);
        for (UUID u : concat(c)) {
            ServerPlayer o = s.getPlayerList().getPlayer(u);
            if (o != null) state(o, c, "end");
        }
    }

    private static List<UUID> concat(GCall c) {
        List<UUID> l = new ArrayList<>(c.joined);
        l.addAll(c.invited);
        return l;
    }

    public static void playerLeft(UUID u, MinecraftServer s) {
        GCall c = of(u);
        if (c != null && s != null) leave(s, c, u);
    }

    /** Voix sans Voice Chat : relayée aux autres participants. */
    public static boolean voice(ServerPlayer p, byte[] data) {
        GCall c = of(p.getUUID());
        if (c == null || !c.joined.contains(p.getUUID())) return false;
        for (UUID u : c.joined) {
            if (u.equals(p.getUUID())) continue;
            ServerPlayer o = p.server.getPlayerList().getPlayer(u);
            if (o != null) Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> o), new Net.VoiceDown(data));
        }
        return true;
    }

    public static void tick(MinecraftServer s) {
        if (CALLS.isEmpty()) return;
        int now = s.getTickCount();
        for (GCall c : new ArrayList<>(CALLS)) {
            if (now - c.started >= RING_TICKS && !c.invited.isEmpty()) {
                for (UUID u : new ArrayList<>(c.invited)) {
                    c.invited.remove(u);
                    ServerPlayer o = s.getPlayerList().getPlayer(u);
                    if (o != null) state(o, c, "end");
                }
                check(s, c);
                continue;
            }
            // Sonnerie simple chez les appelés
            if ((now - c.started) % 30 == 0)
                for (UUID u : c.invited) {
                    ServerPlayer o = s.getPlayerList().getPlayer(u);
                    if (o != null) o.level().playSound(null, o.getX(), o.getY(), o.getZ(), SoundEvents.NOTE_BLOCK_CHIME.get(), SoundSource.PLAYERS, 0.8f, 1.2f);
                }
        }
    }
}
