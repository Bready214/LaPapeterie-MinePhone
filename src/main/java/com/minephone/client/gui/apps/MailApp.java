package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.ClientEco;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/** Appli Mail (MineMail) : connexion / création de compte, réception, envoyés, lecture, rédaction. */
public class MailApp extends App {
    private static final int BLUE = 0xFF0F6CBD;
    private String page = "list";
    private boolean sentBox, create;
    private CompoundTag open;
    private int scroll;
    private final TextField email = new TextField("adresse@minemail.fr"), pass = new TextField("Mot de passe"),
            user = new TextField("prenom.nom"), pass1 = new TextField("Mot de passe (4 min.)"),
            to = new TextField("À"), subj = new TextField("Objet"), body = new TextField("Message").emoji();

    @Override
    public void open(String arg) {
        ClientEco.request();
        email.maxLen = to.maxLen = 50;
        subj.maxLen = 60;
        body.maxLen = 1500;
        user.maxLen = 20;
        pass.secret = pass1.secret = true;
    }

    @Override
    public boolean back() {
        os.focused = null;
        if (!page.equals("list")) {
            page = "list";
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
        if (!ClientEco.logged()) {
            login(g);
            return;
        }
        switch (page) {
            case "read" -> read(g);
            case "compose" -> compose(g);
            default -> list(g);
        }
    }

    private void login(GuiGraphics g) {
        int cy = y + TOP + 18;
        Apps(g, cy);
        cy += 46;
        Ui.centered(g, create ? "Créer une adresse MineMail" : "Connexion à MineMail", x + w / 2, cy, Ui.fg());
        cy += 16;
        int fb = Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF;
        if (!create) {
            email.render(os, g, x + 10, cy, w - 20, 18, fb);
            pass.render(os, g, x + 10, cy + 22, w - 20, 18, fb);
            pass.onEnter = v -> doLogin();
            button(g, "Se connecter", x + 10, cy + 48, w - 20, 18, BLUE, this::doLogin);
            Ui.centered(g, "Créer un compte", x + w / 2, cy + 74, BLUE);
            os.hit(x + 10, cy + 70, w - 20, 14, () -> create = true);
        } else {
            user.render(os, g, x + 10, cy, w - 20, 18, fb);
            Ui.scaled(g, "@minemail.fr", x + w - 12 - font.width("@minemail.fr") * 0.7f, cy + 20, 0.7f, Ui.sub(), false);
            pass1.render(os, g, x + 10, cy + 30, w - 20, 18, fb);
            button(g, "Créer", x + 10, cy + 56, w - 20, 18, BLUE, () -> {
                CompoundTag t = new CompoundTag();
                t.putString("user", user.value.trim());
                t.putString("pass", pass1.value);
                t.putString("role", "");
                ClientEco.send("mail_register", t);
            });
            Ui.centered(g, "J'ai déjà un compte", x + w / 2, cy + 82, BLUE);
            os.hit(x + 10, cy + 78, w - 20, 14, () -> create = false);
            for (String l : Ui.wrap(font, "Les comptes pro (agent, banquier) se créent depuis les sites, sur ordinateur.", w - 20)) {
                Ui.scaled(g, l, x + 10, cy + 100, 0.7f, Ui.sub(), false);
                cy += 8;
            }
        }
    }

    private void Apps(GuiGraphics g, int cy) {
        com.minephone.client.gui.Apps.drawIcon(g, "mail", x + w / 2 - 18, cy, 36);
    }

    private void doLogin() {
        CompoundTag t = new CompoundTag();
        t.putString("email", email.value.trim());
        t.putString("pass", pass.value);
        ClientEco.send("mail_login", t);
        pass.value = "";
    }

    private void list(GuiGraphics g) {
        int top = y + TOP + 40;
        List<CompoundTag> l = sentBox ? ClientEco.sent : ClientEco.inbox;
        os.pushClip(g, x, top, x + w, y + h - 10);
        int cy = top - scroll;
        for (CompoundTag m : l) {
            boolean unread = !sentBox && !m.getBoolean("read");
            if (unread) Ui.circle(g, x + 6, cy + 9, 2, BLUE);
            String who = sentBox ? "À " + m.getString("to") : m.getString("from");
            String d = Ui.day(m.getLong("ts"));
            String bold = unread || ClientPhone.flag("bold") ? "§l" : "";
            g.drawString(font, Ui.clip(font, bold + who, w - 24 - font.width(d)), x + 12, cy + 3, Ui.fg(), false);
            g.drawString(font, d, x + w - 6 - font.width(d), cy + 3, Ui.sub(), false);
            g.drawString(font, Ui.clip(font, m.getString("subj"), w - 18), x + 12, cy + 14, Ui.sub(), false);
            g.fill(x + 12, cy + 25, x + w, cy + 26, Ui.sep());
            os.hit(x, cy, w, 26, () -> {
                open = m;
                page = "read";
                if (unread) {
                    CompoundTag t = new CompoundTag();
                    t.putLong("id", m.getLong("id"));
                    ClientEco.send("mail_read", t);
                }
            });
            cy += 27;
        }
        if (l.isEmpty()) Ui.centered(g, "Aucun message", x + w / 2, top + 20, Ui.sub());
        int content = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, content - (y + h - 10 - top)));
        g.fill(x, y + TOP, x + w, top, Ui.bg());
        largeTitle(g, sentBox ? "Envoyés" : "Réception", y + TOP + 4);
        Ui.scaled(g, Ui.clip(font, ClientEco.email, (int) ((w - 16) / 0.65f)), x + 8, y + TOP + 20, 0.65f, Ui.sub(), false);
        Ui.text(g, sentBox ? "Réception" : "Envoyés", x + 8, y + TOP + 29, BLUE);
        os.hit(x, y + TOP + 26, 60, 12, () -> {
            sentBox = !sentBox;
            scroll = 0;
        });
        Ui.scaled(g, "✎", x + w - 14, y + TOP + 4, 1.3f, BLUE, true);
        os.hit(x + w - 24, y + TOP, 22, 18, () -> {
            to.value = subj.value = body.value = "";
            page = "compose";
            os.focused = to;
        });
        Ui.text(g, "Déconnexion", x + w - 8 - font.width("Déconnexion"), y + TOP + 29, Ui.sub());
        os.hit(x + w - 70, y + TOP + 26, 66, 12, () -> ClientEco.send("mail_logout", new CompoundTag()));
    }

    private void read(GuiGraphics g) {
        navBar(g, "", sentBox ? "Envoyés" : "Réception", this::back, sentBox ? null : "Répondre", () -> {
            to.value = open.getString("from");
            subj.value = "RE: " + open.getString("subj");
            body.value = "";
            page = "compose";
            os.focused = body;
        });
        int cy = y + TOP + 24;
        for (String l : Ui.wrap(font, open.getString("subj"), w - 16)) {
            Ui.text(g, "§l" + l, x + 8, cy, Ui.fg());
            cy += 10;
        }
        Ui.scaled(g, (sentBox ? "À " + open.getString("to") : "De " + open.getString("from")) + " · " + Ui.day(open.getLong("ts")),
                x + 8, cy + 2, 0.7f, Ui.sub(), false);
        cy += 14;
        for (String para : open.getString("body").split("\n", -1))
            for (String l : Ui.wrap(font, para.isEmpty() ? " " : para, w - 16)) {
                g.drawString(font, l, x + 8, cy, Ui.fg(), false);
                cy += 10;
            }
        if (!sentBox) {
            long id = open.getLong("id");
            button(g, "Supprimer", x + 8, y + h - 34, w - 16, 18, Ui.RED, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("id", id);
                ClientEco.send("mail_del", t);
                page = "list";
            });
        }
    }

    private void compose(GuiGraphics g) {
        navBar(g, "Nouveau message", "Annuler", this::back, "Envoyer", () -> {
            if (to.value.isBlank()) return;
            CompoundTag t = new CompoundTag();
            t.putString("to", to.value.trim());
            t.putString("subj", subj.value.isBlank() ? "(sans objet)" : subj.value);
            t.putString("body", body.value);
            ClientEco.send("mail_send", t);
            page = "list";
            os.focused = null;
        });
        int fb = Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF;
        int cy = y + TOP + 24;
        to.render(os, g, x + 6, cy, w - 12, 16, fb);
        subj.render(os, g, x + 6, cy + 20, w - 12, 16, fb);
        body.render(os, g, x + 6, cy + 40, w - 12, 16, fb);
        body.onEnter = v -> body.value += "\n";
        int ly = cy + 62;
        for (String para : body.value.split("\n", -1))
            for (String l : Ui.wrap(font, para.isEmpty() ? " " : para, w - 16)) {
                g.drawString(font, l, x + 8, ly, Ui.sub(), false);
                ly += 10;
            }
    }
}
