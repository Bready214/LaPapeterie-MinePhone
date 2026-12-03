package com.minephone.client.gui.apps;

import com.minephone.client.CameraMode;
import com.minephone.client.ClientPhone;
import com.minephone.client.PhotoCache;
import com.minephone.client.gui.App;
import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.LongConsumer;

/** Galerie : grille de photos, affichage, partage, fond d'écran, suppression. */
public class PhotosApp extends App {
    private String page = "grid";
    private long pid;
    private int scroll;

    @Override
    public boolean back() {
        if (!page.equals("grid")) {
            page = page.equals("share") || page.equals("topc") ? "view" : "grid";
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
        switch (page) {
            case "view" -> renderView(g);
            case "share" -> renderShare(g);
            case "topc" -> renderToPc(g);
            default -> {
                largeTitle(g, "Photos", y + TOP + 6);
                Ui.text(g, ClientPhone.gallery.length + " éléments", x + 8, y + TOP + 22, Ui.sub());
                Ui.scaled(g, "◉", x + w - 14, y + TOP + 4, 1.3f, Ui.BLUE, true);
                os.hit(x + w - 24, y + TOP, 22, 16, () -> CameraMode.enter(new CompoundTag()));
                if (ClientPhone.gallery.length == 0) {
                    Ui.centered(g, "Aucune photo",
                            x + w / 2, y + h / 2, Ui.sub());
                }
                grid(this, os, g, x, y + TOP + 34, w, h - TOP - 44, scroll, p -> {
                    pid = p;
                    page = "view";
                });
            }
        }
    }

    /** Grille de miniatures (les plus récentes en premier). */
    public static void grid(App app, PhoneScreen os, GuiGraphics g, int gx, int gy, int gw, int gh, int scroll, LongConsumer click) {
        long[] gal = ClientPhone.gallery;
        int cols = 3, cell = (gw - 2) / cols;
        os.pushClip(g, gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < gal.length; i++) {
            long p = gal[gal.length - 1 - i];
            int cx = gx + 1 + (i % cols) * cell, cy = gy + (i / cols) * cell - scroll;
            if (cy + cell < gy || cy > gy + gh) continue;
            var ph = PhotoCache.get(p);
            if (ph != null) {
                // recadrage carré au centre
                int side = Math.min(ph.w(), ph.h());
                g.blit(ph.tex(), cx, cy, cell - 1, cell - 1, (ph.w() - side) / 2f, (ph.h() - side) / 2f, side, side, ph.w(), ph.h());
            } else g.fill(cx, cy, cx + cell - 1, cy + cell - 1, 0xFF3A3A3C);
            if (com.minephone.client.VideoCache.isVideo(p)) {
                Ui.circle(g, cx + cell / 2, cy + cell / 2, 6, 0x90000000);
                g.drawString(Ui.font(), "▶", cx + cell / 2 - 2, cy + cell / 2 - 4, 0xFFFFFFFF, false);
            }
            os.hit(cx, cy, cell - 1, cell - 1, () -> click.accept(p));
        }
        os.popClip(g);
    }

    /** Affiche une photo entière, centrée. */
    static void fit(GuiGraphics g, long pid, int fx, int fy, int fw, int fh) {
        var p = com.minephone.client.VideoCache.isVideo(pid) ? com.minephone.client.VideoCache.frame(pid) : PhotoCache.get(pid);
        if (p == null) {
            Ui.centered(g, com.minephone.client.VideoCache.isVideo(pid) && !com.minephone.client.VideoCache.missing(pid)
                    ? "Chargement " + Math.round(com.minephone.client.VideoCache.progress(pid) * 100) + " %" : "Chargement…", fx + fw / 2, fy + fh / 2, Ui.GRAY);
            return;
        }
        float s = Math.min(fw / (float) p.w(), fh / (float) p.h());
        int dw = (int) (p.w() * s), dh = (int) (p.h() * s);
        g.blit(p.tex(), fx + (fw - dw) / 2, fy + (fh - dh) / 2, dw, dh, 0, 0, p.w(), p.h(), p.w(), p.h());
        if (com.minephone.client.VideoCache.isVideo(pid) && com.minephone.client.VideoCache.progress(pid) < 1) {
            float pr = com.minephone.client.VideoCache.progress(pid);
            String m = com.minephone.client.VideoCache.missing(pid) ? "Vidéo introuvable" : "Chargement " + Math.round(pr * 100) + " %";
            Ui.roundRect(g, fx + fw / 2 - 40, fy + fh / 2 - 8, 80, 16, 8, 0xA0000000);
            Ui.centered(g, m, fx + fw / 2, fy + fh / 2 - 4, 0xFFFFFFFF);
        }
    }

    private void renderView(GuiGraphics g) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (com.minephone.client.VideoCache.isVideo(pid)) {
            com.minephone.client.VideoCache.play(pid);
        }
        if (PhoneScreen.landscape) {
            fit(g, pid, x, y, w, h);
            Ui.circle(g, x + 14, y + 14, 9, 0xB0303035);
            Ui.centered(g, "‹", x + 14, y + 10, 0xFFFFFFFF);
            os.hit(x + 4, y + 4, 20, 20, () -> page = "grid");
            return;
        }
        fit(g, pid, x, y + TOP + 18, w, h - TOP - 58);
        Ui.text(g, "‹ Photos", x + 6, y + TOP + 4, Ui.BLUE);
        os.hit(x, y + TOP, 60, 16, () -> page = "grid");
        int by = y + h - 36;
        int bw = (w - 16) / 3;
        // Envoi vers un ordinateur du même Wi-Fi
        button(g, "Imprimer", x + 4 + (w - 8) / 2 + 2, by - 22, (w - 8) / 2 - 2, 18, 0xFF5E5CE6,
                () -> com.minephone.client.ClientWifi.print(0, "photo", "Photo", "", pid));
        button(g, "Envoyer au PC", x + 4, by - 22, (w - 8) / 2 - 2, 18, 0xFF0A84FF, () -> {
            if (!ClientPhone.wifiConnected()) {
                ClientPhone.notify("photos", "Photos", "Connecte-toi au Wi-Fi d'une box (Réglages › Wi-Fi)");
                return;
            }
            com.minephone.client.ClientWifi.pcs.clear();
            CompoundTag t = new CompoundTag();
            t.putLong("box", ClientPhone.settings().getLong("wifiBox"));
            com.minephone.client.ClientWifi.send("wifi_pcs", t);
            page = "topc";
        });
        button(g, "Partager", x + 4, by, bw, 18, 0xFF2C2C2E, () -> page = "share");
        button(g, "Fond d'écran", x + 8 + bw, by, bw, 18, 0xFF2C2C2E, () -> {
            ClientPhone.settings().putLong("wallPhoto", pid);
            ClientPhone.saveSettings();
            ClientPhone.notify("photos", "Photos", "Fond d'écran défini");
        });
        button(g, "Supprimer", x + 12 + bw * 2, by, bw, 18, 0xFF3A1A1A, () -> {
            CompoundTag t = ClientPhone.action("photo_del");
            t.putLong("pid", pid);
            Net.toServer(t);
            page = "grid";
        });
    }

    private void renderToPc(GuiGraphics g) {
        navBar(g, "Envoyer au PC", "Retour", () -> page = "view", null, null);
        int ry = y + TOP + 26;
        Ui.text(g, "Réseau : " + ClientPhone.settings().getString("wifiSsid"), x + 8, ry, Ui.sub());
        ry += 14;
        var list = com.minephone.client.ClientWifi.pcs;
        if (list.isEmpty()) {
            for (String l : Ui.wrap(font, "Aucun ordinateur sur ce réseau. Connecte le PC au même Wi-Fi (Paramètres › Réseau et Internet).", w - 16)) {
                Ui.text(g, l, x + 8, ry, Ui.sub());
                ry += 10;
            }
        }
        for (CompoundTag pc : list) {
            Ui.roundRect(g, x + 6, ry, w - 12, 22, 6, Ui.card());
            Ui.text(g, "▭  " + pc.getString("name"), x + 12, ry + 7, Ui.fg());
            long to = pc.getLong("pos");
            os.hit(x + 6, ry, w - 12, 22, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("box", ClientPhone.settings().getLong("wifiBox"));
                t.putLong("to", to);
                t.putLong("pid", pid);
                com.minephone.client.ClientWifi.send("wifi_share", t);
                page = "view";
            });
            ry += 26;
        }
    }

    private void renderShare(GuiGraphics g) {
        navBar(g, "Envoyer à…", "Retour", () -> page = "view", null, null);
        Set<String> nums = new LinkedHashSet<>();
        for (int i = ClientPhone.msgs.size() - 1; i >= 0; i--) {
            CompoundTag m = ClientPhone.msgs.get(i);
            nums.add(m.getString("f").equals(ClientPhone.number) ? m.getString("t") : m.getString("f"));
        }
        nums.addAll(ClientPhone.contacts.getAllKeys());
        nums.remove(ClientPhone.number);
        int ry = y + TOP + 24;
        for (String n : nums) {
            MessagesApp.avatar(g, ClientPhone.name(n), x + 8, ry, 18);
            Ui.text(g, Ui.clip(font, ClientPhone.name(n), w - 40), x + 32, ry + 5, Ui.fg());
            os.hit(x, ry - 2, w, 22, () -> {
                CompoundTag t = ClientPhone.action("send_msg");
                t.putString("to", n);
                t.putString("type", "photo");
                t.putLong("pid", pid);
                Net.toServer(t);
                os.launch("messages", "conv:" + n);
            });
            ry += 24;
            if (ry > y + h - 20) break;
        }
        if (nums.isEmpty()) Ui.centered(g, "Aucun contact", x + w / 2, y + h / 2, Ui.sub());
    }

    @Override
    public boolean landscapeOk() {
        return page.equals("view");
    }

    @Override
    public boolean lightStatus() {
        return !page.equals("grid") && !page.equals("share") || Ui.dark();
    }
}
