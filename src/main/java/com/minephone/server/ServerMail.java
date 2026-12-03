package com.minephone.server;

import com.minephone.api.Economy;
import com.minephone.compat.EcoBridge;
import com.minephone.compat.FinesBridge;
import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/**
 * MineMail et MineConnect : comptes e-mail (identifiant + mot de passe) servant aussi à se connecter
 * aux sites (ANTS, Info.gouv, CréditCraft). Comptes pro : « agent » (État) et « banquier » (CréditCraft),
 * autorisés par un opérateur (/minephone pro). Rangé dans PhoneData.eco["mail"].
 */
public final class ServerMail {
    public static final String DOMAIN = "minemail.fr";
    /**
     * Session MineMail / MineConnect par joueur (UUID → adresse), enregistrée avec le monde : on reste connecté
     * (mail, ANTS, Info.gouv, CréditCraft…) après une déconnexion du jeu, jusqu'à « Se déconnecter ».
     */
    private static CompoundTag sessions(PhoneData d) {
        if (!d.gram.contains("mailSess")) d.gram.put("mailSess", new CompoundTag());
        return d.gram.getCompound("mailSess");
    }

    /** Adresse de la session du joueur, ou null. */
    static String email(ServerPlayer p) {
        CompoundTag m = Devices.of(phoneSess(PhoneData.get(p.server)), p);
        if (m.contains("mail")) return m.getString("mail");
        // Sans téléphone (ordinateur) : session du joueur
        CompoundTag s = sessions(PhoneData.get(p.server));
        String k = p.getUUID().toString();
        return Devices.phone(p) == null && s.contains(k) ? s.getString(k) : null;
    }

    private static void open(ServerPlayer p, String email) {
        PhoneData d = PhoneData.get(p.server);
        if (Devices.phone(p) != null) {
            CompoundTag all = phoneSess(d);
            CompoundTag m = Devices.of(all, p);
            m.putString("mail", email);
            all.put(Devices.key(p), m);
        } else sessions(d).putString(p.getUUID().toString(), email);
        d.setDirty();
    }

    /** Sessions mail des téléphones (même rangement que les comptes d'applis). */
    private static CompoundTag phoneSess(PhoneData d) {
        if (!d.gram.contains("mailDev")) {
            // Reprise : l'ancienne session du joueur devient celle de son téléphone (clé « mail »).
            CompoundTag all = new CompoundTag(), old = sessions(d);
            for (String k : old.getAllKeys()) {
                CompoundTag m = new CompoundTag();
                m.putString("mail", old.getString(k));
                all.put(k, m);
            }
            d.gram.put("mailDev", all);
        }
        return d.gram.getCompound("mailDev");
    }

    private ServerMail() {}

    static CompoundTag root(PhoneData d) {
        if (!d.eco.contains("mail")) d.eco.put("mail", new CompoundTag());
        return d.eco.getCompound("mail");
    }

    static CompoundTag sub(PhoneData d, String k) {
        CompoundTag r = root(d);
        if (!r.contains(k)) r.put(k, new CompoundTag());
        return r.getCompound(k);
    }

    static ListTag box(PhoneData d, String email) {
        CompoundTag b = sub(d, "box");
        if (!b.contains(email)) b.put(email, new ListTag());
        return b.getList(email, Tag.TAG_COMPOUND);
    }

    static String hash(String email, String pass) {
        return ServerPhone.hash(new UUID(email.hashCode(), 42), pass);
    }

    /** La session reste ouverte quand le joueur quitte le jeu. */
    public static void playerLeft(UUID id) {}

    /** Rôle pro autorisé pour ce joueur (par un opérateur) : "agent", "banquier" ou "". */
    public static String allowedRole(PhoneData d, ServerPlayer p) {
        return sub(d, "pro").getString(p.getUUID().toString());
    }

    public static void grant(MinecraftServer s, UUID player, String role) {
        PhoneData d = PhoneData.get(s);
        if (role.isEmpty()) sub(d, "pro").remove(player.toString());
        else sub(d, "pro").putString(player.toString(), role);
        FinesBridge.setPolice(s, player, role.equals("agent"));
        d.setDirty();
    }

    public static CompoundTag session(PhoneData d, ServerPlayer p) {
        String e = email(p);
        if (e == null) return null;
        CompoundTag a = sub(d, "acc").getCompound(e);
        return a.isEmpty() ? null : a;
    }

    static String role(PhoneData d, ServerPlayer p) {
        CompoundTag a = session(d, p);
        return a == null ? "" : a.getString("role");
    }

    /** Envoie un e-mail (aussi utilisé par le système : bienvenue, amendes…). */
    public static void deliver(MinecraftServer s, String from, String to, String subj, String body) {
        PhoneData d = PhoneData.get(s);
        if (!sub(d, "acc").contains(to)) return;
        CompoundTag m = new CompoundTag();
        m.putLong("id", d.id());
        m.putString("from", from);
        m.putString("to", to);
        m.putString("subj", subj.length() > 60 ? subj.substring(0, 60) : subj);
        m.putString("body", body.length() > 1500 ? body.substring(0, 1500) : body);
        m.putLong("ts", System.currentTimeMillis());
        ListTag b = box(d, to);
        b.add(m);
        while (b.size() > 150) b.remove(0);
        d.setDirty();
        // notification au propriétaire de l'adresse s'il est en ligne
        String owner = sub(d, "acc").getCompound(to).getString("uuid");
        for (ServerPlayer o : s.getPlayerList().getPlayers()) {
            if (o.getUUID().toString().equals(owner)) {
                CompoundTag n = new CompoundTag();
                n.putString("a", "mail_new");
                n.putString("from", from);
                n.putString("subj", m.getString("subj"));
                Net.toPlayer(o, n);
                if (to.equals(email(o))) ServerEco.sync(o);
            }
        }
    }

    private static String slug(String s) {
        String n = java.text.Normalizer.normalize(s.toLowerCase().trim(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    /** Partie locale d'une adresse particulière : prénom.nom (sans accents), 20 caractères au plus. */
    static String base(String first, String last) {
        String base = slug(first) + "." + slug(last);
        if (base.length() > 20) base = base.substring(0, 20);
        return base;
    }

    /** Première adresse libre base@, base2@… ({@code keep} : adresse actuelle, considérée comme libre). */
    static String freeAddress(PhoneData d, String base, String keep) {
        String email = base + "@" + DOMAIN;
        for (int i = 2; sub(d, "acc").contains(email) && !email.equals(keep); i++) email = base + i + "@" + DOMAIN;
        return email;
    }

    /** Une adresse a été renommée : les sessions ouvertes suivent. */
    static void renameSessions(PhoneData d, String old, String neu) {
        CompoundTag s = sessions(d);
        for (String k : s.getAllKeys()) if (s.getString(k).equals(old)) s.putString(k, neu);
        CompoundTag dev = phoneSess(d);
        for (String k : dev.getAllKeys()) if (dev.getCompound(k).getString("mail").equals(old)) dev.getCompound(k).putString("mail", neu);
    }

    /** Ferme les sessions ouvertes sur ces adresses. */
    static void dropSessions(PhoneData d, java.util.Set<String> emails) {
        CompoundTag s = sessions(d);
        for (String k : new java.util.ArrayList<>(s.getAllKeys())) if (emails.contains(s.getString(k))) s.remove(k);
        CompoundTag dev = phoneSess(d);
        for (String k : dev.getAllKeys()) if (emails.contains(dev.getCompound(k).getString("mail"))) dev.getCompound(k).remove("mail");
    }

    /** Crée la boîte particulière prénom.nom@minemail.fr (numéro ajouté si déjà prise) et ouvre la session. */
    public static String createPersonal(ServerPlayer p, String first, String last, String pass) {
        PhoneData d = PhoneData.get(p.server);
        String base = base(first, last);
        if (base.length() < 3) base = p.getGameProfile().getName().toLowerCase();
        String email = freeAddress(d, base, null);
        CompoundTag acc = new CompoundTag();
        acc.putString("pass", hash(email, pass));
        acc.putString("uuid", p.getUUID().toString());
        acc.putString("name", (first + " " + last).trim());
        acc.putBoolean("perso", true);
        acc.putString("role", "");
        sub(d, "acc").put(email, acc);
        d.setDirty();
        open(p, email);
        deliver(p.server, "bienvenue@" + DOMAIN, email, "Bienvenue " + first + " !",
                "Ta boîte " + email + " a été créée avec ton personnage.\n\nElle te sert aussi à te connecter à l'ANTS, à Info.gouv "
                        + "et à CréditCraft. Ta carte d'identité est enregistrée et la carte physique est dans ton inventaire.");
        return email;
    }

    /** Change la catégorie d'un compte existant (administration). */
    public static boolean setRole(MinecraftServer s, String email, String role) {
        PhoneData d = PhoneData.get(s);
        CompoundTag acc = sub(d, "acc").getCompound(email.toLowerCase());
        if (acc.isEmpty()) return false;
        acc.putString("role", role);
        if (!acc.getString("uuid").isEmpty()) FinesBridge.setPolice(s, UUID.fromString(acc.getString("uuid")), role.equals("agent"));
        d.setDirty();
        return true;
    }

    public static java.util.Set<String> emails(MinecraftServer s) {
        return sub(PhoneData.get(s), "acc").getAllKeys();
    }

    /** Envoie un e-mail à toutes les adresses MineMail d'un joueur. */
    public static void toPlayer(MinecraftServer s, UUID player, String from, String subj, String body) {
        PhoneData d = PhoneData.get(s);
        CompoundTag acc = sub(d, "acc");
        for (String email : acc.getAllKeys())
            if (acc.getCompound(email).getString("uuid").equals(player.toString())) deliver(s, from, email, subj, body);
    }

    /** Ajoute la session et la boîte de réception à la synchro « eco ». */
    static void fillSession(CompoundTag r, PhoneData d, ServerPlayer p) {
        CompoundTag a = session(d, p);
        r.putString("allowed", allowedRole(d, p).isEmpty() && p.hasPermissions(2) ? "op" : allowedRole(d, p));
        if (a == null) return;
        String email = email(p);
        r.putString("email", email);
        r.putString("role", a.getString("role"));
        ListTag b = box(d, email).copy();
        ListTag sent = new ListTag();
        for (Tag x : sub(d, "box").getAllKeys().stream().map(k -> (Tag) box(d, k)).toList())
            for (Tag m : (ListTag) x) if (((CompoundTag) m).getString("from").equals(email)) sent.add(m.copy());
        r.put("inbox", b);
        r.put("sent", sent);
    }

    static void msg(ServerPlayer p, String text) {
        msg(p, "mail", text);
    }

    /** Petite notification rangée sous l'icône de l'application {@code app}. */
    static void msg(ServerPlayer p, String app, String text) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", app);
        t.putString("text", text);
        Net.toPlayer(p, t);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        MinecraftServer s = p.server;
        PhoneData d = PhoneData.get(s);
        String a = t.getString("a");
        switch (a) {
            case "mail_register" -> {
                String user = t.getString("user").trim().toLowerCase();
                String pass = t.getString("pass");
                if (!user.matches("[a-z0-9._-]{3,20}")) {
                    msg(p, "Adresse invalide : 3 à 20 caractères (a-z, 0-9, . _ -)");
                    return;
                }
                if (pass.length() < 4) {
                    msg(p, "Mot de passe trop court (4 caractères minimum)");
                    return;
                }
                String role = t.getString("role");
                String domain = DOMAIN;
                if (!role.isEmpty()) {
                    String allowed = allowedRole(d, p);
                    if (!(p.hasPermissions(2) || allowed.equals(role)) || !(role.equals("agent") || role.equals("banquier"))) {
                        msg(p, "Compte professionnel non autorisé : demande à un administrateur (/minephone pro)");
                        return;
                    }
                    domain = role.equals("agent") ? "ants.gouv.fr" : "creditcraft.fr";
                }
                String email = user + "@" + domain;
                if (sub(d, "acc").contains(email)) {
                    msg(p, "Cette adresse existe déjà");
                    return;
                }
                CompoundTag acc = new CompoundTag();
                acc.putString("pass", hash(email, pass));
                acc.putString("uuid", p.getUUID().toString());
                acc.putString("name", com.minephone.compat.Names.of(p));
                acc.putString("role", role);
                sub(d, "acc").put(email, acc);
                if (role.equals("agent")) FinesBridge.setPolice(s, p.getUUID(), true);
                d.setDirty();
                open(p, email);
                deliver(s, "bienvenue@" + DOMAIN, email, "Bienvenue sur MineMail !",
                        "Bonjour " + com.minephone.compat.Names.of(p) + ",\n\nTon adresse " + email + " est prête. "
                                + "Elle te sert aussi d'identifiant MineConnect pour les sites ANTS, Info.gouv et CréditCraft."
                                + (role.isEmpty() ? "" : "\n\nCompte professionnel : " + (role.equals("agent") ? "agent de l'État" : "banquier CréditCraft") + "."));
                msg(p, "Compte créé : " + email);
                ServerEco.sync(p);
            }
            case "mail_login" -> {
                String email = t.getString("email").trim().toLowerCase();
                if (!email.contains("@")) email = email + "@" + DOMAIN;
                CompoundTag acc = sub(d, "acc").getCompound(email);
                if (acc.isEmpty() || !acc.getString("pass").equals(hash(People.hashKey(acc, email), t.getString("pass")))) {
                    msg(p, "Adresse ou mot de passe incorrect");
                    return;
                }
                open(p, email);
                msg(p, "Connecté : " + email);
                ServerEco.sync(p);
            }
            case "mail_logout" -> {
                PhoneData dd = PhoneData.get(p.server);
                if (Devices.phone(p) != null) Devices.of(phoneSess(dd), p).remove("mail");
                else sessions(dd).remove(p.getUUID().toString());
                dd.setDirty();
                ServerEco.sync(p);
            }
            case "mail_send" -> {
                String from = email(p);
                if (from == null) return;
                String to = t.getString("to").trim().toLowerCase();
                if (!to.contains("@")) to = to + "@" + DOMAIN;
                if (!sub(d, "acc").contains(to)) {
                    msg(p, "Adresse inconnue : " + to);
                    return;
                }
                deliver(s, from, to, t.getString("subj"), t.getString("body"));
                msg(p, "Message envoyé");
                ServerEco.sync(p);
            }
            case "mail_read", "mail_del" -> {
                String email = email(p);
                if (email == null) return;
                long id = t.getLong("id");
                ListTag b = box(d, email);
                if (a.equals("mail_del")) b.removeIf(x -> ((CompoundTag) x).getLong("id") == id);
                else for (Tag x : b) if (((CompoundTag) x).getLong("id") == id) ((CompoundTag) x).putBoolean("read", true);
                d.setDirty();
                ServerEco.sync(p);
            }
            default -> pro(p, t, a, s, d);
        }
    }

    // ---------- Espaces professionnels ----------

    private static UUID byName(MinecraftServer s, PhoneData d, String name) {
        ServerPlayer o = s.getPlayerList().getPlayerByName(name);
        if (o != null) return o.getUUID();
        var prof = s.getProfileCache() == null ? null : s.getProfileCache().get(name).orElse(null);
        return prof == null ? null : prof.getId();
    }

    private static void reply(ServerPlayer p, String kind, CompoundTag data) {
        data.putString("a", "pro");
        data.putString("kind", kind);
        Net.toPlayer(p, data);
    }

    private static void pro(ServerPlayer p, CompoundTag t, String a, MinecraftServer s, PhoneData d) {
        String role = role(d, p);
        if (a.startsWith("pro_cg_")) {
            // Cartes grises émises (mod Véhicules) : réservé aux admins.
            if (!p.hasPermissions(2)) {
                msg(p, "Réservé aux administrateurs");
                return;
            }
            if (a.equals("pro_cg_delete")) {
                String plate = t.getString("plate");
                msg(p, com.minephone.compat.RegBridge.remove(s, plate) ? "Carte grise " + plate + " supprimée" : "Carte grise introuvable");
            }
            CompoundTag r = new CompoundTag();
            r.put("list", com.minephone.compat.RegBridge.list(s));
            r.putBoolean("veh", com.minephone.compat.FinesBridge.present());
            reply(p, "cg", r);
            return;
        }
        if (a.startsWith("pro_ants") || a.startsWith("pro_fine") || a.startsWith("pro_vfine") || a.startsWith("pro_id")) {
            if (!role.equals("agent")) {
                msg(p, "Réservé aux agents de l'État");
                return;
            }
            switch (a) {
                case "pro_fine_add" -> {
                    UUID target = byName(s, d, t.getString("player").trim());
                    long amt = t.getLong("amt");
                    String motif = t.getString("motif").trim();
                    if (target == null || amt <= 0 || motif.isEmpty()) {
                        msg(p, target == null ? "Joueur introuvable" : "Motif et montant obligatoires");
                        return;
                    }
                    Economy.addFine(s, target, motif.length() > 60 ? motif.substring(0, 60) : motif, amt, p.getGameProfile().getName());
                    msg(p, "Amende ajoutée");
                }
                case "pro_fine_cancel" -> {
                    UUID target = UUID.fromString(t.getString("uuid"));
                    long id = t.getLong("id");
                    ServerEco.fines(d, target).removeIf(x -> ((CompoundTag) x).getLong("id") == id);
                    d.setDirty();
                    msg(p, "Amende annulée");
                }
                case "pro_vfine_cancel" -> msg(p, FinesBridge.cancel(s, t.getLong("id")) ? "Avis annulé" : "Annulation impossible");
                case "pro_vfine_extend" -> msg(p, FinesBridge.extend(s, t.getLong("id"), 72) ? "Délai prolongé de 3 jours" : "Impossible");
                case "pro_id_revoke" -> {
                    // Tout ce qui concerne la personne disparait (comptes, banque, entreprises, personnage).
                    People.revoke(s, UUID.fromString(t.getString("uuid")));
                    msg(p, "Identité révoquée : toutes les données de la personne ont été supprimées");
                }
                default -> {}
            }
            // Données de l'espace agent
            CompoundTag r = new CompoundTag();
            ListTag people = new ListTag();
            Set<String> ids = new LinkedHashSet<>(ServerEco.identityRoot(d).getAllKeys());
            ids.addAll(ServerEco.finesRoot(d).getAllKeys());
            for (String k : ids) {
                UUID u = UUID.fromString(k);
                CompoundTag e = new CompoundTag();
                e.putString("uuid", k);
                e.putString("name", ServerEco.name(s, u));
                e.put("id", ServerEco.identity(d, u).copy());
                e.put("fines", ServerEco.fines(d, u).copy());
                people.add(e);
            }
            r.put("people", people);
            r.put("vfines", FinesBridge.list(s, null));
            reply(p, "agent", r);
            return;
        }
        if (a.startsWith("pro_bank")) {
            if (!role.equals("banquier")) {
                msg(p, "Réservé aux banquiers CréditCraft");
                return;
            }
            if (a.equals("pro_bank_adjust")) {
                UUID target = UUID.fromString(t.getString("uuid"));
                long amt = t.getLong("amt");
                String label = t.getString("label").trim();
                if (amt != 0) {
                    ServerEco.credit(d, target, amt, (label.isEmpty() ? "Opération bancaire" : label) + " (" + com.minephone.compat.Names.of(p) + ")");
                    msg(p, "Compte mis à jour");
                    ServerPlayer o = s.getPlayerList().getPlayer(target);
                    if (o != null) ServerEco.sync(o);
                }
            }
            CompoundTag r = new CompoundTag();
            ListTag accs = new ListTag();
            Set<String> keys = new LinkedHashSet<>(ServerEco.bankRoot(d).getAllKeys());
            if (EcoBridge.present()) for (var acc : EcoBridge.accounts()) keys.add(acc.id().toString());
            for (String k : keys) {
                UUID u = UUID.fromString(k);
                CompoundTag e = ServerEco.view(d, u);
                e.putString("uuid", k);
                e.putString("name", ServerEco.name(s, u));
                accs.add(e);
            }
            r.put("accounts", accs);
            reply(p, "bank", r);
        }
    }
}
