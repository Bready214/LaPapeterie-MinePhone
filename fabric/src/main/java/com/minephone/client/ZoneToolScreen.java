package com.minephone.client;

import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Écran de l'outil « Zone météo » : nommer la sélection A–B et gérer les zones existantes. */
public class ZoneToolScreen extends Screen {
    private final CompoundTag sel;
    private EditBox name, country, base;
    private long editId;
    private int page;

    public ZoneToolScreen(CompoundTag sel) {
        super(Component.literal("Zone météo"));
        this.sel = sel;
    }

    public static void open(ItemStack st) {
        CompoundTag t = st.getTag() == null ? new CompoundTag() : st.getTag().copy();
        Minecraft.getInstance().setScreen(new ZoneToolScreen(t));
    }

    private boolean hasSel() {
        return sel.getBoolean("a") && sel.getBoolean("b");
    }

    @Override
    protected void init() {
        int cx = width / 2;
        name = new EditBox(font, cx - 150, 52, 140, 18, Component.literal("Ville"));
        name.setMaxLength(40);
        name.setHint(Component.literal("Ville (ex. Paris)"));
        country = new EditBox(font, cx - 150, 78, 140, 18, Component.literal("Pays"));
        country.setMaxLength(40);
        country.setHint(Component.literal("Pays (ex. France)"));
        base = new EditBox(font, cx - 150, 104, 60, 18, Component.literal("Température"));
        base.setMaxLength(3);
        base.setValue("18");
        addRenderableWidget(name);
        addRenderableWidget(country);
        addRenderableWidget(base);
        addRenderableWidget(Button.builder(Component.literal(editId > 0 ? "Mettre à jour" : "Enregistrer la zone"), b -> save())
                .bounds(cx - 150, 130, 140, 20).build());
        // Liste des zones (5 par page)
        int y = 52;
        var zones = ClientWeather.ZONES;
        int from = page * 5;
        for (int i = from; i < Math.min(zones.size(), from + 5); i++) {
            CompoundTag z = zones.get(i);
            addRenderableWidget(Button.builder(Component.literal("✎"), b -> edit(z)).bounds(cx + 112, y, 18, 18).build());
            addRenderableWidget(Button.builder(Component.literal("§c✕"), b -> {
                CompoundTag t = new CompoundTag();
                t.putString("a", "wx_del");
                t.putLong("id", z.getLong("id"));
                Net.toServer(t);
            }).bounds(cx + 132, y, 18, 18).build());
            y += 24;
        }
        if (zones.size() > 5) {
            addRenderableWidget(Button.builder(Component.literal("‹"), b -> {
                page = Math.max(0, page - 1);
                rebuildWidgets();
            }).bounds(cx + 10, 176, 20, 18).build());
            addRenderableWidget(Button.builder(Component.literal("›"), b -> {
                page = Math.min((zones.size() - 1) / 5, page + 1);
                rebuildWidgets();
            }).bounds(cx + 130, 176, 20, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose()).bounds(cx - 50, height - 30, 100, 20).build());
    }

    private void edit(CompoundTag z) {
        String n = name.getValue(), c = country.getValue(), b = base.getValue();
        editId = z.getLong("id");
        sel.putBoolean("a", true);
        sel.putBoolean("b", true);
        sel.putInt("ax", z.getInt("x1"));
        sel.putInt("az", z.getInt("z1"));
        sel.putInt("bx", z.getInt("x2"));
        sel.putInt("bz", z.getInt("z2"));
        rebuildWidgets();
        name.setValue(z.getString("name"));
        country.setValue(z.getString("country"));
        base.setValue(String.valueOf(z.getInt("base")));
        if (n.isEmpty() && c.isEmpty() && b.isEmpty()) return;
    }

    private void save() {
        if (!hasSel()) return;
        int temp;
        try {
            temp = Integer.parseInt(base.getValue().trim());
        } catch (NumberFormatException e) {
            temp = 18;
        }
        CompoundTag t = new CompoundTag();
        t.putString("a", "wx_save");
        t.putLong("id", editId);
        t.putString("name", name.getValue());
        t.putString("country", country.getValue());
        t.putInt("base", temp);
        t.putInt("x1", sel.getInt("ax"));
        t.putInt("z1", sel.getInt("az"));
        t.putInt("x2", sel.getInt("bx"));
        t.putInt("z2", sel.getInt("bz"));
        Net.toServer(t);
        onClose();
    }

    private int lastCount = -1;

    @Override
    public void tick() {
        if (lastCount >= 0 && lastCount != ClientWeather.ZONES.size()) {
            String n = name.getValue(), c = country.getValue(), b = base.getValue();
            rebuildWidgets();
            name.setValue(n);
            country.setValue(c);
            base.setValue(b);
        }
        lastCount = ClientWeather.ZONES.size();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int cx = width / 2;
        g.drawCenteredString(font, "§lZones météo (villes)", cx, 14, 0xFFFFFF);
        g.drawString(font, editId > 0 ? "Modifier la zone" : "Nouvelle zone", cx - 150, 26, 0xFFD27F);
        String a = sel.getBoolean("a") ? sel.getInt("ax") + ", " + sel.getInt("az") : "—";
        String b = sel.getBoolean("b") ? sel.getInt("bx") + ", " + sel.getInt("bz") : "—";
        g.drawString(font, "§bA " + a + "  §dB " + b, cx - 150, 38, 0xFFFFFF);
        g.drawString(font, "°C de base", cx - 84, 109, 0xA0A0A0);
        if (!hasSel()) {
            g.drawString(font, "§cSélectionne A (clic gauche)", cx - 150, 156, 0xFFFFFF);
            g.drawString(font, "§cet B (clic droit sur un bloc)", cx - 150, 166, 0xFFFFFF);
        } else {
            g.drawString(font, "§7La température varie avec", cx - 150, 156, 0xFFFFFF);
            g.drawString(font, "§7l'heure (±5°) et la pluie (-3°).", cx - 150, 166, 0xFFFFFF);
        }
        g.drawString(font, "Zones existantes (" + ClientWeather.ZONES.size() + ")", cx + 10, 38, 0xFFD27F);
        int y = 52;
        var zones = ClientWeather.ZONES;
        for (int i = page * 5; i < Math.min(zones.size(), page * 5 + 5); i++) {
            CompoundTag z = zones.get(i);
            String n = z.getString("name") + (z.getString("country").isEmpty() ? "" : ", " + z.getString("country"));
            g.drawString(font, font.plainSubstrByWidth(n, 98), cx + 10, y + 1, 0xFFFFFF);
            g.drawString(font, "§7" + z.getInt("base") + "° · " + (z.getInt("x2") - z.getInt("x1") + 1) + "×"
                    + (z.getInt("z2") - z.getInt("z1") + 1), cx + 10, y + 10, 0xFFFFFF);
            y += 24;
        }
        if (zones.isEmpty()) g.drawString(font, "§7Aucune zone", cx + 10, 52, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
