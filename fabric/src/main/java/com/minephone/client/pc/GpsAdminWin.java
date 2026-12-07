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
        super("Gestion GPS", "gps", 400, 290);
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
        if (roads) {
            renderRoads(g, x, y, w, h, lw);
            tabs(g, x, y, w);
            return;
        }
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
        tabs(g, x, y, w);
        search.render(os, g, lx, y + 20, lww, 14);
        Pc.scaled(g, Gps.PLACES.size() + " adresse(s) partagée(s)", lx, y + 37, 0.7f, os.sub());
        int top = y + 46;
        os.pushClip(g, lx, top, x + w, y + h);
        int ry = top - scroll;
        String q = search.value.trim().toLowerCase();
        for (CompoundTag p : Gps.PLACES) {
            if (!q.isEmpty() && !(p.getString("name") + " " + p.getString("cat")).toLowerCase().contains(q)) continue;
            Pc.round(g, lx, ry, lww, 24, 4, os.dark() ? 0xFF2B2B2B : 0xFFF3F3F3);
            Pc.text(g, Pc.clip(p.getString("name"), lww - 44), lx + 5, ry + 3, os.fg());
            var street = com.minephone.client.Roads.nearest(p.getString("dim"), p.getInt("x"), p.getInt("y"), p.getInt("z"), 24);
            Pc.scaled(g, (p.getString("cat").isEmpty() ? "" : p.getString("cat") + " · ") + (street == null ? "" : street.label() + " · ")
                            + p.getInt("x") + ", " + p.getInt("y") + ", " + p.getInt("z"),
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

    // ------------------------------------------------------------ onglet Rues

    private boolean roads;
    private final PcField rName = new PcField("Nom de la voie").max(48), rSpeed = new PcField("km/h").max(3), rToll = new PcField("Péage €").max(6),
            rSearch = new PcField("Rechercher une voie").max(40), rCity = new PcField("Ville").max(32), rCp = new PcField("Code postal").max(10),
            rCountry = new PcField("Pays").max(32);
    private com.minephone.client.Roads.Way sel;
    private int rType, rDir, rKind;
    private boolean rNoCar;

    private void tabs(GuiGraphics g, int x, int y, int w) {
        int lx = x + Math.min(170, w / 2) + 8;
        Pc.text(g, roads ? "Adresses" : "§lAdresses", lx, y + 6, roads ? os.sub() : Pc.accent());
        os.hit(lx, y + 4, 46, 12, () -> roads = false);
        Pc.text(g, roads ? "§lRues" : "Rues", lx + 56, y + 6, roads ? Pc.accent() : os.sub());
        os.hit(lx + 54, y + 4, 40, 12, () -> roads = true);
    }

    private void link(GuiGraphics g, String label, int fx, int cy, Runnable r) {
        Pc.text(g, "§n" + label, fx, cy, Pc.accent());
        os.hit(fx, cy - 2, com.minephone.client.Hd.font().width(label) + 4, 12, r);
    }

    private void renderRoads(GuiGraphics g, int x, int y, int w, int h, int lw) {
        var R = com.minephone.client.Roads.WAYS;
        int fxp = x + 8, cy = y + 8;
        if (sel != null && !R.contains(sel)) sel = null;
        Pc.scaled(g, "§l" + (sel != null ? "Modifier la voie" : "Rues du GPS"), fxp, cy, 1f, os.fg());
        cy += 14;
        if (sel == null || !Gps.admin) {
            String txt = !Gps.admin ? "Seuls les administrateurs peuvent modifier les rues."
                    : "Les rues se tracent en jeu avec l'Outil Voirie (clic droit sur la route pour poser les points, "
                    + "clic droit dans le vide pour enregistrer). Ici tu peux les renommer, changer le sens, la vitesse, "
                    + "le péage, indiquer un pont ou un tunnel, ou les supprimer : clique sur ✎.";
            for (String l : Pc.wrap(txt, lw - 16)) {
                Pc.text(g, l, fxp, cy, os.sub());
                cy += 10;
            }
        } else {
            rName.render(os, g, fxp, cy, lw - 16, 14);
            cy += 18;
            String[] T = com.minephone.client.Roads.TYPES;
            link(g, "Type : " + T[rType], fxp, cy + 2, () -> rType = (rType + 1) % T.length);
            cy += 13;
            link(g, com.minephone.client.RoadToolScreen.dirLabel(rDir), fxp, cy + 2, () -> rDir = rDir == 0 ? 1 : rDir == 1 ? -1 : 0);
            cy += 13;
            link(g, "Ouvrage : " + com.minephone.client.RoadToolScreen.kindLabel(com.minephone.client.Roads.KINDS[rKind]), fxp, cy + 2,
                    () -> rKind = (rKind + 1) % com.minephone.client.Roads.KINDS.length);
            cy += 13;
            link(g, rNoCar ? "Interdit aux voitures" : "Voitures autorisées", fxp, cy + 2, () -> rNoCar = !rNoCar);
            cy += 14;
            int half = (lw - 20) / 2;
            rSpeed.render(os, g, fxp, cy, half, 14);
            rToll.render(os, g, fxp + half + 4, cy, half, 14);
            cy += 18;
            rCity.render(os, g, fxp, cy, half, 14);
            rCp.render(os, g, fxp + half + 4, cy, half, 14);
            cy += 18;
            rCountry.render(os, g, fxp, cy, lw - 16, 14);
            cy += 18;
            Pc.round(g, fxp, cy, 80, 15, 4, Pc.accent());
            Pc.centered(g, "Mettre à jour", fxp + 40, cy + 4, 0xFFFFFFFF);
            os.hit(fxp, cy, 80, 15, this::saveRoad);
            Pc.text(g, "§nAnnuler", fxp + 88, cy + 4, os.sub());
            os.hit(fxp + 86, cy, 44, 15, () -> sel = null);
            cy += 20;
            Pc.scaled(g, "Longueur : " + (int) com.minephone.client.Roads.length(sel) + " blocs · " + sel.n.length + " points", fxp, cy, 0.7f, os.sub());
        }
        g.fill(x + lw, y + 4, x + lw + 1, y + h - 4, os.sep());
        int lx = x + lw + 8, lww = w - lw - 14;
        rSearch.render(os, g, lx, y + 20, lww, 14);
        Pc.scaled(g, R.size() + " voie(s)", lx, y + 37, 0.7f, os.sub());
        int top = y + 46;
        os.pushClip(g, lx, top, x + w, y + h);
        int ry = top - scroll;
        String q = rSearch.value.trim().toLowerCase();
        var list = new java.util.ArrayList<>(R);
        list.sort(java.util.Comparator.comparing(v -> v.label().toLowerCase()));
        for (var v : list) {
            if (!q.isEmpty() && !(v.label() + " " + v.type).toLowerCase().contains(q)) continue;
            Pc.round(g, lx, ry, lww, 24, 4, v == sel ? (os.dark() ? 0xFF203A5A : 0xFFDCEBFF) : os.dark() ? 0xFF2B2B2B : 0xFFF3F3F3);
            g.fill(lx, ry + 3, lx + 2, ry + 21, com.minephone.client.RoadOverlay.color(v));
            Pc.text(g, Pc.clip(v.label(), lww - 60), lx + 5, ry + 3, os.fg());
            Pc.scaled(g, v.type + " · " + (v.dir == 0 ? "double sens" : "sens unique") + (v.kind.isEmpty() ? "" : " · " + v.kind)
                    + (com.minephone.client.Roads.place(v).isEmpty() ? "" : " · " + com.minephone.client.Roads.place(v)) + " · " + v.speed + " km/h" + (v.toll > 0 ? " · péage " + v.toll + " €" : "") + (v.carsAllowed() ? "" : " · piétons"),
                    lx + 5, ry + 14, 0.65f, os.sub());
            if (Gps.admin) {
                Pc.text(g, "⇢", lx + lww - 44, ry + 7, os.fg());
                os.hit(lx + lww - 48, ry, 14, 24, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "gps_road_tp");
                    t.putLong("id", v.id);
                    Net.toServer(t);
                });
                Pc.text(g, "✎", lx + lww - 28, ry + 7, Pc.accent());
                os.hit(lx + lww - 32, ry, 14, 24, () -> editRoad(v));
                Pc.text(g, "✕", lx + lww - 12, ry + 7, 0xFFC42B1C);
                os.hit(lx + lww - 16, ry, 14, 24, () -> {
                    CompoundTag t = new CompoundTag();
                    t.putString("a", "gps_road_del");
                    t.putLong("id", v.id);
                    Net.toServer(t);
                });
            }
            ry += 27;
        }
        if (R.isEmpty()) Pc.text(g, "Aucune rue tracée pour l'instant", lx, ry + 4, os.sub());
        os.popClip(g);
        int content = ry + scroll - top;
        scroll = Math.max(0, Math.min(scroll, content - (y + h - top)));
    }

    private void editRoad(com.minephone.client.Roads.Way v) {
        sel = v;
        rName.value = v.name;
        rType = Math.max(0, java.util.Arrays.asList(com.minephone.client.Roads.TYPES).indexOf(v.type));
        rDir = v.dir;
        rKind = Math.max(0, java.util.Arrays.asList(com.minephone.client.Roads.KINDS).indexOf(v.kind));
        rNoCar = v.noCar;
        rSpeed.value = String.valueOf(v.speed);
        rToll.value = String.valueOf(v.toll);
        rCity.value = v.city;
        rCp.value = v.cp;
        rCountry.value = v.country;
    }

    private void saveRoad() {
        if (sel == null) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_road_save");
        t.putLong("id", sel.id);
        t.putString("name", rName.value.trim());
        t.putString("type", com.minephone.client.Roads.TYPES[rType]);
        t.putInt("dir", rDir);
        t.putString("kind", com.minephone.client.Roads.KINDS[rKind]);
        int sp, tl;
        try {
            sp = Integer.parseInt(rSpeed.value.trim());
        } catch (NumberFormatException e) {
            sp = com.minephone.client.Roads.defSpeed(com.minephone.client.Roads.TYPES[rType]);
        }
        try {
            tl = Integer.parseInt(rToll.value.trim());
        } catch (NumberFormatException e) {
            tl = 0;
        }
        t.putInt("speed", sp);
        t.putInt("toll", tl);
        t.putBoolean("nocar", rNoCar);
        t.putString("city", rCity.value.trim());
        t.putString("cp", rCp.value.trim());
        t.putString("country", rCountry.value.trim());
        Net.toServer(t);
        sel = null;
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
