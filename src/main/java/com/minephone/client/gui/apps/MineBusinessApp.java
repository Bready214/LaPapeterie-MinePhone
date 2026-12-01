package com.minephone.client.gui.apps;

import com.minephone.client.ClientBiz;
import com.minephone.client.ClientEco;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * MineBusiness : mes entreprises (compte, membres, ventes), demande de création, et validation des demandes
 * pour les admins / agents de la mairie.
 */
public class MineBusinessApp extends App {
    private static final int MAIN = 0xFF1F3A93, LIGHT = 0xFF3D5AC4;
    /** home, request, mod, biz */
    private String page = "home";
    /** Onglet de l'entreprise ouverte : compte, membres, ventes. */
    private String tab = "compte";
    private String bizId = "";
    private int scroll;
    private String error = "";
    private final TextField name = new TextField("Nom de l'entreprise");
    private final TextField act = new TextField("Activité (ex. station-service)");
    private final TextField amount = new TextField("Montant (€)");
    private final TextField member = new TextField("Pseudo du joueur à ajouter");
    private final TextField reason = new TextField("Motif (facultatif)");

    @Override
    public void open(String arg) {
        ClientBiz.request();
        ClientEco.request();
        name.maxLen = 32;
        act.maxLen = 48;
        amount.maxLen = 12;
        member.maxLen = 16;
        reason.maxLen = 80;
    }

    private void go(String p) {
        page = p;
        scroll = 0;
        error = "";
        os.focused = null;
    }

    @Override
    public boolean back() {
        if (!page.equals("home")) {
            go("home");
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    @Override
    public boolean lightStatus() {
        return true;
    }

    private int fieldBg() {
        return Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, Ui.bg());
        g.fill(x, y, x + w, y + TOP + 24, MAIN);
        Ui.scaled(g, "§lMineBusiness", x + 10, y + TOP + 6, 1.2f, 0xFFFFFFFF, false);
        if (!ClientBiz.loaded) {
            Ui.centered(g, "Chargement…", x + w / 2, y + h / 2, Ui.sub());
            return;
        }
        int top = y + TOP + 24;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int cy = top + 8 - scroll;
        cy = switch (page) {
            case "request" -> request(g, cy);
            case "mod" -> moderation(g, cy);
            case "biz" -> business(g, cy);
            default -> home(g, cy);
        };
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 10 - top)));
    }

    private int backLink(GuiGraphics g, int cy) {
        Ui.text(g, "‹ Retour", x + 8, cy, Ui.BLUE);
        os.hit(x, cy - 3, 60, 14, this::back);
        return cy + 16;
    }

    private int small(GuiGraphics g, String text, int cy) {
        for (String l : Ui.wrap(font, text, (int) ((w - 16) / 0.75f))) {
            Ui.scaled(g, l, x + 8, cy, 0.75f, Ui.sub(), false);
            cy += 8;
        }
        return cy;
    }

    // ---------- Accueil ----------

    private int home(GuiGraphics g, int cy) {
        int bw = (w - 24) / 2;
        button(g, "+ Créer", x + 8, cy, ClientBiz.mod ? bw : w - 16, 20, LIGHT, () -> {
            go("request");
            os.focused = name;
        });
        if (ClientBiz.mod) {
            int n = ClientBiz.pending.size();
            button(g, "Mairie" + (n > 0 ? " (" + n + ")" : ""), x + 16 + bw, cy, bw, 20, n > 0 ? Ui.ORANGE : 0xFF5A6070, () -> go("mod"));
        }
        cy += 28;
        Ui.text(g, "Mes entreprises", x + 8, cy, Ui.fg());
        cy += 12;
        if (ClientBiz.mine.isEmpty()) {
            cy = small(g, "Aucune entreprise. Fais une demande de création : la mairie l'étudiera.", cy + 2) + 4;
        }
        for (CompoundTag b : ClientBiz.mine) {
            Ui.roundRect(g, x + 6, cy, w - 12, 30, 7, Ui.card());
            g.drawString(font, Ui.clip(font, "§l" + b.getString("name"), w - 90), x + 12, cy + 5, Ui.fg(), false);
            Ui.scaled(g, Ui.clip(font, b.getString("act") + (b.getBoolean("boss") ? " · Patron" : " · Membre"), (int) ((w - 90) / 0.65f)),
                    x + 12, cy + 18, 0.65f, Ui.sub(), false);
            String m = ClientEco.money(b.getLong("bal"));
            g.drawString(font, m, x + w - 12 - font.width(m), cy + 11, 0xFF17A35E, false);
            String id = b.getString("id");
            os.hit(x + 6, cy, w - 12, 30, () -> {
                bizId = id;
                tab = "compte";
                go("biz");
            });
            cy += 34;
        }
        if (!ClientBiz.reqs.isEmpty()) {
            cy += 4;
            Ui.text(g, "Mes demandes", x + 8, cy, Ui.fg());
            cy += 12;
            for (CompoundTag r : ClientBiz.reqs) {
                boolean refused = r.getString("status").equals("refused");
                Ui.roundRect(g, x + 6, cy, w - 12, 26, 7, Ui.card());
                g.drawString(font, Ui.clip(font, r.getString("name"), w - 80), x + 12, cy + 4, Ui.fg(), false);
                String st = refused ? "Refusée" : "En attente";
                g.drawString(font, st, x + w - 12 - font.width(st), cy + 4, refused ? Ui.RED : Ui.ORANGE, false);
                String sub = refused && !r.getString("reason").isEmpty() ? "Motif : " + r.getString("reason") : r.getString("act");
                Ui.scaled(g, Ui.clip(font, sub, (int) ((w - 24) / 0.65f)), x + 12, cy + 16, 0.65f, Ui.sub(), false);
                cy += 30;
            }
        }
        return cy;
    }

    // ---------- Demande ----------

    private int request(GuiGraphics g, int cy) {
        cy = backLink(g, cy);
        Ui.scaled(g, "§lCréer une entreprise", x + 8, cy, 1.1f, Ui.fg(), false);
        cy += 16;
        cy = small(g, "Ta demande est envoyée à la mairie. Une fois acceptée, l'entreprise reçoit son propre compte bancaire.", cy) + 4;
        name.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 24;
        act.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 26;
        name.onEnter = v -> os.focused = act;
        act.onEnter = v -> submit();
        if (!error.isEmpty()) {
            Ui.text(g, error, x + 8, cy, Ui.RED);
            cy += 12;
        }
        button(g, "Envoyer la demande", x + 8, cy, w - 16, 20, LIGHT, this::submit);
        return cy + 28;
    }

    private void submit() {
        if (name.value.trim().length() < 2) error = "Nom trop court";
        else if (act.value.trim().length() < 2) error = "Activité obligatoire";
        else {
            CompoundTag t = new CompoundTag();
            t.putString("name", name.value.trim());
            t.putString("act", act.value.trim());
            ClientBiz.send("biz_request", t);
            name.value = "";
            act.value = "";
            go("home");
        }
    }

    // ---------- Mairie ----------

    private int moderation(GuiGraphics g, int cy) {
        cy = backLink(g, cy);
        Ui.scaled(g, "§lDemandes à traiter", x + 8, cy, 1.1f, Ui.fg(), false);
        cy += 16;
        reason.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 24;
        if (ClientBiz.pending.isEmpty()) Ui.text(g, "Aucune demande en attente", x + 10, cy + 2, Ui.sub());
        for (CompoundTag r : ClientBiz.pending) {
            Ui.roundRect(g, x + 6, cy, w - 12, 52, 7, Ui.card());
            g.drawString(font, Ui.clip(font, "§l" + r.getString("name"), w - 24), x + 12, cy + 4, Ui.fg(), false);
            Ui.scaled(g, Ui.clip(font, r.getString("act"), (int) ((w - 24) / 0.7f)), x + 12, cy + 15, 0.7f, Ui.sub(), false);
            Ui.scaled(g, Ui.clip(font, "Par " + r.getString("owner"), (int) ((w - 24) / 0.7f)), x + 12, cy + 24, 0.7f, Ui.sub(), false);
            int bw = (w - 30) / 2;
            String id = r.getString("id");
            button(g, "Accepter", x + 12, cy + 33, bw, 15, Ui.GREEN, () -> decide(id, true));
            button(g, "Refuser", x + 18 + bw, cy + 33, bw, 15, Ui.RED, () -> decide(id, false));
            cy += 56;
        }
        return cy;
    }

    private void decide(String id, boolean ok) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putBoolean("ok", ok);
        t.putString("reason", reason.value.trim());
        ClientBiz.send("biz_decide", t);
        reason.value = "";
    }

    // ---------- Entreprise ----------

    private int business(GuiGraphics g, int cy) {
        CompoundTag b = ClientBiz.find(bizId);
        if (b == null) {
            go("home");
            return cy;
        }
        cy = backLink(g, cy);
        Ui.roundRectV(g, x + 8, cy, w - 16, 54, 10, LIGHT, MAIN);
        Ui.scaled(g, Ui.clip(font, b.getString("name"), (int) ((w - 32) / 0.85f)), x + 16, cy + 7, 0.85f, 0xFFD6DEFF, false);
        Ui.scaled(g, "§l" + ClientEco.money(b.getLong("bal")), x + 16, cy + 20, 1.5f, 0xFFFFFFFF, false);
        Ui.scaled(g, Ui.clip(font, b.getString("iban").isEmpty() ? b.getString("act") : b.getString("iban"), (int) ((w - 32) / 0.6f)),
                x + 16, cy + 40, 0.6f, 0xFFD6DEFF, false);
        cy += 60;
        String[][] tabs = {{"compte", "Compte"}, {"membres", "Membres"}, {"ventes", "Ventes"}};
        int tw = (w - 16) / 3;
        for (int i = 0; i < 3; i++) {
            String id = tabs[i][0];
            boolean on = tab.equals(id);
            int tx = x + 8 + i * tw;
            Ui.roundRect(g, tx + 1, cy, tw - 2, 16, 6, on ? LIGHT : Ui.card());
            Ui.centered(g, tabs[i][1], tx + tw / 2, cy + 4, on ? 0xFFFFFFFF : Ui.fg());
            os.hit(tx, cy, tw, 16, () -> {
                tab = id;
                error = "";
                os.focused = null;
            });
        }
        cy += 22;
        return switch (tab) {
            case "membres" -> members(g, b, cy);
            case "ventes" -> sales(g, b, cy);
            default -> account(g, b, cy);
        };
    }

    private int account(GuiGraphics g, CompoundTag b, int cy) {
        amount.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
        cy += 22;
        if (!error.isEmpty()) {
            Ui.text(g, error, x + 8, cy, Ui.RED);
            cy += 12;
        }
        int bw = (w - 24) / 2;
        if (b.getBoolean("boss")) {
            button(g, "Vers mon compte", x + 8, cy, bw, 18, 0xFF17A35E, () -> money(b, "biz_withdraw", b.getLong("bal")));
            button(g, "Apport perso", x + 16 + bw, cy, bw, 18, LIGHT, () -> money(b, "biz_deposit", ClientEco.balance()));
        } else {
            button(g, "Apport depuis mon compte", x + 8, cy, w - 16, 18, LIGHT, () -> money(b, "biz_deposit", ClientEco.balance()));
        }
        cy += 24;
        Ui.text(g, "Opérations", x + 8, cy, Ui.fg());
        cy += 12;
        ListTag h = b.getList("hist", Tag.TAG_COMPOUND);
        if (h.isEmpty()) Ui.text(g, "Aucune opération", x + 10, cy + 2, Ui.sub());
        for (int i = h.size() - 1; i >= 0 && i >= h.size() - 50; i--) cy = line(g, h.getCompound(i), cy);
        return cy + 12;
    }

    private void money(CompoundTag b, String action, long max) {
        long cents = ClientEco.parse(amount.value);
        if (cents <= 0) error = "Montant invalide";
        else if (cents > max) error = "Solde insuffisant";
        else {
            error = "";
            CompoundTag t = new CompoundTag();
            t.putString("id", b.getString("id"));
            t.putLong("amt", cents);
            ClientBiz.send(action, t);
            amount.value = "";
            os.focused = null;
        }
    }

    private int line(GuiGraphics g, CompoundTag hh, int cy) {
        long amt = hh.getLong("amt");
        Ui.roundRect(g, x + 6, cy, w - 12, 24, 6, Ui.card());
        g.drawString(font, Ui.clip(font, hh.getString("label"), w - 80), x + 12, cy + 4, Ui.fg(), false);
        String date = new java.text.SimpleDateFormat("dd/MM HH:mm").format(new java.util.Date(hh.getLong("ts")));
        Ui.scaled(g, date, x + 12, cy + 15, 0.65f, Ui.sub(), false);
        String m = (amt > 0 ? "+" : "") + ClientEco.money(amt);
        g.drawString(font, m, x + w - 12 - font.width(m), cy + 8, amt > 0 ? 0xFF17A35E : Ui.fg(), false);
        return cy + 27;
    }

    private int members(GuiGraphics g, CompoundTag b, int cy) {
        boolean boss = b.getBoolean("boss");
        java.util.UUID me = net.minecraft.client.Minecraft.getInstance().player == null ? null
                : net.minecraft.client.Minecraft.getInstance().player.getUUID();
        for (Tag x0 : b.getList("members", Tag.TAG_COMPOUND)) {
            CompoundTag m = (CompoundTag) x0;
            Ui.roundRect(g, x + 6, cy, w - 12, 20, 6, Ui.card());
            g.drawString(font, Ui.clip(font, m.getString("name"), w - 90), x + 12, cy + 6, Ui.fg(), false);
            java.util.UUID who = m.getUUID("id");
            if (m.getBoolean("boss")) {
                g.drawString(font, "Patron", x + w - 12 - font.width("Patron"), cy + 6, Ui.sub(), false);
            } else if (boss || who.equals(me)) {
                String l = boss ? "Retirer" : "Quitter";
                g.drawString(font, l, x + w - 12 - font.width(l), cy + 6, Ui.RED, false);
                os.hit(x + w - 16 - font.width(l), cy, font.width(l) + 10, 20, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("id", b.getString("id"));
                    t.putUUID("who", who);
                    ClientBiz.send("biz_member_remove", t);
                });
            }
            cy += 23;
        }
        if (boss) {
            cy += 6;
            member.render(os, g, x + 8, cy, w - 16, 18, fieldBg());
            member.onEnter = v -> addMember(b);
            cy += 22;
            button(g, "Ajouter le membre", x + 8, cy, w - 16, 18, LIGHT, () -> addMember(b));
            cy += 24;
            cy = small(g, "Le joueur doit être connecté. Les membres peuvent voir le compte et faire des apports ; seul le patron peut retirer.", cy);
        }
        return cy + 8;
    }

    private void addMember(CompoundTag b) {
        if (member.value.trim().isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putString("id", b.getString("id"));
        t.putString("player", member.value.trim());
        ClientBiz.send("biz_member_add", t);
        member.value = "";
        os.focused = null;
    }

    private int sales(GuiGraphics g, CompoundTag b, int cy) {
        ListTag s = b.getList("sales", Tag.TAG_COMPOUND);
        long total = 0, today = 0;
        long dayStart = System.currentTimeMillis() - 24L * 3600 * 1000;
        int stations = 0;
        for (Tag t : s) {
            CompoundTag c = (CompoundTag) t;
            if (!c.getString("src").startsWith("station")) continue;
            stations++;
            total += c.getLong("amt");
            if (c.getLong("ts") > dayStart) today += c.getLong("amt");
        }
        Ui.text(g, "⛽ Stations-service", x + 8, cy, Ui.fg());
        cy += 12;
        Ui.roundRect(g, x + 6, cy, w - 12, 30, 7, Ui.card());
        Ui.scaled(g, "24 h", x + 12, cy + 5, 0.65f, Ui.sub(), false);
        g.drawString(font, ClientEco.money(today), x + 12, cy + 15, Ui.fg(), false);
        Ui.scaled(g, "Total (" + stations + " ventes)", x + w / 2, cy + 5, 0.65f, Ui.sub(), false);
        g.drawString(font, ClientEco.money(total), x + w / 2, cy + 15, Ui.fg(), false);
        cy += 36;
        if (stations == 0) {
            cy = small(g, "Aucune vente. Relie une station-service à cette entreprise (mod Véhicules) : chaque plein payé y sera crédité.", cy);
        }
        for (int i = s.size() - 1; i >= 0 && i >= s.size() - 50; i--) {
            CompoundTag c = s.getCompound(i);
            if (!c.getString("src").startsWith("station")) continue;
            CompoundTag l = c.copy();
            String src = c.getString("src").contains(":") ? c.getString("src").substring(c.getString("src").indexOf(':') + 1) : "";
            if (!src.isEmpty()) l.putString("label", src + " · " + c.getString("label"));
            cy = line(g, l, cy);
        }
        return cy + 8;
    }
}
