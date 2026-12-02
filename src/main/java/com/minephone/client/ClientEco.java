package com.minephone.client;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/** Banque, identité et amendes du joueur (reçues du serveur). */
public final class ClientEco {
    public static CompoundTag bank = new CompoundTag();
    public static CompoundTag id = new CompoundTag();
    public static final List<CompoundTag> fines = new ArrayList<>();
    public static String player = "";
    public static String lastMsg = "";
    public static long lastMsgAt;
    public static boolean loaded, ecoMod;
    /** Permis de conduire (vide si aucun). */
    public static CompoundTag permit = new CompoundTag();

    public static boolean hasPermit() {
        return !permit.isEmpty() && permit.getBoolean("valid") && permit.getInt("points") > 0;
    }
    /** Avis de contravention du mod Véhicules adressés au joueur. */
    public static final List<CompoundTag> vfines = new ArrayList<>();
    /** Session MineConnect / MineMail. */
    public static String email = "", role = "", allowed = "";
    public static final List<CompoundTag> inbox = new ArrayList<>(), sent = new ArrayList<>();
    /** Données des espaces pro (agent, banquier). */
    public static CompoundTag agent = new CompoundTag(), banker = new CompoundTag(), cg = new CompoundTag();
    /** Administrateur du serveur (permission 2). */
    public static boolean admin;

    private ClientEco() {}

    private static boolean hooked;

    public static void request() {
        if (!hooked) {
            hooked = true;
            VehClient.install();
        }
        CompoundTag t = new CompoundTag();
        t.putString("a", "eco_sync");
        Net.toServer(t);
    }

    public static void send(String a, CompoundTag t) {
        t.putString("a", a);
        Net.toServer(t);
    }

    static void update(CompoundTag t) {
        bank = t.getCompound("bank");
        id = t.getCompound("id");
        player = t.getString("player");
        fines.clear();
        for (Tag x : t.getList("fines", Tag.TAG_COMPOUND)) fines.add((CompoundTag) x);
        vfines.clear();
        for (Tag x : t.getList("vfines", Tag.TAG_COMPOUND)) vfines.add((CompoundTag) x);
        ecoMod = t.getBoolean("eco");
        admin = t.getBoolean("admin");
        permit = t.getCompound("permit");
        email = t.getString("email");
        role = t.getString("role");
        allowed = t.getString("allowed");
        inbox.clear();
        for (Tag x : t.getList("inbox", Tag.TAG_COMPOUND)) inbox.add(0, (CompoundTag) x);
        sent.clear();
        for (Tag x : t.getList("sent", Tag.TAG_COMPOUND)) sent.add(0, (CompoundTag) x);
        loaded = true;
    }

    static void message(String text) {
        message("bank", text);
    }

    static void message(String app, String text) {
        lastMsg = text;
        lastMsgAt = System.currentTimeMillis();
        Banners.push(app, switch (app) {
            case "ants" -> "ANTS";
            case "bank", "creditcraft" -> "CréditCraft";
            case "mail" -> "MineMail";
            case "settings" -> "Réglages";
            default -> com.minephone.client.gui.Apps.name(app);
        }, text);
    }

    public static long balance() {
        return bank.getLong("bal");
    }

    public static String iban() {
        return bank.getString("iban");
    }

    public static List<CompoundTag> history() {
        List<CompoundTag> l = new ArrayList<>();
        ListTag h = bank.getList("hist", Tag.TAG_COMPOUND);
        for (int i = h.size() - 1; i >= 0; i--) l.add(h.getCompound(i));
        return l;
    }

    /** Solde juste après l'opération n° i de {@link #history()} (la plus récente en 0). */
    public static long balanceAfter(int i) {
        var h = history();
        long b = balance();
        for (int k = 0; k < i && k < h.size(); k++) b -= h.get(k).getLong("amt");
        return b;
    }

    public static boolean hasId() {
        return !id.getString("nom").isEmpty();
    }

    static void pro(CompoundTag t) {
        if (t.getString("kind").equals("cg")) cg = t;
        else if (t.getString("kind").equals("agent")) agent = t;
        else banker = t;
    }

    public static boolean logged() {
        return !email.isEmpty();
    }

    public static int unread() {
        int n = 0;
        for (CompoundTag m : inbox) if (!m.getBoolean("read")) n++;
        return n;
    }

    public static long unpaidTotal() {
        long s = 0;
        for (CompoundTag f : vfines) if (f.getBoolean("open")) s += f.getLong("amt");
        for (CompoundTag f : fines) if (!f.getBoolean("paid")) s += f.getLong("amt");
        return s;
    }

    public static String money(long cents) {
        return String.format(java.util.Locale.FRENCH, "%,.2f €", cents / 100.0).replace(' ', ' ').replace(' ', ' ');
    }

    /** Montant saisi (« 12,50 » ou « 12.5 ») en centimes, -1 si invalide. */
    public static long parse(String s) {
        try {
            double v = Double.parseDouble(s.trim().replace(',', '.').replace(" ", "").replace("€", ""));
            return v <= 0 ? -1 : Math.round(v * 100);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
