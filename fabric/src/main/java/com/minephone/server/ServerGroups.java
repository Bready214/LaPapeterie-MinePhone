package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * Groupes de discussion pour iMessage ("msg", membres = numéros), MineChats ("snap") et MineGram ("gram")
 * (membres = clés de compte). Un message de groupe a pour destinataire l'identifiant du groupe « grp:… ».
 */
public final class ServerGroups {
    public static final String PREFIX = "grp:";

    private ServerGroups() {}

    public static boolean isGroup(String to) {
        return to.startsWith(PREFIX);
    }

    private static ListTag groups(PhoneData d, String app) {
        String k = "groups_" + app;
        if (!d.gram.contains(k)) d.gram.put(k, new ListTag());
        return d.gram.getList(k, Tag.TAG_COMPOUND);
    }

    public static CompoundTag get(PhoneData d, String app, String gid) {
        for (Tag x : groups(d, app)) if (((CompoundTag) x).getString("id").equals(gid)) return (CompoundTag) x;
        return null;
    }

    public static List<String> members(CompoundTag g) {
        List<String> l = new ArrayList<>();
        if (g != null) for (Tag x : g.getList("m", Tag.TAG_STRING)) l.add(x.getAsString());
        return l;
    }

    public static boolean member(PhoneData d, String app, String gid, String who) {
        return isGroup(gid) && members(get(d, app, gid)).contains(who);
    }

    private static boolean exists(PhoneData d, String app, String who) {
        return switch (app) {
            case "msg" -> d.exists(who);
            case "snap" -> ServerSnap.exists(d, who);
            default -> ServerGram.exists(d, who);
        };
    }

    public static void sendTo(MinecraftServer s, String app, String who, String action, CompoundTag t) {
        switch (app) {
            case "msg" -> ServerPhone.sendToNumber(s, who, action, t);
            case "snap" -> ServerSnap.sendToKey(s, who, action, t);
            default -> ServerGram.sendToKey(s, who, action, t);
        }
    }

    /** Envoie à tous les membres du groupe. */
    public static void broadcast(MinecraftServer s, PhoneData d, String app, String gid, String action, CompoundTag t) {
        for (String m : members(get(d, app, gid))) sendTo(s, app, m, action, t.copy());
    }

    /** Liste des groupes de {@code who} pour l'appli. */
    public static void sendList(MinecraftServer s, String app, String who) {
        PhoneData d = PhoneData.get(s);
        ListTag l = new ListTag();
        for (Tag x : groups(d, app)) if (members((CompoundTag) x).contains(who)) l.add(x.copy());
        CompoundTag r = new CompoundTag();
        r.putString("app", app);
        r.put("l", l);
        sendTo(s, app, who, "grp", r);
    }

    private static void sendListAll(MinecraftServer s, String app, List<String> who) {
        for (String w : who) sendList(s, app, w);
    }

    /** grp_create {app, n, m:[…]} et grp_leave {app, id}. */
    public static void handle(ServerPlayer p, String me, CompoundTag t) {
        String app = t.getString("app");
        if (!app.equals("msg") && !app.equals("snap") && !app.equals("gram")) return;
        if (me == null || me.isEmpty()) return;
        PhoneData d = PhoneData.get(p.server);
        switch (t.getString("a")) {
            case "grp_create" -> {
                String name = t.getString("n").trim();
                if (name.length() > 30) name = name.substring(0, 30);
                ListTag m = new ListTag();
                m.add(StringTag.valueOf(me));
                for (Tag x : t.getList("m", Tag.TAG_STRING)) {
                    String w = app.equals("msg") ? x.getAsString().replaceAll("\\D", "") : x.getAsString();
                    if (!w.equals(me) && exists(d, app, w) && !m.contains(StringTag.valueOf(w))) m.add(StringTag.valueOf(w));
                    if (m.size() >= 16) break;
                }
                if (m.size() < 2) return;
                if (name.isEmpty()) name = "Groupe";
                CompoundTag g = new CompoundTag();
                g.putString("id", PREFIX + d.id());
                g.putString("n", name);
                g.putString("o", me);
                g.put("m", m);
                groups(d, app).add(g);
                d.setDirty();
                sendListAll(p.server, app, members(g));
                CompoundTag r = new CompoundTag();
                r.putString("app", app);
                r.putString("id", g.getString("id"));
                sendTo(p.server, app, me, "grp_open", r);
            }
            case "grp_leave" -> {
                CompoundTag g = get(d, app, t.getString("id"));
                if (g == null) return;
                List<String> before = members(g);
                ListTag m = g.getList("m", Tag.TAG_STRING);
                m.removeIf(x -> x.getAsString().equals(me));
                if (m.isEmpty()) groups(d, app).remove(g);
                else if (g.getString("o").equals(me)) g.putString("o", m.getString(0));
                d.setDirty();
                sendListAll(p.server, app, before);
            }
            case "grp_call" -> GroupCalls.start(p, app, t.getString("id"), me);
            // Renommer : n'importe quel membre.
            case "grp_rename" -> {
                CompoundTag g = get(d, app, t.getString("id"));
                if (g == null || !members(g).contains(me)) return;
                String name = t.getString("n").trim();
                if (name.length() > 30) name = name.substring(0, 30);
                if (name.isEmpty()) return;
                g.putString("n", name);
                d.setDirty();
                sendListAll(p.server, app, members(g));
            }
            // Photo du groupe : n'importe quel membre (une photo de sa galerie, 0 = retirer).
            case "grp_pic" -> {
                CompoundTag g = get(d, app, t.getString("id"));
                if (g == null || !members(g).contains(me)) return;
                long pid = t.getLong("pid");
                if (pid > 0) g.putLong("pic", pid);
                else g.remove("pic");
                d.setDirty();
                sendListAll(p.server, app, members(g));
            }
            // Ajouter : n'importe quel membre (16 membres maximum).
            case "grp_add" -> {
                CompoundTag g = get(d, app, t.getString("id"));
                if (g == null || !members(g).contains(me)) return;
                ListTag m = g.getList("m", Tag.TAG_STRING);
                for (Tag x : t.getList("m", Tag.TAG_STRING)) {
                    if (m.size() >= 16) break;
                    String w = app.equals("msg") ? x.getAsString().replaceAll("\\D", "") : x.getAsString();
                    if (exists(d, app, w) && !m.contains(StringTag.valueOf(w))) m.add(StringTag.valueOf(w));
                }
                g.put("m", m);
                d.setDirty();
                sendListAll(p.server, app, members(g));
            }
            // Retirer : n'importe quel membre.
            case "grp_kick" -> {
                CompoundTag g = get(d, app, t.getString("id"));
                String who = t.getString("who");
                if (g == null || !members(g).contains(me) || who.equals(me)) return;
                ServerPhone.toast(p, "Retiré du groupe");
                List<String> before = members(g);
                g.getList("m", Tag.TAG_STRING).removeIf(x -> x.getAsString().equals(who));
                d.setDirty();
                sendListAll(p.server, app, before);
            }
            default -> {}
        }
    }
}
