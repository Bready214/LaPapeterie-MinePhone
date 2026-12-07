package com.minephone.server;

import com.minephone.item.PhoneItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Comptes MineChats : nom d'utilisateur unique (choisi au premier lancement), amis ajoutés par
 * nom d'utilisateur (demande → acceptation), indépendants des numéros/contacts.
 * Rangé dans PhoneData.gram (clés snapUsers, snapFriends, snapReq).
 */
public final class ServerSnap {
    public static final String USER_RULE = "[a-z0-9._]{3,16}";

    private ServerSnap() {}

    private static CompoundTag sub(PhoneData d, String k) {
        if (!d.gram.contains(k)) d.gram.put(k, new CompoundTag());
        return d.gram.getCompound(k);
    }

    private static ListTag list(PhoneData d, String k, String num) {
        CompoundTag c = sub(d, k);
        if (!c.contains(num)) c.put(num, new ListTag());
        return c.getList(num, Tag.TAG_STRING);
    }

    private static boolean has(ListTag l, String s) {
        for (Tag t : l) if (t.getAsString().equals(s)) return true;
        return false;
    }

    private static void add(ListTag l, String s) {
        if (!has(l, s)) l.add(StringTag.valueOf(s));
    }

    private static void remove(ListTag l, String s) {
        l.removeIf(t -> t.getAsString().equals(s));
    }

    public static String user(PhoneData d, String num) {
        return sub(d, "snapUsers").getString(num);
    }

    public static String byUser(PhoneData d, String user) {
        CompoundTag u = sub(d, "snapUsers");
        for (String k : u.getAllKeys()) if (u.getString(k).equalsIgnoreCase(user)) return k;
        return null;
    }

    public static boolean friends(PhoneData d, String a, String b) {
        return has(list(d, "snapFriends", a), b);
    }

    /** Une story est visible par « me » si c'est la sienne, si elle est publique, ou si l'auteur est son ami. */
    public static boolean canSee(PhoneData d, CompoundTag story, String me) {
        String f = story.getString("f");
        return f.equals(me) || story.getBoolean("pub") || friends(d, f, me);
    }

    /** Envoie à chaque joueur en ligne la story s'il a le droit de la voir. */
    public static void broadcastStory(MinecraftServer s, PhoneData d, CompoundTag st) {
        CompoundTag r = new CompoundTag();
        r.put("st", st);
        r.putString("user", user(d, st.getString("f")));
        for (ServerPlayer o : s.getPlayerList().getPlayers()) {
            String key = ServerApps.session(o, "snap");
            if (key != null && canSee(d, st, key)) ServerPhone.send(o, "story", r.copy());
        }
    }

    static String numberOf(ServerPlayer p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            String n = PhoneItem.number(inv.getItem(i));
            if (!n.isEmpty()) return n;
        }
        return null;
    }

    /** Données du compte envoyées avec la synchro. */
    public static void fill(CompoundTag r, PhoneData d, String me) {
        CompoundTag acc = new CompoundTag();
        acc.putString("me", user(d, me));
        ListTag fr = list(d, "snapFriends", me).copy();
        ListTag in = list(d, "snapReq", me).copy();
        ListTag out = new ListTag();
        CompoundTag req = sub(d, "snapReq");
        for (String k : req.getAllKeys()) if (has(req.getList(k, Tag.TAG_STRING), me)) out.add(StringTag.valueOf(k));
        acc.put("friends", fr);
        acc.put("in", in);
        acc.put("out", out);
        // Tous les noms d'utilisateur (petit serveur) : affichage + suggestions.
        acc.put("users", sub(d, "snapUsers").copy());
        r.put("snapacc", acc);
    }

    private static void refresh(MinecraftServer s, String key) {
        for (ServerPlayer o : ServerApps.online(s, key)) if (key.equals(ServerApps.session(o, "snap"))) syncSnap(o, key);
    }

    /** Un compte MineChats existe pour cette clé (adresse e-mail). */
    public static boolean exists(PhoneData d, String key) {
        return sub(d, "snapUsers").contains(key);
    }

    /** Envoie une action à tous les joueurs connectés au compte MineChats {@code key}. */
    public static void sendToKey(MinecraftServer s, String key, String action, CompoundTag t) {
        for (ServerPlayer o : s.getPlayerList().getPlayers())
            if (key.equals(ServerApps.session(o, "snap"))) ServerPhone.send(o, action, t.copy());
    }

    /** Tout MineChats pour le compte {@code key} : snaps, chats, stories visibles, amis, scores. */
    public static void syncSnap(ServerPlayer p, String key) {
        PhoneData d = PhoneData.get(p.server);
        d.pruneStories();
        CompoundTag r = new CompoundTag();
        r.putString("key", key);
        ListTag snaps = new ListTag();
        long now = System.currentTimeMillis();
        for (Tag x : d.snaps) {
            CompoundTag s = (CompoundTag) x;
            if ((s.getString("f").equals(key) || s.getString("t").equals(key) || ServerGroups.member(d, "snap", s.getString("t"), key)) && now - s.getLong("ts") < 7L * 24 * 3600 * 1000) snaps.add(s);
        }
        while (snaps.size() > 200) snaps.remove(0);
        r.put("snaps", snaps);
        ListTag stories = new ListTag();
        for (Tag x : d.stories) if (canSee(d, (CompoundTag) x, key)) stories.add(x.copy());
        r.put("stories", stories);
        SnapStreaks.fill(p.server, d, key, r);
        r.put("mem", SnapStreaks.memories(p.server, d, key));
        fill(r, d, key);
        r.put("pfp", d.gram.getCompound("snapPfp").copy());
        ServerPhone.send(p, "snap_sync", r);
        ServerGroups.sendList(p.server, "snap", key);
    }

    private static void notify(MinecraftServer s, String num, String text) {
        CompoundTag t = new CompoundTag();
        t.putString("text", text);
        sendToKey(s, num, "snap_notif", t);
    }

    public static boolean handle(ServerPlayer p, String me, String a, CompoundTag t) {
        MinecraftServer s = p.server;
        PhoneData d = PhoneData.get(s);
        switch (a) {
            // Photo de profil : une photo de la galerie (0 = retirer).
            case "snap_pfp" -> {
                if (!d.gram.contains("snapPfp")) d.gram.put("snapPfp", new CompoundTag());
                long pid = t.getLong("pid");
                if (pid <= 0) d.gram.getCompound("snapPfp").remove(me);
                else d.gram.getCompound("snapPfp").putLong(me, pid);
                d.setDirty();
                for (ServerPlayer o : s.getPlayerList().getPlayers()) {
                    String k = ServerApps.session(o, "snap");
                    if (k != null) syncSnap(o, k);
                }
                return true;
            }
            case "snap_register" -> {
                String u = t.getString("user").trim().toLowerCase();
                if (!u.matches(USER_RULE)) {
                    ServerPhone.toast(p, "Nom invalide : 3 à 16 caractères (a-z, 0-9, . _)");
                    return true;
                }
                String owner = byUser(d, u);
                if (owner != null && !owner.equals(me)) {
                    ServerPhone.toast(p, "Ce nom d'utilisateur est déjà pris");
                    return true;
                }
                sub(d, "snapUsers").putString(me, u);
                d.setDirty();
                syncSnap(p, me);
            }
            case "snap_add" -> {
                String target = byUser(d, t.getString("user").trim());
                if (target == null) {
                    ServerPhone.toast(p, "Aucun compte MineChats à ce nom");
                    return true;
                }
                if (target.equals(me) || friends(d, me, target)) return true;
                ListTag mine = list(d, "snapReq", me);
                if (has(mine, target)) {
                    // L'autre m'avait déjà demandé : on devient amis tout de suite.
                    accept(d, me, target);
                    notify(s, target, user(d, me) + " a accepté ta demande d'ami");
                } else {
                    add(list(d, "snapReq", target), me);
                    sub(d, "snapReq").put(target, list(d, "snapReq", target));
                    notify(s, target, user(d, me) + " veut t'ajouter en ami");
                    ServerPhone.toast(p, "Demande envoyée à " + user(d, target));
                }
                d.setDirty();
                refresh(s, me);
                refresh(s, target);
            }
            case "snap_accept" -> {
                String who = t.getString("num");
                if (!has(list(d, "snapReq", me), who)) return true;
                accept(d, me, who);
                notify(s, who, user(d, me) + " a accepté ta demande d'ami");
                d.setDirty();
                refresh(s, me);
                refresh(s, who);
            }
            case "snap_decline" -> {
                String who = t.getString("num");
                ListTag l = list(d, "snapReq", me);
                remove(l, who);
                sub(d, "snapReq").put(me, l);
                d.setDirty();
                refresh(s, me);
                refresh(s, who);
            }
            case "snap_remove" -> {
                String who = t.getString("num");
                ListTag a1 = list(d, "snapFriends", me), b1 = list(d, "snapFriends", who);
                remove(a1, who);
                remove(b1, me);
                sub(d, "snapFriends").put(me, a1);
                sub(d, "snapFriends").put(who, b1);
                // annule aussi une demande en cours
                ListTag r = list(d, "snapReq", who);
                remove(r, me);
                sub(d, "snapReq").put(who, r);
                d.setDirty();
                refresh(s, me);
                refresh(s, who);
            }
            // Carte Snap : position des amis connectés (sauf mode fantôme), même dimension.
            case "snap_map" -> {
                CompoundTag ghosts = sub(d, "snapGhost");
                ListTag l = new ListTag();
                for (ServerPlayer o : s.getPlayerList().getPlayers()) {
                    String k = ServerApps.session(o, "snap");
                    if (k == null || k.equals(me) || !friends(d, me, k) || ghosts.getBoolean(k)) continue;
                    if (!o.level().dimension().equals(p.level().dimension())) continue;
                    CompoundTag e = new CompoundTag();
                    e.putString("k", k);
                    e.putInt("x", o.getBlockX());
                    e.putInt("y", o.getBlockY());
                    e.putInt("z", o.getBlockZ());
                    e.putString("u", user(d, k));
                    l.add(e);
                }
                CompoundTag r = new CompoundTag();
                r.put("l", l);
                r.putBoolean("ghost", ghosts.getBoolean(me));
                ServerPhone.send(p, "snap_map", r);
            }
            case "snap_ghost" -> {
                sub(d, "snapGhost").putBoolean(me, t.getBoolean("on"));
                d.setDirty();
                ServerPhone.toast(p, t.getBoolean("on") ? "Mode fantôme activé : tes amis ne te voient plus sur la carte" : "Tes amis te voient sur la carte");
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void accept(PhoneData d, String me, String who) {
        ListTag req = list(d, "snapReq", me);
        remove(req, who);
        sub(d, "snapReq").put(me, req);
        ListTag other = list(d, "snapReq", who);
        remove(other, me);
        sub(d, "snapReq").put(who, other);
        ListTag a = list(d, "snapFriends", me), b = list(d, "snapFriends", who);
        add(a, who);
        add(b, me);
        sub(d, "snapFriends").put(me, a);
        sub(d, "snapFriends").put(who, b);
    }
}
