package com.minephone.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Field;
import java.util.Map;

/** Police lisse (Noto Sans, OFL) pour le téléphone et l'ordinateur : un Font dont toutes les polices pointent sur minephone:hd. */
public final class Hd {
    private Hd() {}

    public static final ResourceLocation ID = new ResourceLocation("minephone", "hd");
    private static Font font;
    private static boolean failed;

    @SuppressWarnings("unchecked")
    public static Font font() {
        Minecraft mc = Minecraft.getInstance();
        if (font != null || failed) return font != null ? font : mc.font;
        try {
            FontManager fm = null;
            for (Field f : Minecraft.class.getDeclaredFields())
                if (f.getType() == FontManager.class) {
                    f.setAccessible(true);
                    fm = (FontManager) f.get(mc);
                }
            Map<ResourceLocation, FontSet> sets = null;
            for (Field f : FontManager.class.getDeclaredFields())
                if (Map.class.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    Object o = f.get(fm);
                    if (o instanceof Map<?, ?> m && m.containsKey(ID)) sets = (Map<ResourceLocation, FontSet>) m;
                }
            if (sets == null) {
                failed = true;
                return mc.font;
            }
            final Map<ResourceLocation, FontSet> s = sets;
            font = new Font(id -> s.get(ID), false);
        } catch (Throwable t) {
            failed = true;
            return mc.font;
        }
        return font;
    }

    /** Après un rechargement des ressources (F3+T) : le FontSet est recréé. */
    public static void reset() {
        font = null;
        failed = false;
    }

    private static final java.util.Set<ResourceLocation> smooth = new java.util.HashSet<>();

    /** Dessine une texture HD (fond d'écran…) remplissant la zone, recadrée au centre, avec filtrage lisse. */
    public static void cover(net.minecraft.client.gui.GuiGraphics g, ResourceLocation tex, int tw, int th, int x, int y, int w, int h) {
        if (smooth.add(tex)) Minecraft.getInstance().getTextureManager().getTexture(tex).setFilter(true, false);
        float s = Math.max(w / (float) tw, h / (float) th);
        int sw = Math.round(w / s), sh = Math.round(h / s);
        g.blit(tex, x, y, w, h, (tw - sw) / 2f, (th - sh) / 2f, sw, sh, tw, th);
    }

    public static ResourceLocation wall(String name) {
        return new ResourceLocation("minephone", "textures/gui/wall/" + name + ".png");
    }
}
