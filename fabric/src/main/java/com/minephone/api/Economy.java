package com.minephone.api;

import com.minephone.server.PhoneData;
import com.minephone.server.ServerEco;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * API publique pour les autres mods (économie, police…) : banque CréditCraft, amendes ANTS,
 * identité Info.gouv. Montants en centimes. À appeler côté serveur.
 */
public final class Economy {
    private Economy() {}

    public static long balance(MinecraftServer s, UUID player) {
        return ServerEco.balance(PhoneData.get(s), player);
    }

    public static String iban(MinecraftServer s, UUID player) {
        return ServerEco.account(PhoneData.get(s), player).getString("iban");
    }

    /** Crédite (ou débite si négatif) le compte, avec un libellé d'historique. */
    public static void deposit(MinecraftServer s, UUID player, long cents, String label) {
        ServerEco.credit(PhoneData.get(s), player, cents, label);
        refresh(s, player);
    }

    /** Retire si le solde suffit ; renvoie false sinon. */
    public static boolean withdraw(MinecraftServer s, UUID player, long cents, String label) {
        if (balance(s, player) < cents) return false;
        deposit(s, player, -cents, label);
        return true;
    }

    /** Ajoute une amende (visible sur le site de l'ANTS). Renvoie son identifiant. */
    public static long addFine(MinecraftServer s, UUID player, String motif, long cents, String agent) {
        PhoneData d = PhoneData.get(s);
        CompoundTag f = new CompoundTag();
        long id = d.id();
        f.putLong("id", id);
        f.putString("motif", motif);
        f.putLong("amt", cents);
        f.putString("agent", agent == null ? "" : agent);
        f.putLong("ts", System.currentTimeMillis());
        ServerEco.fines(d, player).add(f);
        d.setDirty();
        com.minephone.server.ServerMail.toPlayer(s, player, "amendes@ants.gouv.fr", "Avis d'amende : " + ServerEco.money(cents),
                "Une amende de " + ServerEco.money(cents) + " a été dressée à votre nom.\nMotif : " + motif
                        + (agent == null || agent.isEmpty() ? "" : "\nAgent : " + agent)
                        + "\n\nRéglez-la sur ants.gouv.fr (Autres amendes).");
        refresh(s, player);
        return id;
    }

    public static boolean isFinePaid(MinecraftServer s, UUID player, long id) {
        for (Tag x : ServerEco.fines(PhoneData.get(s), player))
            if (((CompoundTag) x).getLong("id") == id) return ((CompoundTag) x).getBoolean("paid");
        return false;
    }

    /** Carte d'identité (vide si non créée) : nom, prenom, naissance, lieu, sexe, taille, numero. */
    public static CompoundTag identity(MinecraftServer s, UUID player) {
        return ServerEco.identity(PhoneData.get(s), player).copy();
    }

    private static void refresh(MinecraftServer s, UUID player) {
        ServerPlayer p = s.getPlayerList().getPlayer(player);
        if (p != null) ServerEco.sync(p);
    }
}
