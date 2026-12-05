package com.minephone.client.pc;

import com.minephone.client.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Paramètres façon Windows 11 : Système (écran, son), Personnalisation, Comptes, À propos. */
public class SettingsWin extends Win {
    String page = "system";
    private final PcField key = new PcField("Clé de sécurité réseau").max(40);
    private long joining;
    private final PcField name = new PcField("Nom de l'ordinateur").max(24);

    public SettingsWin() {
        super("Paramètres", "settings", 330, 220);
    }

    private void setInt(String k, int v) {
        os.set.putInt(k, v);
        os.save();
    }

    private void toggle(String k) {
        os.set.putBoolean(k, !os.set.getBoolean(k));
        os.save();
    }

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        // Menu latéral
        int side = 96;
        String user = Minecraft.getInstance().getUser().getName();
        Ui.circle(g, x + 18, y + 16, 9, Pc.accent());
        Pc.centered(g, user.substring(0, 1).toUpperCase(), x + 18, y + 12, 0xFFFFFFFF);
        Pc.scaled(g, Pc.clip(user, 80), x + 31, y + 9, 0.8f, os.fg());
        Pc.scaled(g, "Compte local", x + 31, y + 17, 0.6f, os.sub());
        String[][] pages = {{"system", "Système"}, {"network", "Réseau et Internet"}, {"display", "Écran"}, {"sound", "Son"}, {"perso", "Personnalisation"},
                {"accounts", "Comptes"}, {"about", "À propos"}};
        for (int i = 0; i < pages.length; i++) {
            int py = y + 32 + i * 16;
            boolean sel = page.equals(pages[i][0]);
            if (sel) {
                Pc.round(g, x + 4, py, side - 8, 14, 4, os.dark() ? 0xFF2D2D2D : 0xFFE6E6E6);
                g.fill(x + 5, py + 3, x + 7, py + 11, Pc.accent());
            }
            Pc.text(g, pages[i][1], x + 12, py + 3, os.fg());
            String id = pages[i][0];
            os.hit(x + 4, py, side - 8, 14, () -> page = id);
        }
        int cx = x + side + 6, cw = w - side - 12, cy = y + 6;
        String title = switch (page) {
            case "network" -> "Réseau et Internet";
            case "display" -> "Système › Écran";
            case "sound" -> "Système › Son";
            case "perso" -> "Personnalisation";
            case "accounts" -> "Comptes";
            case "about" -> "Système › À propos";
            default -> "Système";
        };
        Pc.scaled(g, title, cx, cy, 1.3f, os.fg());
        cy += 18;
        switch (page) {
            case "display" -> {
                cy = slider(g, "Luminosité", "bright", 100, 15, cx, cy, cw, mx, my);
                cy = row(g, "Éclairage nocturne", "Teinte plus chaude pour reposer les yeux", os.set.getBoolean("night"), () -> toggle("night"), cx, cy, cw);
                cy = row(g, "Police lisse", "Désactivée : police Minecraft d'origine", os.set.getBoolean("hdFont"), () -> {
                    toggle("hdFont");
                    Pc.smooth = os.set.getBoolean("hdFont");
                    os.refreshFont();
                }, cx, cy, cw);
            }
            case "sound" -> cy = slider(g, "Volume principal", "vol", 70, 0, cx, cy, cw, mx, my);
            case "network" -> {
                card(g, cx, cy, cw, 30);
                Pc.scaled(g, "≋", cx + 8, cy + 8, 1.5f, os.online ? Pc.accent() : os.sub());
                Pc.text(g, os.online ? os.ssid : "Non connecté", cx + 26, cy + 5, os.fg());
                Pc.scaled(g, os.online ? "Connecté, sécurisé · Internet disponible" : "Aucun accès à Internet", cx + 26, cy + 17, 0.7f, os.sub());
                if (os.online) os.button(g, "Déconnecter", cx + cw - 70, cy + 8, 64, 14, false, () -> {
                    net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
                    t.putLong("pc", os.pos.asLong());
                    com.minephone.client.ClientWifi.send("wifi_leave", t);
                });
                cy += 36;
                Pc.text(g, "Réseaux disponibles", cx, cy, os.sub());
                os.button(g, "Actualiser", cx + cw - 60, cy - 3, 58, 13, false, this::scan);
                cy += 14;
                if (!com.minephone.client.ClientWifi.scanned) scan();
                if (com.minephone.client.ClientWifi.networks.isEmpty()) {
                    Pc.scaled(g, "Aucun réseau à portée. Pose une box internet à moins de 40 blocs.", cx, cy + 2, 0.7f, os.sub());
                }
                for (var n : com.minephone.client.ClientWifi.networks) {
                    long box = n.getLong("box");
                    boolean open = joining == box;
                    card(g, cx, cy, cw, open ? 44 : 22);
                    int sig = n.getInt("signal");
                    for (int i = 0; i < 4; i++)
                        g.fill(cx + 8 + i * 3, cy + 14 - i * 2, cx + 10 + i * 3, cy + 16, i < sig ? os.fg() : os.sub() & 0x60FFFFFF);
                    Pc.text(g, n.getString("ssid"), cx + 26, cy + 7, os.fg());
                    if (os.online && n.getString("ssid").equals(os.ssid)) Pc.scaled(g, "Connecté", cx + cw - 50, cy + 8, 0.7f, Pc.accent());
                    else os.hit(cx, cy, cw, 22, () -> {
                        joining = open ? 0 : box;
                        key.value = "";
                        os.focused = key;
                    });
                    if (open) {
                        key.secret = true;
                        key.onEnter = v -> join(box);
                        key.render(os, g, cx + 8, cy + 24, cw - 90, 14);
                        os.button(g, "Se connecter", cx + cw - 78, cy + 24, 72, 14, true, () -> join(box));
                    }
                    cy += open ? 48 : 26;
                }
            }
            case "perso" -> {
                Pc.text(g, "Arrière-plan", cx, cy, os.sub());
                cy += 12;
                String[] names = {"Bloom", "Nuit", "Lagune", "Coucher", "Forêt"};
                int tw = (cw - 16) / 5;
                for (int i = 0; i < 5; i++) {
                    int tx = cx + i * (tw + 4);
                    os.pushClip(g, tx, cy, tx + tw, cy + tw * 2 / 3);
                    ComputerScreen.wallpaper(g, i, tx, cy, tw, tw * 2 / 3);
                    os.popClip(g);
                    if (os.setting("wall", 0) == i) Pc.outline(g, tx - 1, cy - 1, tw + 2, tw * 2 / 3 + 2, Pc.accent());
                    Pc.scaled(g, names[i], tx, cy + tw * 2 / 3 + 2, 0.6f, os.sub());
                    int k = i;
                    os.hit(tx, cy, tw, tw * 2 / 3, () -> {
                        setInt("wall", k);
                        os.set.putLong("wallPhoto", 0); // un fond prédéfini remplace la photo
                        os.save();
                    });
                }
                cy += tw * 2 / 3 + 14;
                // photo personnelle en fond d'écran
                long wp = os.set.getLong("wallPhoto");
                os.button(g, "Choisir une photo…", cx, cy, 104, 14, false, () -> os.openApp("photos"));
                os.button(g, "Importer depuis le PC…", cx + 108, cy, 124, 14, true, () -> ImageImport.pick(os, true));
                if (wp > 0) os.button(g, "Retirer la photo", cx + 236, cy, 90, 14, false, () -> {
                    os.set.putLong("wallPhoto", 0);
                    os.save();
                });
                if (!ImageImport.status.isEmpty()) Pc.scaled(g, ImageImport.status, cx, cy + 16, 0.65f, os.sub());
                cy += 26;
                cy = row(g, "Mode sombre", "Thème des fenêtres et applications", os.dark(), () -> toggle("light"), cx, cy, cw);
                Pc.text(g, "Couleur d'accentuation", cx, cy + 2, os.sub());
                int[] cols = {0xFF0067C0, 0xFF8764B8, 0xFF00B294, 0xFFE81123, 0xFFFF8C00, 0xFF498205};
                for (int i = 0; i < cols.length; i++) {
                    int c = cols[i];
                    Ui.circle(g, cx + 6 + i * 16, cy + 18, 6, c);
                    if (Pc.accent() == c) Ui.circle(g, cx + 6 + i * 16, cy + 18, 2, 0xFFFFFFFF);
                    os.hit(cx + i * 16, cy + 12, 13, 13, () -> {
                        Pc.accent = c;
                        setInt("accent", c);
                    });
                }
            }
            case "accounts" -> {
                card(g, cx, cy, cw, 30);
                Pc.text(g, Minecraft.getInstance().getUser().getName(), cx + 8, cy + 6, os.fg());
                Pc.scaled(g, "Administrateur · Compte local", cx + 8, cy + 18, 0.7f, os.sub());
                cy += 36;
                card(g, cx, cy, cw, 30);
                Pc.text(g, "Code de connexion", cx + 8, cy + 6, os.fg());
                Pc.scaled(g, "Bientôt disponible", cx + 8, cy + 18, 0.7f, os.sub());
            }
            case "about" -> {
                String pcName = os.set.getString("name");
                if (pcName.isEmpty()) pcName = os.laptop ? "PORTABLE-" + Math.abs(os.pos.hashCode() % 9999) : "PC-" + Math.abs(os.pos.hashCode() % 9999);
                card(g, cx, cy, cw, 22);
                Pc.text(g, pcName, cx + 8, cy + 7, os.fg());
                cy += 28;
                String[][] specs = {
                        {"Appareil", os.laptop ? "Ordinateur portable MineBook 14\"" : "PC de bureau " + (os.tower ? "MineTower" : "(sans tour !)")},
                        {"Processeur", os.laptop || os.tower ? "Redstone Core i7 @ 4,2 GHz" : "—"},
                        {"Mémoire", "16 Go"},
                        {"Système", "MineOS 11 Famille"},
                        {"Version", "23H2"}};
                for (String[] s : specs) {
                    Pc.text(g, s[0], cx + 4, cy, os.sub());
                    Pc.text(g, Pc.clip(s[1], cw - 80), cx + 74, cy, os.fg());
                    cy += 12;
                }
                cy += 6;
                Pc.text(g, "Renommer ce PC", cx + 4, cy, os.sub());
                name.onEnter = v -> {
                    os.set.putString("name", v.trim());
                    os.save();
                    os.focused = null;
                };
                name.render(os, g, cx, cy + 11, cw - 4, 14);
            }
            default -> {
                String[][] items = {{"display", "Écran", "Luminosité, éclairage nocturne"}, {"sound", "Son", "Volume"},
                        {"perso", "Personnalisation", "Arrière-plan, couleurs, thème"}, {"about", "À propos", "Spécifications de l'appareil"}};
                for (String[] it : items) {
                    card(g, cx, cy, cw, 24);
                    Pc.text(g, it[1], cx + 8, cy + 4, os.fg());
                    Pc.scaled(g, it[2], cx + 8, cy + 14, 0.7f, os.sub());
                    Pc.text(g, "›", cx + cw - 10, cy + 8, os.sub());
                    String id = it[0];
                    os.hit(cx, cy, cw, 24, () -> page = id);
                    cy += 28;
                }
            }
        }
    }

    private void scan() {
        com.minephone.client.ClientWifi.scanned = true;
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putLong("pc", os.pos.asLong());
        com.minephone.client.ClientWifi.send("wifi_scan", t);
    }

    private void join(long box) {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putLong("pc", os.pos.asLong());
        t.putLong("box", box);
        t.putString("key", key.value);
        com.minephone.client.ClientWifi.send("wifi_join", t);
        joining = 0;
        os.focused = null;
    }

    private void card(GuiGraphics g, int x, int y, int w, int h) {
        Pc.round(g, x, y, w, h, 4, os.card());
    }

    private int row(GuiGraphics g, String title, String desc, boolean on, Runnable r, int x, int y, int w) {
        card(g, x, y, w, 26);
        Pc.text(g, title, x + 8, y + 4, os.fg());
        Pc.scaled(g, Pc.clip(desc, (int) ((w - 50) / 0.7f)), x + 8, y + 15, 0.7f, os.sub());
        int tx = x + w - 30;
        Pc.round(g, tx, y + 8, 22, 11, 5, on ? Pc.accent() : (os.dark() ? 0xFF555555 : 0xFFBBBBBB));
        Ui.circle(g, on ? tx + 16 : tx + 5, y + 13, 3, 0xFFFFFFFF);
        os.hit(x, y, w, 26, r);
        return y + 30;
    }

    private int slider(GuiGraphics g, String title, String key, int def, int min, int x, int y, int w, int mx, int my) {
        card(g, x, y, w, 30);
        int v = os.setting(key, def);
        Pc.text(g, title, x + 8, y + 4, os.fg());
        Pc.text(g, v + " %", x + w - 30, y + 4, os.sub());
        int sx = x + 8, sw = w - 16, sy = y + 20;
        g.fill(sx, sy, sx + sw, sy + 2, os.dark() ? 0xFF555555 : 0xFFBBBBBB);
        g.fill(sx, sy, sx + sw * v / 100, sy + 2, Pc.accent());
        Ui.circle(g, sx + sw * v / 100, sy + 1, 4, Pc.accent());
        os.hit(sx - 4, sy - 6, sw + 8, 14, () -> {
            double mxx = Minecraft.getInstance().mouseHandler.xpos() * os.width / Minecraft.getInstance().getWindow().getScreenWidth();
            setInt(key, (int) Math.max(min, Math.min(100, (mxx - sx) * 100 / sw)));
        });
        return y + 34;
    }

    @Override
    public void scroll(double d) {}
}
