package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import com.minephone.client.pc.Pc;
import com.minephone.client.pc.PcField;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** CréditCraft : banque en ligne (solde, RIB, virements, historique). */
public class BankSite implements BrowserWin.Site {
    public static final int GREEN = 0xFF0E7C47, DARK = 0xFF0A5A34;
    private final PcField iban = new PcField("FR76 …").max(40), amount = new PcField("0,00").max(12),
            label = new PcField("Libellé (facultatif)").max(40);
    private String error = "";

    public String title() {
        return "CréditCraft - Mes comptes";
    }

    @Override
    public String icon() {
        return "bank";
    }

    @Override
    public void opened(BrowserWin b) {
        ClientEco.request();
    }

    public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
        g.fill(x, y, x + w, y + 30, GREEN);
        Pc.icon(g, "bank", x + 12, y + 7, 16);
        Pc.scaled(g, "§lCréditCraft", x + 34, y + 9, 1.3f, 0xFFFFFFFF);
        Pc.scaled(g, "La banque des bâtisseurs", x + 34, y + 21, 0.55f, 0xFFCDEFD9);
        Pc.text(g, ClientEco.player, x + w - 12 - Pc.font().width(ClientEco.player), y + 11, 0xFFFFFFFF);
        int cy = y + 40, mx = x + 16, mw = w - 32;
        if (!ClientEco.loaded) {
            Pc.text(g, "Connexion sécurisée…", mx, cy, Sites.GRAY);
            return 60;
        }
        Sites.btn(os, g, "Mes comptes", mx + mw - 160, cy, 74, 13, pro ? 0xFFEEEEEE : GREEN, pro ? Sites.TEXT : 0xFFFFFFFF, () -> pro = false);
        Sites.btn(os, g, "Espace banquier", mx + mw - 82, cy, 82, 13, pro ? GREEN : 0xFFEEEEEE, pro ? 0xFFFFFFFF : Sites.TEXT, () -> {
            pro = true;
            ClientEco.send("pro_bank_list", new CompoundTag());
        });
        if (pro) return banker(os, g, x, y, mx, cy + 20, mw);
        Pc.scaled(g, "§lBonjour " + ClientEco.player, mx, cy, 1.2f, Sites.TEXT);
        cy += 18;
        // Compte
        int half = (mw - 8) / 2;
        com.minephone.client.gui.Ui.roundRectV(g, mx, cy, half, 50, 6, GREEN, DARK);
        Pc.scaled(g, "Compte courant", mx + 8, cy + 7, 0.7f, 0xFFCDEFD9);
        Pc.scaled(g, "§l" + ClientEco.money(ClientEco.balance()), mx + 8, cy + 20, 1.4f, 0xFFFFFFFF);
        Pc.scaled(g, "Solde disponible", mx + 8, cy + 38, 0.6f, 0xFFCDEFD9);
        Sites.box(g, mx + half + 8, cy, half, 50, 0xFFF7F7F7, Sites.LINE);
        int rx = mx + half + 14;
        Pc.scaled(g, "§lMon RIB", rx, cy + 6, 0.8f, Sites.TEXT);
        Pc.scaled(g, "IBAN", rx, cy + 18, 0.55f, Sites.GRAY);
        Pc.scaled(g, ClientEco.iban(), rx, cy + 24, 0.62f, Sites.TEXT);
        Pc.scaled(g, "BIC  CRCFFRPPXXX", rx, cy + 34, 0.55f, Sites.GRAY);
        Sites.btn(os, g, "Copier", mx + mw - 42, cy + 38, 36, 10, GREEN, 0xFFFFFFFF,
                () -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(ClientEco.iban()));
        cy += 60;
        // Virement
        Pc.scaled(g, "§lFaire un virement", mx, cy, 1.1f, Sites.TEXT);
        cy += 14;
        Sites.box(g, mx, cy, mw, 80, 0xFFF7F7F7, Sites.LINE);
        Pc.text(g, "IBAN du bénéficiaire", mx + 8, cy + 8, Sites.TEXT);
        iban.render(os, g, mx + 120, cy + 5, mw - 128, 14);
        Pc.text(g, "Montant (€)", mx + 8, cy + 26, Sites.TEXT);
        amount.render(os, g, mx + 120, cy + 23, 70, 14);
        Pc.text(g, "Libellé", mx + 8, cy + 44, Sites.TEXT);
        label.render(os, g, mx + 120, cy + 41, mw - 128, 14);
        if (!error.isEmpty()) Pc.text(g, error, mx + 8, cy + 64, 0xFFC42B1C);
        Sites.btn(os, g, "Valider le virement", mx + mw - 118, cy + 60, 110, 15, GREEN, 0xFFFFFFFF, this::transfer);
        cy += 90;
        // Historique
        Pc.scaled(g, "§lDernières opérations", mx, cy, 1.1f, Sites.TEXT);
        cy += 14;
        var hist = ClientEco.history();
        if (hist.isEmpty()) cy = Sites.para(g, "Aucune opération pour le moment.", mx, cy, mw, Sites.GRAY);
        for (int idx = 0; idx < hist.size(); idx++) {
            CompoundTag h = hist.get(idx);
            long amt = h.getLong("amt");
            String key = h.getLong("ts") + "|" + h.getString("label");
            os.hit(mx, cy, mw, 14, () -> openOp = openOp.equals(key) ? "" : key);
            if (openOp.equals(key)) {
                // Détail de l'opération (clic pour refermer).
                var lines = Pc.wrap(h.getString("label"), mw - 16);
                int bh = 36 + lines.size() * 10;
                Sites.box(g, mx, cy, mw, bh, 0xFFF3FAF6, GREEN);
                int ly = cy + 5;
                for (String l : lines) {
                    Pc.text(g, l, mx + 8, ly, Sites.TEXT);
                    ly += 10;
                }
                String m = (amt > 0 ? "+" : "") + ClientEco.money(amt);
                Pc.text(g, "§l" + m, mx + 8, ly + 2, amt > 0 ? GREEN : Sites.TEXT);
                Pc.scaled(g, new java.text.SimpleDateFormat("dd/MM/yyyy 'à' HH:mm:ss").format(new java.util.Date(h.getLong("ts")))
                        + "   ·   Solde après : " + ClientEco.money(ClientEco.balanceAfter(idx)), mx + 8, ly + 14, 0.7f, Sites.GRAY);
                cy += bh + 2;
                continue;
            }
            String date = new java.text.SimpleDateFormat("dd/MM HH:mm").format(new java.util.Date(h.getLong("ts")));
            Pc.scaled(g, date, mx + 2, cy + 3, 0.65f, Sites.GRAY);
            Pc.scaled(g, Pc.clip(h.getString("label"), (int) ((mw - 150) / 0.75f)), mx + 60, cy + 3, 0.75f, Sites.TEXT);
            String m = (amt > 0 ? "+" : "") + ClientEco.money(amt);
            Pc.text(g, m, mx + mw - Pc.font().width(m) - 2, cy + 2, amt > 0 ? GREEN : Sites.TEXT);
            g.fill(mx, cy + 13, mx + mw, cy + 14, Sites.LINE);
            cy += 15;
        }
        return cy - y + 16;
    }

    private boolean pro;
    private String openOp = "";
    private String selected = "";
    private final ConnectBox connect = new ConnectBox();
    private final PcField adjAmt = new PcField("+50 ou -20").max(12), adjLabel = new PcField("Motif").max(40);

    /** Espace banquier : tous les comptes, crédit / débit avec motif, historique. */
    private int banker(ComputerScreen os, GuiGraphics g, int x, int y, int mx, int cy, int mw) {
        if (!ClientEco.role.equals("banquier")) {
            cy = Sites.para(g, ClientEco.logged() ? "Ce compte n'est pas un compte banquier. Connectez-vous avec une adresse @creditcraft.fr."
                    : "Accès réservé aux conseillers CréditCraft.", mx, cy, mw, Sites.GRAY) + 6;
            if (ClientEco.logged()) {
                ConnectBox.connected(os, g, mx, cy, mw, GREEN);
                return cy - y + 30;
            }
            cy += connect.render(os, g, mx, cy, mw, GREEN, "l'espace banquier");
            return cy - y + 20;
        }
        ConnectBox.connected(os, g, mx, cy, mw, GREEN);
        cy += 12;
        Pc.scaled(g, "§lComptes clients" + (ClientEco.ecoMod ? " (banque La Papeterie)" : ""), mx, cy, 1.1f, Sites.TEXT);
        cy += 16;
        var accs = ClientEco.banker.getList("accounts", net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (accs.isEmpty()) cy = Sites.para(g, "Aucun compte.", mx, cy, mw, Sites.GRAY);
        for (var t0 : accs) {
            CompoundTag a = (CompoundTag) t0;
            String uuid = a.getString("uuid");
            boolean sel = uuid.equals(selected);
            int bh = sel ? 60 + Math.min(6, a.getList("hist", 10).size()) * 10 : 22;
            Sites.box(g, mx, cy, mw, bh, sel ? 0xFFF3FAF6 : 0xFFFFFFFF, Sites.LINE);
            Pc.text(g, "§l" + a.getString("name"), mx + 6, cy + 3, Sites.TEXT);
            Pc.scaled(g, a.getString("iban"), mx + 6, cy + 13, 0.6f, Sites.GRAY);
            String bal = ClientEco.money(a.getLong("bal"));
            Pc.text(g, bal, mx + mw - 10 - Pc.font().width(bal), cy + 7, a.getLong("bal") < 0 ? 0xFFC42B1C : GREEN);
            os.hit(mx, cy, mw - 4, 22, () -> {
                selected = sel ? "" : uuid;
                adjAmt.value = adjLabel.value = "";
            });
            if (sel) {
                int fy = cy + 26;
                adjAmt.render(os, g, mx + 6, fy, 70, 14);
                adjLabel.render(os, g, mx + 80, fy, mw - 160, 14);
                Sites.btn(os, g, "Appliquer", mx + mw - 74, fy, 68, 14, GREEN, 0xFFFFFFFF, () -> {
                    String v = adjAmt.value.trim();
                    boolean neg = v.startsWith("-");
                    long c = ClientEco.parse(v.replace("-", "").replace("+", ""));
                    if (c <= 0) return;
                    CompoundTag t = new CompoundTag();
                    t.putString("uuid", uuid);
                    t.putLong("amt", neg ? -c : c);
                    t.putString("label", adjLabel.value);
                    ClientEco.send("pro_bank_adjust", t);
                    adjAmt.value = adjLabel.value = "";
                });
                int hy = fy + 20;
                var hist = a.getList("hist", 10);
                for (int i = hist.size() - 1; i >= Math.max(0, hist.size() - 6); i--) {
                    CompoundTag h = hist.getCompound(i);
                    long amt = h.getLong("amt");
                    Pc.scaled(g, Pc.clip(h.getString("label"), 200), mx + 8, hy, 0.65f, Sites.TEXT);
                    String m = (amt > 0 ? "+" : "") + ClientEco.money(amt);
                    Pc.scaled(g, m, mx + mw - 70, hy, 0.65f, amt > 0 ? GREEN : Sites.TEXT);
                    hy += 10;
                }
            }
            cy += bh + 4;
        }
        return cy - y + 20;
    }

    private void transfer() {
        long cents = ClientEco.parse(amount.value);
        if (iban.value.replace(" ", "").length() < 15) {
            error = "IBAN invalide";
            return;
        }
        if (cents <= 0) {
            error = "Montant invalide";
            return;
        }
        if (cents > ClientEco.balance()) {
            error = "Solde insuffisant";
            return;
        }
        error = "";
        CompoundTag t = new CompoundTag();
        t.putString("iban", iban.value);
        t.putLong("amt", cents);
        t.putString("label", label.value);
        ClientEco.send("eco_transfer", t);
        amount.value = "";
        label.value = "";
    }
}
