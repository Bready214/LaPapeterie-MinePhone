package com.minephone.client;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;

/**
 * Jeux à deux par le réseau téléphonique : le serveur relaie les messages au numéro de l'adversaire.
 * Messages : invite, accept, decline, state (état complet de la partie), quit.
 */
public final class GameNet {
    /** Messages reçus en attente : {g, from, k, d}. */
    public static final List<CompoundTag> INBOX = new ArrayList<>();
    /** Invitations reçues : {g, from}. */
    public static final List<CompoundTag> INVITES = new ArrayList<>();

    private GameNet() {}

    public static void send(String game, String to, String k, CompoundTag d) {
        CompoundTag t = ClientPhone.action("game");
        t.putString("to", to);
        t.putString("g", game);
        t.putString("k", k);
        t.put("d", d == null ? new CompoundTag() : d);
        Net.toServer(t);
    }

    public static void handle(CompoundTag t) {
        String k = t.getString("k"), g = t.getString("g"), from = t.getString("from");
        if (k.equals("invite")) {
            INVITES.removeIf(i -> i.getString("g").equals(g) && i.getString("from").equals(from));
            INVITES.add(t);
            var info = com.minephone.client.gui.Apps.ALL.get(g);
            ClientPhone.notify(g, info == null ? "Jeu" : info.name(), ClientPhone.name(from) + " te défie ! Ouvre le jeu pour accepter.");
            return;
        }
        INBOX.add(t);
    }

    /** Prochain message de ce jeu venant de ce numéro, ou null. */
    public static CompoundTag poll(String game, String from) {
        for (int i = 0; i < INBOX.size(); i++) {
            CompoundTag t = INBOX.get(i);
            if (t.getString("g").equals(game) && t.getString("from").equals(from)) return INBOX.remove(i);
        }
        return null;
    }

    public static void reset() {
        INBOX.clear();
        INVITES.clear();
    }
}
