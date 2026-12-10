package com.minephone.client.gui.apps;

import com.minephone.client.ClientEco;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Logos;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.Date;

/** Appli CréditCraft, façon appli bancaire : compte, actions rapides, opérations par jour, virements, RIB, profil. */
public class BankApp extends App {
    private static final int NAVY = Logos.CC_NAVY, TEAL = Logos.CC_TEAL, GREEN = 0xFF00A884, RED_OUT = 0xFFE5484D;
    private String tab = "home";   // home, pay, profile
    private String page = "";      // "", rib, op, history
    private int scroll;
    private boolean hideBalance;
    private final TextField iban = new TextField("IBAN du bénéficiaire");
    private final TextField amount = new TextField("0,00 €");
    private final TextField label = new TextField("Motif (facultatif)");
    private String error = "";

    @Override
    public void open(String arg) {
        ClientEco.request();
        iban.maxLen = 40;
        amount.maxLen = 12;
        label.maxLen = 40;
    }

    @Override
    public boolean back() {
        os.focused = null;
        if (!page.isEmpty()) {
            page = "";
            scroll = 0;
            return true;
        }
        if (!tab.equals("home")) {
            tab = "home";
            scroll = 0;
            return true;
        }
        return false;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private int bg() {
        return Ui.dark() ? 0xFF0B0F14 : 0xFFF3F5F8;
    }

    private int card() {
        return Ui.dark() ? 0xFF161C24 : 0xFFFFFFFF;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, bg());
        if (!ClientEco.loaded) {
            g.fill(x, y, x + w, y + h, NAVY);
            Logos.creditCraftMark(g, x + w / 2 - 18, y + h / 2 - 40, 36, NAVY);
            Ui.scaled(g, "§lCréditCraft", x + w / 2f, y + h / 2f + 4, 1.2f, 0xFFFFFFFF, true);
            Ui.centered(g, "Connexion sécurisée…", x + w / 2, y + h / 2 + 22, 0xFF9FB3C8);
            return;
        }
        if (!ClientEco.logged()) {
            login(g);
            return;
        }
        switch (page) {
            case "rib" -> rib(g);
            case "op" -> operation(g);
            case "history" -> history(g);
            default -> {
                switch (tab) {
                    case "pay" -> transfer(g);
                    case "profile" -> profile(g);
                    default -> home(g);
                }
                tabBar(g);
            }
        }
    }

    private final TextField lEmail = new TextField("Adresse e-mail"), lPass = new TextField("Mot de passe");

    /** Première connexion : e-mail et mot de passe créés avec le personnage (PersoManager) ; la session reste ouverte. */
    private void login(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, NAVY);
        Logos.creditCraftMark(g, x + w / 2 - 18, y + TOP + 20, 36, NAVY);
        Ui.scaled(g, "§lCréditCraft", x + w / 2f, y + TOP + 62, 1.2f, 0xFFFFFFFF, true);
        int cy = y + TOP + 84;
        for (String l : Ui.wrap(font, "Connecte-toi avec l'adresse e-mail et le mot de passe de ton personnage.", w - 24)) {
            Ui.scaled(g, l, x + w / 2f, cy, 0.7f, 0xFF9FB3C8, true);
            cy += 8;
        }
        cy += 6;
        lPass.secret = true;
        lEmail.onEnter = v -> os.focused = lPass;
        lPass.onEnter = v -> doLogin();
        lEmail.render(os, g, x + 10, cy, w - 20, 18, 0xFFFFFFFF);
        lPass.render(os, g, x + 10, cy + 22, w - 20, 18, 0xFFFFFFFF);
        cy += 48;
        Ui.roundRect(g, x + 10, cy, w - 20, 20, 10, TEAL);
        Ui.centered(g, "§lSe connecter", x + w / 2, cy + 6, 0xFFFFFFFF);
        os.hit(x + 10, cy, w - 20, 20, this::doLogin);
        if (!ClientEco.lastMsg.isEmpty() && System.currentTimeMillis() - ClientEco.lastMsgAt < 5000)
            Ui.centered(g, Ui.clip(font, ClientEco.lastMsg, w - 16), x + w / 2, cy + 28, 0xFFFFB4B4);
    }

    private void doLogin() {
        CompoundTag t = new CompoundTag();
        t.putString("email", lEmail.value.trim());
        t.putString("pass", lPass.value);
        ClientEco.send("mail_login", t);
        lPass.value = "";
    }

    private int bottom() {
        return y + h - 30;
    }

    private void tabBar(GuiGraphics g) {
        int ty = bottom();
        g.fill(x, ty, x + w, y + h, card());
        g.fill(x, ty, x + w, ty + 1, Ui.dark() ? 0xFF222A35 : 0xFFE3E7EC);
        String[][] tabs = {{"home", "⌂", "Comptes"}, {"pay", "⇄", "Virer"}, {"profile", "☺", "Profil"}};
        for (int i = 0; i < 3; i++) {
            int cx = x + w * (2 * i + 1) / 6;
            boolean sel = tab.equals(tabs[i][0]);
            int col = sel ? TEAL : Ui.sub();
            Ui.scaled(g, tabs[i][1], cx, ty + 4, 1.2f, col, true);
            Ui.scaled(g, tabs[i][2], cx, ty + 17, 0.6f, col, true);
            String id = tabs[i][0];
            os.hit(x + w * i / 3, ty, w / 3, y + h - ty, () -> {
                tab = id;
                scroll = 0;
                error = "";
                if (id.equals("pay")) os.focused = iban;
            });
        }
    }

    /** En-tête bleu nuit avec logo. */
    private int header(GuiGraphics g, String title, boolean backBtn) {
        int hh = TOP + 26;
        g.fill(x, y, x + w, y + hh, NAVY);
        if (backBtn) {
            Ui.text(g, "‹", x + 8, y + TOP + 8, 0xFFFFFFFF);
            os.hit(x, y + TOP, 22, 24, this::back);
            Ui.centered(g, "§l" + title, x + w / 2, y + TOP + 8, 0xFFFFFFFF);
        } else {
            Logos.creditCraftWordmark(g, x + 10, y + TOP + 5, 14, 0xFFFFFFFF, NAVY);
        }
        return y + hh;
    }

    private static String initials(String n) {
        if (n == null || n.isBlank()) return "?";
        String[] p = n.trim().split("[ _.]+");
        return (p[0].substring(0, 1) + (p.length > 1 ? p[1].substring(0, 1) : "")).toUpperCase();
    }

    private void home(GuiGraphics g) {
        int top = header(g, "", false);
        // Avatar (initiales) en haut à droite
        Ui.circle(g, x + w - 18, y + TOP + 12, 9, TEAL);
        Ui.centered(g, initials(ClientEco.player), x + w - 18, y + TOP + 8, 0xFFFFFFFF);
        os.hit(x + w - 28, y + TOP + 2, 20, 20, () -> tab = "profile");
        os.pushClip(g, x, top, x + w, bottom());
        int cy = top - scroll;
        // Bandeau bleu qui se prolonge sous la carte
        g.fill(x, cy, x + w, cy + 34, NAVY);
        Ui.scaled(g, "Bonjour " + ClientEco.player.split(" ")[0], x + 12, cy + 4, 0.85f, 0xFFB8C7D9, false);
        cy += 16;
        // Carte du compte
        // Carte façon Wallet : dégradé bleu nuit vers turquoise, texte blanc
        int ch = 78;
        Ui.roundRectV(g, x + 8, cy, w - 16, ch, 14, Ui.mix(NAVY, TEAL, 0.35f), Ui.mix(NAVY, TEAL, 0.85f));
        Ui.scaled(g, "Compte courant", x + 18, cy + 10, 0.75f, 0xC0FFFFFF, false);
        String bal = hideBalance ? "•••• €" : ClientEco.money(ClientEco.balance());
        Ui.fit(g, "§l" + bal, x + 18, cy + 24, w - 44, 1.8f, 0xFFFFFFFF, false);
        Ui.scaled(g, hideBalance ? "◉" : "◎", x + w - 22, cy + 10, 1f, 0xC0FFFFFF, true);
        os.hit(x + w - 32, cy + 4, 20, 16, () -> hideBalance = !hideBalance);
        String ib = ClientEco.iban();
        Ui.scaled(g, "Solde disponible", x + 18, cy + 50, 0.6f, 0xC0FFFFFF, false);
        Ui.scaled(g, "IBAN ···· " + (ib.length() > 4 ? ib.substring(ib.length() - 4) : ib), x + 18, cy + 62, 0.7f, 0xFFFFFFFF, false);
        os.hit(x + 8, cy + 44, w - 40, 34, () -> page = "rib");
        cy += ch + 10;
        // Actions rapides
        String[][] acts = {{"⇄", "Virement"}, {"▤", "RIB"}, {"☰", "Historique"}, {"⎘", "Copier IBAN"}};
        int aw = (w - 16) / 4;
        for (int i = 0; i < 4; i++) {
            int ax = x + 8 + i * aw + aw / 2;
            Ui.circle(g, ax, cy + 12, 11, Ui.dark() ? 0xFF1E2833 : 0xFFE6F6F1);
            Ui.scaled(g, acts[i][0], ax, cy + 8, 1.1f, TEAL, true);
            Ui.fit(g, acts[i][1], ax, cy + 27, aw - 2, 0.58f, Ui.fg(), true);
            int k = i;
            os.hit(ax - aw / 2, cy, aw, 34, () -> {
                switch (k) {
                    case 0 -> {
                        tab = "pay";
                        error = "";
                        os.focused = iban;
                    }
                    case 1 -> page = "rib";
                    case 2 -> {
                        page = "history";
                        scroll = 0;
                    }
                    default -> {
                        net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(ClientEco.iban());
                        com.minephone.client.ClientPhone.notify("creditcraft", "CréditCraft", "IBAN copié");
                    }
                }
            });
        }
        cy += 42;
        // Résumé du mois
        long in = 0, out = 0;
        long monthAgo = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        var hist = ClientEco.history();
        for (CompoundTag hh : hist) {
            if (hh.getLong("ts") < monthAgo) continue;
            if (hh.getLong("amt") > 0) in += hh.getLong("amt");
            else out -= hh.getLong("amt");
        }
        Ui.roundRect(g, x + 8, cy, w - 16, 34, 10, card());
        int half = (w - 16) / 2;
        Ui.scaled(g, "Entrées (30 j)", x + 16, cy + 6, 0.6f, Ui.sub(), false);
        Ui.fit(g, "+" + ClientEco.money(in), x + 16, cy + 17, half - 14, 1f, GREEN, false);
        g.fill(x + 8 + half, cy + 6, x + 9 + half, cy + 28, Ui.dark() ? 0xFF222A35 : 0xFFE3E7EC);
        Ui.scaled(g, "Sorties (30 j)", x + 16 + half, cy + 6, 0.6f, Ui.sub(), false);
        Ui.fit(g, "-" + ClientEco.money(out), x + 16 + half, cy + 17, half - 14, 1f, Ui.fg(), false);
        cy += 42;
        // Opérations récentes
        Ui.text(g, "§lOpérations récentes", x + 10, cy, Ui.fg());
        Ui.text(g, "›", x + w - 14, cy, TEAL);
        os.hit(x + 8, cy - 2, w - 16, 12, () -> {
            page = "history";
            scroll = 0;
        });
        cy += 13;
        cy = ops(g, cy, 6);
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (bottom() - top)));
    }

    /** Liste d'opérations groupées par jour ; renvoie le y suivant. */
    private int ops(GuiGraphics g, int cy, int max) {
        var hist = ClientEco.history();
        if (hist.isEmpty()) {
            Ui.roundRect(g, x + 8, cy, w - 16, 30, 10, card());
            Ui.scaled(g, Ui.clip(font, "Aucune opération pour le moment", (int) ((w - 28) / 0.75f)), x + w / 2f, cy + 12, 0.75f, Ui.sub(), true);
            return cy + 36;
        }
        String lastDay = "";
        int n = Math.min(max, hist.size());
        for (int idx = 0; idx < n; idx++) {
            CompoundTag hh = hist.get(idx);
            String d = Ui.dateFull(hh.getLong("ts"));
            if (!d.equals(lastDay)) {
                lastDay = d;
                Ui.scaled(g, Character.toUpperCase(d.charAt(0)) + d.substring(1), x + 10, cy + 2, 0.65f, Ui.sub(), false);
                cy += 11;
            }
            long amt = hh.getLong("amt");
            Ui.roundRect(g, x + 8, cy, w - 16, 26, 8, card());
            boolean inc = amt > 0;
            Ui.circle(g, x + 21, cy + 13, 8, inc ? (Ui.dark() ? 0xFF15382F : 0xFFE6F6F1) : (Ui.dark() ? 0xFF2A2F36 : 0xFFEFF1F4));
            Ui.centered(g, inc ? "↓" : "↑", x + 21, cy + 9, inc ? GREEN : Ui.sub());
            String lab = hh.getString("label").isEmpty() ? (inc ? "Virement reçu" : "Paiement") : hh.getString("label");
            String m = (inc ? "+" : "") + ClientEco.money(amt);
            int mw = Math.min(font.width(m), (w - 60) / 2);
            Ui.fit(g, m, x + w - 14 - mw, cy + 9, mw, 1f, inc ? GREEN : Ui.fg(), false);
            g.drawString(font, Ui.clip(font, lab, w - 56 - mw), x + 34, cy + 4, Ui.fg(), false);
            Ui.scaled(g, Ui.time(hh.getLong("ts")) + (inc ? " · Crédit" : " · Débit"),
                    x + 34, cy + 15, 0.6f, Ui.sub(), false);
            int sel = idx;
            os.hit(x + 8, cy, w - 16, 26, () -> {
                op = hh;
                opBal = ClientEco.balanceAfter(sel);
                page = "op";
            });
            cy += 29;
        }
        return cy;
    }

    private void history(GuiGraphics g) {
        int top = header(g, "Historique", true);
        os.pushClip(g, x, top, x + w, y + h - 6);
        int cy = top + 8 - scroll;
        cy = ops(g, cy, 500);
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 6 - top)));
    }

    private void transfer(GuiGraphics g) {
        int top = header(g, "Virement", false);
        int cy = top + 10;
        int fb = card();
        Ui.roundRect(g, x + 8, cy, w - 16, 44, 10, fb);
        Ui.scaled(g, "Depuis", x + 16, cy + 6, 0.6f, Ui.sub(), false);
        Ui.text(g, "Compte courant", x + 16, cy + 15, Ui.fg());
        Ui.fit(g, "Solde : " + ClientEco.money(ClientEco.balance()), x + 16, cy + 28, w - 32, 0.8f, Ui.sub(), false);
        cy += 52;
        Ui.scaled(g, "Bénéficiaire", x + 10, cy, 0.65f, Ui.sub(), false);
        cy += 9;
        var bens = benefs();
        int selIdx = -1;
        for (int i = 0; i < bens.size(); i++)
            if (!iban.value.isBlank() && bens.getCompound(i).getString("i").replace(" ", "").equalsIgnoreCase(iban.value.replace(" ", ""))) selIdx = i;
        if (selIdx >= 0) {
            // Bénéficiaire choisi : ✕ pour en changer sans perdre le montant ni le motif
            var bt = bens.getCompound(selIdx);
            Ui.roundRect(g, x + 8, cy, w - 16, 26, 8, fb);
            Ui.circle(g, x + 21, cy + 13, 8, TEAL);
            Ui.centered(g, initials(bt.getString("n")), x + 21, cy + 9, 0xFFFFFFFF);
            g.drawString(font, Ui.clip(font, bt.getString("n"), w - 64), x + 34, cy + 4, Ui.fg(), false);
            Ui.scaled(g, Ui.clip(font, bt.getString("i"), (int) ((w - 64) / 0.6f)), x + 34, cy + 15, 0.6f, Ui.sub(), false);
            Ui.text(g, "✕", x + w - 20, cy + 9, Ui.sub());
            os.hit(x + w - 26, cy, 18, 26, () -> {
                iban.value = "";
                error = "";
            });
            cy += 30;
        } else {
            // Liste des bénéficiaires enregistrés
            os.pushClip(g, x, cy, x + w, cy + 4 * 18);
            int ly = cy;
            for (int i = 0; i < bens.size() && i < 4; i++) {
                var bt = bens.getCompound(i);
                Ui.roundRect(g, x + 8, ly, w - 16, 16, 6, fb);
                g.drawString(font, Ui.clip(font, bt.getString("n"), w - 40), x + 14, ly + 4, Ui.fg(), false);
                g.drawString(font, "🗑", x + w - 20, ly + 4, Ui.sub(), false);
                int k = i;
                os.hit(x + 8, ly, w - 32, 16, () -> {
                    iban.value = bt.getString("i");
                    os.focused = amount;
                });
                os.hit(x + w - 24, ly, 16, 16, () -> {
                    var l = benefs();
                    l.remove(k);
                    com.minephone.client.ClientPhone.settings().put("ccBenef", l);
                    com.minephone.client.ClientPhone.saveSettings();
                });
                ly += 18;
            }
            os.popClip(g);
            cy += Math.min(4, bens.size()) * 18;
            iban.render(os, g, x + 8, cy, w - 16, 18, fb);
            cy += 22;
            if (iban.value.replace(" ", "").length() >= 15) {
                benName.render(os, g, x + 8, cy, w - 70, 16, fb);
                Ui.roundRect(g, x + w - 58, cy, 50, 16, 8, TEAL);
                Ui.centered(g, "+ Ajouter", x + w - 33, cy + 4, 0xFFFFFFFF);
                os.hit(x + w - 58, cy, 50, 16, this::addBenef);
                cy += 20;
            }
        }
        cy += 2;
        Ui.scaled(g, "Montant", x + 10, cy, 0.65f, Ui.sub(), false);
        cy += 9;
        amount.render(os, g, x + 8, cy, w - 16, 18, fb);
        cy += 24;
        Ui.scaled(g, "Motif", x + 10, cy, 0.65f, Ui.sub(), false);
        cy += 9;
        label.render(os, g, x + 8, cy, w - 16, 18, fb);
        cy += 26;
        iban.onEnter = v -> os.focused = amount;
        amount.onEnter = v -> os.focused = label;
        label.onEnter = v -> send();
        if (!error.isEmpty()) {
            Ui.text(g, error, x + 10, cy, RED_OUT);
            cy += 12;
        }
        Ui.roundRect(g, x + 8, cy, w - 16, 22, 11, TEAL);
        Ui.centered(g, "§lEnvoyer", x + w / 2, cy + 7, 0xFFFFFFFF);
        os.hit(x + 8, cy, w - 16, 22, this::send);
        cy += 30;
        for (String l : Ui.wrap(font, "Virement instantané et gratuit. Ton ami trouve son IBAN dans « RIB ».", w - 20)) {
            Ui.scaled(g, l, x + 10, cy, 0.7f, Ui.sub(), false);
            cy += 8;
        }
    }

    private final TextField benName = new TextField("Nom du bénéficiaire");

    private static net.minecraft.nbt.ListTag benefs() {
        return com.minephone.client.ClientPhone.settings().getList("ccBenef", net.minecraft.nbt.Tag.TAG_COMPOUND);
    }

    private void addBenef() {
        String n = benName.value.trim();
        if (n.isEmpty()) {
            error = "Donne un nom au bénéficiaire";
            os.focused = benName;
            return;
        }
        var l = benefs();
        CompoundTag t = new CompoundTag();
        t.putString("n", n.length() > 20 ? n.substring(0, 20) : n);
        t.putString("i", iban.value.trim());
        l.add(t);
        com.minephone.client.ClientPhone.settings().put("ccBenef", l);
        com.minephone.client.ClientPhone.saveSettings();
        benName.value = "";
        error = "";
        os.focused = amount;
    }

    private void send() {
        long cents = ClientEco.parse(amount.value.replace("€", "").trim());
        if (iban.value.replace(" ", "").length() < 15) error = "IBAN invalide";
        else if (cents <= 0) error = "Montant invalide";
        else if (cents > ClientEco.balance()) error = "Solde insuffisant";
        else {
            error = "";
            CompoundTag t = new CompoundTag();
            t.putString("iban", iban.value);
            t.putLong("amt", cents);
            t.putString("label", label.value);
            ClientEco.send("eco_transfer", t);
            amount.value = "";
            label.value = "";
            tab = "home";
            os.focused = null;
        }
    }

    private void profile(GuiGraphics g) {
        int top = header(g, "", false);
        int cy = top + 14;
        Ui.circle(g, x + w / 2, cy + 18, 18, TEAL);
        Ui.scaled(g, initials(ClientEco.player), x + w / 2f, cy + 13, 1.3f, 0xFFFFFFFF, true);
        cy += 42;
        Ui.centered(g, "§l" + ClientEco.player, x + w / 2, cy, Ui.fg());
        cy += 12;
        Ui.centered(g, "Client CréditCraft", x + w / 2, cy, Ui.sub());
        cy += 18;
        String[][] rows = {{"Titulaire", ClientEco.player}, {"IBAN", ClientEco.iban()}, {"BIC", "CRCFFRPPXXX"},
                {"Agence", "CréditCraft en ligne"}};
        Ui.roundRect(g, x + 8, cy, w - 16, rows.length * 24, 10, card());
        for (int i = 0; i < rows.length; i++) {
            int ry = cy + i * 24;
            Ui.scaled(g, rows[i][0], x + 16, ry + 5, 0.6f, Ui.sub(), false);
            float sc = Math.min(0.85f, (w - 36f) / Math.max(1, font.width(rows[i][1])));
            Ui.scaled(g, rows[i][1], x + 16, ry + 13, sc, Ui.fg(), false);
            if (i < rows.length - 1) g.fill(x + 16, ry + 23, x + w - 16, ry + 24, Ui.dark() ? 0xFF222A35 : 0xFFE9ECF0);
        }
        cy += rows.length * 24 + 10;
        Ui.roundRect(g, x + 8, cy, w - 16, 20, 10, Ui.dark() ? 0xFF1E2833 : 0xFFE6F6F1);
        Ui.centered(g, "Copier mon IBAN", x + w / 2, cy + 6, TEAL);
        os.hit(x + 8, cy, w - 16, 20, () -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(ClientEco.iban()));
        cy += 28;
        for (String l : Ui.wrap(font, "Banque en ligne aussi sur l'ordinateur : creditcraft.fr", w - 20)) {
            Ui.scaled(g, l, x + w / 2f, cy, 0.7f, Ui.sub(), true);
            cy += 8;
        }
    }

    private CompoundTag op = new CompoundTag();
    private long opBal;

    /** Détail d'une opération : libellé complet, montant, date et heure, solde après. */
    private void operation(GuiGraphics g) {
        int top = header(g, "Opération", true);
        int cy = top + 14;
        long amt = op.getLong("amt");
        boolean inc = amt > 0;
        Ui.circle(g, x + w / 2, cy + 14, 14, inc ? (Ui.dark() ? 0xFF15382F : 0xFFE6F6F1) : (Ui.dark() ? 0xFF2A2F36 : 0xFFEFF1F4));
        Ui.scaled(g, inc ? "↓" : "↑", x + w / 2f, cy + 9, 1.4f, inc ? GREEN : Ui.fg(), true);
        cy += 34;
        String m = (inc ? "+" : "") + ClientEco.money(amt);
        Ui.scaled(g, "§l" + m, x + w / 2f, cy, 1.8f, inc ? GREEN : Ui.fg(), true);
        cy += 24;
        var lines = Ui.wrap(font, op.getString("label").isEmpty() ? "—" : op.getString("label"), w - 32);
        int bh = 92 + lines.size() * 10;
        Ui.roundRect(g, x + 8, cy, w - 16, bh, 10, card());
        int ly = cy + 8;
        Ui.scaled(g, "Libellé", x + 16, ly, 0.65f, Ui.sub(), false);
        ly += 8;
        for (String l : lines) {
            Ui.text(g, l, x + 16, ly, Ui.fg());
            ly += 10;
        }
        ly += 4;
        Ui.scaled(g, "Date", x + 16, ly, 0.65f, Ui.sub(), false);
        Ui.text(g, Ui.dateNum(op.getLong("ts")) + " à " + Ui.time(op.getLong("ts")), x + 16, ly + 8, Ui.fg());
        ly += 22;
        Ui.scaled(g, "Solde après l'opération", x + 16, ly, 0.65f, Ui.sub(), false);
        Ui.fit(g, ClientEco.money(opBal), x + 16, ly + 8, w - 32, 1f, Ui.fg(), false);
        ly += 22;
        Ui.scaled(g, "Statut", x + 16, ly, 0.65f, Ui.sub(), false);
        Ui.text(g, "✔ Effectuée", x + 16, ly + 8, GREEN);
    }

    private void rib(GuiGraphics g) {
        int top = header(g, "Relevé d'identité bancaire", true);
        int cy = top + 12;
        Ui.roundRect(g, x + 8, cy, w - 16, 112, 10, card());
        Logos.creditCraftWordmark(g, x + 16, cy + 8, 12, Ui.fg(), card());
        Ui.scaled(g, "Titulaire", x + 16, cy + 28, 0.65f, Ui.sub(), false);
        Ui.text(g, ClientEco.player, x + 16, cy + 36, Ui.fg());
        Ui.scaled(g, "IBAN", x + 16, cy + 52, 0.65f, Ui.sub(), false);
        Ui.scaled(g, ClientEco.iban(), x + 16, cy + 60, Math.min(0.85f, (w - 32f) / Math.max(1, font.width(ClientEco.iban()))), Ui.fg(), false);
        Ui.scaled(g, "BIC", x + 16, cy + 76, 0.65f, Ui.sub(), false);
        Ui.text(g, "CRCFFRPPXXX", x + 16, cy + 84, Ui.fg());
        Ui.scaled(g, "Domiciliation : CréditCraft en ligne", x + 16, cy + 99, 0.6f, Ui.sub(), false);
        cy += 120;
        Ui.roundRect(g, x + 8, cy, w - 16, 22, 11, TEAL);
        Ui.centered(g, "§lCopier l'IBAN", x + w / 2, cy + 7, 0xFFFFFFFF);
        os.hit(x + 8, cy, w - 16, 22, () -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(ClientEco.iban()));
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
