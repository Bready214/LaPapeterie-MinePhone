package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.VehClient;
import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import com.minephone.client.pc.Pc;
import com.minephone.client.pc.PcField;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * ANTS : avis de contravention (radars du mod Véhicules, payables par carte + code) et amendes de l'État,
 * état des titres. Espace agent : amendes de tous les joueurs, ajout, annulation, délai.
 */
public class AntsSite implements BrowserWin.Site {
    private final ConnectBox connect = new ConnectBox();
    private boolean agentTab;
    private long payId = -1;
    private String payKind = "";
    private final PcField pin = new PcField("Code de la carte").max(4), designate = new PcField("Pseudo du conducteur").max(16),
            fPlayer = new PcField("Pseudo").max(16), fMotif = new PcField("Motif").max(60), fAmt = new PcField("Montant").max(10);

    public String title() {
        return "ANTS - Mon espace";
    }

    @Override
    public String icon() {
        return "gov";
    }

    @Override
    public void opened(BrowserWin b) {
        ClientEco.request();
        pin.digits = true;
    }

    private static String date(long ts) {
        return new java.text.SimpleDateFormat("dd/MM/yy").format(new java.util.Date(ts));
    }

    public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
        int cy = GouvSite.header(g, x, y, w, "ANTS", "Agence Nationale des Titres Sécurisés") + 8;
        int mx = x + 16, mw = w - 32;
        if (!ClientEco.loaded) {
            Pc.text(g, "Chargement…", mx, cy, Sites.GRAY);
            return cy - y + 20;
        }
        if (!ClientEco.logged()) {
            cy = Sites.para(g, "Connectez-vous pour consulter vos amendes et vos titres.", mx, cy, mw, Sites.GRAY) + 6;
            cy += connect.render(os, g, mx, cy, mw, GouvSite.BLUE, "l'ANTS et Info.gouv");
            return cy - y + 20;
        }
        ConnectBox.connected(os, g, mx, cy, mw, GouvSite.BLUE);
        cy += 12;
        boolean agent = ClientEco.role.equals("agent");
        if (!ClientEco.admin && cgTab) cgTab = false;
        if (agent || ClientEco.admin) {
            boolean mine = !agentTab && !cgTab;
            Sites.btn(os, g, "Mon espace", mx, cy, 70, 14, mine ? GouvSite.BLUE : 0xFFEEEEEE, mine ? 0xFFFFFFFF : Sites.TEXT, () -> {
                agentTab = false;
                cgTab = false;
            });
            int bx = mx + 74;
            if (agent) {
                Sites.btn(os, g, "Espace agent", bx, cy, 80, 14, agentTab ? GouvSite.BLUE : 0xFFEEEEEE, agentTab ? 0xFFFFFFFF : Sites.TEXT, () -> {
                    agentTab = true;
                    cgTab = false;
                    ClientEco.send("pro_ants_list", new CompoundTag());
                });
                bx += 84;
            }
            if (ClientEco.admin) {
                Sites.btn(os, g, "Cartes grises (admin)", bx, cy, 110, 14, cgTab ? GouvSite.BLUE : 0xFFEEEEEE, cgTab ? 0xFFFFFFFF : Sites.TEXT, () -> {
                    cgTab = true;
                    agentTab = false;
                    ClientEco.send("pro_cg_list", new CompoundTag());
                });
            }
            cy += 20;
        }
        if (ClientEco.admin && cgTab) return cgView(os, g, y, mx, cy, mw);
        if (agent && agentTab) return agentView(b, os, g, x, y, mx, cy, mw);
        return playerView(b, os, g, x, y, mx, cy, mw);
    }

    // ---------- Admin : cartes grises ----------

    private boolean cgTab;
    private String cgConfirm = "";

    private int cgView(ComputerScreen os, GuiGraphics g, int y, int mx, int cy, int mw) {
        CompoundTag data = ClientEco.cg;
        Pc.scaled(g, "§lCartes grises émises", mx, cy, 1.1f, Sites.TEXT);
        Sites.btn(os, g, "Actualiser", mx + mw - 60, cy - 2, 60, 12, 0xFFEEEEEE, Sites.TEXT, () -> ClientEco.send("pro_cg_list", new CompoundTag()));
        cy += 16;
        if (!data.getBoolean("veh")) {
            return Sites.para(g, "Le mod La Papeterie - Véhicules n'est pas installé sur le serveur.", mx, cy, mw, Sites.GRAY) - y + 16;
        }
        var list = data.getList("list", net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (list.isEmpty()) return Sites.para(g, "Aucune carte grise émise.", mx, cy, mw, Sites.GRAY) - y + 16;
        int c1 = mx + 4, c2 = mx + 74, c3 = mx + 74 + (mw - 210) / 2, c4 = mx + mw - 130;
        Pc.scaled(g, "§lPlaque", c1, cy, 0.7f, Sites.GRAY);
        Pc.scaled(g, "§lModèle", c2, cy, 0.7f, Sites.GRAY);
        Pc.scaled(g, "§lTitulaire", c3, cy, 0.7f, Sites.GRAY);
        Pc.scaled(g, "§lDate", c4, cy, 0.7f, Sites.GRAY);
        cy += 10;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag r = list.getCompound(i);
            String plate = r.getString("plate");
            g.fill(mx, cy + 14, mx + mw, cy + 15, Sites.LINE);
            Pc.text(g, "§l" + plate, c1, cy + 3, Sites.TEXT);
            Pc.text(g, Pc.clip(r.getString("model"), c3 - c2 - 6), c2, cy + 3, Sites.TEXT);
            Pc.text(g, Pc.clip(r.getString("owner"), c4 - c3 - 6), c3, cy + 3, Sites.TEXT);
            Pc.scaled(g, date(r.getLong("date")), c4, cy + 4, 0.7f, Sites.GRAY);
            boolean conf = cgConfirm.equals(plate);
            Sites.btn(os, g, conf ? "Confirmer" : "Supprimer", mx + mw - 54, cy + 1, 54, 12, conf ? 0xFFE1000F : 0xFFEEEEEE,
                    conf ? 0xFFFFFFFF : 0xFFE1000F, () -> {
                        if (cgConfirm.equals(plate)) {
                            CompoundTag t = new CompoundTag();
                            t.putString("plate", plate);
                            ClientEco.send("pro_cg_delete", t);
                            cgConfirm = "";
                        } else cgConfirm = plate;
                    });
            cy += 16;
        }
        return cy - y + 16;
    }

    // ---------- Joueur ----------

    private int playerView(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int mx, int cy, int mw) {
        long due = ClientEco.unpaidTotal();
        int cw = (mw - 12) / 3;
        String[][] tiles = {
                {"Montant à payer", due > 0 ? ClientEco.money(due) : "Rien à payer"},
                {"Permis de conduire", ClientEco.permit.isEmpty() ? "Aucun" : ClientEco.hasPermit() ? ClientEco.permit.getInt("points") + "/12 points" : "Annulé"},
                {"Solde CréditCraft", ClientEco.money(ClientEco.balance())}};
        for (int i = 0; i < 3; i++) {
            int tx = mx + i * (cw + 6);
            Sites.box(g, tx, cy, cw, 34, 0xFFF5F5FE, GouvSite.BLUE);
            Pc.scaled(g, tiles[i][0], tx + 6, cy + 6, 0.65f, Sites.GRAY);
            Pc.text(g, Pc.clip(tiles[i][1], cw - 10), tx + 6, cy + 18, i == 0 && due > 0 ? GouvSite.RED : GouvSite.BLUE);
        }
        cy += 44;
        // Permis de conduire
        Pc.scaled(g, "§lMon permis de conduire", mx, cy, 1.1f, Sites.TEXT);
        cy += 16;
        if (ClientEco.hasPermit()) {
            int cw2 = Math.min(220, mw);
            cy = GouvSite.licenseCard(g, ClientEco.permit, mx, cy, cw2) + 6;
            Sites.btn(os, g, "Obtenir un duplicata", mx, cy, 110, 13, 0xFFEEEEEE, Sites.TEXT,
                    () -> ClientEco.send("eco_permit_duplicate", new CompoundTag()));
            cy += 18;
            var log = ClientEco.permit.getList("log", Tag.TAG_COMPOUND);
            for (int i = log.size() - 1; i >= Math.max(0, log.size() - 5); i--) {
                CompoundTag e = log.getCompound(i);
                Pc.scaled(g, date(e.getLong("ts")) + " · " + e.getInt("pts") + " pts · " + e.getString("reason"), mx + 4, cy, 0.65f, GouvSite.RED);
                cy += 9;
            }
        } else {
            String txt = ClientEco.permit.isEmpty()
                    ? "Vous n'avez pas de permis. Sans permis valide, impossible de conduire ou de demander une carte grise."
                    : "Votre permis a été annulé (plus de points). Vous devez le repasser.";
            cy = Sites.para(g, txt, mx, cy, mw, ClientEco.permit.isEmpty() ? Sites.GRAY : GouvSite.RED) + 4;
            if (!ClientEco.hasId()) cy = Sites.para(g, "Il faut d'abord une carte d'identité (Info.gouv).", mx, cy, mw, Sites.GRAY) + 4;
            Sites.btn(os, g, "Demander mon permis · 250,00 €", mx, cy, 170, 16, GouvSite.BLUE, 0xFFFFFFFF,
                    () -> ClientEco.send("eco_permit", new CompoundTag()));
            cy += 20;
            cy = Sites.para(g, "12 points à la délivrance. Excès de vitesse : moins de 20 km/h -1 pt, 20 à 29 -2 pts, 30 à 39 -3 pts, "
                    + "40 à 49 -4 pts, 50 et plus -6 pts. Annulation à 0 point.",
                    mx, cy, mw, Sites.GRAY) + 4;
        }
        cy += 6;
        // Avis de contravention (radars)
        Pc.scaled(g, "§lAvis de contravention", mx, cy, 1.1f, Sites.TEXT);
        cy += 16;
        if (ClientEco.vfines.isEmpty()) {
            cy = Sites.para(g, VehClient.present() ? "Aucun avis de contravention à votre nom." : "Service des radars indisponible.", mx, cy, mw, Sites.GRAY) + 4;
        }
        for (CompoundTag f : ClientEco.vfines) {
            boolean open = f.getBoolean("open");
            long id = f.getLong("id");
            boolean sel = payId == id && payKind.startsWith("v");
            int bh = sel ? 52 : 30;
            Sites.box(g, mx, cy, mw, bh, 0xFFFFFFFF, Sites.LINE);
            Pc.text(g, "N° " + id + "  ·  " + f.getString("plate") + "  ·  " + f.getInt("speed") + " km/h (limite " + f.getInt("limit") + ")",
                    mx + 6, cy + 4, Sites.TEXT);
            Pc.scaled(g, date(f.getLong("ts")) + " · " + f.getString("model") + " · " + f.getString("label"), mx + 6, cy + 16, 0.65f, Sites.GRAY);
            Pc.text(g, ClientEco.money(f.getLong("amt")), mx + mw - 120, cy + 4, open ? GouvSite.RED : 0xFF2E7D32);
            if (open) {
                Sites.btn(os, g, "Payer", mx + mw - 56, cy + 3, 50, 12, GouvSite.BLUE, 0xFFFFFFFF, () -> {
                    payId = sel && payKind.equals("vpay") ? -1 : id;
                    payKind = "vpay";
                    pin.value = "";
                    os.focused = pin;
                });
                Sites.btn(os, g, "Désigner", mx + mw - 56, cy + 16, 50, 11, 0xFFEEEEEE, Sites.TEXT, () -> {
                    payId = sel && payKind.equals("vdes") ? -1 : id;
                    payKind = "vdes";
                    designate.value = "";
                    os.focused = designate;
                });
            }
            if (sel) {
                if (payKind.equals("vpay")) {
                    pin.secret = true;
                    Pc.scaled(g, "Carte bancaire sur vous + code :", mx + 6, cy + 34, 0.7f, Sites.TEXT);
                    pin.onEnter = v -> pay(id);
                    pin.render(os, g, mx + 130, cy + 31, 60, 14);
                    Sites.btn(os, g, "Valider", mx + 196, cy + 31, 50, 14, GouvSite.BLUE, 0xFFFFFFFF, () -> pay(id));
                } else {
                    Pc.scaled(g, "Conducteur au volant :", mx + 6, cy + 34, 0.7f, Sites.TEXT);
                    designate.onEnter = v -> {
                        VehClient.designate(id, v.trim());
                        payId = -1;
                    };
                    designate.render(os, g, mx + 100, cy + 31, 90, 14);
                    Sites.btn(os, g, "Désigner", mx + 196, cy + 31, 50, 14, GouvSite.BLUE, 0xFFFFFFFF, () -> {
                        VehClient.designate(id, designate.value.trim());
                        payId = -1;
                    });
                }
            }
            cy += bh + 4;
        }
        String vm = VehClient.lastMessage();
        if (!vm.isEmpty()) cy = Sites.para(g, vm, mx, cy, mw, GouvSite.BLUE) + 4;
        // Amendes de l'État (agents)
        cy += 4;
        Pc.scaled(g, "§lAutres amendes", mx, cy, 1.1f, Sites.TEXT);
        cy += 16;
        if (ClientEco.fines.isEmpty()) cy = Sites.para(g, "Aucune amende.", mx, cy, mw, Sites.GRAY) + 4;
        for (int i = ClientEco.fines.size() - 1; i >= 0; i--) {
            CompoundTag f = ClientEco.fines.get(i);
            Sites.box(g, mx, cy, mw, 22, 0xFFFFFFFF, Sites.LINE);
            Pc.text(g, Pc.clip(f.getString("motif"), mw - 190), mx + 6, cy + 3, Sites.TEXT);
            Pc.scaled(g, date(f.getLong("ts")) + (f.getString("agent").isEmpty() ? "" : " · agent " + f.getString("agent")), mx + 6, cy + 13, 0.6f, Sites.GRAY);
            Pc.text(g, ClientEco.money(f.getLong("amt")), mx + mw - 120, cy + 7, f.getBoolean("paid") ? 0xFF2E7D32 : GouvSite.RED);
            if (f.getBoolean("paid")) Pc.scaled(g, "§2Payée", mx + mw - 50, cy + 8, 0.7f, Sites.TEXT);
            else {
                long id = f.getLong("id");
                Sites.btn(os, g, "Payer", mx + mw - 56, cy + 5, 50, 12, GouvSite.BLUE, 0xFFFFFFFF, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putLong("id", id);
                    ClientEco.send("eco_fine_pay", t);
                });
            }
            cy += 26;
        }
        cy = Sites.para(g, "Les « autres amendes » sont prélevées sur votre compte CréditCraft.", mx, cy + 2, mw, Sites.GRAY) + 6;
        Sites.link(os, g, b, "Mes papiers d'identité sur Info.gouv ›", "info.gouv.fr", mx, cy + 2, GouvSite.BLUE);
        return cy - y + 24;
    }

    private void pay(long id) {
        if (pin.value.length() != 4) return;
        VehClient.pay(id, pin.value);
        pin.value = "";
        payId = -1;
    }

    // ---------- Agent ----------

    private int agentView(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int mx, int cy, int mw) {
        CompoundTag data = ClientEco.agent;
        // Nouvelle amende
        Sites.box(g, mx, cy, mw, 46, 0xFFF5F5FE, GouvSite.BLUE);
        Pc.scaled(g, "§lDresser une amende", mx + 6, cy + 5, 0.9f, GouvSite.BLUE);
        int fx = mx + 6, fy = cy + 18, third = (mw - 70) / 3;
        fPlayer.render(os, g, fx, fy, third - 4, 14);
        fMotif.render(os, g, fx + third, fy, third + 20, 14);
        fAmt.render(os, g, fx + third * 2 + 24, fy, third - 28, 14);
        Sites.btn(os, g, "Émettre", mx + mw - 58, fy, 52, 14, GouvSite.RED, 0xFFFFFFFF, () -> {
            long cents = ClientEco.parse(fAmt.value);
            if (fPlayer.value.isBlank() || fMotif.value.isBlank() || cents <= 0) return;
            CompoundTag t = new CompoundTag();
            t.putString("player", fPlayer.value.trim());
            t.putString("motif", fMotif.value.trim());
            t.putLong("amt", cents);
            ClientEco.send("pro_fine_add", t);
            fMotif.value = fAmt.value = "";
        });
        cy += 54;
        // Avis radars
        Pc.scaled(g, "§lAvis de contravention (radars)", mx, cy, 1f, Sites.TEXT);
        Sites.btn(os, g, "Actualiser", mx + mw - 60, cy - 2, 60, 12, 0xFFEEEEEE, Sites.TEXT, () -> ClientEco.send("pro_ants_list", new CompoundTag()));
        cy += 14;
        var vl = data.getList("vfines", Tag.TAG_COMPOUND);
        if (vl.isEmpty()) cy = Sites.para(g, VehClient.present() ? "Aucun avis." : "Mod Véhicules absent.", mx, cy, mw, Sites.GRAY) + 4;
        for (int i = vl.size() - 1; i >= 0; i--) {
            CompoundTag f = vl.getCompound(i);
            boolean open = f.getBoolean("open");
            Sites.box(g, mx, cy, mw, 22, 0xFFFFFFFF, Sites.LINE);
            String who = f.getString("holder").isEmpty() ? "§c(à identifier)" : f.getString("holder");
            Pc.scaled(g, "N° " + f.getLong("id") + " · " + who + " §r· " + f.getString("plate") + " · " + f.getInt("speed") + "/" + f.getInt("limit") + " km/h",
                    mx + 6, cy + 3, 0.7f, Sites.TEXT);
            Pc.scaled(g, date(f.getLong("ts")) + " · conducteur : " + f.getString("driver") + " · " + f.getString("label") + " · "
                    + ClientEco.money(f.getLong("amt")), mx + 6, cy + 13, 0.6f, Sites.GRAY);
            if (open) {
                long id = f.getLong("id");
                Sites.btn(os, g, "+3 j", mx + mw - 82, cy + 5, 30, 12, 0xFFEEEEEE, Sites.TEXT, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putLong("id", id);
                    ClientEco.send("pro_vfine_extend", t);
                });
                Sites.btn(os, g, "Annuler", mx + mw - 48, cy + 5, 44, 12, GouvSite.RED, 0xFFFFFFFF, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putLong("id", id);
                    ClientEco.send("pro_vfine_cancel", t);
                });
            }
            cy += 25;
        }
        // Joueurs et amendes de l'État
        cy += 6;
        Pc.scaled(g, "§lCitoyens", mx, cy, 1f, Sites.TEXT);
        cy += 14;
        var people = data.getList("people", Tag.TAG_COMPOUND);
        if (people.isEmpty()) cy = Sites.para(g, "Aucun dossier.", mx, cy, mw, Sites.GRAY) + 4;
        for (Tag t0 : people) {
            CompoundTag p = (CompoundTag) t0;
            var fl = p.getList("fines", Tag.TAG_COMPOUND);
            long open = 0;
            for (Tag x0 : fl) if (!((CompoundTag) x0).getBoolean("paid")) open += ((CompoundTag) x0).getLong("amt");
            Sites.box(g, mx, cy, mw, 16, 0xFFF7F7F7, Sites.LINE);
            Pc.text(g, "§l" + p.getString("name"), mx + 6, cy + 4, Sites.TEXT);
            Pc.scaled(g, (p.getCompound("id").getString("nom").isEmpty() ? "Sans carte d'identité" : "CNI " + p.getCompound("id").getString("numero"))
                    + " · impayé : " + ClientEco.money(open), mx + 110, cy + 5, 0.65f, Sites.GRAY);
            cy += 18;
            for (Tag x0 : fl) {
                CompoundTag f = (CompoundTag) x0;
                Pc.scaled(g, "• " + Pc.clip(f.getString("motif"), 150) + " · " + ClientEco.money(f.getLong("amt"))
                        + (f.getBoolean("paid") ? " §2(payée)" : ""), mx + 10, cy + 2, 0.7f, Sites.TEXT);
                if (!f.getBoolean("paid")) {
                    String uuid = p.getString("uuid");
                    long id = f.getLong("id");
                    Sites.btn(os, g, "Annuler", mx + mw - 48, cy, 44, 11, 0xFFEEEEEE, Sites.TEXT, () -> {
                        CompoundTag t = new CompoundTag();
                        t.putString("uuid", uuid);
                        t.putLong("id", id);
                        ClientEco.send("pro_fine_cancel", t);
                    });
                }
                cy += 13;
            }
            cy += 4;
        }
        return cy - y + 20;
    }
}
