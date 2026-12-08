package com.minephone.client.gui.apps;

import com.minephone.Ringtones;
import com.minephone.client.ClientPhone;
import com.minephone.client.Scheduler;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.item.SimCardItem;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;

/** Réglages : mode avion, Wi-Fi, sons, luminosité, fond d'écran, accessibilité, SIM, informations. */
public class SettingsApp extends App {
    private String page = "main";
    private int scroll;
    private int cy; // curseur de mise en page
    private final TextField oldPin = new TextField("Ancien code PIN").digits(4);
    private final TextField newPin = new TextField("Nouveau code PIN").digits(4);
    private final TextField phoneName = new TextField("Nom de l'iPhone");
    private final TextField lockOld = new TextField("Code actuel").digits(6);
    private final TextField lockNew = new TextField("Nouveau code (4 ou 6 chiffres)").digits(6);
    private final TextField lockNew2 = new TextField("Confirmer le nouveau code").digits(6);

    @Override
    public boolean back() {
        if (!page.equals("main")) {
            page = "main";
            scroll = 0;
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

    private void go(String p) {
        page = p;
        scroll = 0;
    }

    private void setPfp(long pid) {
        CompoundTag t = ClientPhone.action("phone_pfp");
        t.putLong("pid", pid);
        com.minephone.network.Net.toServer(t);
        go("main");
    }

    private static void set(String k, boolean v) {
        ClientPhone.settings().putBoolean(k, v);
        ClientPhone.saveSettings();
    }

    private static void setInt(String k, int v) {
        ClientPhone.settings().putInt(k, v);
        ClientPhone.saveSettings();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (page.equals("pfp")) {
            // Photo de profil du propriétaire, choisie dans la galerie
            boolean has = ClientPhone.phoneTag().getLong("ownerPfp") > 0;
            navBar(g, "Photo de profil", "Réglages", () -> go("main"), has ? "Retirer" : null, () -> setPfp(0));
            PhotosApp.grid(this, os, g, x, y + TOP + 22, w, h - TOP - 24, scroll, this::setPfp);
            if (ClientPhone.gallery.length == 0) Ui.centered(g, "Galerie vide : prends une photo d'abord", x + w / 2, y + h / 2, Ui.sub());
            return;
        }
        String title = switch (page) {
            case "sounds" -> "Sons et vibrations";
            case "display" -> "Luminosité et affichage";
            case "wall" -> "Fond d'écran";
            case "access" -> "Accessibilité";
            case "sim" -> "Carte SIM";
            case "about" -> "Informations";
            case "wifi" -> "Wi-Fi";
            case "bt" -> "Bluetooth";
            case "lock" -> "Code";
            case "ring" -> "Sonnerie";
            case "tone" -> "Son des messages";
            default -> "Réglages";
        };
        int top = y + TOP + (page.equals("main") ? 30 : 20);
        os.pushClip(g, x, top, x + w, y + h - 10);
        cy = top + 6 - scroll;
        switch (page) {
            case "sounds" -> sounds(g);
            case "display" -> display(g);
            case "wall" -> wall(g);
            case "access" -> access(g);
            case "sim" -> sim(g);
            case "about" -> about(g);
            case "wifi" -> wifi(g);
            case "bt" -> bluetooth(g);
            case "lock" -> lock(g);
            case "ring" -> ring(g);
            case "tone" -> tone(g);
            default -> main(g);
        }
        int contentH = cy + scroll - top;
        os.popClip(g);
        scroll = Math.max(0, Math.min(scroll, contentH - (y + h - 10 - top)));
        g.fill(x, y + TOP, x + w, top, Ui.bg());
        if (page.equals("main")) largeTitle(g, title, y + TOP + 10);
        else navBar(g, title, page.equals("ring") || page.equals("tone") ? "Sons" : "Réglages",
                () -> go(page.equals("ring") || page.equals("tone") ? "sounds" : "main"), null, null);
    }

    // ---------- Composants ----------

    private void group(int rows) {
        // espace avant un groupe
    }

    private void row(GuiGraphics g, int color, String glyph, String label, String value, Runnable click) {
        Ui.roundRect(g, x + 6, cy, w - 12, 20, 0, Ui.card());
        int tx = x + 12;
        if (glyph != null) {
            Ui.roundRect(g, x + 10, cy + 3, 14, 14, 4, color);
            Ui.centered(g, glyph, x + 17, cy + 6, 0xFFFFFFFF);
            tx = x + 30;
        }
        int right = x + w - 12;
        if (value != null) {
            int lw = Math.min(font.width(label), (right - tx) * 3 / 5);
            String v = Ui.clip(font, value, Math.max(8, right - tx - lw - 8 - (click != null ? font.width(" ›") : 0))) + (click != null ? " ›" : "");
            g.drawString(font, v, right - font.width(v), cy + 6, Ui.sub(), false);
            right -= font.width(v) + 6;
        } else if (click == null) right = x + w - 42; // place de l'interrupteur
        Ui.text(g, Ui.clip(font, label, right - tx), tx, cy + 6, Ui.fg());
        g.fill(tx, cy + 19, x + w - 6, cy + 20, Ui.sep());
        if (click != null) os.hit(x + 6, cy, w - 12, 20, click);
        cy += 20;
    }

    private void toggleRow(GuiGraphics g, int color, String glyph, String label, boolean on, Runnable click) {
        row(g, color, glyph, label, null, null);
        toggle(g, x + w - 36, cy - 16, on, click);
    }

    private void header(GuiGraphics g, String s) {
        cy += 6;
        g.drawString(font, s.toUpperCase(), x + 12, cy, Ui.sub(), false);
        cy += 11;
    }

    private void note(GuiGraphics g, String s) {
        for (String l : Ui.wrap(font, s, w - 24)) {
            g.drawString(font, l, x + 12, cy + 3, Ui.sub(), false);
            cy += 10;
        }
        cy += 4;
    }

    private void sliderRow(GuiGraphics g, String left, int value, java.util.function.IntConsumer set) {
        Ui.roundRect(g, x + 6, cy, w - 12, 22, 0, Ui.card());
        g.drawString(font, left, x + 12, cy + 7, Ui.sub(), false);
        slider(g, x + 26, cy + 7, w - 44, value, set);
        cy += 22;
    }

    // ---------- Pages ----------

    private void main(GuiGraphics g) {
        // Fiche du propriétaire : le premier qui a déverrouillé ce téléphone
        var tag = ClientPhone.phoneTag();
        String owner = tag.getString("owner");
        boolean mine = tag.hasUUID("ownerId") && Minecraft.getInstance().player != null
                && tag.getUUID("ownerId").equals(Minecraft.getInstance().player.getUUID());
        String shown = owner.isEmpty() ? Minecraft.getInstance().getUser().getName() : owner;
        Ui.roundRect(g, x + 6, cy, w - 12, 34, 10, Ui.card());
        MessagesApp.ownerAvatar(g, shown, x + 12, cy + 5, 24, Ui.card());
        Ui.text(g, Ui.clip(font, shown, w - 60), x + 42, cy + 7, Ui.fg());
        g.drawString(font, owner.isEmpty() ? "Identifiant MinePhone" : mine ? "Propriétaire · photo de profil ›" : "Propriétaire de ce téléphone",
                x + 42, cy + 18, Ui.sub(), false);
        if (mine) os.hit(x + 6, cy, w - 12, 34, () -> go("pfp"));
        cy += 40;
        toggleRow(g, Ui.ORANGE, "✈", "Mode Avion", ClientPhone.flag("airplane"), () -> {
            set("airplane", !ClientPhone.flag("airplane"));
            if (!ClientPhone.flag("airplane")) ClientPhone.send("sync");
        });
        row(g, Ui.BLUE, "≋", "Wi-Fi", ClientPhone.wifiConnected() ? ClientPhone.settings().getString("wifiSsid")
                : ClientPhone.flag("noWifi") ? "Désactivé" : "Non connecté", () -> {
            go("wifi");
            com.minephone.client.ClientWifi.scanned = false;
        });
        row(g, Ui.BLUE, "B", "Bluetooth", com.minephone.client.ClientBt.connected != null ? "Enceinte" : "Non connecté", () -> {
            go("bt");
            com.minephone.client.ClientBt.scan();
        });
        row(g, Ui.GREEN, "▲", "Réseau cellulaire", !ClientPhone.hasSim() ? "Pas de SIM" : ClientPhone.unlocked ? "MineTel 5G" : "Verrouillée",
                () -> go("sim"));
        cy += 10;
        row(g, Ui.RED, "♪", "Sons et vibrations", null, () -> go("sounds"));
        toggleRow(g, 0xFF5E5CE6, "☾", "Ne pas déranger", ClientPhone.flag("dnd"), () -> set("dnd", !ClientPhone.flag("dnd")));
        cy += 10;
        row(g, Ui.GRAY, "⚙", "Général", null, () -> go("about"));
        row(g, Ui.BLUE, "☼", "Luminosité et affichage", null, () -> go("display"));
        row(g, 0xFF30B0C7, "❀", "Fond d'écran", null, () -> go("wall"));
        row(g, Ui.BLUE, "♿", "Accessibilité", null, () -> go("access"));
        cy += 10;
        row(g, Ui.RED, "⚿", "Code de verrouillage", ClientPhone.hasLock ? "Activé" : "Désactivé", () -> {
            lockOld.value = "";
            lockNew.value = "";
            lockNew2.value = "";
            go("lock");
        });
        row(g, Ui.GREEN, "▣", "Code PIN de la SIM", null, () -> go("sim"));
        row(g, Ui.GRAY, "A", "Store", null, () -> os.launch("store", ""));
    }

    private long joining;
    private final TextField wifiKey = new TextField("Mot de passe");

    private void scan() {
        com.minephone.client.ClientWifi.scanned = true;
        com.minephone.client.ClientWifi.send("wifi_scan", new CompoundTag());
    }

    private void bluetooth(GuiGraphics g) {
        if (com.minephone.client.ClientBt.connected != null) {
            int[] c = com.minephone.client.ClientBt.connected;
            row(g, Ui.GREEN, "♫", "Enceinte Bluetooth", c[0] + " " + c[1] + " " + c[2], null);
            note(g, "La musique du téléphone (YouTube Music, vidéos…) sort sur l'enceinte : tous les joueurs proches l'entendent.");
            row(g, Ui.RED, "✕", "Se déconnecter", null, com.minephone.client.ClientBt::disconnect);
        }
        header(g, "Appareils à proximité (50 blocs)");
        if (com.minephone.client.ClientBt.scanning) row(g, Ui.GRAY, "…", "Recherche en cours", null, null);
        for (var sp : com.minephone.client.ClientBt.FOUND) {
            boolean cur = com.minephone.client.ClientBt.isConnected(sp);
            String busy = sp.getString("busy");
            String v = cur ? "Connecté" : !busy.isEmpty() ? "Utilisée par " + busy : sp.getInt("d") + " m";
            String name = sp.contains("name") ? sp.getString("name") : "Enceinte Bluetooth";
            row(g, cur ? Ui.GREEN : Ui.BLUE, "♫", name, v, cur || !busy.isEmpty() ? null : () -> com.minephone.client.ClientBt.connect(sp));
        }
        if (!com.minephone.client.ClientBt.scanning && com.minephone.client.ClientBt.FOUND.isEmpty())
            note(g, "Aucun appareil trouvé. Allume une enceinte (clic droit dessus) et approche-toi à moins de 50 blocs, ou monte dans un véhicule équipé d'une radio.");
        cy += 6;
        row(g, Ui.BLUE, "⟳", "Rechercher des appareils", null, com.minephone.client.ClientBt::scan);
    }

    private void wifi(GuiGraphics g) {
        toggleRow(g, Ui.BLUE, "≋", "Wi-Fi", !ClientPhone.flag("noWifi"), () -> set("noWifi", !ClientPhone.flag("noWifi")));
        if (ClientPhone.flag("noWifi")) {
            note(g, "Le Wi-Fi est désactivé. Internet passe par les données de la carte SIM.");
            return;
        }
        if (ClientPhone.wifiConnected()) {
            row(g, Ui.GREEN, "✔", "Connecté à " + ClientPhone.settings().getString("wifiSsid"), null, null);
            row(g, Ui.RED, "✕", "Oublier ce réseau", null, () -> {
                ClientPhone.settings().remove("wifiBox");
                ClientPhone.settings().remove("wifiSsid");
                ClientPhone.saveSettings();
            });
        }
        header(g, "Réseaux");
        if (!com.minephone.client.ClientWifi.scanned) scan();
        for (var n : com.minephone.client.ClientWifi.networks) {
            long box = n.getLong("box");
            boolean cur = ClientPhone.wifiConnected() && ClientPhone.settings().getLong("wifiBox") == box;
            String bars = "▂▄▆█".substring(0, Math.max(1, Math.min(4, n.getInt("signal"))));
            row(g, Ui.BLUE, "≋", n.getString("ssid"), cur ? "✔" : bars + " ⚿", cur ? null : () -> {
                joining = joining == box ? 0 : box;
                wifiKey.value = "";
                os.focused = wifiKey;
            });
            if (joining == box) {
                wifiKey.secret = true;
                wifiKey.maxLen = 40;
                wifiKey.onEnter = v -> joinWifi(box);
                Ui.roundRect(g, x + 6, cy, w - 12, 24, 0, Ui.card());
                wifiKey.render(os, g, x + 10, cy + 4, w - 80, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
                button(g, "Rejoindre", x + w - 66, cy + 4, 56, 16, Ui.BLUE, () -> joinWifi(box));
                cy += 26;
            }
        }
        if (com.minephone.client.ClientWifi.networks.isEmpty()) note(g, "Aucun réseau à portée (40 blocs autour d'une box internet).");
        cy += 4;
        row(g, Ui.GRAY, "⟳", "Rechercher à nouveau", null, this::scan);
        note(g, "La clé Wi-Fi est écrite sur l'étiquette de la box (clic droit sur la box).");
    }

    private void joinWifi(long box) {
        CompoundTag t = new CompoundTag();
        t.putLong("box", box);
        t.putString("key", wifiKey.value);
        com.minephone.client.ClientWifi.send("wifi_join", t);
        joining = 0;
        os.focused = null;
    }

    private void sounds(GuiGraphics g) {
        header(g, "Sonnerie et alertes");
        sliderRow(g, "◀", ClientPhone.setting("ringVol", 80), v -> setInt("ringVol", v));
        note(g, "Volume de la sonnerie, entendue aussi par les joueurs autour de toi. 0 = vibreur.");
        row(g, Ui.RED, "♪", "Sonnerie", Ringtones.NAMES[ClientPhone.setting("ringtone", 0) % Ringtones.NAMES.length], () -> go("ring"));
        row(g, Ui.BLUE, "✉", "Son des messages", Ringtones.TONES[ClientPhone.setting("msgTone", 0)], () -> go("tone"));
        header(g, "Volume des messages");
        sliderRow(g, "◀", ClientPhone.setting("msgVol", 70), v -> setInt("msgVol", v));
        header(g, "Volume des appels");
        sliderRow(g, "◀", ClientPhone.setting("callVol", 80), v -> setInt("callVol", v));
        header(g, "Système");
        toggleRow(g, Ui.GRAY, "⌨", "Clics du clavier", ClientPhone.flag("keyClicks"), () -> set("keyClicks", !ClientPhone.flag("keyClicks")));
        toggleRow(g, Ui.GRAY, "≈", "Vibreur", !ClientPhone.flag("noVibrate"), () -> set("noVibrate", !ClientPhone.flag("noVibrate")));
    }

    private void ring(GuiGraphics g) {
        header(g, "Sonneries");
        int cur = ClientPhone.setting("ringtone", 0);
        for (int i = 0; i < Ringtones.NAMES.length; i++) {
            int k = i;
            row(g, 0, null, Ringtones.NAMES[i], k == cur ? "✔" : "", () -> {
                setInt("ringtone", k);
                preview(k);
            });
        }
    }

    private void tone(GuiGraphics g) {
        header(g, "Sons des messages");
        int cur = ClientPhone.setting("msgTone", 0);
        for (int i = 0; i < Ringtones.TONES.length; i++) {
            int k = i;
            row(g, 0, null, Ringtones.TONES[i], k == cur ? "✔" : "", () -> {
                setInt("msgTone", k);
                ClientPhone.playTone(k);
            });
        }
    }

    private static void preview(int tone) {
        var sm = Minecraft.getInstance().getSoundManager();
        float vol = Math.max(0.15f, ClientPhone.setting("ringVol", 80) / 100f);
        for (int step = 0; step < Ringtones.length(tone); step++) {
            int n = Ringtones.note(tone, step);
            if (n < 0) continue;
            Scheduler.later(step * 2, () -> sm.play(SimpleSoundInstance.forUI(Ringtones.instrument(tone), Ringtones.pitch(n), vol)));
        }
    }

    private void display(GuiGraphics g) {
        header(g, "Apparence");
        Ui.roundRect(g, x + 6, cy, w - 12, 60, 0, Ui.card());
        int half = (w - 12) / 2;
        for (int i = 0; i < 2; i++) {
            boolean dark = i == 1;
            int px = x + 6 + half * i + half / 2 - 12;
            Ui.roundRect(g, px, cy + 6, 24, 34, 4, dark ? 0xFF1C1C1E : 0xFFF2F2F7);
            Ui.roundRect(g, px + 3, cy + 10, 18, 4, 2, dark ? 0xFF3A3A3C : 0xFFD0D0D5);
            Ui.centered(g, dark ? "Sombre" : "Clair", px + 12, cy + 43, Ui.fg());
            boolean sel = ClientPhone.dark() == dark;
            Ui.circle(g, px + 12, cy + 55, 3, sel ? Ui.BLUE : Ui.sep());
            os.hit(px - 6, cy, 36, 60, () -> set("dark", dark));
        }
        cy += 60;
        header(g, "Luminosité");
        sliderRow(g, "☼", ClientPhone.setting("bright", 100), v -> setInt("bright", Math.max(15, v)));
        header(g, "Affichage");
        toggleRow(g, Ui.ORANGE, "☀", "Texte en gras", ClientPhone.flag("bold"), () -> set("bold", !ClientPhone.flag("bold")));
        int isz = ClientPhone.setting("iconSize", 1);
        toggleRow(g, Ui.BLUE, "▦", "Grandes icônes (" + new String[]{"petites", "normales", "grandes"}[Math.max(0, Math.min(2, isz))] + ")", isz == 2,
                () -> setInt("iconSize", (isz + 1) % 3));
        toggleRow(g, Ui.BLUE, "⤢", "Zoom de l'écran", ClientPhone.flag("zoom"), () -> {
            set("zoom", !ClientPhone.flag("zoom"));
            os.init(Minecraft.getInstance(), os.width, os.height);
        });
        toggleRow(g, Ui.BLUE, "A", "Police lisse (HD)", ClientPhone.flag("hdFont"), () -> {
            set("hdFont", !ClientPhone.flag("hdFont"));
            os.init(Minecraft.getInstance(), os.width, os.height);
        });
    }

    private void wall(GuiGraphics g) {
        header(g, "Choisir un fond d'écran");
        int cols = 3, cw = (w - 24) / cols, chh = cw * 2;
        int start = cy;
        for (int i = 0; i < Ui.WALLPAPERS.length; i++) {
            int wx = x + 8 + (i % cols) * (cw + 4), wy = start + (i / cols) * (chh + 16);
            int old = ClientPhone.setting("wallpaper", 0);
            long oldPhoto = ClientPhone.settings().getLong("wallPhoto");
            ClientPhone.settings().putInt("wallpaper", i);
            ClientPhone.settings().putLong("wallPhoto", 0);
            os.pushClip(g, wx, wy, wx + cw, wy + chh);
            Ui.wallpaper(g, wx, wy, cw, chh);
            os.popClip(g);
            ClientPhone.settings().putInt("wallpaper", old);
            ClientPhone.settings().putLong("wallPhoto", oldPhoto);
            boolean sel = old == i && oldPhoto <= 0;
            if (sel) {
                g.fill(wx - 1, wy - 1, wx + cw + 1, wy, Ui.BLUE);
                g.fill(wx - 1, wy + chh, wx + cw + 1, wy + chh + 1, Ui.BLUE);
                g.fill(wx - 1, wy, wx, wy + chh, Ui.BLUE);
                g.fill(wx + cw, wy, wx + cw + 1, wy + chh, Ui.BLUE);
            }
            Ui.scaled(g, Ui.clip(font, Ui.WALLPAPERS[i], (int) (cw / 0.7f)), wx + cw / 2f, wy + chh + 3, 0.7f, Ui.fg(), true);
            int k = i;
            os.hit(wx, wy, cw, chh, () -> {
                ClientPhone.settings().putInt("wallpaper", k);
                ClientPhone.settings().putLong("wallPhoto", 0);
                ClientPhone.saveSettings();
            });
        }
        cy = start + ((Ui.WALLPAPERS.length + cols - 1) / cols) * (chh + 16);
        row(g, 0xFF30B0C7, "❀", "Choisir dans Photos", null, () -> os.launch("photos", ""));
        note(g, "Ouvre une photo puis touche « Fond d'écran ».");
    }

    private void access(GuiGraphics g) {
        header(g, "Vision");
        toggleRow(g, Ui.BLUE, "B", "Texte en gras", ClientPhone.flag("bold"), () -> set("bold", !ClientPhone.flag("bold")));
        toggleRow(g, Ui.BLUE, "◐", "Contraste élevé", ClientPhone.flag("contrast"), () -> set("contrast", !ClientPhone.flag("contrast")));
        toggleRow(g, Ui.BLUE, "⤢", "Zoom (téléphone plus grand)", ClientPhone.flag("zoom"), () -> {
            set("zoom", !ClientPhone.flag("zoom"));
            os.init(Minecraft.getInstance(), os.width, os.height);
        });
        toggleRow(g, Ui.BLUE, "☾", "Mode sombre", ClientPhone.dark(), () -> set("dark", !ClientPhone.dark()));
        header(g, "Audition");
        toggleRow(g, Ui.RED, "!", "Flash des notifications", ClientPhone.flag("flash"), () -> set("flash", !ClientPhone.flag("flash")));
        note(g, "Les notifications apparaissent en haut de l'écran même quand le téléphone est rangé.");
        header(g, "Interaction");
        toggleRow(g, Ui.GRAY, "⌨", "Clics du clavier", ClientPhone.flag("keyClicks"), () -> set("keyClicks", !ClientPhone.flag("keyClicks")));
    }

    private void sim(GuiGraphics g) {
        if (!ClientPhone.hasSim()) {
            header(g, "Carte SIM");
            note(g, "Aucune carte SIM. Fabrique une carte SIM (ou prends-la dans l'onglet créatif) : elle reçoit un numéro unique, un code PIN et un code PUK dès qu'elle est dans ton inventaire.");
            row(g, Ui.GREEN, "+", "Insérer une carte SIM", null, () -> ClientPhone.send("insert_sim"));
            return;
        }
        header(g, "Ma ligne");
        row(g, Ui.GREEN, "☎", "Numéro", SimCardItem.format(ClientPhone.number), null);
        row(g, Ui.GREEN, "▲", "Opérateur", "MineTel", null);
        row(g, Ui.GREEN, "●", "État", ClientPhone.blocked ? "Bloquée (PUK)" : ClientPhone.unlocked ? "Connectée" : "Code PIN requis", null);
        if (!ClientPhone.unlocked) {
            row(g, Ui.BLUE, "▣", "Saisir le code PIN", null, () -> {
                os.home();
                os.refresh();
            });
        }
        header(g, "Changer le code PIN");
        Ui.roundRect(g, x + 6, cy, w - 12, 68, 0, Ui.card());
        oldPin.secret = true;
        newPin.secret = true;
        oldPin.render(os, g, x + 12, cy + 6, w - 24, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
        newPin.render(os, g, x + 12, cy + 26, w - 24, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0);
        int by = cy + 46;
        cy += 68;
        button(g, "Modifier le code", x + 12, by, w - 24, 16, Ui.BLUE, () -> {
            CompoundTag t = ClientPhone.action("change_pin");
            t.putString("old", oldPin.value);
            t.putString("new", newPin.value);
            Net.toServer(t);
            oldPin.value = "";
            newPin.value = "";
        });
        note(g, "Le PIN est demandé à chaque démarrage du téléphone. Après 3 erreurs la SIM se bloque : le code PUK est écrit sur la carte.");
        cy += 4;
        row(g, Ui.RED, "⏏", "Retirer la carte SIM", null, () -> ClientPhone.send("remove_sim"));
    }

    private void about(GuiGraphics g) {
        header(g, "Informations");
        phoneName.maxLen = 24;
        String name = ClientPhone.settings().getString("name");
        if (name.isEmpty()) name = "iPhone de " + Minecraft.getInstance().getUser().getName();
        row(g, 0, null, "Nom", name, null);
        row(g, 0, null, "Version d'iOS", com.minephone.client.gui.OsUpdate.installed(), null);
        row(g, 0, null, "Modèle", "iPhone 16 Pro", null);
        row(g, 0, null, "Numéro", ClientPhone.hasSim() ? SimCardItem.format(ClientPhone.number) : "—", null);
        row(g, 0, null, "Applications", String.valueOf(ClientPhone.apps().size()), null);
        row(g, 0, null, "Photos", String.valueOf(ClientPhone.gallery.length), null);
        header(g, "Stockage");
        {
            long apps = com.minephone.client.ClientStorage.appsBytes(), ph = com.minephone.client.ClientStorage.photos,
                    vi = com.minephone.client.ClientStorage.videos, cap = com.minephone.client.ClientStorage.CAPACITY;
            long used = apps + ph + vi;
            Ui.roundRect(g, x + 6, cy, w - 12, 52, 0, Ui.card());
            Ui.fit(g, com.minephone.client.ClientStorage.format(used) + " utilisés sur 32 Go", x + 12, cy + 4, w - 24, 1f, Ui.fg(), false);
            int bw = w - 24, bx = x + 12;
            g.fill(bx, cy + 17, bx + bw, cy + 23, Ui.sep());
            long[] parts = {apps, ph, vi};
            int[] cols = {0xFF0A84FF, 0xFFFFCC00, 0xFFFF2D55};
            String[] names = {"Applis", "Photos", "Vidéos"};
            int px = bx;
            for (int k = 0; k < 3; k++) {
                int pw = parts[k] <= 0 ? 0 : Math.max(2, (int) (bw * (double) parts[k] / cap));
                g.fill(px, cy + 17, Math.min(bx + bw, px + pw), cy + 23, cols[k]);
                px += pw;
            }
            int lx = bx;
            for (int k = 0; k < 3; k++) {
                Ui.circle(g, lx + 3, cy + 31, 3, cols[k]);
                String lab = names[k] + " " + com.minephone.client.ClientStorage.format(parts[k]);
                Ui.fit(g, lab, lx + 8, cy + 28, bw / 3 - 10, 0.7f, Ui.sub(), false);
                lx += bw / 3;
            }
            Ui.fit(g, "Disponible : " + com.minephone.client.ClientStorage.format(Math.max(0, cap - used)), x + 12, cy + 40, w - 24, 0.75f, Ui.sub(), false);
            cy += 56;
        }
        header(g, "Renommer");
        phoneName.render(os, g, x + 8, cy, w - 16, 16, Ui.card());
        phoneName.onEnter = v -> {
            ClientPhone.settings().putString("name", v.trim());
            ClientPhone.saveSettings();
            os.focused = null;
        };
        cy += 20;
    }

    private void lock(GuiGraphics g) {
        lockOld.secret = lockNew.secret = lockNew2.secret = true;
        int fb = Ui.dark() ? 0xFF2C2C2E : 0xFFEDEDF0;
        header(g, ClientPhone.hasLock ? "Modifier le code" : "Activer le code");
        note(g, "Le code est demandé à chaque ouverture du téléphone : les autres joueurs ne peuvent plus l'utiliser. "
                + "Après 5 erreurs, le téléphone se bloque un moment.");
        int rows = ClientPhone.hasLock ? 3 : 2;
        Ui.roundRect(g, x + 6, cy, w - 12, rows * 20 + 6, 0, Ui.card());
        int fy = cy + 4;
        if (ClientPhone.hasLock) {
            lockOld.render(os, g, x + 12, fy, w - 24, 16, fb);
            fy += 20;
        }
        lockNew.render(os, g, x + 12, fy, w - 24, 16, fb);
        lockNew2.render(os, g, x + 12, fy + 20, w - 24, 16, fb);
        cy += rows * 20 + 10;
        button(g, ClientPhone.hasLock ? "Changer le code" : "Activer le code", x + 12, cy, w - 24, 16, Ui.BLUE, () -> {
            String c = lockNew.value;
            if (!c.matches("\\d{4}|\\d{6}")) {
                ClientPhone.notify("settings", "Code", "Le code doit faire 4 ou 6 chiffres");
                return;
            }
            if (!c.equals(lockNew2.value)) {
                ClientPhone.notify("settings", "Code", "Les deux codes ne correspondent pas");
                return;
            }
            CompoundTag t = ClientPhone.action("set_lock");
            t.putString("old", lockOld.value);
            t.putString("code", c);
            Net.toServer(t);
            go("main");
        });
        cy += 22;
        if (ClientPhone.hasLock) {
            button(g, "Désactiver le code", x + 12, cy, w - 24, 16, Ui.RED, () -> {
                CompoundTag t = ClientPhone.action("set_lock");
                t.putString("old", lockOld.value);
                t.putString("code", "");
                Net.toServer(t);
                go("main");
            });
            cy += 22;
            note(g, "Pour désactiver, saisis d'abord le code actuel.");
        }
    }
}
