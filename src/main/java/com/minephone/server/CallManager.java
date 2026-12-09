package com.minephone.server;

import com.minephone.Ringtones;
import com.minephone.api.VirtualLines;
import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Appels vocaux : sonnerie chez l'appelé (audible autour de lui), décroché, voix relayée, journal. */
public final class CallManager {
    private static final int RING_TICKS = 30 * 20;

    private static final class Call {
        String from, to;
        UUID fromPlayer, toPlayer;
        boolean active, virtFrom, virtTo;
        /** FaceTime : vidéo (le correspondant voit l'autre joueur de face). */
        boolean ft;
        /** Demande FaceTime en attente (numéro qui l'a faite). */
        String ftAsk = "";
        int started, answered;
        final String id = "c" + (++seq);

        boolean svc() {
            return !virtFrom && !virtTo && com.minephone.compat.PhoneVoice.available();
        }
    }

    private static int seq;

    public static boolean inCallPlayer(UUID u) {
        for (Call c : CALLS) if (u.equals(c.fromPlayer) || u.equals(c.toPlayer)) return true;
        return false;
    }

    private static final List<Call> CALLS = new ArrayList<>();

    private CallManager() {}

    private static Call find(String num) {
        for (Call c : CALLS) if (c.from.equals(num) || c.to.equals(num)) return c;
        return null;
    }

    private static void state(MinecraftServer s, String num, String state, String other, int since) {
        state(s, num, state, other, since, false);
    }

    private static void state(MinecraftServer s, String num, String state, String other, int since, boolean svc) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("svc", svc);
        t.putString("state", state);
        t.putString("num", other);
        t.putInt("since", since);
        ServerPhone.sendToNumber(s, num, "call", t);
    }

    public static void start(ServerPlayer p, String me, String to) {
        start(p, me, to, false);
    }

    /** État FaceTime envoyé aux deux téléphones : actif ou non, et le joueur en face. */
    private static void ftSync(MinecraftServer s, Call c) {
        if (c.virtFrom || c.virtTo) return;
        for (int i = 0; i < 2; i++) {
            UUID peer = i == 0 ? c.toPlayer : c.fromPlayer;
            CompoundTag t = new CompoundTag();
            t.putBoolean("on", c.ft);
            if (peer != null) t.putUUID("peer", peer);
            ServerPhone.sendToNumber(s, i == 0 ? c.from : c.to, "call_ft", t);
        }
    }

    /** Pendant un appel : demande FaceTime (ok=null), réponse (ok=true/false), ou retour à l'audio (off). */
    public static void facetime(ServerPlayer p, String me, String what) {
        Call c = find(me);
        if (c == null || !c.active || c.virtFrom || c.virtTo) return;
        String other = c.from.equals(me) ? c.to : c.from;
        switch (what) {
            case "ask" -> {
                if (c.ft) return;
                c.ftAsk = me;
                ServerPhone.sendToNumber(p.server, other, "call_ft_req", new CompoundTag());
            }
            case "yes", "no" -> {
                if (c.ftAsk.isEmpty() || c.ftAsk.equals(me)) return;
                c.ftAsk = "";
                if (what.equals("yes")) {
                    c.ft = true;
                    ftSync(p.server, c);
                } else for (ServerPlayer o : ServerPhone.owners(p.server, other)) ServerPhone.toast(o, "FaceTime refusé");
            }
            case "off" -> {
                c.ft = false;
                ftSync(p.server, c);
            }
            default -> {}
        }
    }

    public static void start(ServerPlayer p, String me, String to, boolean ft) {
        MinecraftServer s = p.server;
        PhoneData data = PhoneData.get(s);
        if (to.equals(me) || !data.exists(to)) {
            ServerPhone.toast(p, "Ce numéro n'est pas attribué");
            state(s, me, "end", to, 0);
            return;
        }
        if (find(me) != null || GroupCalls.busy(p.getUUID())) return;
        if (find(to) != null) {
            ServerPhone.toast(p, "La ligne est occupée");
            state(s, me, "end", to, 0);
            data.addCall(me, to, "busy", 0);
            return;
        }
        boolean virt = VirtualLines.isVirtual(s, to) && VirtualLines.handler() != null;
        if (!virt && ServerPhone.owners(s, to).isEmpty()) {
            ServerPhone.toast(p, "Votre correspondant n'est pas joignable");
            state(s, me, "end", to, 0);
            data.addCall(me, to, "missed", 0);
            return;
        }
        Call c = new Call();
        c.from = me;
        c.to = to;
        c.fromPlayer = p.getUUID();
        c.started = s.getTickCount();
        c.virtTo = virt;
        c.ft = ft && !virt;
        CALLS.add(c);
        state(s, me, "out", to, 0);
        if (virt) VirtualLines.handler().onCall(s, to, me, p);
        else state(s, to, "in", me, 0);
        if (c.ft) ftSync(s, c);
    }

    /** Une ligne virtuelle appelle un joueur. */
    public static boolean startVirtual(MinecraftServer s, String virt, String to) {
        if (find(virt) != null || find(to) != null || ServerPhone.owners(s, to).isEmpty()) return false;
        Call c = new Call();
        c.from = virt;
        c.to = to;
        c.virtFrom = true;
        c.started = s.getTickCount();
        CALLS.add(c);
        state(s, to, "in", virt, 0);
        return true;
    }

    /** Une ligne virtuelle decroche. */
    public static void answerVirtual(MinecraftServer s, String virt) {
        for (Call c : CALLS) {
            if (c.virtTo && c.to.equals(virt) && !c.active) {
                c.active = true;
                c.answered = s.getTickCount();
                state(s, c.from, "active", c.to, c.answered);
                ServerPlayer p = s.getPlayerList().getPlayer(c.fromPlayer);
                if (p != null) VirtualLines.handler().onCallActive(s, virt, c.from, p);
                return;
            }
        }
    }

    public static boolean inCall(String num) { return find(num) != null; }

    public static void answer(ServerPlayer p, String me) {
        for (Call c : CALLS) {
            if (c.to.equals(me) && !c.active) {
                c.active = true;
                c.toPlayer = p.getUUID();
                c.answered = p.server.getTickCount();
                if (c.svc()) {
                    com.minephone.compat.PhoneVoice.join(c.id, "Appel", c.fromPlayer);
                    com.minephone.compat.PhoneVoice.join(c.id, "Appel", c.toPlayer);
                }
                if (!c.virtFrom) state(p.server, c.from, "active", c.to, c.answered, c.svc());
                // Les autres téléphones de la même ligne arrêtent de sonner.
                for (ServerPlayer o : ServerPhone.owners(p.server, me)) {
                    if (o != p) {
                        CompoundTag t = new CompoundTag();
                        t.putString("state", "end");
                        t.putString("num", c.from);
                        ServerPhone.send(o, "call", t);
                    }
                }
                CompoundTag t = new CompoundTag();
                t.putString("state", "active");
                t.putString("num", c.from);
                t.putInt("since", c.answered);
                t.putBoolean("svc", c.svc());
                ServerPhone.send(p, "call", t);
                if (c.virtFrom && VirtualLines.handler() != null) VirtualLines.handler().onCallActive(p.server, c.from, me, p);
                if (c.ft) ftSync(p.server, c);
                return;
            }
        }
    }

    public static void hangupNumber(MinecraftServer s, String num) {
        Call c = find(num);
        if (c == null) return;
        end(s, c, c.active ? "ok" : (num.equals(c.to) ? "declined" : "missed"));
    }

    private static void end(MinecraftServer s, Call c, String status) {
        CALLS.remove(c);
        com.minephone.compat.PhoneVoice.end(c.id);
        int secs = c.active ? (s.getTickCount() - c.answered) / 20 : 0;
        PhoneData.get(s).addCall(c.from, c.to, status, secs);
        state(s, c.from, "end", c.to, 0);
        state(s, c.to, "end", c.from, 0);
        if (VirtualLines.handler() != null) {
            if (c.virtFrom) VirtualLines.handler().onCallEnd(s, c.from, c.to, status);
            if (c.virtTo) VirtualLines.handler().onCallEnd(s, c.to, c.from, status);
        }
        for (String n : new String[]{c.from, c.to})
            for (ServerPlayer o : ServerPhone.owners(s, n)) ServerPhone.sync(o, n);
    }

    public static void playerLeft(UUID id, MinecraftServer s) {
        if (s == null) return;
        GroupCalls.playerLeft(id, s);
        for (Call c : new ArrayList<>(CALLS)) {
            if (id.equals(c.fromPlayer) || id.equals(c.toPlayer)) end(s, c, c.active ? "ok" : "missed");
        }
    }

    public static void voice(ServerPlayer p, byte[] data) {
        if (data.length > 2048) return;
        if (GroupCalls.voice(p, data)) return;
        for (Call c : CALLS) {
            if (!c.active) continue;
            if ((c.virtTo && p.getUUID().equals(c.fromPlayer)) || (c.virtFrom && p.getUUID().equals(c.toPlayer))) {
                if (VirtualLines.handler() != null) {
                    short[] pcm = new short[2048];
                    int n = decode(data, pcm);
                    VirtualLines.handler().onVoice(p.server, c.virtTo ? c.to : c.from, p, pcm, n);
                }
                return;
            }
            UUID other = p.getUUID().equals(c.fromPlayer) ? c.toPlayer : p.getUUID().equals(c.toPlayer) ? c.fromPlayer : null;
            if (other == null) continue;
            ServerPlayer o = p.server.getPlayerList().getPlayer(other);
            if (o != null) Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> o), new Net.VoiceDown(data));
            return;
        }
    }

    // IMA-ADPCM (meme format que VoiceClient), pour transmettre la voix aux lignes virtuelles.
    private static final int[] STEPS = {7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31, 34, 37, 41, 45,
            50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143, 157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408,
            449, 494, 544, 598, 658, 724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499,
            2749, 3024, 3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635,
            13899, 15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767};
    private static final int[] INDEX = {-1, -1, -1, -1, 2, 4, 6, 8, -1, -1, -1, -1, 2, 4, 6, 8};

    static int decode(byte[] d, short[] out) {
        if (d.length < 4) return 0;
        int pred = (short) ((d[0] & 0xFF) | (d[1] << 8)), idx = 0;
        int n = Math.min((d.length - 3) * 2, out.length);
        for (int i = 0; i < n; i++) {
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
        return n;
    }

    public static void tick(MinecraftServer s) {
        GroupCalls.tick(s);
        if (CALLS.isEmpty()) return;
        int now = s.getTickCount();
        for (Call c : new ArrayList<>(CALLS)) {
            if (c.active) {
                // Appel coupé si un des deux n'a plus son téléphone en ligne.
                if (now % 20 == 0 && ((!c.virtFrom && ServerPhone.owners(s, c.from).isEmpty()) || (!c.virtTo && ServerPhone.owners(s, c.to).isEmpty())))
                    end(s, c, "ok");
                continue;
            }
            if (now - c.started > RING_TICKS || (!c.virtTo && ServerPhone.owners(s, c.to).isEmpty())) {
                end(s, c, "missed");
                continue;
            }
            if ((now - c.started) % 2 != 0 || c.virtTo) continue;
            int step = (now - c.started) / 2;
            for (ServerPlayer o : ServerPhone.owners(s, c.to)) {
                ItemStack ph = ServerPhone.phoneOf(o, c.to);
                if (ph == null) continue;
                CompoundTag set = ph.getTag().getCompound("set");
                if (set.getBoolean("dnd") || set.getBoolean("silent")) continue;
                int vol = set.contains("ringVol") ? set.getInt("ringVol") : 80;
                int tone = set.getInt("ringtone");
                int note = Ringtones.note(tone, step);
                if (vol > 0 && note >= 0) {
                    o.level().playSound(null, o.getX(), o.getY(), o.getZ(), Ringtones.instrument(tone),
                            SoundSource.PLAYERS, vol / 100f * 1.5f, Ringtones.pitch(note));
                }
            }
        }
    }
}
