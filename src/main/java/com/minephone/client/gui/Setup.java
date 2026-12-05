package com.minephone.client.gui;

import com.minephone.client.ClientEco;
import com.minephone.client.ClientPhone;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/**
 * Première configuration d'un téléphone neuf (sorti de l'inventaire créatif ou fabriqué) :
 * « Bonjour », installation de MineOS, ce que sait faire le téléphone, apparence, affichage,
 * connexion au compte (l'adresse MineMail créée avec le personnage PersoManager), puis accueil.
 */
public final class Setup {
    private Setup() {}

    private static int step; // 0 bonjour, 1 installation, 2 fonctions, 3 apparence, 4 affichage, 5 compte, 6 fini
    private static int scroll;
    private static final TextField EMAIL = new TextField("prenom.nom@minemail.fr");
    private static final TextField PASS = new TextField("Mot de passe");
    private static long sentAt;

    static {
        PASS.secret = true;
    }

    /** Téléphone neuf pas encore configuré. */
    public static boolean pending() {
        return ClientPhone.id != null && ClientPhone.phone.getBoolean("fresh") && !ClientPhone.flag("setupDone");
    }

    private static final String[] HELLO = {"Bonjour", "Hello", "Hola", "Ciao", "Hallo", "Olá", "Привет", "こんにちは"};

    private static final String[][] FEATURES = {
            {"Messages et appels", "Écris et appelle tes contacts, en groupe aussi."},
            {"Lumi", "Ton assistante vocale : dis « Lumi » et demande."},
            {"GPS", "Itinéraires, adresses, favoris et guidage vocal."},
            {"Appareil photo", "Photos, selfies et vidéos, partage dans Photos."},
            {"Mail", "Ta boîte MineMail, aussi pour les sites officiels."},
            {"YouTube Music", "La musique continue même téléphone rangé."},
            {"Store", "Télécharge MineGram, MineChats et bien d'autres."},
            {"Réglages", "Mode sombre, sonneries, volume, texte en gras…"}};

    private static void finish() {
        CompoundTag s = ClientPhone.settings();
        s.putBoolean("setupDone", true);
        s.putString("osSeen", OsUpdate.modVersion());
        s.putString("osNews", OsUpdate.newsKeyPublic());
        ClientPhone.saveSettings();
        step = 0;
    }

    private static void next() {
        step++;
        scroll = 0;
        OsUpdate.t0 = System.currentTimeMillis();
    }

    private static void button(PhoneScreen os, GuiGraphics g, String label, int x, int y, int w, Runnable r) {
        Ui.roundRect(g, x, y, w, 20, 10, Ui.BLUE);
        var font = Ui.font();
        float s = Math.min(0.85f, (w - 16) / (float) font.width("§l" + label));
        Ui.scaled(g, "§l" + label, x + w / 2f, y + 10 - 4 * s, s, 0xFFFFFFFF, true);
        os.hit(x, y, w, 20, r);
    }

    private static void choice(PhoneScreen os, GuiGraphics g, String label, boolean sel, int x, int y, int w, int h, Runnable r) {
        Ui.roundRect(g, x, y, w, h, 8, sel ? Ui.BLUE : Ui.card());
        Ui.scaled(g, label, x + w / 2f, y + h - 11, 0.7f, sel ? 0xFFFFFFFF : Ui.fg(), true);
        os.hit(x, y, w, h, r);
    }

    public static void render(PhoneScreen os, GuiGraphics g, int x, int y, int w, int h) {
        var font = Ui.font();
        long now = System.currentTimeMillis();
        int top = y + 26;
        int bx = x + 12, bw = w - 24, by = y + h - 36;
        if (step == 1) {
            // Installation de MineOS : mêmes écrans que la mise à jour
            if (OsUpdate.renderInstall(os, g, x, y, w, h)) next();
            return;
        }
        if (step == 0) {
            g.fill(x, y, x + w, y + h, 0xFFFFFFFF);
            int i = (int) ((now / 1600) % HELLO.length);
            float a = (now % 1600) / 1600f;
            int alpha = (int) (255 * Math.min(1, Math.min(a * 4, (1 - a) * 4)));
            Ui.scaled(g, "§l" + HELLO[i], x + w / 2f, y + h / 2f - 20, 2f, (Math.max(8, alpha) << 24), true);
            Ui.scaled(g, "Touche pour commencer", x + w / 2f, y + h - 50, 0.7f, 0xFF8E8E93, true);
            os.hit(x, y, w, h, Setup::next);
            return;
        }
        g.fill(x, y, x + w, y + h, Ui.bg());
        int fg = Ui.fg(), sub = Ui.sub();
        switch (step) {
            case 2 -> {
                Ui.scaled(g, "§lTon nouveau téléphone", x + w / 2f, top, 1f, fg, true);
                int ly = top + 18;
                for (String[] f : FEATURES) {
                    Ui.circle(g, x + 16, ly + 5, 3, Ui.BLUE);
                    Ui.scaled(g, "§l" + f[0], x + 24, ly, 0.75f, fg, false);
                    ly += 9;
                    for (String l : Ui.wrap(font, f[1], (int) ((w - 34) / 0.62f))) {
                        Ui.scaled(g, l, x + 24, ly, 0.62f, sub, false);
                        ly += 7;
                    }
                    ly += 4;
                    if (ly > by - 12) break;
                }
                button(os, g, "Continuer", bx, by, bw, Setup::next);
            }
            case 3 -> {
                Ui.scaled(g, "§lApparence", x + w / 2f, top, 1f, fg, true);
                Ui.scaled(g, "Choisis un thème, modifiable dans Réglages.", x + w / 2f, top + 14, 0.6f, sub, true);
                int cw = (w - 36) / 2, ch = 92, cy = top + 30;
                boolean dark = ClientPhone.dark();
                // aperçus
                Ui.roundRect(g, x + 12, cy, cw, ch, 8, !dark ? Ui.BLUE : 0x00000000);
                Ui.roundRect(g, x + 14, cy + 2, cw - 4, ch - 18, 6, 0xFFF2F2F7);
                Ui.roundRect(g, x + 20, cy + 10, cw - 16, 8, 3, 0xFFFFFFFF);
                Ui.roundRect(g, x + 20, cy + 22, cw - 26, 8, 3, 0xFFFFFFFF);
                Ui.scaled(g, "Clair", x + 12 + cw / 2f, cy + ch - 12, 0.75f, fg, true);
                os.hit(x + 12, cy, cw, ch, () -> setFlag("dark", false));
                int dx = x + 24 + cw;
                Ui.roundRect(g, dx, cy, cw, ch, 8, dark ? Ui.BLUE : 0x00000000);
                Ui.roundRect(g, dx + 2, cy + 2, cw - 4, ch - 18, 6, 0xFF000000);
                Ui.roundRect(g, dx + 8, cy + 10, cw - 16, 8, 3, 0xFF2C2C2E);
                Ui.roundRect(g, dx + 8, cy + 22, cw - 26, 8, 3, 0xFF2C2C2E);
                Ui.scaled(g, "Sombre", dx + cw / 2f, cy + ch - 12, 0.75f, fg, true);
                os.hit(dx, cy, cw, ch, () -> setFlag("dark", true));
                button(os, g, "Continuer", bx, by, bw, Setup::next);
            }
            case 4 -> {
                Ui.scaled(g, "§lAffichage", x + w / 2f, top, 1f, fg, true);
                int cy = top + 20;
                Ui.scaled(g, "Taille des icônes", x + 12, cy, 0.75f, fg, false);
                cy += 11;
                int size = ClientPhone.setting("iconSize", 1), cw = (w - 32) / 3;
                String[] names = {"Petites", "Normales", "Grandes"};
                for (int i = 0; i < 3; i++) {
                    int k = i, cx = x + 12 + i * (cw + 4);
                    choice(os, g, names[i], size == i, cx, cy, cw, 40, () -> setInt("iconSize", k));
                    int s = 8 + i * 3;
                    com.minephone.client.gui.Apps.drawIcon(g, "messages", cx + (cw - s) / 2, cy + 5, s);
                }
                cy += 50;
                boolean bold = ClientPhone.flag("bold");
                Ui.roundRect(g, x + 12, cy, w - 24, 22, 8, Ui.card());
                Ui.scaled(g, "Texte en gras", x + 18, cy + 8, 0.75f, fg, false);
                int tx = x + w - 40;
                Ui.roundRect(g, tx, cy + 5, 22, 12, 6, bold ? 0xFF34C759 : 0xFF8E8E93);
                Ui.circle(g, bold ? tx + 16 : tx + 6, cy + 11, 5, 0xFFFFFFFF);
                os.hit(x + 12, cy, w - 24, 22, () -> setFlag("bold", !bold));
                cy += 30;
                Ui.scaled(g, "Aperçu : Bonjour, voici ton téléphone.", x + 12, cy, 0.75f, sub, false);
                button(os, g, "Continuer", bx, by, bw, Setup::next);
            }
            case 5 -> {
                com.minephone.client.gui.Apps.drawIcon(g, "mail", x + w / 2 - 14, top - 2, 28);
                Ui.scaled(g, "§lConnexion au compte", x + w / 2f, top + 32, 0.95f, fg, true);
                int ly = top + 46;
                for (String l : Ui.wrap(font, "Utilise l'adresse et le mot de passe choisis à la création de ton personnage. Mail sera déjà connecté.", (int) ((w - 24) / 0.6f))) {
                    Ui.scaled(g, l, x + w / 2f, ly, 0.6f, sub, true);
                    ly += 7;
                }
                ly += 6;
                int fb = Ui.dark() ? 0xFF2C2C2E : 0xFFFFFFFF;
                EMAIL.render(os, g, x + 12, ly, w - 24, 18, fb);
                PASS.render(os, g, x + 12, ly + 22, w - 24, 18, fb);
                PASS.onEnter = v -> login();
                boolean waiting = now - sentAt < 3000;
                if (ClientEco.logged()) {
                    next();
                    return;
                }
                button(os, g, waiting ? "Connexion…" : "Se connecter", bx, ly + 48, bw, Setup::login);
                Ui.scaled(g, "Plus tard", x + w / 2f, by + 8, 0.7f, Ui.BLUE, true);
                os.hit(x + w / 2 - 30, by + 2, 60, 16, Setup::next);
            }
            default -> {
                Ui.scaled(g, "§lBienvenue !", x + w / 2f, y + h / 2f - 40, 1.6f, fg, true);
                String who = ClientEco.logged() ? ClientEco.email : "";
                if (!who.isEmpty()) Ui.scaled(g, "Connecté : " + who, x + w / 2f, y + h / 2f - 16, 0.6f, sub, true);
                Ui.scaled(g, "Ton téléphone est prêt.", x + w / 2f, y + h / 2f - 6, 0.75f, sub, true);
                button(os, g, "Commencer", bx, by, bw, Setup::finish);
            }
        }
    }

    private static void login() {
        if (EMAIL.value.isBlank() || PASS.value.isEmpty()) return;
        CompoundTag t = new CompoundTag();
        t.putString("email", EMAIL.value.trim());
        t.putString("pass", PASS.value);
        ClientEco.send("mail_login", t);
        PASS.value = "";
        sentAt = System.currentTimeMillis();
    }

    private static void setFlag(String k, boolean v) {
        ClientPhone.settings().putBoolean(k, v);
        ClientPhone.saveSettings();
    }

    private static void setInt(String k, int v) {
        ClientPhone.settings().putInt(k, v);
        ClientPhone.saveSettings();
    }
}
