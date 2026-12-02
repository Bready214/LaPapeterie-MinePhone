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
        cy += 16;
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

    @SuppressWarnings("unused")
    private static void unused(App a) {}
}
