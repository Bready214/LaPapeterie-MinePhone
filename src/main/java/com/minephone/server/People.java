package com.minephone.server;

import com.minephone.MinePhone;
import com.minephone.compat.EcoBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

/**
 * Changement de nom et révocation d'une personne.
 * <ul>
 *   <li>Nom changé : l'adresse MineMail particulière (prénom.nom@minemail.fr) change, et avec elle tous les comptes
 *       créés avec (MineGram, MineChats…), messages, abonnements, groupes… : toutes les données sont réécrites.</li>
 *   <li>Identité révoquée : tout ce qui concerne la personne est supprimé (carte d'identité, adresses e-mail et
 *       comptes créés avec, publications, messages, compte bancaire, entreprises, permis, amendes…).</li>
 * </ul>
 */
public final class People {
    /** Champs jamais réécrits : mot de passe et clé de hachage du mot de passe. */
    private static final Set<String> SKIP = Set.of("pass", "hk");
    /** Champs qui désignent l'auteur / le destinataire d'une entrée de liste : l'entrée part avec la personne. */
    private static final Set<String> OWNER_FIELDS = Set.of("f", "t", "from", "to", "uuid", "owner");

    private People() {}

    // ------------------------------------------------------------------ changement de nom

    /** Clé utilisée pour hacher le mot de passe d'un compte (l'adresse d'origine, même après un changement de nom). */
    static String hashKey(CompoundTag acc, String fallback) {
        return acc.contains("hk") ? acc.getString("hk") : fallback;
    }

    /** Adresses MineMail particulières d'un joueur qui correspondent à son ancien nom. */
    static List<String> personalEmails(PhoneData d, UUID player, String oldFirst, String oldLast) {
        String base = ServerMail.base(oldFirst, oldLast);
        List<String> out = new ArrayList<>();
        CompoundTag accs = ServerMail.sub(d, "acc");
        for (String email : accs.getAllKeys()) {
            CompoundTag a = accs.getCompound(email);
            if (!a.getString("uuid").equals(player.toString()) || !email.endsWith("@" + ServerMail.DOMAIN)) continue;
            String local = email.substring(0, email.indexOf('@'));
            if (a.getBoolean("perso") || local.equals(base) || local.matches(java.util.regex.Pattern.quote(base) + "\\d+")) out.add(email);
        }
        return out;
    }

    /**
     * Nouveau nom RP : l'adresse particulière suit le nom, partout (comptes, messages, groupes…),
     * la carte d'identité et le compte bancaire prennent le nouveau nom.
     * @return la nouvelle adresse (vide si le joueur n'avait pas d'adresse particulière)
     */
    public static String rename(ServerPlayer p, String oldFirst, String oldLast, String first, String last) {
        MinecraftServer s = p.server;
        PhoneData d = PhoneData.get(s);
        String full = (first + " " + last).trim();
        String result = "";
        for (String old : personalEmails(d, p.getUUID(), oldFirst, oldLast)) {
            String neu = ServerMail.freeAddress(d, ServerMail.base(first, last), old);
            if (!neu.equals(old)) {
                renameKey(s, d, old, neu);
                ServerMail.deliver(s, "securite@" + ServerMail.DOMAIN, neu, "Ton adresse a changé",
                        "Suite à ton changement de nom, ton adresse " + old + " devient " + neu + ".\n\n"
                                + "Tes comptes MineGram, MineChats et tes connexions aux sites suivent automatiquement. "
                                + "Ton mot de passe ne change pas.");
            }
            CompoundTag acc = ServerMail.sub(d, "acc").getCompound(neu);
            acc.putString("name", full);
            acc.putBoolean("perso", true);
            if (result.isEmpty()) result = neu;
        }
        // Carte d'identité (Info.gouv / ANTS) : même numéro, nouveau nom
        CompoundTag id = ServerEco.identity(d, p.getUUID());
        if (!id.isEmpty()) {
            id.putString("prenom", first);
            id.putString("nom", last.toUpperCase());
            refreshIdCards(p, id);
        }
        if (EcoBridge.present()) EcoBridge.rename(p.getUUID(), full);
        d.setDirty();
        ServerEco.sync(p);
        return result;
    }

    /** Remplace la carte d'identité physique du joueur par une carte au nouveau nom. */
    private static void refreshIdCards(ServerPlayer p, CompoundTag id) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var st = inv.getItem(i);
            if (st.getItem() != MinePhone.ID_CARD.get()) continue;
            CompoundTag cni = com.minephone.item.IdCardItem.data(st);
            if (cni.hasUUID("owner") && cni.getUUID("owner").equals(p.getUUID()))
                inv.setItem(i, com.minephone.item.IdCardItem.create(p.getUUID(), id));
        }
    }

    /** Renomme une clé de compte (adresse e-mail) dans toutes les données du téléphone. */
    static void renameKey(MinecraftServer s, PhoneData d, String old, String neu) {
        // Les mots de passe restent valides : on garde la clé de hachage d'origine.
        CompoundTag mail = ServerMail.sub(d, "acc").getCompound(old);
        if (!mail.isEmpty() && !mail.contains("hk")) mail.putString("hk", old);
        CompoundTag apps = ServerApps.accounts(d);
        for (String app : List.of("gram", "snap")) {
            CompoundTag a = apps.getCompound(app + ":" + old);
            if (!a.isEmpty() && !a.contains("hk")) a.putString("hk", app + old);
        }
        d.gram = (CompoundTag) rewrite(d.gram, old, neu);
        d.eco = (CompoundTag) rewrite(d.eco, old, neu);
        d.msgs = (ListTag) rewrite(d.msgs, old, neu);
        d.snaps = (ListTag) rewrite(d.snaps, old, neu);
        d.stories = (ListTag) rewrite(d.stories, old, neu);
        d.scores = (CompoundTag) rewrite(d.scores, old, neu);
        d.calls = (ListTag) rewrite(d.calls, old, neu);
        ServerMail.renameSessions(d, old, neu);
        ServerApps.renameSessions(d, old, neu);
        d.setDirty();
    }

    /** Remplace {@code old} par {@code neu} : valeur exacte, « app:old », ou une moitié d'une paire « a|b ». */
    static String mapStr(String v, String old, String neu) {
        if (v.equals(old)) return neu;
        int c = v.indexOf(':');
        if (c > 0 && v.substring(c + 1).equals(old)) return v.substring(0, c + 1) + neu;
        int bar = v.indexOf('|');
        if (bar > 0 && v.indexOf('|', bar + 1) < 0) {
            String a = v.substring(0, bar), b = v.substring(bar + 1);
            if (a.equals(old) || b.equals(old)) {
                a = a.equals(old) ? neu : a;
                b = b.equals(old) ? neu : b;
                return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
            }
        }
        return v;
    }

    static Tag rewrite(Tag t, String old, String neu) {
        if (t instanceof StringTag st) {
            String v = st.getAsString();
            String n = mapStr(v, old, neu);
            return n.equals(v) ? t : StringTag.valueOf(n);
        }
        if (t instanceof CompoundTag c) {
            for (String k : new ArrayList<>(c.getAllKeys())) {
                Tag v = c.get(k);
                Tag nv = SKIP.contains(k) ? v : rewrite(v, old, neu);
                String nk = mapStr(k, old, neu);
                if (!nk.equals(k)) {
                    c.remove(k);
                    c.put(nk, nv);
                } else if (nv != v) c.put(k, nv);
            }
            return c;
        }
        if (t instanceof ListTag l) {
            for (int i = 0; i < l.size(); i++) {
                Tag v = l.get(i);
                Tag nv = rewrite(v, old, neu);
                if (nv != v) l.set(i, nv);
            }
            return l;
        }
        return t;
    }

    // ------------------------------------------------------------------ révocation

    /** Toutes les clés qui désignent la personne : UUID, adresses e-mail, comptes « app:adresse ». */
    static Set<String> keysOf(PhoneData d, UUID player) {
        Set<String> keys = new HashSet<>();
        keys.add(player.toString());
        CompoundTag accs = ServerMail.sub(d, "acc");
        for (String email : accs.getAllKeys())
            if (accs.getCompound(email).getString("uuid").equals(player.toString())) keys.add(email);
        CompoundTag apps = ServerApps.accounts(d);
        for (String k : apps.getAllKeys()) {
            if (!apps.getCompound(k).getString("uuid").equals(player.toString())) continue;
            int c = k.indexOf(':');
            keys.add(c > 0 ? k.substring(c + 1) : k);
        }
        return keys;
    }

    static boolean matches(String v, Set<String> keys) {
        if (keys.contains(v)) return true;
        int c = v.indexOf(':');
        if (c > 0 && keys.contains(v.substring(c + 1))) return true;
        int bar = v.indexOf('|');
        return bar > 0 && (keys.contains(v.substring(0, bar)) || keys.contains(v.substring(bar + 1)));
    }

    /** Supprime tout ce qui appartient à ces clés ; renvoie false si {@code t} lui-même doit disparaître. */
    static boolean purge(Tag t, Set<String> keys) {
        if (t instanceof CompoundTag c) {
            for (String f : OWNER_FIELDS)
                if (c.contains(f, Tag.TAG_STRING) && keys.contains(c.getString(f))) return false;
            for (String k : new ArrayList<>(c.getAllKeys())) {
                if (matches(k, keys)) {
                    c.remove(k);
                    continue;
                }
                Tag v = c.get(k);
                if (v instanceof StringTag || SKIP.contains(k)) continue;
                if (!purge(v, keys)) c.remove(k);
            }
            return true;
        }
        if (t instanceof ListTag l) {
            l.removeIf(v -> (v instanceof StringTag st && matches(st.getAsString(), keys)) || !purge(v, keys));
            return true;
        }
        return true;
    }

    /** Joueurs dont l'identité a été révoquée hors ligne : leur personnage est effacé à la prochaine connexion. */
    static ListTag pending(PhoneData d) {
        if (!d.eco.contains("revokedPending")) d.eco.put("revokedPending", new ListTag());
        return d.eco.getList("revokedPending", Tag.TAG_STRING);
    }

    /**
     * Révocation : la personne disparait de tous les services. Son personnage (PersoManager) est effacé :
     * à sa prochaine connexion (ou tout de suite si elle est connectée) elle en crée un nouveau.
     */
    public static void revoke(MinecraftServer s, UUID player) {
        PhoneData d = PhoneData.get(s);
        Set<String> keys = keysOf(d, player);
        // Entreprises dont elle est propriétaire, et leurs comptes
        ServerBusiness.removeOwnedBy(s, d, player);
        // Groupes : elle en sort (les groupes devenus vides disparaissent)
        for (String g : new ArrayList<>(d.gram.getAllKeys()))
            if (g.startsWith("groups_")) d.gram.getList(g, Tag.TAG_COMPOUND).removeIf(x -> {
                purge(x, keys);
                ListTag m = ((CompoundTag) x).getList("m", Tag.TAG_STRING);
                // Créateur révoqué : le groupe passe au premier membre restant.
                if (keys.contains(((CompoundTag) x).getString("o")) && !m.isEmpty()) ((CompoundTag) x).putString("o", m.getString(0));
                return m.isEmpty();
            });
        purge(d.gram, keys);
        purge(d.eco, keys);
        purge(d.msgs, keys);
        purge(d.snaps, keys);
        purge(d.stories, keys);
        purge(d.scores, keys);
        purge(d.calls, keys);
        ServerMail.dropSessions(d, keys);
        ServerApps.dropSessions(d, keys);
        if (EcoBridge.present()) EcoBridge.close(player);
        ServerMail.sub(d, "pro").remove(player.toString());
        com.minephone.compat.FinesBridge.setPolice(s, player, false);
        ServerPlayer online = s.getPlayerList().getPlayer(player);
        if (online != null && resetCharacter(online)) {
            // personnage effacé tout de suite
        } else if (!pending(d).contains(StringTag.valueOf(player.toString()))) pending(d).add(StringTag.valueOf(player.toString()));
        d.setDirty();
        MinePhone.LOGGER.info("Identité révoquée : {} ({} clé(s) supprimée(s))", player, keys.size());
    }

    /** Efface le personnage PersoManager (s'il est installé) : l'éditeur de création s'ouvre. */
    static boolean resetCharacter(ServerPlayer p) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("persomanager")) return false;
        try {
            Class.forName("com.persomanager.ServerLogic").getMethod("resetCharacter", ServerPlayer.class).invoke(null, p);
            return true;
        } catch (Exception e) {
            MinePhone.LOGGER.warn("Réinitialisation du personnage impossible : {}", e.toString());
            return false;
        }
    }

    /** À la connexion : identité révoquée pendant l'absence du joueur ? (appelé par PersoManager) */
    public static boolean consumePendingReset(ServerPlayer p) {
        PhoneData d = PhoneData.get(p.server);
        boolean had = pending(d).removeIf(x -> x.getAsString().equals(p.getUUID().toString()));
        if (had) d.setDirty();
        return had;
    }
}
