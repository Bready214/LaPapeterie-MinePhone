package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/**
 * Comptes MineGram et MineChats : identifiant (nom d'utilisateur) + adresse MineMail + mot de passe.
 * Indépendants de la SIM : la clé du compte est l'adresse e-mail. On se connecte depuis le téléphone
 * (Wi-Fi ou 5G) ou depuis le PC ; la session dure jusqu'à la déconnexion du joueur.
 */
public final class ServerApps {
    /** joueur → { "gram" → clé du compte, "snap" → clé du compte } */
    private static final Map<UUID, Map<String, String>> SESSIONS = new HashMap<>();

    private ServerApps() {}

    static CompoundTag accounts(PhoneData d) {
        if (!d.gram.contains("appAcc")) d.gram.put("appAcc", new CompoundTag());
        return d.gram.getCompound("appAcc");
    }

    static CompoundTag users(PhoneData d, String app) {
        String k = app.equals("gram") ? "gramUsers" : "snapUsers";
        if (!d.gram.contains(k)) d.gram.put(k, new CompoundTag());
        return d.gram.getCompound(k);
    }

    public static String session(ServerPlayer p, String app) {
        Map<String, String> m = SESSIONS.get(p.getUUID());
        return m == null ? null : m.get(app);
    }

    public static void playerLeft(UUID id) {
        SESSIONS.remove(id);
    }

    /** Joueurs connectés à ce compte (pour lui envoyer messages, snaps, notifications). */
    public static List<ServerPlayer> online(MinecraftServer s, String key) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer o : s.getPlayerList().getPlayers()) {
            Map<String, String> m = SESSIONS.get(o.getUUID());
            if (m != null && m.containsValue(key)) out.add(o);
        }
        return out;
    }

    public static boolean isAccountAction(String a) {
        return a.startsWith("app_") || a.startsWith("gram_") || a.equals("snap_send") || a.equals("snap_text") || a.equals("snap_open")
                || a.equals("snap_sync") || a.equals("snap_add") || a.equals("snap_accept") || a.equals("snap_decline")
                || a.equals("snap_remove") || a.equals("gram_dm") || a.equals("gram_dm_read") || (a.equals("typing") && false);
    }

    /** Aiguille les actions MineGram / MineChats ; true si traité. */
    public static boolean handle(ServerPlayer p, CompoundTag t) {
        String a = t.getString("a");
        PhoneData d = PhoneData.get(p.server);
        switch (a) {
            case "app_register" -> {
                register(p, d, t);
                return true;
            }
            case "app_login" -> {
                String app = t.getString("app");
                // Connexion par identifiant (l'adresse e-mail ne sert qu'à l'inscription) ; l'ancienne
                // connexion par adresse reste acceptée.
                String id = t.getString("user").trim().toLowerCase();
                if (id.isEmpty()) id = t.getString("email").trim().toLowerCase();
                String email = null;
                if (id.contains("@")) email = id;
                else {
                    CompoundTag us = users(d, app);
                    for (String k : us.getAllKeys()) if (us.getString(k).equalsIgnoreCase(id.startsWith("@") ? id.substring(1) : id)) email = k;
                }
                if (email == null) email = "?";
                CompoundTag acc = accounts(d).getCompound(app + ":" + email);
                if (acc.isEmpty() || !acc.getString("pass").equals(ServerMail.hash(app + email, t.getString("pass")))) {
                    ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Identifiant ou mot de passe incorrect");
                    reply(p, app, null);
                    return true;
                }
                SESSIONS.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(app, email);
                ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", (app.equals("gram") ? "MineGram" : "MineChats") + " : connecté en tant que @" + users(d, app).getString(email));
                reply(p, app, email);
                return true;
            }
            case "app_logout" -> {
                String app = t.getString("app");
                Map<String, String> m = SESSIONS.get(p.getUUID());
                if (m != null) m.remove(app);
                reply(p, app, null);
                return true;
            }
            default -> {}
        }
        boolean gram = a.startsWith("gram_");
        String app = gram ? "gram" : "snap";
        String key = session(p, app);
        if (key == null) {
            reply(p, app, null);
            return true;
        }
        if (gram) ServerGram.handle(p, key, a, t);
        else if (a.equals("snap_sync")) ServerSnap.syncSnap(p, key);
        else if (!ServerSnap.handle(p, key, a, t)) ServerPhone.snapAction(p, key, a, t);
        return true;
    }

    /** Envoie l'état du compte (ou « non connecté » si key == null). */
    static void reply(ServerPlayer p, String app, String key) {
        if (app.equals("gram")) {
            if (key == null) {
                CompoundTag r = new CompoundTag();
                r.putString("me", "");
                ServerPhone.send(p, "gram", r);
            } else ServerGram.sync(p, key, PhoneData.get(p.server));
        } else {
            if (key == null) {
                CompoundTag r = new CompoundTag();
                r.putString("key", "");
                ServerPhone.send(p, "snap_sync", r);
            } else ServerSnap.syncSnap(p, key);
        }
    }

    private static void register(ServerPlayer p, PhoneData d, CompoundTag t) {
        String app = t.getString("app");
        if (!app.equals("gram") && !app.equals("snap")) return;
        String user = t.getString("user").trim().toLowerCase();
        String email = t.getString("email").trim().toLowerCase();
        if (!email.contains("@")) email += "@" + ServerMail.DOMAIN;
        String pass = t.getString("pass");
        if (!user.matches(ServerSnap.USER_RULE)) {
            ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Identifiant invalide : 3 à 16 caractères (a-z, 0-9, . _)");
            return;
        }
        if (pass.length() < 4) {
            ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Mot de passe : 4 caractères minimum");
            return;
        }
        // L'adresse doit être une vraie boîte MineMail appartenant au joueur.
        CompoundTag mail = ServerMail.sub(d, "acc").getCompound(email);
        if (mail.isEmpty() || !mail.getString("uuid").equals(p.getUUID().toString())) {
            ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Utilise une de tes adresses MineMail (crée-la dans l'appli Mail)");
            return;
        }
        if (accounts(d).contains(app + ":" + email)) {
            ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Un compte existe déjà avec cette adresse : connecte-toi");
            return;
        }
        CompoundTag u = users(d, app);
        for (String k : u.getAllKeys())
            if (u.getString(k).equalsIgnoreCase(user)) {
                ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Cet identifiant est déjà pris");
                return;
            }
        CompoundTag acc = new CompoundTag();
        acc.putString("pass", ServerMail.hash(app + email, pass));
        acc.putString("uuid", p.getUUID().toString());
        accounts(d).put(app + ":" + email, acc);
        u.putString(email, user);
        if (app.equals("gram")) {
            if (!d.gram.contains("names")) d.gram.put("names", new CompoundTag());
            d.gram.getCompound("names").putString(email, user);
        }
        d.setDirty();
        SESSIONS.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(app, email);
        ServerMail.deliver(p.server, "bienvenue@" + (app.equals("gram") ? "minegram.com" : "minechats.com"), email,
                "Bienvenue sur " + (app.equals("gram") ? "MineGram" : "MineChats") + " !",
                "Ton compte @" + user + " est prêt. Connecte-toi avec cette adresse et ton mot de passe, sur le téléphone ou l'ordinateur.");
        ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Compte @" + user + " créé");
        reply(p, app, email);
    }
}
