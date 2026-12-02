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
    public static final int GREEN = 0xFF00A884, DARK = 0xFF0B2E4F;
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

    public static final int NAVY = com.minephone.client.gui.Logos.CC_NAVY, TEAL = com.minephone.client.gui.Logos.CC_TEAL,
            PAGE = 0xFFF3F5F8, CARD = 0xFFFFFFFF;

    /** En-tête façon banque en ligne : logo, menu, client connecté. */
    private int header(ComputerScreen os, GuiGraphics g, int x, int y, int w) {
        boolean mob = Sites.mobile(os);
        g.fill(x, y, x + w, y + 30, CARD);
        g.fill(x, y + 30, x + w, y + 31, Sites.LINE);
        com.minephone.client.gui.Logos.creditCraftWordmark(g, x + 10, y + 8, 14, NAVY, CARD);
        if (!mob) {
            String[] menu = {"Mes comptes", "Virements", "Espace conseiller"};
            int mx = x + 130;
            for (int i = 0; i < menu.length; i++) {
                boolean sel = (i == 2) == pro && (i != 1 || !pro);
                if (i == 1) sel = false;
                Pc.text(g, (i == 0 && !pro) || (i == 2 && pro) ? "§l" + menu[i] : menu[i], mx, y + 11, Sites.TEXT);
                if ((i == 0 && !pro) || (i == 2 && pro)) g.fill(mx, y + 27, mx + Pc.font().width("§l" + menu[i]), y + 30, TEAL);
                int k = i;
                os.hit(mx - 2, y + 6, Pc.font().width(menu[i]) + 4, 20, () -> {
                    if (k == 2) {
                        pro = true;
                        ClientEco.send("pro_bank_list", new CompoundTag());
                    } else {
                        pro = false;
                        if (k == 1) os.focused = iban;
                    }
                });
                mx += Pc.font().width("§l" + menu[i]) + 14;
                if (sel) mx += 0;
            }
            String who = ClientEco.player;
            com.minephone.client.gui.Ui.circle(g, x + w - 18, y + 15, 8, TEAL);
            Pc.centered(g, who.isEmpty() ? "?" : who.substring(0, 1).toUpperCase(), x + w - 18, y + 11, 0xFFFFFFFF);
            Pc.text(g, Pc.clip(who, 90), x + w - 30 - Math.min(90, Pc.font().width(who)), y + 11, Sites.TEXT);
        } else {
            Pc.text(g, pro ? "☰ Conseiller" : "☰ Comptes", x + w - 10 - Pc.font().width(pro ? "☰ Conseiller" : "☰ Comptes"), y + 11, NAVY);
            os.hit(x + w - 80, y + 4, 76, 22, () -> {
                pro = !pro;
                if (pro) ClientEco.send("pro_bank_list", new CompoundTag());
            });
        }
        return y + 31;
    }

    public int render(BrowserWin b, ComputerScreen os, GuiGraphics g, int x, int y, int w, int viewH) {
        boolean mob = Sites.mobile(os);
        g.fill(x, y, x + w, y + Math.max(viewH, 400), PAGE);
        int cy = header(os, g, x, y, w) + 12;
        int m = Sites.margin(os, w), mx = x + m, mw = w - 2 * m;
        if (!ClientEco.loaded) {
            Pc.text(g, "Connexion sécurisée…", mx, cy, Sites.GRAY);
            return 80;
        }
        if (pro) return banker(os, g, x, y, mx, cy, mw);
        Pc.scaled(g, "§lBonjour " + ClientEco.player, mx, cy, 1.25f, Sites.TEXT);
        Pc.scaled(g, new java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.FRENCH).format(new java.util.Date()), mx, cy + 14, 0.7f, Sites.GRAY);
        cy += 28;
        // Carte du compte + RIB (côte à côte sur PC, empilés sur mobile)
        int cardW = mob ? mw : (mw - 10) * 3 / 5, ribW = mob ? mw : mw - 10 - cardW;
        com.minephone.client.gui.Ui.roundRectV(g, mx, cy, cardW, 62, 8, 0xFF123E66, NAVY);
        Pc.scaled(g, "Compte courant", mx + 10, cy + 8, 0.7f, 0xFFB8C7D9);
        Pc.scaled(g, "§l" + ClientEco.money(ClientEco.balance()), mx + 10, cy + 22, 1.6f, 0xFFFFFFFF);
        Pc.scaled(g, "Solde disponible · mis à jour à l'instant", mx + 10, cy + 46, 0.55f, 0xFFB8C7D9);
        com.minephone.client.gui.Logos.creditCraftMark(g, mx + cardW - 26, cy + 8, 16, 0xFF0F3558);
        int rx = mob ? mx : mx + cardW + 10, ry = mob ? cy + 70 : cy;
        com.minephone.client.gui.Ui.roundRect(g, rx, ry, ribW, 62, 8, CARD);
        Sites.box(g, rx, ry, ribW, 62, 0, Sites.LINE);
        Pc.scaled(g, "§lRelevé d'identité bancaire", rx + 8, ry + 7, 0.75f, Sites.TEXT);
        Pc.scaled(g, "IBAN", rx + 8, ry + 20, 0.55f, Sites.GRAY);
        float isc = Math.min(0.65f, (ribW - 16f) / Math.max(1, Pc.font().width(ClientEco.iban())));
        Pc.scaled(g, ClientEco.iban(), rx + 8, ry + 27, isc, Sites.TEXT);
        Pc.scaled(g, "BIC  CRCFFRPPXXX", rx + 8, ry + 38, 0.55f, Sites.GRAY);
        Sites.btn(os, g, "Copier l'IBAN", rx + 8, ry + 46, 64, 11, TEAL, 0xFFFFFFFF,
                () -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(ClientEco.iban()));
        cy = (mob ? ry : cy) + 72;
        // Virement
        Pc.scaled(g, "§lFaire un virement", mx, cy, 1.05f, Sites.TEXT);
        cy += 14;
        int fh = mob ? 128 : 84;
        com.minephone.client.gui.Ui.roundRect(g, mx, cy, mw, fh, 8, CARD);
        Sites.box(g, mx, cy, mw, fh, 0, Sites.LINE);
        if (mob) {
            int fy = cy + 6;
            Pc.scaled(g, "Bénéficiaire (IBAN)", mx + 8, fy, 0.65f, Sites.GRAY);
            iban.render(os, g, mx + 8, fy + 8, mw - 16, 14);
            fy += 28;
            Pc.scaled(g, "Montant (€)", mx + 8, fy, 0.65f, Sites.GRAY);
            amount.render(os, g, mx + 8, fy + 8, mw - 16, 14);
            fy += 28;
            Pc.scaled(g, "Motif", mx + 8, fy, 0.65f, Sites.GRAY);
            label.render(os, g, mx + 8, fy + 8, mw - 16, 14);
            fy += 28;
            if (!error.isEmpty()) Pc.text(g, error, mx + 8, fy, 0xFFC42B1C);
            Sites.btn(os, g, "Valider", mx + mw - 68, fy - 2, 60, 14, TEAL, 0xFFFFFFFF, this::transfer);
        } else {
            Pc.text(g, "Bénéficiaire (IBAN)", mx + 10, cy + 9, Sites.TEXT);
            iban.render(os, g, mx + 120, cy + 6, mw - 130, 14);
            Pc.text(g, "Montant (€)", mx + 10, cy + 27, Sites.TEXT);
            amount.render(os, g, mx + 120, cy + 24, 80, 14);
            Pc.text(g, "Motif", mx + 10, cy + 45, Sites.TEXT);
            label.render(os, g, mx + 120, cy + 42, mw - 130, 14);
            if (!error.isEmpty()) Pc.text(g, error, mx + 10, cy + 66, 0xFFC42B1C);
            Sites.btn(os, g, "Valider le virement", mx + mw - 120, cy + 62, 110, 15, TEAL, 0xFFFFFFFF, this::transfer);
        }
        cy += fh + 12;
        // Historique
        Pc.scaled(g, "§lDernières opérations", mx, cy, 1.05f, Sites.TEXT);
        cy += 14;
        var hist = ClientEco.history();
        com.minephone.client.gui.Ui.roundRect(g, mx, cy, mw, Math.max(24, hist.size() * 18 + 4), 8, CARD);
        if (hist.isEmpty()) {
            Pc.text(g, "Aucune opération pour le moment.", mx + 10, cy + 8, Sites.GRAY);
            cy += 30;
        }
        cy += 2;
        for (int idx = 0; idx < hist.size(); idx++) {
            CompoundTag h = hist.get(idx);
            long amt = h.getLong("amt");
            String key = h.getLong("ts") + "|" + h.getString("label");
            os.hit(mx, cy, mw, 16, () -> openOp = openOp.equals(key) ? "" : key);
            if (openOp.equals(key)) {
                var lines = Pc.wrap(h.getString("label"), mw - 20);
                int bh = 34 + lines.size() * 10;
                Sites.box(g, mx + 2, cy, mw - 4, bh, 0xFFEFF8F5, TEAL);
                int ly = cy + 5;
                for (String l : lines) {
                    Pc.text(g, l, mx + 10, ly, Sites.TEXT);
                    ly += 10;
                }
                String mm = (amt > 0 ? "+" : "") + ClientEco.money(amt);
                Pc.text(g, "§l" + mm, mx + 10, ly + 2, amt > 0 ? TEAL : Sites.TEXT);
                Pc.scaled(g, new java.text.SimpleDateFormat("dd/MM/yyyy 'à' HH:mm:ss").format(new java.util.Date(h.getLong("ts")))
                        + "  ·  Solde après : " + ClientEco.money(ClientEco.balanceAfter(idx)), mx + 10, ly + 13, 0.65f, Sites.GRAY);
                cy += bh + 2;
                continue;
            }
            boolean inc = amt > 0;
            com.minephone.client.gui.Ui.circle(g, mx + 12, cy + 8, 6, inc ? 0xFFE6F6F1 : 0xFFEFF1F4);
            Pc.centered(g, inc ? "↓" : "↑", mx + 12, cy + 4, inc ? TEAL : Sites.GRAY);
            String date = new java.text.SimpleDateFormat("dd/MM HH:mm").format(new java.util.Date(h.getLong("ts")));
            int lw = mw - (mob ? 90 : 160);
            Pc.scaled(g, Pc.clip(h.getString("label").isEmpty() ? (inc ? "Virement reçu" : "Paiement") : h.getString("label"), (int) (lw / 0.8f)),
                    mx + 24, cy + 3, 0.8f, Sites.TEXT);
            Pc.scaled(g, date, mx + 24, cy + 11, 0.55f, Sites.GRAY);
            String mm = (inc ? "+" : "") + ClientEco.money(amt);
            Pc.text(g, mm, mx + mw - Pc.font().width(mm) - 8, cy + 4, inc ? TEAL : Sites.TEXT);
            if (idx < hist.size() - 1) g.fill(mx + 24, cy + 17, mx + mw - 8, cy + 18, 0xFFF0F1F3);
            cy += 18;
        }
        cy += 14;
        cy = Sites.footer(g, x, cy, w, "CréditCraft · Banque en ligne · Vos dépôts sont garantis par la Papeterie");
        return cy - y;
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
                ConnectBox.connected(os, g, mx, cy, mw, TEAL);
                return cy - y + 30;
            }
            cy += connect.render(os, g, mx, cy, mw, TEAL, "l'espace banquier");
            return cy - y + 20;
        }
        ConnectBox.connected(os, g, mx, cy, mw, TEAL);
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
            Pc.text(g, bal, mx + mw - 10 - Pc.font().width(bal), cy + 7, a.getLong("bal") < 0 ? 0xFFC42B1C : TEAL);
            os.hit(mx, cy, mw - 4, 22, () -> {
                selected = sel ? "" : uuid;
                adjAmt.value = adjLabel.value = "";
            });
            if (sel) {
                int fy = cy + 26;
                adjAmt.render(os, g, mx + 6, fy, 70, 14);
                adjLabel.render(os, g, mx + 80, fy, mw - 160, 14);
                Sites.btn(os, g, "Appliquer", mx + mw - 74, fy, 68, 14, TEAL, 0xFFFFFFFF, () -> {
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
                    Pc.scaled(g, m, mx + mw - 70, hy, 0.65f, amt > 0 ? TEAL : Sites.TEXT);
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
