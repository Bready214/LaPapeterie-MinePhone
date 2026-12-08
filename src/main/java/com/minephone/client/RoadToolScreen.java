package com.minephone.client;

import com.minephone.item.RoadToolItem;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Écran de l'outil Voirie : fiche de la voie tracée (ou modifiée) et liste des voies existantes. */
public class RoadToolScreen extends Screen {
    private final ListTag pts;
    private EditBox name, speed, toll, filter, city, cp, country;
    /** Ville, code postal et pays de la dernière voie enregistrée : préremplis pour la suivante. */
    private static String lastCity = "", lastCp = "", lastCountry = "";
    private long editId;
    private int type, dir, kind, page;
    /** Largeur en blocs (0 : automatique, 6 en double sens, 3 en sens unique). */
    private int roadWidth;
    private static final int[] WIDTHS = {0, 2, 3, 4, 5, 6, 8, 10, 12, 16};
    private boolean noCar, speedTouched;

    public RoadToolScreen(ListTag pts) {
        super(Component.literal("Voirie"));
        this.pts = pts;
    }

    public static void open(ItemStack st) {
        Minecraft.getInstance().setScreen(new RoadToolScreen(RoadToolItem.points(st).copy()));
    }

    public static String dirLabel(int d) {
        return d == 0 ? "Double sens" : d > 0 ? "Sens unique →" : "Sens unique ←";
    }

    public static String kindLabel(String k) {
        return k.equals("pont") ? "Pont" : k.equals("tunnel") ? "Tunnel" : "Aucun";
    }

    private List<Roads.Way> list() {
        String q = filter == null ? "" : filter.getValue().trim().toLowerCase();
        List<Roads.Way> l = new ArrayList<>();
        for (Roads.Way w : Roads.WAYS) if (q.isEmpty() || (w.label() + " " + w.type).toLowerCase().contains(q)) l.add(w);
        l.sort(Comparator.comparing(w -> w.label().toLowerCase()));
        return l;
    }

    @Override
    protected void init() {
        int cx = width / 2, lx = cx - 160;
        String n = name == null ? "" : name.getValue(), sp = speed == null ? "" : speed.getValue(), tl = toll == null ? "0" : toll.getValue(),
                fl = filter == null ? "" : filter.getValue();
        name = new EditBox(font, lx, 40, 150, 18, Component.literal("Nom"));
        name.setMaxLength(48);
        name.setHint(Component.literal("Nom (vide : rond-point)"));
        name.setValue(n);
        addRenderableWidget(name);
        addRenderableWidget(Button.builder(Component.literal("Type : " + Roads.TYPES[type]), b -> {
            type = (type + 1) % Roads.TYPES.length;
            if (Roads.TYPES[type].equals("rond-point") && dir == 0) dir = 1; // un rond-point se parcourt dans un seul sens
            if (!speedTouched) {
                speed.setValue(String.valueOf(Roads.defSpeed(Roads.TYPES[type])));
                speedTouched = false;
            }
            keep();
        }).bounds(lx, 62, 150, 18).build());
        addRenderableWidget(Button.builder(Component.literal(dirLabel(dir)), b -> {
            dir = dir == 0 ? 1 : dir == 1 ? -1 : 0;
            keep();
        }).bounds(lx, 84, 150, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Ouvrage : " + kindLabel(Roads.KINDS[kind])), b -> {
            kind = (kind + 1) % Roads.KINDS.length;
            keep();
        }).bounds(lx, 106, 96, 18).build());
        addRenderableWidget(Button.builder(Component.literal("↔ " + (roadWidth == 0 ? "auto" : roadWidth + " blocs")), b -> {
            int i = 0;
            while (WIDTHS[i] != roadWidth && i + 1 < WIDTHS.length) i++;
            roadWidth = WIDTHS[(i + 1) % WIDTHS.length];
            keep();
        }).bounds(lx + 100, 106, 50, 18).tooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.literal("Largeur de la chaussée : en double sens, le GPS guide sur la voie de droite"))).build());
        speed = new EditBox(font, lx, 128, 40, 18, Component.literal("Vitesse"));
        speed.setMaxLength(3);
        speed.setValue(sp.isEmpty() ? String.valueOf(Roads.defSpeed(Roads.TYPES[type])) : sp);
        speed.setResponder(v -> speedTouched = true);
        addRenderableWidget(speed);
        toll = new EditBox(font, lx + 78, 128, 40, 18, Component.literal("Péage"));
        toll.setMaxLength(6);
        toll.setValue(tl);
        addRenderableWidget(toll);
        addRenderableWidget(Button.builder(Component.literal(noCar ? "§cInterdit aux voitures" : "Voitures autorisées"), b -> {
            noCar = !noCar;
            keep();
        }).bounds(lx, 150, 150, 18).build());
        String ci = city == null ? lastCity : city.getValue(), co = cp == null ? lastCp : cp.getValue(), cn = country == null ? lastCountry : country.getValue();
        city = box(lx, 172, 92, "Ville", ci, 32);
        cp = box(lx + 96, 172, 54, "Code postal", co, 10);
        country = box(lx, 194, 150, "Pays", cn, 32);
        addRenderableWidget(Button.builder(Component.literal(editId > 0 ? "Mettre à jour" : "Enregistrer la voie"), b -> save())
                .bounds(lx, 216, editId > 0 ? 100 : 150, 20).build());
        if (editId > 0) addRenderableWidget(Button.builder(Component.literal("Annuler"), b -> {
            editId = 0;
            name.setValue("");
            keep();
        }).bounds(lx + 104, 216, 46, 20).build());
        // Liste
        int rx = cx + 10;
        filter = new EditBox(font, rx, 40, 150, 16, Component.literal("Rechercher"));
        filter.setHint(Component.literal("Rechercher une voie"));
        filter.setValue(fl);
        filter.setResponder(v -> {
            page = 0;
            keep();
        });
        addRenderableWidget(filter);
        List<Roads.Way> ways = list();
        int y = 62;
        for (int i = page * 6; i < Math.min(ways.size(), page * 6 + 6); i++) {
            Roads.Way w = ways.get(i);
            addRenderableWidget(Button.builder(Component.literal("⇢"), b -> {
                CompoundTag t = new CompoundTag();
                t.putString("a", "gps_road_tp");
                t.putLong("id", w.id);
                Net.toServer(t);
            }).bounds(rx + 96, y, 18, 18).build());
            addRenderableWidget(Button.builder(Component.literal("✎"), b -> edit(w)).bounds(rx + 116, y, 18, 18).build());
            addRenderableWidget(Button.builder(Component.literal("§c✕"), b -> {
                CompoundTag t = new CompoundTag();
                t.putString("a", "gps_road_del");
                t.putLong("id", w.id);
                Net.toServer(t);
            }).bounds(rx + 136, y, 18, 18).build());
            y += 22;
        }
        if (ways.size() > 6) {
            addRenderableWidget(Button.builder(Component.literal("‹"), b -> {
                page = Math.max(0, page - 1);
                keep();
            }).bounds(rx, 196, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("›"), b -> {
                page = Math.min((ways.size() - 1) / 6, page + 1);
                keep();
            }).bounds(rx + 134, 196, 20, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose()).bounds(cx - 50, height - 26, 100, 20).build());
    }

    private EditBox box(int bx, int by, int bw, String hint, String value, int max) {
        EditBox b = new EditBox(font, bx, by, bw, 18, Component.literal(hint));
        b.setMaxLength(max);
        b.setHint(Component.literal(hint));
        b.setValue(value);
        addRenderableWidget(b);
        return b;
    }

    /** Reconstruit les boutons en gardant la saisie et le focus de la recherche. */
    private void keep() {
        boolean f = filter != null && filter.isFocused();
        rebuildWidgets();
        if (f) setFocused(filter);
    }

    private void edit(Roads.Way w) {
        editId = w.id;
        name.setValue(w.name);
        type = Math.max(0, java.util.Arrays.asList(Roads.TYPES).indexOf(w.type));
        dir = w.dir;
        kind = Math.max(0, java.util.Arrays.asList(Roads.KINDS).indexOf(w.kind));
        roadWidth = w.width;
        speed.setValue(String.valueOf(w.speed));
        speedTouched = true;
        toll.setValue(String.valueOf(w.toll));
        noCar = w.noCar;
        city.setValue(w.city);
        cp.setValue(w.cp);
        country.setValue(w.country);
        keep();
    }

    private static int num(EditBox b, int def) {
        try {
            return Integer.parseInt(b.getValue().trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private void save() {
        if (editId == 0 && pts.size() < 2) return;
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_road_save");
        t.putLong("id", editId);
        t.putString("name", name.getValue());
        t.putString("type", Roads.TYPES[type]);
        t.putInt("dir", dir);
        t.putString("kind", Roads.KINDS[kind]);
        t.putInt("speed", num(speed, Roads.defSpeed(Roads.TYPES[type])));
        t.putInt("toll", Math.max(0, num(toll, 0)));
        t.putBoolean("nocar", noCar);
        t.putInt("width", roadWidth);
        t.putString("city", lastCity = city.getValue().trim());
        t.putString("cp", lastCp = cp.getValue().trim());
        t.putString("country", lastCountry = country.getValue().trim());
        t.put("pts", pts);
        t.putBoolean("tool", true);
        Net.toServer(t);
        onClose();
    }

    private int lastCount = -1;

    @Override
    public void tick() {
        if (lastCount >= 0 && lastCount != Roads.WAYS.size()) keep();
        lastCount = Roads.WAYS.size();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int cx = width / 2, lx = cx - 160, rx = cx + 10;
        g.drawCenteredString(font, "§lVoirie — rues du GPS", cx, 10, 0xFFFFFF);
        g.drawString(font, editId > 0 ? "Modifier la voie" : "Nouvelle voie", lx, 18, 0xFFD27F);
        String tr = pts.size() < 2 ? (editId > 0 ? "§7Tracé inchangé (garde la forme actuelle)" : "§cPose au moins 2 points (clic droit sur la route)")
                : "§b" + pts.size() + " points tracés" + (editId > 0 ? " §7(remplacent l'ancien tracé)" : "");
        g.drawString(font, tr, lx, 28, 0xFFFFFF);
        g.drawString(font, "km/h", lx + 44, 133, 0xA0A0A0);
        g.drawString(font, "€ péage", lx + 122, 133, 0xA0A0A0);
        g.drawString(font, "§7→ = sens où tu as posé les points · Pont/tunnel : clique", lx, 240, 0xFFFFFF);
        g.drawString(font, "§7sur le tablier ou le sol du tunnel (pas relié au-dessous).", lx, 250, 0xFFFFFF);
        g.drawString(font, "§7Même nom exact = même rue (plusieurs tracés possibles).", lx, 260, 0xFFFFFF);
        g.drawString(font, "§7Rond-point : boucle fermée, reviens cliquer sur le 1er point.", lx, 270, 0xFFFFFF);
        g.drawString(font, "Voies (" + Roads.WAYS.size() + ")", rx, 28, 0xFFD27F);
        List<Roads.Way> ways = list();
        int y = 62;
        for (int i = page * 6; i < Math.min(ways.size(), page * 6 + 6); i++) {
            Roads.Way w = ways.get(i);
            g.fill(rx - 3, y + 2, rx - 1, y + 16, RoadOverlay.color(w));
            g.drawString(font, font.plainSubstrByWidth(w.label(), 92), rx, y, 0xFFFFFF);
            String sub = w.type + (w.dir != 0 ? " · sens unique" : "") + (w.kind.isEmpty() ? "" : " · " + w.kind) + (w.toll > 0 ? " · " + w.toll + "€" : "");
            g.pose().pushPose();
            g.pose().scale(0.75f, 0.75f, 1);
            g.drawString(font, font.plainSubstrByWidth(sub, 122), (int) (rx / 0.75f), (int) ((y + 10) / 0.75f), 0x9A9A9A);
            g.pose().popPose();
            y += 22;
        }
        if (ways.isEmpty()) g.drawString(font, "§7Aucune voie", rx, 64, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
