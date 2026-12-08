package com.minephone.client;

import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Outil Adresses : numéroter une maison dans une rue du réseau. Le numéro proposé suit le côté de la rue
 * (pairs à droite, impairs à gauche, dans le sens du tracé) et continue après le plus grand déjà posé.
 */
public class AddressToolScreen extends Screen {
    private final int bx, by, bz;
    private final List<Roads.Way> streets;
    /** Toutes les voies proches (de la plus proche à la plus lointaine), rues de même nom comprises. */
    private final List<Roads.Way> all;
    private int street, page;
    private long editId;
    private EditBox num, bis, label;
    private String error = "";

    public AddressToolScreen(int x, int y, int z) {
        super(Component.literal("Adresses"));
        bx = x;
        by = y;
        bz = z;
        var mc = Minecraft.getInstance();
        String dim = mc.level == null ? "" : mc.level.dimension().location().toString();
        all = Roads.near(dim, x + 0.5, y, z + 0.5, 64);
        streets = new ArrayList<>();
        for (Roads.Way w : all) if (streets.stream().noneMatch(s -> Roads.same(s, w))) streets.add(w);
        // Clic sur (ou tout près d') un numéro déjà posé : on l'ouvre en modification
        CompoundTag best = null;
        double bd = 3.5;
        for (CompoundTag p : Gps.PLACES) {
            if (!p.contains("way") || !p.getString("dim").equals(dim)) continue;
            double d = Math.sqrt(Math.pow(p.getInt("x") - x, 2) + Math.pow(p.getInt("y") - 1 - y, 2) + Math.pow(p.getInt("z") - z, 2));
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        if (best != null) {
            Roads.Way bw = Roads.byId(best.getLong("way"));
            for (int i = 0; i < streets.size(); i++) if (Roads.same(streets.get(i), bw)) street = i;
            pending = best;
        }
    }

    private CompoundTag pending;

    public static void open(int x, int y, int z) {
        Minecraft.getInstance().setScreen(new AddressToolScreen(x, y, z));
    }

    private Roads.Way cur() {
        return streets.isEmpty() ? null : streets.get(street % streets.size());
    }

    /** Voie de la rue choisie la plus proche du bloc cliqué (côté pair/impair, rue de l'adresse). */
    private Roads.Way seg() {
        Roads.Way c = cur();
        for (Roads.Way w : all) if (Roads.same(w, c)) return w;
        return c;
    }

    /** Numéros déjà posés dans la rue choisie, triés. */
    private List<CompoundTag> numbers() {
        List<CompoundTag> l = new ArrayList<>();
        Roads.Way w = cur();
        if (w == null) return l;
        for (CompoundTag p : Gps.PLACES) if (p.contains("way") && Roads.same(Roads.byId(p.getLong("way")), w)) l.add(p);
        l.sort(Comparator.comparingInt((CompoundTag p) -> p.getInt("num")).thenComparing(p -> p.getString("bis")));
        return l;
    }

    private int suggest() {
        Roads.Way w = seg();
        if (w == null) return 1;
        int side = Roads.side(w, bx + 0.5, bz + 0.5);
        int max = 0;
        for (CompoundTag p : numbers()) {
            int n = p.getInt("num");
            if (n > 0 && (n % 2 == 0) == (side > 0)) max = Math.max(max, n);
        }
        if (max > 0) return max + 2;
        return side > 0 ? 2 : 1;
    }

    @Override
    protected void init() {
        int cx = width / 2, lx = cx - 160, rx = cx + 10;
        String nv = num == null ? String.valueOf(suggest()) : num.getValue(), bv = bis == null ? "" : bis.getValue(),
                lv = label == null ? "" : label.getValue();
        Roads.Way w = cur();
        addRenderableWidget(Button.builder(Component.literal(w == null ? "Aucune rue à moins de 64 blocs" : "Rue : " + w.label()), b -> {
            if (streets.size() < 2) return;
            street = (street + 1) % streets.size();
            num.setValue(String.valueOf(suggest()));
            page = 0;
            keep();
        }).bounds(lx, 40, 150, 18).build()).active = streets.size() > 1;
        num = new EditBox(font, lx, 66, 50, 18, Component.literal("Numéro"));
        num.setMaxLength(5);
        num.setValue(nv);
        addRenderableWidget(num);
        bis = new EditBox(font, lx + 54, 66, 96, 18, Component.literal("Complément"));
        bis.setMaxLength(12);
        bis.setHint(Component.literal("bis, ter, A…"));
        bis.setValue(bv);
        addRenderableWidget(bis);
        label = new EditBox(font, lx, 92, 150, 18, Component.literal("Nom du lieu"));
        label.setMaxLength(40);
        label.setHint(Component.literal("Nom (facultatif : Boulangerie…)"));
        label.setValue(lv);
        addRenderableWidget(label);
        addRenderableWidget(Button.builder(Component.literal(editId > 0 ? "Mettre à jour" : "Enregistrer l'adresse"), b -> save())
                .bounds(lx, 118, editId > 0 ? 100 : 150, 20).build()).active = w != null;
        if (editId > 0) addRenderableWidget(Button.builder(Component.literal("Annuler"), b -> {
            editId = 0;
            num.setValue(String.valueOf(suggest()));
            bis.setValue("");
            label.setValue("");
            keep();
        }).bounds(lx + 104, 118, 46, 20).build());
        List<CompoundTag> nums = numbers();
        int y = 52;
        for (int i = page * 7; i < Math.min(nums.size(), page * 7 + 7); i++) {
            CompoundTag p = nums.get(i);
            addRenderableWidget(Button.builder(Component.literal("✎"), b -> edit(p)).bounds(rx + 116, y, 18, 18).build());
            addRenderableWidget(Button.builder(Component.literal("§c✕"), b -> {
                CompoundTag t = new CompoundTag();
                t.putString("a", "gps_del");
                t.putLong("id", p.getLong("id"));
                Net.toServer(t);
            }).bounds(rx + 136, y, 18, 18).build());
            y += 21;
        }
        if (nums.size() > 7) {
            addRenderableWidget(Button.builder(Component.literal("‹"), b -> {
                page = Math.max(0, page - 1);
                keep();
            }).bounds(rx, 202, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("›"), b -> {
                page = Math.min((nums.size() - 1) / 7, page + 1);
                keep();
            }).bounds(rx + 134, 202, 20, 16).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose()).bounds(cx - 50, height - 26, 100, 20).build());
        if (pending != null) {
            CompoundTag p = pending;
            pending = null;
            edit(p);
        }
    }

    private void keep() {
        rebuildWidgets();
    }

    private void edit(CompoundTag p) {
        editId = p.getLong("id");
        num.setValue(String.valueOf(p.getInt("num")));
        bis.setValue(p.getString("bis"));
        label.setValue(p.getString("label"));
        keep();
    }

    private void save() {
        Roads.Way w = seg();
        if (w == null) return;
        int n;
        try {
            n = Integer.parseInt(num.getValue().trim());
        } catch (NumberFormatException e) {
            error = "Numéro invalide";
            return;
        }
        CompoundTag p = null;
        for (CompoundTag c : Gps.PLACES) if (c.getLong("id") == editId) p = c;
        CompoundTag t = new CompoundTag();
        t.putString("a", "gps_save");
        t.putLong("id", editId);
        String addr = n + (bis.getValue().isBlank() ? "" : " " + bis.getValue().trim()) + " " + w.label();
        t.putString("name", addr);
        t.putString("cat", label.getValue().isBlank() ? "Adresse" : label.getValue().trim());
        t.putInt("x", p != null ? p.getInt("x") : bx);
        t.putInt("y", p != null ? p.getInt("y") : by + 1);
        t.putInt("z", p != null ? p.getInt("z") : bz);
        t.putLong("way", w.id);
        t.putInt("num", n);
        t.putString("bis", bis.getValue().trim());
        t.putString("label", label.getValue().trim());
        Net.toServer(t);
        onClose();
    }

    private int lastCount = -1;

    @Override
    public void tick() {
        if (lastCount >= 0 && lastCount != Gps.PLACES.size()) keep();
        lastCount = Gps.PLACES.size();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int cx = width / 2, lx = cx - 160, rx = cx + 10;
        g.drawCenteredString(font, "§lAdresses — numéros de maison", cx, 10, 0xFFFFFF);
        g.drawString(font, editId > 0 ? "Modifier l'adresse" : "Nouvelle adresse", lx, 22, 0xFFD27F);
        g.drawString(font, "§7Bloc " + bx + ", " + by + ", " + bz, lx, 31, 0xFFFFFF);
        Roads.Way w = cur();
        if (w != null) {
            int side = Roads.side(w, bx + 0.5, bz + 0.5);
            g.drawString(font, "§7Côté " + (side > 0 ? "droit (pairs)" : "gauche (impairs)"), lx, 144, 0xFFFFFF);
            String pl = Roads.place(w);
            if (!pl.isEmpty()) g.drawString(font, "§7" + pl, lx, 154, 0xFFFFFF);
            String preview = num.getValue().trim() + (bis.getValue().isBlank() ? "" : " " + bis.getValue().trim()) + " " + w.label();
            g.drawString(font, "§f" + font.plainSubstrByWidth(preview, 150), lx, 168, 0xFFFFFF);
        } else {
            g.drawString(font, "§cTrace d'abord la rue avec l'Outil Voirie,", lx, 144, 0xFFFFFF);
            g.drawString(font, "§cpuis clique près d'elle.", lx, 154, 0xFFFFFF);
        }
        if (!error.isEmpty()) g.drawString(font, "§c" + error, lx, 182, 0xFFFFFF);
        List<CompoundTag> nums = numbers();
        g.drawString(font, "Numéros de la rue (" + nums.size() + ")", rx, 40, 0xFFD27F);
        int y = 52;
        for (int i = page * 7; i < Math.min(nums.size(), page * 7 + 7); i++) {
            CompoundTag p = nums.get(i);
            String t = p.getInt("num") + (p.getString("bis").isEmpty() ? "" : " " + p.getString("bis"))
                    + (p.getString("label").isEmpty() ? "" : " · " + p.getString("label"));
            g.drawString(font, font.plainSubstrByWidth(t, 110), rx, y + 5, 0xFFFFFF);
            y += 21;
        }
        if (nums.isEmpty()) g.drawString(font, "§7Aucun numéro", rx, 54, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
