package com.minephone.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * Message "liste d'objets" (type "items") : une ligne par categorie,
 * "Categorie\tid*quantite|id*quantite|#texte libre". Affiche des icones avec les quantites.
 */
public final class ItemList {
    public record Entry(ItemStack stack, int count, String text) {}
    public record Group(String title, List<Entry> entries) {}

    public static List<Group> parse(String data) {
        List<Group> out = new ArrayList<>();
        for (String line : data.split("\n")) {
            int t = line.indexOf('\t');
            if (t < 0) continue;
            List<Entry> es = new ArrayList<>();
            for (String part : line.substring(t + 1).split("\\|")) {
                if (part.isEmpty()) continue;
                if (part.startsWith("#")) { es.add(new Entry(ItemStack.EMPTY, 0, part.substring(1))); continue; }
                int star = part.lastIndexOf('*');
                String id = star < 0 ? part : part.substring(0, star);
                int n = star < 0 ? 1 : parseInt(part.substring(star + 1));
                Item it = ResourceLocation.isValidResourceLocation(id) ? ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)) : null;
                es.add(it == null ? new Entry(ItemStack.EMPTY, n, id) : new Entry(new ItemStack(it), n, null));
            }
            out.add(new Group(line.substring(0, t), es));
        }
        return out;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 1; }
    }

    /** Hauteur necessaire pour une largeur donnee. */
    public static int height(Font font, List<Group> groups, int width) {
        int perRow = Math.max(1, (width - 4) / 20), h = 0;
        for (Group g : groups) {
            h += 11;
            int icons = 0;
            for (Entry e : g.entries) if (e.text == null) icons++; else h += font.split(Component.literal(e.text), width - 6).size() * 9 + 1;
            h += ((icons + perRow - 1) / perRow) * 20;
            h += 3;
        }
        return h;
    }

    /** Dessine la liste ; renvoie l'objet survole (ou EMPTY). */
    public static Entry render(GuiGraphics g, Font font, List<Group> groups, int x, int y, int width, int mx, int my, int titleColor, int textColor) {
        int perRow = Math.max(1, (width - 4) / 20);
        Entry hover = null;
        int cy = y;
        for (Group grp : groups) {
            g.drawString(font, grp.title, x, cy, titleColor, false);
            cy += 11;
            int i = 0;
            for (Entry e : grp.entries) {
                if (e.text != null) continue;
                int ix = x + (i % perRow) * 20, iy = cy + (i / perRow) * 20;
                g.fill(ix, iy, ix + 18, iy + 18, 0x40000000);
                g.renderItem(e.stack, ix + 1, iy + 1);
                String c = e.count >= 1000 ? (e.count / 1000) + "k" : String.valueOf(e.count);
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.drawString(font, c, ix + 18 - font.width(c), iy + 10, 0xFFFFFFFF, true);
                g.pose().popPose();
                if (mx >= ix && mx < ix + 18 && my >= iy && my < iy + 18) hover = e;
                i++;
            }
            cy += ((i + perRow - 1) / perRow) * 20;
            for (Entry e : grp.entries) {
                if (e.text == null) continue;
                for (var l : font.split(Component.literal("• " + e.text), width - 6)) { g.drawString(font, l, x, cy, textColor, false); cy += 9; }
                cy += 1;
            }
            cy += 3;
        }
        return hover;
    }

    public static void tooltip(GuiGraphics g, Font font, Entry e, int mx, int my) {
        if (e == null || e.stack.isEmpty()) return;
        g.renderTooltip(font, Component.literal(e.count + " x ").append(e.stack.getHoverName()), mx, my);
    }

    /** Apercu texte (notifications, liste des conversations). */
    public static String preview() { return "📋 Liste de matériaux"; }

    private ItemList() {}
}
