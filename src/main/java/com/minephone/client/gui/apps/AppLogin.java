package com.minephone.client.gui.apps;

import com.minephone.client.ClientEco;
import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** Connexion / inscription MineGram ou MineChats sur le téléphone : identifiant + adresse MineMail + mot de passe. */
public class AppLogin {
    private final String app;
    private boolean create;
    private final TextField user = new TextField("Identifiant"), email = new TextField("adresse@minemail.fr"),
            pass = new TextField("Mot de passe"), pass2 = new TextField("Confirmer le mot de passe");

    public AppLogin(String app) {
        this.app = app;
        user.maxLen = 16;
        email.maxLen = 50;
        pass.maxLen = pass2.maxLen = 30;
        pass.secret = pass2.secret = true;
        if (!ClientEco.email.isEmpty()) email.value = ClientEco.email;
    }

    public static void send(String a, CompoundTag t) {
        t.putString("a", a);
        if (com.minephone.client.ClientPhone.id != null && !t.hasUUID("id")) t.putUUID("id", com.minephone.client.ClientPhone.id);
        Net.toServer(t);
    }

    public void render(PhoneScreen os, GuiGraphics g, Font font, int x, int y, int w, int accent, int fg, int sub, int field) {
        int cy = y;
        if (!ClientPhone.internet()) {
            Ui.centered(g, "Pas de connexion internet", x + w / 2, cy, Ui.RED);
            Ui.centered(g, "Wi-Fi ou données mobiles requis", x + w / 2, cy + 12, sub);
            return;
        }
        Ui.centered(g, create ? "Créer un compte" : "Se connecter", x + w / 2, cy, fg);
        cy += 14;
        if (create) {
            user.render(os, g, x + 8, cy, w - 16, 16, field);
            cy += 20;
        }
        if (create) {
            email.render(os, g, x + 8, cy, w - 16, 16, field);
            cy += 20;
        } else {
            user.render(os, g, x + 8, cy, w - 16, 16, field);
            cy += 20;
        }
        pass.onEnter = v -> submit();
        pass.render(os, g, x + 8, cy, w - 16, 16, field);
        cy += 20;
        if (create) {
            pass2.render(os, g, x + 8, cy, w - 16, 16, field);
            cy += 20;
        }
        Ui.roundRect(g, x + 8, cy, w - 16, 18, 9, accent);
        Ui.centered(g, create ? "S'inscrire" : "Se connecter", x + w / 2, cy + 5, 0xFFFFFFFF);
        os.hit(x + 8, cy, w - 16, 18, this::submit);
        cy += 24;
        Ui.centered(g, create ? "J'ai déjà un compte" : "Créer un compte", x + w / 2, cy, accent);
        os.hit(x + 8, cy - 3, w - 16, 14, () -> create = !create);
        cy += 14;
        if (!create) {
            Ui.scaled(g, "Mot de passe oublié ?", x + w / 2f, cy, 0.75f, sub, true);
            os.hit(x + 8, cy - 3, w - 16, 12, this::forgot);
            cy += 12;
        }
        cy += 2;
        for (String l : Ui.wrap(font, create ? "L'adresse MineMail (appli Mail) sert uniquement à l'inscription." : "Connecte-toi avec ton identifiant et ton mot de passe, ici ou sur l'ordinateur.", w - 16)) {
            Ui.scaled(g, l, x + 8, cy, 0.7f, sub, false);
            cy += 8;
        }
    }

    private void submit() {
        CompoundTag t = new CompoundTag();
        t.putString("app", app);
        t.putString("email", email.value.trim());
        t.putString("user", user.value.trim());
        t.putString("pass", pass.value);
        if (create) {
            if (!pass.value.equals(pass2.value)) {
                ClientPhone.notify(app.equals("gram") ? "minegram" : "minechats", "Compte", "Les mots de passe ne correspondent pas");
                return;
            }
            send("app_register", t);
        } else send("app_login", t);
        pass.value = pass2.value = "";
    }

    /** Mot de passe oublié : un mot de passe provisoire est envoyé sur l'adresse MineMail du compte. */
    private void forgot() {
        if (user.value.isBlank()) {
            ClientPhone.notify(app.equals("gram") ? "minegram" : "minechats", "Mot de passe oublié", "Écris d'abord ton identifiant");
            return;
        }
        CompoundTag t = new CompoundTag();
        t.putString("app", app);
        t.putString("user", user.value.trim());
        send("app_forgot", t);
    }

    /** Réglages du compte connecté : changer d'identifiant (@) et de mot de passe. */
    public static final class Settings {
        private final String app;
        private final TextField handle = new TextField("nouvel_identifiant"), old = new TextField("Mot de passe actuel"),
                neu = new TextField("Nouveau mot de passe");

        public Settings(String app) {
            this.app = app;
            handle.maxLen = 16;
            old.maxLen = neu.maxLen = 30;
            old.secret = neu.secret = true;
        }

        public void open(String current) {
            handle.value = current;
            old.value = neu.value = "";
        }

        public int render(PhoneScreen os, GuiGraphics g, Font font, int x, int y, int w, int accent, int sub, int field) {
            int cy = y;
            Ui.scaled(g, "IDENTIFIANT", x + 10, cy, 0.7f, sub, false);
            cy += 9;
            Ui.text(g, "@", x + 8, cy + 4, sub);
            handle.onEnter = v -> saveHandle();
            handle.render(os, g, x + 16, cy, w - 64, 16, field);
            Ui.roundRect(g, x + w - 46, cy, 38, 16, 8, accent);
            Ui.centered(g, "OK", x + w - 27, cy + 4, 0xFFFFFFFF);
            os.hit(x + w - 46, cy, 38, 16, this::saveHandle);
            cy += 20;
            Ui.scaled(g, "3 à 16 caractères : a-z, 0-9, point et _", x + 10, cy, 0.65f, sub, false);
            cy += 14;
            Ui.scaled(g, "MOT DE PASSE", x + 10, cy, 0.7f, sub, false);
            cy += 9;
            old.render(os, g, x + 8, cy, w - 16, 16, field);
            cy += 20;
            neu.onEnter = v -> savePass();
            neu.render(os, g, x + 8, cy, w - 16, 16, field);
            cy += 20;
            Ui.roundRect(g, x + 8, cy, w - 16, 16, 8, accent);
            Ui.centered(g, "Changer le mot de passe", x + w / 2, cy + 4, 0xFFFFFFFF);
            os.hit(x + 8, cy, w - 16, 16, this::savePass);
            return cy + 20 - y;
        }

        private void saveHandle() {
            String u = handle.value.trim().toLowerCase();
            if (u.startsWith("@")) u = u.substring(1);
            if (!u.matches("[a-z0-9._]{3,16}")) {
                ClientPhone.notify(app.equals("gram") ? "minegram" : "minechats", "Identifiant", "3 à 16 caractères (a-z, 0-9, . _)");
                return;
            }
            CompoundTag t = new CompoundTag();
            t.putString("app", app);
            t.putString("user", u);
            send("app_user", t);
        }

        private void savePass() {
            if (old.value.isEmpty() || neu.value.isEmpty()) return;
            CompoundTag t = new CompoundTag();
            t.putString("app", app);
            t.putString("old", old.value);
            t.putString("pass", neu.value);
            send("app_pass", t);
            old.value = neu.value = "";
        }
    }

    @SuppressWarnings("unused")
    private static void unused(App a) {}
}
