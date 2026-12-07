package com.minephone.server;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Random;
import java.util.UUID;

/**
 * Administration et banque, liées au joueur (UUID), pas au téléphone :
 * compte CréditCraft (IBAN, solde en centimes, historique), carte d'identité (Info.gouv),
 * amendes (ANTS). Rangé dans PhoneData.eco. Les montants sont en centimes.
 */
public final class ServerEco {
    private static final Random RND = new Random();

    private ServerEco() {}

    private static CompoundTag sub(PhoneData d, String k) {
        if (!d.eco.contains(k)) d.eco.put(k, new CompoundTag());
        return d.eco.getCompound(k);
    }

    /** Compte bancaire du joueur (créé au premier accès). */
    public static CompoundTag account(PhoneData d, UUID player) {
        CompoundTag banks = sub(d, "banks");
        String k = player.toString();
        if (!banks.contains(k)) {
            CompoundTag a = new CompoundTag();
            String iban;
            do {
                StringBuilder sb = new StringBuilder("FR76 3000 4");
                for (int i = 0; i < 15; i++) {
                    if (i % 4 == 3) sb.append(' ');
                    sb.append(RND.nextInt(10));
                }
                iban = sb.toString();
            } while (byIban(d, iban) != null);
            a.putString("iban", iban);
            a.putLong("bal", 0);
            a.put("hist", new ListTag());
            banks.put(k, a);
            d.setDirty();
        }
        return banks.getCompound(k);
    }

    public static String byIban(PhoneData d, String iban) {
        String norm = iban.replace(" ", "").toUpperCase();
        CompoundTag banks = sub(d, "banks");
        for (String k : banks.getAllKeys())
            if (banks.getCompound(k).getString("iban").replace(" ", "").equals(norm)) return k;
        return null;
    }

    /** Solde réel : banque du mod Économie si présent, sinon CréditCraft seul. */
    public static long balance(PhoneData d, UUID player) {
        if (com.minephone.compat.EcoBridge.present()) return com.minephone.compat.EcoBridge.balance(player);
        return account(d, player).getLong("bal");
    }

    /** Compte + solde + historique à jour, pour l'affichage. */
    public static CompoundTag view(PhoneData d, UUID player) {
        CompoundTag a = account(d, player).copy();
        if (com.minephone.compat.EcoBridge.present()) {
            a.putLong("bal", com.minephone.compat.EcoBridge.balance(player));
            ListTag hist = new ListTag();
            var h = com.minephone.compat.EcoBridge.history(player);
            for (int i = h.size() - 1; i >= 0; i--) {
                CompoundTag x = new CompoundTag();
                x.putLong("ts", h.get(i).time());
                x.putLong("amt", h.get(i).delta());
                x.putString("label", h.get(i).label());
                hist.add(x);
            }
            a.put("hist", hist);
        }
        return a;
    }

    /** Ajoute (ou retire si négatif) de l'argent, avec une ligne d'historique. */
    public static void credit(PhoneData d, UUID player, long cents, String label) {
        if (com.minephone.compat.EcoBridge.present()) {
            if (cents >= 0) com.minephone.compat.EcoBridge.deposit(player, cents, label);
            else com.minephone.compat.EcoBridge.forceWithdraw(player, -cents, label);
            return;
        }
        CompoundTag a = account(d, player);
        a.putLong("bal", a.getLong("bal") + cents);
        CompoundTag h = new CompoundTag();
        h.putLong("ts", System.currentTimeMillis());
        h.putLong("amt", cents);
        h.putString("label", label);
        ListTag hist = a.getList("hist", Tag.TAG_COMPOUND);
        hist.add(h);
        while (hist.size() > 100) hist.remove(0);
        a.put("hist", hist);
        d.setDirty();
    }

    static CompoundTag identityRoot(PhoneData d) {
        return sub(d, "ids");
    }

    static CompoundTag finesRoot(PhoneData d) {
        return sub(d, "fines");
    }

    static CompoundTag bankRoot(PhoneData d) {
        return sub(d, "banks");
    }

    public static CompoundTag identity(PhoneData d, UUID player) {
        return sub(d, "ids").getCompound(player.toString());
    }

    /** Enregistre la carte d'identité (Info.gouv / ANTS) et, si demandé, remet la carte physique. */
    public static CompoundTag createIdentity(ServerPlayer p, String prenom, String nom, String naissance, String lieu, String sexe,
                                             String taille, boolean giveItem) {
        PhoneData d = PhoneData.get(p.server);
        CompoundTag id = new CompoundTag();
        id.putString("nom", nom.toUpperCase());
        id.putString("prenom", prenom);
        id.putString("naissance", naissance);
        id.putString("lieu", lieu);
        id.putString("sexe", sexe);
        id.putString("taille", taille);
        StringBuilder num = new StringBuilder();
        for (int i = 0; i < 12; i++) num.append(RND.nextInt(10));
        id.putString("numero", num.toString());
        id.putLong("delivre", System.currentTimeMillis());
        id.putString("joueur", p.getGameProfile().getName());
        sub(d, "ids").put(p.getUUID().toString(), id);
        d.setDirty();
        if (giveItem) giveCard(p, id);
        return id;
    }

    public static void giveCard(ServerPlayer p, CompoundTag id) {
        var item = com.minephone.item.IdCardItem.create(p.getUUID(), id);
        if (!p.getInventory().add(item)) p.drop(item, false);
    }

    public static ListTag fines(PhoneData d, UUID player) {
        CompoundTag f = sub(d, "fines");
        if (!f.contains(player.toString())) f.put(player.toString(), new ListTag());
        return f.getList(player.toString(), Tag.TAG_COMPOUND);
    }

    /**
     * Compte bancaire utilisé : celui du propriétaire de la session MineMail ouverte sur l'appareil (le téléphone
     * garde les comptes de son propriétaire, même entre d'autres mains), sinon celui du joueur.
     */
    static UUID bankUser(ServerPlayer p) {
        CompoundTag a = ServerMail.session(PhoneData.get(p.server), p);
        if (a != null && !a.getString("uuid").isEmpty()) {
            try {
                return UUID.fromString(a.getString("uuid"));
            } catch (IllegalArgumentException ignored) {}
        }
        return p.getUUID();
    }

    public static void sync(ServerPlayer p) {
        PhoneData d = PhoneData.get(p.server);
        CompoundTag r = new CompoundTag();
        r.putString("a", "eco");
        if (com.minephone.compat.EcoBridge.present()) com.minephone.compat.EcoBridge.ensure(p.getUUID(), null); // nom RP géré par Économie
        r.put("bank", view(d, bankUser(p)));
        r.put("vfines", com.minephone.compat.FinesBridge.list(p.server, p.getUUID()));
        r.putBoolean("eco", com.minephone.compat.EcoBridge.present());
        r.putBoolean("admin", p.hasPermissions(2));
        r.put("permit", ServerPermit.permit(d, p.getUUID()).copy());
        ServerMail.fillSession(r, d, p);
        r.put("id", identity(d, p.getUUID()).copy());
        r.put("fines", fines(d, p.getUUID()).copy());
        r.putString("player", name(p.server, bankUser(p)));
        Net.toPlayer(p, r);
    }

    private static void toast(ServerPlayer p, String text) {
        toast(p, "bank", text);
    }

    /** Démarches ANTS (carte d'identité, permis, amendes) : notifiées sous l'icône ANTS, pas CréditCraft. */
    private static void toastAnts(ServerPlayer p, String text) {
        toast(p, "ants", text);
    }

    private static void toast(ServerPlayer p, String app, String text) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_msg");
        t.putString("app", app);
        t.putString("text", text);
        Net.toPlayer(p, t);
    }

    public static void handle(ServerPlayer p, CompoundTag t) {
        MinecraftServer s = p.server;
        PhoneData d = PhoneData.get(s);
        switch (t.getString("a")) {
            case "eco_sync" -> sync(p);
            case "eco_transfer" -> {
                long amt = t.getLong("amt");
                String to = byIban(d, t.getString("iban"));
                CompoundTag mine = account(d, bankUser(p));
                if (amt <= 0 || amt > 100_000_000_00L) {
                    toast(p, "Montant invalide");
                } else if (to == null) {
                    toast(p, "IBAN inconnu");
                } else if (to.equals(bankUser(p).toString())) {
                    toast(p, "Impossible de virer sur ton propre compte");
                } else if (balance(d, bankUser(p)) < amt) {
                    toast(p, "Solde insuffisant");
                } else {
                    String label = t.getString("label").trim();
                    if (label.length() > 40) label = label.substring(0, 40);
                    UUID dest = UUID.fromString(to);
                    String destName = name(s, dest);
                    credit(d, bankUser(p), -amt, "Virement à " + destName + (label.isEmpty() ? "" : " · " + label));
                    credit(d, dest, amt, "Virement de " + name(s, bankUser(p)) + (label.isEmpty() ? "" : " · " + label));
                    toast(p, "Virement effectué");
                    ServerPlayer o = s.getPlayerList().getPlayer(dest);
                    if (o != null) {
                        sync(o);
                        CompoundTag n = new CompoundTag();
                        n.putString("a", "eco_msg");
                        n.putString("app", "bank");
                        n.putString("text", "Virement reçu de " + com.minephone.compat.Names.of(p) + " : " + money(amt));
                        Net.toPlayer(o, n);
                    }
                }
                sync(p);
            }
            case "eco_id_create" -> {
                if (!identity(d, p.getUUID()).getString("nom").isEmpty()) {
                    toastAnts(p, "Tu as déjà une carte d'identité");
                    sync(p);
                    return;
                }
                for (String f : new String[]{"nom", "prenom", "naissance", "lieu", "sexe", "taille"}) {
                    String v = t.getString(f).trim();
                    if (v.isEmpty() || v.length() > 32) {
                        toastAnts(p, "Formulaire incomplet");
                        return;
                    }
                }
                createIdentity(p, t.getString("prenom").trim(), t.getString("nom").trim(), t.getString("naissance").trim(),
                        t.getString("lieu").trim(), t.getString("sexe").trim(), t.getString("taille").trim(), true);
                toastAnts(p, "Carte d'identité créée : la carte t'a été remise");
                sync(p);
            }
            case "eco_permit" -> ServerPermit.request(p);
            case "eco_permit_duplicate" -> {
                CompoundTag pm = ServerPermit.permit(d, p.getUUID());
                if (pm.isEmpty() || !pm.getBoolean("valid")) return;
                ServerPermit.giveCard(p, pm);
                toastAnts(p, "Duplicata du permis remis");
            }
            case "eco_id_duplicate" -> {
                CompoundTag id = identity(d, p.getUUID());
                if (id.getString("nom").isEmpty()) return;
                giveCard(p, id);
                toastAnts(p, "Duplicata de la carte d'identité remis");
            }
            case "eco_fine_pay" -> {
                long id = t.getLong("id");
                CompoundTag a = account(d, p.getUUID());
                for (Tag x : fines(d, p.getUUID())) {
                    CompoundTag f = (CompoundTag) x;
                    if (f.getLong("id") != id || f.getBoolean("paid")) continue;
                    if (balance(d, p.getUUID()) < f.getLong("amt")) {
                        toastAnts(p, "Solde insuffisant");
                    } else {
                        credit(d, p.getUUID(), -f.getLong("amt"), "Amende ANTS · " + f.getString("motif"));
                        f.putBoolean("paid", true);
                        f.putLong("paidTs", System.currentTimeMillis());
                        toastAnts(p, "Amende payée");
                    }
                }
                d.setDirty();
                sync(p);
            }
            default -> {}
        }
    }

    /** Nom affiché (prénom + nom PersoManager si le personnage existe, sinon pseudo). */
    public static String name(MinecraftServer s, UUID id) {
        return com.minephone.compat.Names.of(s, id, "un joueur");
    }

    public static String money(long cents) {
        return String.format(java.util.Locale.FRENCH, "%,.2f €", cents / 100.0).replace(' ', ' ');
    }
}
