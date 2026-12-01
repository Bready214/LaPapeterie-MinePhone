package com.minephone.client.gui.apps;

import com.minephone.client.ClientEco;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** Appli CréditCraft : solde, RIB (IBAN), virements et historique. */
public class BankApp extends App {
    private static final int GREEN = 0xFF0E7C47, DARK = 0xFF0A5A34;
    private String page = "home";
    private int scroll;
    private final TextField iban = new TextField("IBAN du bénéficiaire");
    private final TextField amount = new TextField("Montant (€)");
    private final TextField label = new TextField("Libellé (facultatif)");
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
        if (!page.equals("home")) {
            page = "home";
            os.focused = null;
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
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, Ui.bg());
        g.fill(x, y, x + w, y + TOP + 24, GREEN);
        Ui.scaled(g, "§lCréditCraft", x + 10, y + TOP + 6, 1.2f, 0xFFFFFFFF, false);
        if (!ClientEco.loaded) {
            Ui.centered(g, "Connexion sécurisée…", x + w / 2, y + h / 2, Ui.sub());
            return;
        }
        switch (page) {
            case "transfer" -> transfer(g);
            case "rib" -> rib(g);
            case "op" -> operation(g);
            default -> home(g);
        }
    }

    private void home(GuiGraphics g) {
        int top = y + TOP + 24;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int cy = top + 8 - scroll;
        Ui.roundRectV(g, x + 8, cy, w - 16, 54, 10, 0xFF17A35E, DARK);
        Ui.scaled(g, "Compte courant", x + 16, cy + 7, 0.75f, 0xFFCDEFD9, false);
        Ui.scaled(g, "§l" + ClientEco.money(ClientEco.balance()), x + 16, cy + 20, 1.5f, 0xFFFFFFFF, false);
        Ui.scaled(g, Ui.clip(font, ClientEco.iban(), (int) ((w - 32) / 0.6f)), x + 16, cy + 40, 0.6f, 0xFFCDEFD9, false);
        cy += 62;
        int bw = (w - 24) / 2;
        button(g, "Virement", x + 8, cy, bw, 20, GREEN, () -> {
            page = "transfer";
            error = "";
            os.focused = iban;
        });
        button(g, "Mon RIB", x + 16 + bw, cy, bw, 20, Ui.dark() ? 0xFF2C2C2E : 0xFF5A6B62, () -> page = "rib");
        cy += 28;
        Ui.text(g, "Dernières opérations", x + 8, cy, Ui.fg());
        cy += 12;
        var hist = ClientEco.history();
        if (hist.isEmpty()) Ui.text(g, "Aucune opération", x + 10, cy + 4, Ui.sub());
        for (int idx = 0; idx < hist.size(); idx++) {
            CompoundTag hh = hist.get(idx);
            long amt = hh.getLong("amt");
            Ui.roundRect(g, x + 6, cy, w - 12, 24, 6, Ui.card());
            int sel = idx;
            os.hit(x + 6, cy, w - 12, 24, () -> {
                op = hh;
                opBal = ClientEco.balanceAfter(sel);
                page = "op";
            });
            g.drawString(font, Ui.clip(font, hh.getString("label"), w - 80), x + 12, cy + 4, Ui.fg(), false);
            String date = new java.text.SimpleDateFormat("dd/MM HH:mm").format(new java.util.Date(hh.getLong("ts")));
            Ui.scaled(g, date, x + 12, cy + 15, 0.65f, Ui.sub(), false);
            String m = (amt > 0 ? "+" : "") + ClientEco.money(amt);
            g.drawString(font, m, x + w - 12 - font.width(m), cy + 8, amt > 0 ? 0xFF17A35E : Ui.fg(), false);
            cy += 27;
        }
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 10 - top)));
    }

    private void transfer(GuiGraphics g) {
        int cy = y + TOP + 30;
        Ui.text(g, "‹ Retour", x + 8, cy, Ui.BLUE);
        os.hit(x, cy - 3, 60, 14, this::back);
        cy += 16;
        Ui.scaled(g, "§lNouveau virement", x + 8, cy, 1.1f, Ui.fg(), false);
        cy += 16;
        Ui.scaled(g, "Solde : " + ClientEco.money(ClientEco.balance()), x + 8, cy, 0.75f, Ui.sub(), false);
        cy += 12;
        int fb = Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF;
        iban.render(os, g, x + 8, cy, w - 16, 18, fb);
        cy += 24;
        amount.render(os, g, x + 8, cy, w - 16, 18, fb);
        cy += 24;
        label.render(os, g, x + 8, cy, w - 16, 18, fb);
        cy += 26;
        iban.onEnter = v -> os.focused = amount;
        amount.onEnter = v -> os.focused = label;
        label.onEnter = v -> send();
        if (!error.isEmpty()) {
            Ui.text(g, error, x + 8, cy, Ui.RED);
            cy += 12;
        }
        button(g, "Envoyer l'argent", x + 8, cy, w - 16, 20, GREEN, this::send);
        cy += 28;
        for (String l : Ui.wrap(font, "Demande l'IBAN de ton ami : il le trouve dans « Mon RIB ». Le virement est instantané.", w - 16)) {
            Ui.scaled(g, l, x + 8, cy, 0.75f, Ui.sub(), false);
            cy += 8;
        }
    }

    private void send() {
        long cents = ClientEco.parse(amount.value);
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
            page = "home";
            os.focused = null;
        }
    }

    private CompoundTag op = new CompoundTag();
    private long opBal;

    /** Détail d'une opération : libellé complet, montant, date et heure, solde après. */
    private void operation(GuiGraphics g) {
        int cy = y + TOP + 30;
        Ui.text(g, "‹ Retour", x + 8, cy, Ui.BLUE);
        os.hit(x, cy - 3, 60, 14, this::back);
        cy += 18;
        long amt = op.getLong("amt");
        String m = (amt > 0 ? "+" : "") + ClientEco.money(amt);
        Ui.scaled(g, "§l" + m, x + w / 2f - font.width("§l" + m) * 0.9f, cy, 1.8f, amt > 0 ? 0xFF17A35E : Ui.fg(), false);
        cy += 22;
        var lines = Ui.wrap(font, op.getString("label"), w - 32);
        int bh = 70 + lines.size() * 10;
        Ui.roundRect(g, x + 8, cy, w - 16, bh, 10, Ui.card());
        int ly = cy + 8;
        Ui.scaled(g, "Libellé", x + 16, ly, 0.65f, Ui.sub(), false);
        ly += 8;
        for (String l : lines) {
            Ui.text(g, l, x + 16, ly, Ui.fg());
            ly += 10;
        }
        ly += 4;
        Ui.scaled(g, "Date", x + 16, ly, 0.65f, Ui.sub(), false);
        Ui.text(g, new java.text.SimpleDateFormat("dd/MM/yyyy 'à' HH:mm:ss").format(new java.util.Date(op.getLong("ts"))), x + 16, ly + 8, Ui.fg());
        ly += 22;
        Ui.scaled(g, "Solde après l'opération", x + 16, ly, 0.65f, Ui.sub(), false);
        Ui.text(g, ClientEco.money(opBal), x + 16, ly + 8, Ui.fg());
    }

    private void rib(GuiGraphics g) {
        int cy = y + TOP + 30;
        Ui.text(g, "‹ Retour", x + 8, cy, Ui.BLUE);
        os.hit(x, cy - 3, 60, 14, this::back);
        cy += 18;
        Ui.roundRect(g, x + 8, cy, w - 16, 92, 10, Ui.card());
        Ui.scaled(g, "§lRelevé d'identité bancaire", x + 16, cy + 8, 0.85f, Ui.fg(), false);
        Ui.scaled(g, "Titulaire", x + 16, cy + 24, 0.65f, Ui.sub(), false);
        Ui.text(g, ClientEco.player, x + 16, cy + 31, Ui.fg());
        Ui.scaled(g, "IBAN", x + 16, cy + 46, 0.65f, Ui.sub(), false);
        Ui.scaled(g, ClientEco.iban(), x + 16, cy + 54, Math.min(0.85f, (w - 32f) / Math.max(1, font.width(ClientEco.iban()))), Ui.fg(), false);
        Ui.scaled(g, "BIC", x + 16, cy + 68, 0.65f, Ui.sub(), false);
        Ui.text(g, "CRCFFRPPXXX", x + 16, cy + 75, Ui.fg());
        cy += 100;
        button(g, "Copier l'IBAN", x + 8, cy, w - 16, 20, GREEN,
                () -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(ClientEco.iban()));
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
