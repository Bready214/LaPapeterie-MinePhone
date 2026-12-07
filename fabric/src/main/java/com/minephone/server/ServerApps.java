package com.minephone.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/**
 * Comptes MineGram et MineChats : identifiant (nom d'utilisateur) + adresse MineMail + mot de passe.
 * Indépendants de la SIM : la clé du compte est l'adresse e-mail. On se connecte depuis le téléphone
 * (Wi-Fi ou 5G) ou depuis le PC ; la session est enregistrée avec le monde : on reste connecté après avoir quitté le jeu, jusqu'à « Se déconnecter ».
 */
public final class ServerApps {
    /**
     * Sessions enregistrées avec le monde : joueur (UUID) → { "gram" → clé du compte, "snap" → clé du compte }.
     * On reste connecté après une déconnexion du jeu ou un redémarrage du serveur, jusqu'à « Se déconnecter ».
     */
    private static CompoundTag sessions(PhoneData d) {
        if (!d.gram.contains("appSess")) d.gram.put("appSess", new CompoundTag());
        return d.gram.getCompound("appSess");
    }

    private static void open(ServerPlayer p, PhoneData d, String app, String email) {
        CompoundTag all = sessions(d);
        CompoundTag m = Devices.of(all, p);
        m.putString(app, email);
        all.put(Devices.key(p), m);
        d.setDirty();
    }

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
        CompoundTag m = Devices.of(sessions(PhoneData.get(p.server)), p);
        return m.contains(app) ? m.getString(app) : null;
    }

    /** La session reste ouverte quand le joueur quitte le jeu. */
    public static void playerLeft(UUID id) {}

    /** Une adresse a été renommée : les sessions ouvertes suivent. */
    static void renameSessions(PhoneData d, String old, String neu) {
        for (String u : sessions(d).getAllKeys()) {
            CompoundTag m = sessions(d).getCompound(u);
            for (String app : m.getAllKeys()) if (m.get(app) instanceof net.minecraft.nbt.StringTag && m.getString(app).equals(old)) m.putString(app, neu);
        }
    }

    /** Ferme les sessions ouvertes sur ces comptes. */
    static void dropSessions(PhoneData d, Set<String> keys) {
        for (String u : sessions(d).getAllKeys()) {
            CompoundTag m = sessions(d).getCompound(u);
            for (String app : new ArrayList<>(m.getAllKeys())) if (m.get(app) instanceof net.minecraft.nbt.StringTag && keys.contains(m.getString(app))) m.remove(app);
        }
    }

    private static String appId(String app) {
        return app.equals("gram") ? "minegram" : "minechats";
    }

    private static String appName(String app) {
        return app.equals("gram") ? "MineGram" : "MineChats";
    }

    /** Clé (adresse) du compte qui porte cet identifiant (@ facultatif), ou null. */
    static String keyOfUser(PhoneData d, String app, String user) {
        String u = user.startsWith("@") ? user.substring(1) : user;
        if (u.contains("@")) return accounts(d).contains(app + ":" + u) ? u : null;
        CompoundTag us = users(d, app);
        for (String k : us.getAllKeys()) if (us.getString(k).equalsIgnoreCase(u)) return k;
        return null;
    }

    /** Mot de passe oublié : un mot de passe provisoire est envoyé sur l'adresse MineMail du compte. */
    private static void forgot(ServerPlayer p, PhoneData d, String app, String user) {
        if (!app.equals("gram") && !app.equals("snap")) return;
        String key = user.isEmpty() ? null : keyOfUser(d, app, user);
        // Même réponse que le compte existe ou non : on ne révèle pas quels identifiants existent.
        ServerMail.msg(p, appId(app), "Si ce compte existe, un mot de passe provisoire a été envoyé sur son adresse MineMail");
        if (key == null) return;
        CompoundTag acc = accounts(d).getCompound(app + ":" + key);
        String temp = tempPassword();
        acc.putString("pass", ServerMail.hash(People.hashKey(acc, app + key), temp));
        d.setDirty();
        ServerMail.deliver(p.server, "securite@" + (app.equals("gram") ? "minegram.com" : "minechats.com"), key,
                appName(app) + " : mot de passe oublié",
                "Une demande de mot de passe oublié a été faite pour ton compte @" + users(d, app).getString(key) + ".\n\n"
                        + "Ton mot de passe provisoire : " + temp + "\n\n"
                        + "Connecte-toi avec, puis choisis un nouveau mot de passe dans les réglages du compte. "
                        + "Ton ancien mot de passe ne fonctionne plus.");
    }

    private static String tempPassword() {
        String chars = "abcdefghjkmnpqrstuvwxyz23456789";
        Random r = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        return sb.toString();
    }

    /** Changer son identifiant (@) : unique dans l'appli ; publications et noms affichés suivent. */
    private static void changeUser(ServerPlayer p, PhoneData d, String app, String user) {
        if (!app.equals("gram") && !app.equals("snap")) return;
        String key = session(p, app);
        if (key == null) return;
        if (user.startsWith("@")) user = user.substring(1);
        if (!user.matches(ServerSnap.USER_RULE)) {
            ServerMail.msg(p, appId(app), "Identifiant invalide : 3 à 16 caractères (a-z, 0-9, . _)");
            return;
        }
        String other = keyOfUser(d, app, user);
        if (other != null && !other.equals(key)) {
            ServerMail.msg(p, appId(app), "Cet identifiant est déjà pris");
            return;
        }
        users(d, app).putString(key, user);
        if (app.equals("gram")) ServerGram.renamed(d, key, user);
        d.setDirty();
        ServerMail.msg(p, appId(app), appName(app) + " : tu es maintenant @" + user);
        reply(p, app, key);
    }

    /** Changer son mot de passe (connecté) : action app_pass {app, old, pass}. */
    static void changePassword(ServerPlayer p, PhoneData d, String app, String old, String pass) {
        String key = session(p, app);
        if (key == null) return;
        CompoundTag acc = accounts(d).getCompound(app + ":" + key);
        String hk = People.hashKey(acc, app + key);
        if (!acc.getString("pass").equals(ServerMail.hash(hk, old))) {
            ServerMail.msg(p, appId(app), "Mot de passe actuel incorrect");
            return;
        }
        if (pass.length() < 4) {
            ServerMail.msg(p, appId(app), "Mot de passe : 4 caractères minimum");
            return;
        }
        acc.putString("pass", ServerMail.hash(hk, pass));
        d.setDirty();
        ServerMail.msg(p, appId(app), "Mot de passe modifié");
    }

    /** Joueurs connectés à ce compte (pour lui envoyer messages, snaps, notifications). */
    public static List<ServerPlayer> online(MinecraftServer s, String key) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer o : s.getPlayerList().getPlayers()) {
            if (key.equals(session(o, "gram")) || key.equals(session(o, "snap"))) out.add(o);
        }
        return out;
    }

    public static boolean isAccountAction(String a) {
        return a.startsWith("app_") || a.startsWith("gram_") || a.equals("snap_send") || a.equals("snap_text") || a.equals("snap_open")
                || a.equals("snap_sync") || a.equals("snap_add") || a.equals("snap_accept") || a.equals("snap_decline")
                || a.equals("snap_remove") || a.equals("snap_pfp") || a.equals("snap_map") || a.equals("snap_ghost") || a.equals("gram_dm") || a.equals("gram_dm_read") || (a.equals("typing") && false);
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
                if (acc.isEmpty() || !acc.getString("pass").equals(ServerMail.hash(People.hashKey(acc, app + email), t.getString("pass")))) {
                    ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Identifiant ou mot de passe incorrect");
                    reply(p, app, null);
                    return true;
                }
                open(p, d, app, email);
                ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", (app.equals("gram") ? "MineGram" : "MineChats") + " : connecté en tant que @" + users(d, app).getString(email));
                reply(p, app, email);
                return true;
            }
            case "app_forgot" -> {
                forgot(p, d, t.getString("app"), t.getString("user").trim().toLowerCase());
                return true;
            }
            case "app_user" -> {
                changeUser(p, d, t.getString("app"), t.getString("user").trim().toLowerCase());
                return true;
            }
            case "app_pass" -> {
                changePassword(p, d, t.getString("app"), t.getString("old"), t.getString("pass"));
                return true;
            }
            case "app_logout" -> {
                String app = t.getString("app");
                Devices.of(sessions(d), p).remove(app);
                d.setDirty();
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
        open(p, d, app, email);
        ServerMail.deliver(p.server, "bienvenue@" + (app.equals("gram") ? "minegram.com" : "minechats.com"), email,
                "Bienvenue sur " + (app.equals("gram") ? "MineGram" : "MineChats") + " !",
                "Ton compte @" + user + " est prêt. Connecte-toi avec cette adresse et ton mot de passe, sur le téléphone ou l'ordinateur.");
        ServerMail.msg(p, app.equals("gram") ? "minegram" : "minechats", "Compte @" + user + " créé");
        reply(p, app, email);
    }
}
