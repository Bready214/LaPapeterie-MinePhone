package com.minephone.client.pc;

import com.minephone.client.Gps;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;

/**
 * Gestion GPS : adresses (rues, lieux, commerces…) avec nom et coordonnées, partagées avec le GPS
 * de tous les joueurs. Modification réservée aux administrateurs.
 */
public class GpsAdminWin extends Win {
    private final PcField name = new PcField("Nom (ex. 12 rue de la Paix)").max(48), cat = new PcField("Catégorie (Rue, Lieu…)").max(24),
            fx = new PcField("X").max(9), fy = new PcField("Y").max(5), fz = new PcField("Z").max(9), search = new PcField("Rechercher").max(40);
    private long editId;
    private boolean synced;
    private int scroll;
    private String error = "";

    public GpsAdminWin() {
        super("Gestion GPS", "gps", 360, 230);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        if (!synced) {
            synced = true;
            CompoundTag t = new CompoundTag();
            t.putString("a", "gps_sync");
            Net.toServer(t);
        }
        g.fill(x, y, x + w, y + h, os.winBg());
        int lw = Math.min(170, w / 2);
        // ---- Formulaire (gauche)
        int fxp = x + 8, cy = y + 8;
        Pc.scaled(g, "§l" + (editId > 0 ? "Modifier l'adresse" : "Nouvelle adresse"), fxp, cy, 1f, os.fg());
        cy += 14;
        if (!Gps.admin) {
            for (String l : Pc.wrap("Seuls les administrateurs du serveur peuvent ajouter ou modifier les adresses. "
                    + "Elles apparaissent dans le GPS de tous les joueurs.", lw - 16)) {
                Pc.text(g, l, fxp, cy, os.sub());
                cy += 10;
            }
        } else {
            name.render(os, g, fxp, cy, lw - 16, 14);
            cy += 18;
            cat.render(os, g, fxp, cy, lw - 16, 14);
            cy += 18;
            int third = (lw - 24) / 3;
            fx.render(os, g, fxp, cy, third, 14);
            fy.render(os, g, fxp + third + 4, cy, third, 14);
            fz.render(os, g, fxp + 2 * third + 8, cy, third, 14);
            cy += 18;
            Pc.text(g, "§n⌖ Ma position", fxp, cy + 2, Pc.accent());
            os.hit(fxp, cy, 70, 12, () -> {
                var p = Minecraft.getInstance().player;
                if (p == null) return;
                fx.value = String.valueOf(p.getBlockX());
                fy.value = String.valueOf(p.getBlockY());
                fz.value = String.valueOf(p.getBlockZ());
            });
            cy += 16;
            Pc.round(g, fxp, cy, 80, 15, 4, Pc.accent());
            Pc.centered(g, editId > 0 ? "Mettre à jour" : "Enregistrer", fxp + 40, cy + 4, 0xFFFFFFFF);
            os.hit(fxp, cy, 80, 15, this::save);
            if (editId > 0) {
                Pc.text(g, "§nAnnuler", fxp + 88, cy + 4, os.sub());
                os.hit(fxp + 86, cy, 44, 15, this::clear);
            }
            cy += 20;
            if (!error.isEmpty()) Pc.text(g, error, fxp, cy, 0xFFC42B1C);
        }
        g.fill(x + lw, y + 4, x + lw + 1, y + h - 4, os.sep());
        // ---- Liste (droite)
        int lx = x + lw + 8, lww = w - lw - 14;
        search.render(os, g, lx, y + 6, lww, 14);
        Pc.scaled(g, Gps.PLACES.size() + " adresse(s) partagée(s)", lx, y + 24, 0.7f, os.sub());
        int top = y + 34;
        os.pushClip(g, lx, top, x + w, y + h);
        int ry = top - scroll;
        String q = search.value.trim().toLowerCase();
        for (CompoundTag p : Gps.PLACES) {
            if (!q.isEmpty() && !(p.getString("name") + " " + p.getString("cat")).toLowerCase().contains(q)) continue;
            Pc.round(g, lx, ry, lww, 24, 4, os.dark() ? 0xFF2B2B2B : 0xFFF3F3F3);
            Pc.text(g, Pc.clip(p.getString("name"), lww - 44), lx + 5, ry + 3, os.fg());
            Pc.scaled(g, (p.getString("cat").isEmpty() ? "" : p.getString("cat") + " · ") + p.getInt("x") + ", " + p.getInt("y") + ", " + p.getInt("z"),
                    lx + 5, ry + 14, 0.65f, os.sub());
            if (Gps.admin) {
                Pc.text(g, "✎", lx + lww - 28, ry + 7, Pc.accent());
                os.hit(lx + lww - 32, ry, 14, 24, () -> edit(p));
                Pc.text(g, "✕", lx + lww - 12, ry + 7, 0xFFC42B1C);
                os.hit(lx + lww - 16, ry, 14, 24, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "gps_del");
                    t.putLong("id", p.getLong("id"));
                    Net.toServer(t);
                });
            }
            ry += 27;
        }
        if (Gps.PLACES.isEmpty()) Pc.text(g, "Aucune adresse pour l'instant", lx, ry + 4, os.sub());
        os.popClip(g);
        int content = ry + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (y + h - top)));
    }

    private void edit(CompoundTag p) {
        editId = p.getLong("id");
        name.value = p.getString("name");
        cat.value = p.getString("cat");
        fx.value = String.valueOf(p.getInt("x"));
        fy.value = String.valueOf(p.getInt("y"));
        fz.value = String.valueOf(p.getInt("z"));
    }

    private void clear() {
        editId = 0;
        name.value = cat.value = fx.value = fy.value = fz.value = "";
        error = "";
    }

    private void save() {
        try {
            if (name.value.isBlank()) {
                error = "Donne un nom à l'adresse";
                return;
            }
            CompoundTag t = new CompoundTag();
            t.putString("a", "gps_save");
            t.putLong("id", editId);
            t.putString("name", name.value.trim());
            t.putString("cat", cat.value.trim());
            t.putInt("x", Integer.parseInt(fx.value.trim()));
            t.putInt("y", fy.value.isBlank() ? 64 : Integer.parseInt(fy.value.trim()));
            t.putInt("z", Integer.parseInt(fz.value.trim()));
            Net.toServer(t);
            clear();
        } catch (NumberFormatException e) {
            error = "Coordonnées invalides";
        }
    }

    @Override
    public void scroll(double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
    }
}
