package com.minephone.client.pc.sites;

import com.minephone.client.ClientEco;
import com.minephone.client.pc.BrowserWin;
import com.minephone.client.pc.ComputerScreen;
import com.minephone.client.pc.Pc;
import com.minephone.client.pc.PcField;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/**
 * Formulaire MineConnect commun aux sites : connexion avec l'adresse MineMail et le mot de passe,
 * ou création de compte (particulier ou professionnel si autorisé).
 */
public class ConnectBox {
    private final PcField email = new PcField("adresse@minemail.fr").max(50), pass = new PcField("Mot de passe").max(30),
            user = new PcField("prenom.nom").max(20), pass1 = new PcField("Mot de passe").max(30),
            pass2 = new PcField("Confirmer le mot de passe").max(30);
    private boolean create;
    private String role = "";
    private String error = "";

    /** Dessine le formulaire ; renvoie sa hauteur. */
    public int render(ComputerScreen os, GuiGraphics g, int x, int y, int w, int accent, String service) {
        int h = create ? 150 : 104;
        Sites.box(g, x, y, w, h, 0xFFFFFFFF, Sites.LINE);
        int cy = y + 8;
        Pc.scaled(g, "§l" + (create ? "Créer un compte MineConnect" : "Se connecter avec MineConnect"), x + 10, cy, 1f, Sites.TEXT);
        cy += 12;
        Pc.scaled(g, "Votre adresse MineMail donne accès à " + service + ".", x + 10, cy, 0.65f, Sites.GRAY);
        cy += 12;
        int fw = Math.min(w - 120, 170);
        pass.secret = pass1.secret = pass2.secret = true;
        if (!create) {
            Pc.text(g, "Adresse e-mail", x + 10, cy + 3, Sites.TEXT);
            email.render(os, g, x + 100, cy, fw, 14);
            cy += 18;
            Pc.text(g, "Mot de passe", x + 10, cy + 3, Sites.TEXT);
            pass.onEnter = v -> login();
            pass.render(os, g, x + 100, cy, fw, 14);
            cy += 20;
            Sites.btn(os, g, "Se connecter", x + 10, cy, 90, 16, accent, 0xFFFFFFFF, this::login);
            Pc.scaled(g, "§nCréer un compte", x + 110, cy + 5, 0.8f, accent);
            os.hit(x + 106, cy, 80, 16, () -> {
                create = true;
                error = "";
            });
        } else {
            Pc.text(g, "Adresse", x + 10, cy + 3, Sites.TEXT);
            user.render(os, g, x + 100, cy, fw - 70, 14);
            String dom = role.equals("agent") ? "@ants.gouv.fr" : role.equals("banquier") ? "@creditcraft.fr" : "@minemail.fr";
            Pc.scaled(g, dom, x + 102 + fw - 70, cy + 4, 0.7f, Sites.GRAY);
            cy += 18;
            Pc.text(g, "Mot de passe", x + 10, cy + 3, Sites.TEXT);
            pass1.render(os, g, x + 100, cy, fw, 14);
            cy += 18;
            Pc.text(g, "Confirmation", x + 10, cy + 3, Sites.TEXT);
            pass2.render(os, g, x + 100, cy, fw, 14);
            cy += 18;
            // Type de compte : particulier, ou professionnel si autorisé par un administrateur
            String allowed = ClientEco.allowed;
            Pc.text(g, "Compte", x + 10, cy + 3, Sites.TEXT);
            String[][] types = {{"", "Particulier"}, {"agent", "Agent de l'État"}, {"banquier", "Banquier"}};
            int bx = x + 100;
            for (String[] t : types) {
                boolean ok = t[0].isEmpty() || allowed.equals("op") || allowed.equals(t[0]);
                if (!ok) continue;
                int bw = Pc.font().width(t[1]) + 10;
                boolean sel = role.equals(t[0]);
                Sites.btn(os, g, t[1], bx, cy, bw, 14, sel ? accent : 0xFFEEEEEE, sel ? 0xFFFFFFFF : Sites.TEXT, () -> role = t[0]);
                bx += bw + 4;
            }
            cy += 20;
            Sites.btn(os, g, "Créer le compte", x + 10, cy, 100, 16, accent, 0xFFFFFFFF, this::register);
            Pc.scaled(g, "§nJ'ai déjà un compte", x + 120, cy + 5, 0.8f, accent);
            os.hit(x + 116, cy, 90, 16, () -> {
                create = false;
                error = "";
            });
        }
        if (!error.isEmpty()) Pc.scaled(g, error, x + 10, y + h - 10, 0.7f, 0xFFC42B1C);
        return h;
    }

    private void login() {
        if (email.value.isBlank() || pass.value.isEmpty()) {
            error = "Adresse et mot de passe obligatoires";
            return;
        }
        error = "";
        CompoundTag t = new CompoundTag();
        t.putString("email", email.value.trim());
        t.putString("pass", pass.value);
        ClientEco.send("mail_login", t);
        pass.value = "";
    }

    private void register() {
        if (!user.value.trim().toLowerCase().matches("[a-z0-9._-]{3,20}")) {
            error = "Adresse : 3 à 20 caractères (a-z, 0-9, . _ -)";
            return;
        }
        if (pass1.value.length() < 4 || !pass1.value.equals(pass2.value)) {
            error = pass1.value.length() < 4 ? "Mot de passe : 4 caractères minimum" : "Les mots de passe ne correspondent pas";
            return;
        }
        error = "";
        CompoundTag t = new CompoundTag();
        t.putString("user", user.value.trim());
        t.putString("pass", pass1.value);
        t.putString("role", role);
        ClientEco.send("mail_register", t);
        pass1.value = pass2.value = "";
    }

    /** Petit bandeau « connecté en tant que … » avec déconnexion. */
    public static void connected(ComputerScreen os, GuiGraphics g, int x, int y, int w, int accent) {
        String s = "Connecté : " + ClientEco.email + (ClientEco.role.isEmpty() ? "" : "  · " + (ClientEco.role.equals("agent") ? "Agent" : "Banquier"));
        Pc.scaled(g, s, x, y, 0.7f, Sites.GRAY);
        Pc.scaled(g, "§nSe déconnecter", x + w - 62, y, 0.7f, accent);
        os.hit(x + w - 64, y - 2, 64, 10, () -> ClientEco.send("mail_logout", new CompoundTag()));
    }

    @SuppressWarnings("unused")
    private static void unused(BrowserWin b) {}
}
