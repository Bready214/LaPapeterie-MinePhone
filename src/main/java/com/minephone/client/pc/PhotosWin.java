package com.minephone.client.pc;

import com.minephone.client.ClientWifi;
import com.minephone.client.PhotoCache;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/** Photos reçues du téléphone par le Wi-Fi (Photos › Envoyer à l'ordinateur sur le téléphone). */
public class PhotosWin extends Win {
    private long view;
    private int scroll;
    private boolean asked;

    public PhotosWin() {
        super("Photos", "photos", 320, 220);
    }

    private void refresh() {
        CompoundTag t = new CompoundTag();
        t.putLong("pc", os.pos.asLong());
        ClientWifi.send("pc_photos", t);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        if (!asked) {
            asked = true;
            ClientWifi.pcPhotos = os.set.getLongArray("photos");
            refresh();
        }
        long[] ph = ClientWifi.pcPhotos;
        if (view != 0) {
            g.fill(x, y, x + w, y + h, 0xFF101010);
            if (com.minephone.client.VideoCache.isVideo(view)) com.minephone.client.VideoCache.play(view);
            var p = com.minephone.client.VideoCache.isVideo(view) ? com.minephone.client.VideoCache.frame(view) : PhotoCache.get(view);
            if (p != null) {
                float s = Math.min(w / (float) p.w(), (h - 24) / (float) p.h());
                int dw = (int) (p.w() * s), dh = (int) (p.h() * s);
                g.blit(p.tex(), x + (w - dw) / 2, y + (h - 24 - dh) / 2, dw, dh, 0, 0, p.w(), p.h(), p.w(), p.h());
            }
            long v = view;
            os.button(g, "‹ Retour", x + 6, y + h - 20, 56, 14, false, () -> view = 0);
            os.button(g, "Imprimer", x + 66, y + h - 20, 54, 14, false,
                    () -> ClientWifi.print(os.pos.asLong(), "photo", "Photo", "", v));
            os.button(g, "Vers le tél.", x + 124, y + h - 20, 62, 14, false, () -> {
                CompoundTag t = com.minephone.client.ClientPhone.action("photo_bt");
                t.putLong("pid", v);
                com.minephone.network.Net.toServer(t);
            });
            os.button(g, "Fond d'écran", x + 190, y + h - 20, 60, 14, true, () -> {
                os.set.putLong("wallPhoto", v);
                os.save();
            });
            os.button(g, "Supprimer", x + w - 56, y + h - 20, 50, 14, false, () -> {
                CompoundTag t = new CompoundTag();
                t.putLong("pc", os.pos.asLong());
                t.putLong("pid", v);
                ClientWifi.send("pc_photo_del", t);
                view = 0;
            });
            return;
        }
        Pc.scaled(g, "Galerie", x + 8, y + 6, 1.2f, os.fg());
        Pc.scaled(g, ph.length + " photo(s) reçue(s) du téléphone", x + 8, y + 20, 0.7f, os.sub());
        os.button(g, "Actualiser", x + w - 66, y + 5, 60, 13, false, this::refresh);
        os.button(g, "Importer depuis le PC…", x + w - 192, y + 5, 120, 13, true, () -> ImageImport.pick(os, false));
        if (!ImageImport.status.isEmpty()) Pc.scaled(g, ImageImport.status, x + w - 192, y + 20, 0.65f, os.sub());
        int top = y + 30, cell = (w - 16) / 4;
        os.pushClip(g, x, top, x + w, y + h);
        if (ph.length == 0) {
            int ty = top + 10;
            for (String l : Pc.wrap("Aucune photo. Importe une image depuis ton PC, ou sur le téléphone : Wi-Fi de la même box, ouvre une photo puis « Envoyer au PC ».", w - 20)) {
                Pc.text(g, l, x + 10, ty, os.sub());
                ty += 10;
            }
        }
        for (int i = 0; i < ph.length; i++) {
            long pid = ph[ph.length - 1 - i];
            int cx = x + 8 + (i % 4) * cell, cy = top + (i / 4) * cell - scroll;
            var p = PhotoCache.get(pid);
            if (p != null) {
                int side = Math.min(p.w(), p.h());
                g.blit(p.tex(), cx, cy, cell - 3, cell - 3, (p.w() - side) / 2f, (p.h() - side) / 2f, side, side, p.w(), p.h());
            } else g.fill(cx, cy, cx + cell - 3, cy + cell - 3, 0xFF3A3A3A);
            os.hit(cx, cy, cell - 3, cell - 3, () -> view = pid);
        }
        os.popClip(g);
    }

    @Override
    public void scroll(double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
    }
}
