package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** MineGram : publications photo, j'aime, commentaires, abonnements, activité. Comptes = numéros de SIM. */
public final class ServerGram {
    private static final int MAX_POSTS = 800;

    private ServerGram() {}

    private static ListTag posts(PhoneData d) {
        if (!d.gram.contains("posts")) d.gram.put("posts", new ListTag());
        return d.gram.getList("posts", Tag.TAG_COMPOUND);
    }

    private static CompoundTag sub(PhoneData d, String key) {
        if (!d.gram.contains(key)) d.gram.put(key, new CompoundTag());
        return d.gram.getCompound(key);
    }

    private static ListTag following(PhoneData d, String num) {
        CompoundTag f = sub(d, "follows");
        if (!f.contains(num)) f.put(num, new ListTag());
        return f.getList(num, Tag.TAG_STRING);
    }

    private static boolean contains(ListTag l, String s) {
        for (Tag t : l) if (t.getAsString().equals(s)) return true;
        return false;
    }

    private static void remove(ListTag l, String s) {
        l.removeIf(t -> t.getAsString().equals(s));
    }

    private static CompoundTag post(PhoneData d, long id) {
        for (Tag t : posts(d)) if (((CompoundTag) t).getLong("id") == id) return (CompoundTag) t;
        return null;
    }

    private static void activity(ServerPlayer p, PhoneData d, String me, String to, String type, String text, long post) {
        activity(p.server, display(d, me, p), d, me, to, type, text, post);
    }

    private static void activity(MinecraftServer srv, String who, PhoneData d, String me, String to, String type, String text, long post) {
        if (to.equals(me)) return;
        CompoundTag act = sub(d, "activity");
        if (!act.contains(to)) act.put(to, new ListTag());
        ListTag l = act.getList(to, Tag.TAG_COMPOUND);
        CompoundTag a = new CompoundTag();
        a.putString("ty", type);
        a.putString("name", who);
        a.putString("f", me); // compte qui a agi (photo de profil, bouton suivre / message)
        a.putString("tx", text);
        a.putLong("post", post);
        a.putLong("ts", System.currentTimeMillis());
        l.add(a);
        while (l.size() > 60) l.remove(0);
        String msg = switch (type) {
            case "like" -> who + " a aimé ta publication";
            case "comment" -> who + " a commenté : " + text;
            case "comlike" -> who + " a aimé ton commentaire : " + text;
            case "reply" -> who + " a répondu à ton commentaire : " + text;
            case "tag" -> who + " t'a identifié(e) : " + text;
            default -> who + " s'est abonné(e) à toi";
        };
        CompoundTag n = new CompoundTag();
        n.putString("text", msg);
        sendToKey(srv, to, "gram_notif", n);
    }

    /** Envoie à tous les joueurs connectés au compte MineGram {@code key}. */
    static void sendToKey(MinecraftServer s, String key, String action, CompoundTag t) {
        for (ServerPlayer o : s.getPlayerList().getPlayers())
            if (key.equals(ServerApps.session(o, "gram"))) ServerPhone.send(o, action, t.copy());
    }

    /** Compte MineGram existant (joueur inscrit ou compte virtuel d'un autre mod). */
    static boolean exists(PhoneData d, String key) {
        return sub(d, "gramUsers").contains(key) || sub(d, "names").contains(key) || d.exists(key);
    }

    private static ListTag dms(PhoneData d) {
        if (!d.gram.contains("dms")) d.gram.put("dms", new ListTag());
        return d.gram.getList("dms", Tag.TAG_COMPOUND);
    }

    /** Une publication a changé : tous les joueurs en ligne la reçoivent. */
    private static void broadcast(ServerPlayer p, CompoundTag post, boolean deleted) { broadcast(p.server, post, deleted); }

    private static void broadcast(MinecraftServer srv, CompoundTag post, boolean deleted) {
        CompoundTag t = new CompoundTag();
        t.put("post", post.copy());
        t.putBoolean("del", deleted);
        for (ServerPlayer o : srv.getPlayerList().getPlayers()) ServerPhone.send(o, "gram_post", t.copy());
    }

    // ------------------------------------------------------------ comptes virtuels (PNJ d'autres mods)

    /** Nom et bio d'un compte virtuel (apparait dans les suggestions). */
    public static void profile(MinecraftServer s, String num, String name, String bio) {
        PhoneData d = PhoneData.get(s);
        sub(d, "names").putString(num, name);
        if (bio != null) sub(d, "bios").putString(num, bio.length() > 120 ? bio.substring(0, 120) : bio);
        d.setDirty();
    }

    /** Publication sans photo : grande icone d'objet (ex. minecraft:bread) + legende. Renvoie l'id. */
    public static long post(MinecraftServer s, String num, String name, String item, String cap) {
        PhoneData d = PhoneData.get(s);
        CompoundTag post = new CompoundTag();
        post.putLong("id", d.id());
        post.putString("f", num);
        post.putString("name", name);
        post.putLong("p", 0);
        post.putString("item", item == null ? "" : item);
        post.putString("cap", cap.length() > 300 ? cap.substring(0, 300) : cap);
        post.putLong("ts", System.currentTimeMillis());
        post.put("likes", new ListTag());
        post.put("com", new ListTag());
        posts(d).add(post);
        while (posts(d).size() > MAX_POSTS) posts(d).remove(0);
        sub(d, "names").putString(num, name);
        d.setDirty();
        broadcast(s, post, false);
        return post.getLong("id");
    }

    public static void like(MinecraftServer s, String num, String name, long id) {
        PhoneData d = PhoneData.get(s);
        CompoundTag post = post(d, id);
        if (post == null) return;
        ListTag likes = post.getList("likes", Tag.TAG_STRING);
        if (contains(likes, num)) return;
        likes.add(StringTag.valueOf(num));
        post.put("likes", likes);
        activity(s, name, d, num, post.getString("f"), "like", "", id);
        d.setDirty();
        broadcast(s, post, false);
    }

    public static void comment(MinecraftServer s, String num, String name, long id, String tx) {
        PhoneData d = PhoneData.get(s);
        CompoundTag post = post(d, id);
        if (post == null || tx.isBlank()) return;
        if (tx.length() > 200) tx = tx.substring(0, 200);
        ListTag com = post.getList("com", Tag.TAG_COMPOUND);
        CompoundTag c = new CompoundTag();
        c.putString("f", num);
        c.putString("name", name);
        c.putString("tx", tx);
        c.putLong("ts", System.currentTimeMillis());
        com.add(c);
        while (com.size() > 100) com.remove(0);
        post.put("com", com);
        activity(s, name, d, num, post.getString("f"), "comment", tx, id);
        d.setDirty();
        broadcast(s, post, false);
    }

    public static void follow(MinecraftServer s, String num, String name, String who) {
        PhoneData d = PhoneData.get(s);
        if (who.equals(num) || !exists(d, who)) return;
        ListTag f = following(d, num);
        if (contains(f, who)) return;
        f.add(StringTag.valueOf(who));
        sub(d, "follows").put(num, f);
        activity(s, name, d, num, who, "follow", "", 0);
        d.setDirty();
    }

    /** Les {@code n} dernieres publications (copies). */
    public static java.util.List<CompoundTag> recent(MinecraftServer s, int n) {
        ListTag l = posts(PhoneData.get(s));
        java.util.List<CompoundTag> out = new java.util.ArrayList<>();
        for (int i = Math.max(0, l.size() - n); i < l.size(); i++) out.add(((CompoundTag) l.get(i)).copy());
        return out;
    }

    public static boolean handle(ServerPlayer p, String me, String a, CompoundTag t) {
        PhoneData d = PhoneData.get(p.server);
        sub(d, "names").putString(me, display(d, me, p));
        switch (a) {
            case "gram_sync" -> sync(p, me, d);
            case "gram_register" -> {
                String u = t.getString("user").trim().toLowerCase();
                if (!u.matches(ServerSnap.USER_RULE)) {
                    ServerPhone.toast(p, "Nom invalide : 3 à 16 caractères (a-z, 0-9, . _)");
                    return true;
                }
                CompoundTag users = sub(d, "gramUsers");
                for (String k : users.getAllKeys())
                    if (!k.equals(me) && users.getString(k).equalsIgnoreCase(u)) {
                        ServerPhone.toast(p, "Ce nom d'utilisateur est déjà pris");
                        return true;
                    }
                users.putString(me, u);
                sub(d, "names").putString(me, u);
                // Les anciennes publications prennent le nouveau nom.
                for (Tag x : posts(d)) if (((CompoundTag) x).getString("f").equals(me)) ((CompoundTag) x).putString("name", u);
                sync(p, me, d);
            }
            case "gram_story" -> {
                long pid = t.getLong("pid");
                if (pid <= 0) return true;
                String cap = t.getString("cap");
                CompoundTag st = new CompoundTag();
                st.putLong("id", d.id());
                st.putString("f", me);
                st.putString("name", display(d, me, p));
                st.putLong("p", pid);
                st.putString("cap", cap.length() > 120 ? cap.substring(0, 120) : cap);
                st.putLong("ts", System.currentTimeMillis());
                st.putBoolean("pub", t.getBoolean("pub"));
                stories(d).add(st);
                CompoundTag r = new CompoundTag();
                r.put("st", st);
                for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
                    String n = ServerApps.session(o, "gram");
                    if (n != null && canSee(d, st, n)) ServerPhone.send(o, "gram_story", r.copy());
                }
            }
            case "gram_story_del" -> {
                long id = t.getLong("id");
                stories(d).removeIf(x -> ((CompoundTag) x).getLong("id") == id && ((CompoundTag) x).getString("f").equals(me));
                sync(p, me, d);
            }
            case "gram_post" -> {
                long pid = t.getLong("pid");
                if (pid <= 0) return true;
                String cap = t.getString("cap");
                if (cap.length() > 300) cap = cap.substring(0, 300);
                CompoundTag post = new CompoundTag();
                post.putLong("id", d.id());
                post.putString("f", me);
                post.putString("name", display(d, me, p));
                post.putLong("p", pid);
                post.putString("cap", cap);
                post.putLong("ts", System.currentTimeMillis());
                post.put("likes", new ListTag());
                post.put("com", new ListTag());
                posts(d).add(post);
                while (posts(d).size() > MAX_POSTS) posts(d).remove(0);
                tags(p, d, me, cap, post.getLong("id"), "une publication");
                broadcast(p, post, false);
            }
            // J'aime sur un commentaire : {post, ts, f} identifient le commentaire.
            case "gram_com_like" -> {
                CompoundTag post = post(d, t.getLong("post"));
                if (post == null) return true;
                for (Tag x : post.getList("com", Tag.TAG_COMPOUND)) {
                    CompoundTag c = (CompoundTag) x;
                    if (c.getLong("ts") != t.getLong("ts") || !c.getString("f").equals(t.getString("f"))) continue;
                    ListTag likes = c.getList("likes", Tag.TAG_STRING);
                    if (contains(likes, me)) remove(likes, me);
                    else {
                        likes.add(StringTag.valueOf(me));
                        String tx = c.getString("tx");
                        activity(p, d, me, c.getString("f"), "comlike", tx.length() > 40 ? tx.substring(0, 40) + "…" : tx, post.getLong("id"));
                    }
                    c.put("likes", likes);
                    broadcast(p, post, false);
                    break;
                }
            }
            // Photo de profil : une photo de la galerie (0 = retirer).
            case "gram_pfp" -> {
                long pid = t.getLong("pid");
                if (pid <= 0) sub(d, "pfp").remove(me);
                else sub(d, "pfp").putLong(me, pid);
                d.setDirty();
                for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
                    String k = ServerApps.session(o, "gram");
                    if (k != null) sync(o, k, d);
                }
            }
            case "gram_like" -> {
                CompoundTag post = post(d, t.getLong("post"));
                if (post == null) return true;
                ListTag likes = post.getList("likes", Tag.TAG_STRING);
                if (contains(likes, me)) remove(likes, me);
                else {
                    likes.add(StringTag.valueOf(me));
                    activity(p, d, me, post.getString("f"), "like", "", post.getLong("id"));
                }
                post.put("likes", likes);
                broadcast(p, post, false);
            }
            case "gram_comment" -> {
                CompoundTag post = post(d, t.getLong("post"));
                String tx = t.getString("tx").trim();
                if (post == null || tx.isEmpty()) return true;
                if (tx.length() > 200) tx = tx.substring(0, 200);
                ListTag com = post.getList("com", Tag.TAG_COMPOUND);
                CompoundTag c = new CompoundTag();
                c.putString("f", me);
                c.putString("name", display(d, me, p));
                c.putString("tx", tx);
                c.putLong("ts", System.currentTimeMillis());
                // Réponse à un commentaire : {rts, rf} désignent le commentaire principal.
                String parentAuthor = null;
                if (t.getLong("rts") > 0) {
                    for (Tag x : com) {
                        CompoundTag pc = (CompoundTag) x;
                        if (pc.getLong("ts") == t.getLong("rts") && pc.getString("f").equals(t.getString("rf"))) {
                            // Réponse à une réponse : rattachée au même commentaire principal.
                            c.putLong("rts", pc.contains("rts") ? pc.getLong("rts") : pc.getLong("ts"));
                            c.putString("rf", pc.contains("rts") ? pc.getString("rf") : pc.getString("f"));
                            parentAuthor = pc.getString("f");
                            break;
                        }
                    }
                }
                com.add(c);
                while (com.size() > 100) com.remove(0);
                post.put("com", com);
                activity(p, d, me, post.getString("f"), "comment", tx, post.getLong("id"));
                if (parentAuthor != null && !parentAuthor.equals(post.getString("f")))
                    activity(p, d, me, parentAuthor, "reply", tx, post.getLong("id"));
                tags(p, d, me, tx, post.getLong("id"), "un commentaire");
                broadcast(p, post, false);
            }
            case "gram_del" -> {
                CompoundTag post = post(d, t.getLong("post"));
                if (post == null || !post.getString("f").equals(me)) return true;
                posts(d).remove(post);
                broadcast(p, post, true);
            }
            case "gram_follow" -> {
                String who = t.getString("num");
                if (who.equals(me) || !exists(d, who)) return true;
                ListTag f = following(d, me);
                if (contains(f, who)) remove(f, who);
                else {
                    f.add(StringTag.valueOf(who));
                    activity(p, d, me, who, "follow", "", 0);
                }
                sub(d, "follows").put(me, f);
                sync(p, me, d);
            }
            case "gram_dm" -> {
                String to = t.getString("to");
                String tx = t.getString("tx").trim();
                boolean grp = ServerGroups.isGroup(to);
                if (grp ? !ServerGroups.member(d, "gram", to, me) || tx.isEmpty() : to.equals(me) || tx.isEmpty() || !exists(d, to)) return true;
                if (tx.length() > 300) tx = tx.substring(0, 300);
                CompoundTag m = new CompoundTag();
                m.putLong("id", d.id());
                m.putString("f", me);
                m.putString("t", to);
                m.putString("tx", tx);
                m.putLong("ts", System.currentTimeMillis());
                if (t.getLong("post") > 0) m.putLong("post", t.getLong("post"));
                dms(d).add(m);
                while (dms(d).size() > 3000) dms(d).remove(0);
                CompoundTag r = new CompoundTag();
                r.put("m", m);
                r.putString("name", display(d, me, p));
                if (grp) {
                    ServerGroups.broadcast(p.server, d, "gram", to, "gram_dm", r);
                    return true;
                }
                sendToKey(p.server, to, "gram_dm", r);
                sendToKey(p.server, me, "gram_dm", r);
            }
            case "gram_dm_read" -> {
                String who = t.getString("with");
                boolean ch = false;
                for (Tag x : dms(d)) {
                    CompoundTag m = (CompoundTag) x;
                    if (m.getString("f").equals(who) && m.getString("t").equals(me) && !m.getBoolean("r")) {
                        m.putBoolean("r", true);
                        ch = true;
                    }
                }
                if (ch) {
                    sync(p, me, d);
                    for (ServerPlayer o : p.server.getPlayerList().getPlayers())
                        if (who.equals(ServerApps.session(o, "gram"))) sync(o, who, d);
                }
            }
            case "gram_bio" -> {
                String bio = t.getString("bio");
                sub(d, "bios").putString(me, bio.length() > 120 ? bio.substring(0, 120) : bio);
                sync(p, me, d);
            }
            default -> {
                return false;
            }
        }
        d.setDirty();
        return true;
    }

    /** Nom affiché : toujours l'identifiant (@) choisi, jamais le pseudo Minecraft d'un compte inscrit. */
    private static String display(PhoneData d, String me, ServerPlayer p) {
        String u = sub(d, "gramUsers").getString(me);
        if (!u.isEmpty()) return u;
        u = sub(d, "names").getString(me);
        return u.isEmpty() ? p.getGameProfile().getName() : u;
    }

    private static final java.util.regex.Pattern TAG = java.util.regex.Pattern.compile("@([a-z0-9._]{3,16})", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** Identifications « @pseudo » d'un texte : chaque compte cité reçoit une notification. */
    private static void tags(ServerPlayer p, PhoneData d, String me, String text, long post, String where) {
        java.util.Set<String> done = new java.util.HashSet<>();
        var m = TAG.matcher(text);
        while (m.find() && done.size() < 10) {
            String key = ServerApps.keyOfUser(d, "gram", m.group(1).toLowerCase());
            if (key == null || key.equals(me) || !done.add(key)) continue;
            String tx = text.length() > 50 ? text.substring(0, 50) + "…" : text;
            activity(p, d, me, key, "tag", "dans " + where + " : " + tx, post);
        }
    }

    /** L'identifiant d'un compte a changé : nom affiché, publications, commentaires et stories suivent. */
    static void renamed(PhoneData d, String key, String user) {
        sub(d, "names").putString(key, user);
        for (Tag x : posts(d)) {
            CompoundTag post = (CompoundTag) x;
            if (post.getString("f").equals(key)) post.putString("name", user);
            for (Tag c : post.getList("com", Tag.TAG_COMPOUND))
                if (((CompoundTag) c).getString("f").equals(key)) ((CompoundTag) c).putString("name", user);
        }
        for (Tag x : stories(d)) if (((CompoundTag) x).getString("f").equals(key)) ((CompoundTag) x).putString("name", user);
        d.setDirty();
    }

    private static ListTag stories(PhoneData d) {
        if (!d.gram.contains("stories")) d.gram.put("stories", new ListTag());
        return d.gram.getList("stories", Tag.TAG_COMPOUND);
    }

    /** Story visible : la mienne, publique, ou d'un compte que je suis (privée = abonnés). */
    private static boolean canSee(PhoneData d, CompoundTag st, String me) {
        String f = st.getString("f");
        return f.equals(me) || st.getBoolean("pub") || contains(following(d, me), f);
    }

    static void sync(ServerPlayer p, String me, PhoneData d) {
        CompoundTag r = new CompoundTag();
        r.putString("me", sub(d, "gramUsers").getString(me));
        r.put("users", sub(d, "gramUsers").copy());
        r.putString("num", me);
        long now = System.currentTimeMillis();
        stories(d).removeIf(x -> now - ((CompoundTag) x).getLong("ts") > PhoneData.STORY_LIFE);
        ListTag st = new ListTag();
        for (Tag x : stories(d)) if (canSee(d, (CompoundTag) x, me)) st.add(x.copy());
        r.put("stories", st);
        ListTag posts = posts(d);
        ListTag out = new ListTag();
        for (int i = Math.max(0, posts.size() - 300); i < posts.size(); i++) out.add(posts.get(i).copy());
        r.put("posts", out);
        r.put("following", following(d, me).copy());
        CompoundTag followers = new CompoundTag();
        CompoundTag followingCount = new CompoundTag();
        CompoundTag all = sub(d, "follows");
        for (String k : all.getAllKeys()) {
            ListTag l = all.getList(k, Tag.TAG_STRING);
            followingCount.putInt(k, l.size());
            for (Tag x : l) followers.putInt(x.getAsString(), followers.getInt(x.getAsString()) + 1);
        }
        r.put("followers", followers);
        r.put("followingCount", followingCount);
        r.put("names", sub(d, "names").copy());
        r.put("bios", sub(d, "bios").copy());
        r.put("pfp", sub(d, "pfp").copy());
        CompoundTag act = sub(d, "activity");
        ListTag dm = new ListTag();
        for (Tag x : dms(d)) {
            CompoundTag m = (CompoundTag) x;
            if (m.getString("f").equals(me) || m.getString("t").equals(me) || ServerGroups.member(d, "gram", m.getString("t"), me)) dm.add(m.copy());
        }
        while (dm.size() > 400) dm.remove(0);
        r.put("dms", dm);
        r.put("activity", act.contains(me) ? act.getList(me, Tag.TAG_COMPOUND).copy() : new ListTag());
        ServerPhone.send(p, "gram", r);
        ServerGroups.sendList(p.server, "gram", me);
    }

}
