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
        if (font != null) {
            if (++calls % 300 == 0) smoothGlyphs();
            return font;
        }
        if (failed) return mc.font;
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
            setMap = s;
            font = new Font(id -> s.get(ID), false) {
                // police fine : l'ombre portée décalée d'un pixel la faisait paraître dédoublée
                @Override
                public int drawInBatch(String t, float x, float y, int c, boolean sh, org.joml.Matrix4f m, net.minecraft.client.renderer.MultiBufferSource b, Font.DisplayMode d, int bg, int l) {
                    return super.drawInBatch(t, x, y, c, false, m, b, d, bg, l);
                }

                @Override
                public int drawInBatch(String t, float x, float y, int c, boolean sh, org.joml.Matrix4f m, net.minecraft.client.renderer.MultiBufferSource b, Font.DisplayMode d, int bg, int l, boolean bidi) {
                    return super.drawInBatch(t, x, y, c, false, m, b, d, bg, l, bidi);
                }

                @Override
                public int drawInBatch(net.minecraft.network.chat.Component t, float x, float y, int c, boolean sh, org.joml.Matrix4f m, net.minecraft.client.renderer.MultiBufferSource b, Font.DisplayMode d, int bg, int l) {
                    return super.drawInBatch(t, x, y, c, false, m, b, d, bg, l);
                }

                @Override
                public int drawInBatch(net.minecraft.util.FormattedCharSequence t, float x, float y, int c, boolean sh, org.joml.Matrix4f m, net.minecraft.client.renderer.MultiBufferSource b, Font.DisplayMode d, int bg, int l) {
                    return super.drawInBatch(t, x, y, c, false, m, b, d, bg, l);
                }
            };
        } catch (Throwable t) {
            failed = true;
            return mc.font;
        }
        return font;
    }

    private static int calls;
    private static Map<ResourceLocation, FontSet> setMap;
    private static final java.util.Set<Object> smoothed = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** Les planches de glyphes de la police HD en filtrage lisse : réduite, elle ne perd plus de traits. */
    private static void smoothGlyphs() {
        try {
            FontSet fs = setMap.get(ID);
            if (fs == null) return;
            for (Field f : FontSet.class.getDeclaredFields()) {
                if (!java.util.List.class.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                for (Object o : (java.util.List<?>) f.get(fs))
                    if (o instanceof net.minecraft.client.renderer.texture.AbstractTexture t && smoothed.add(t)) t.setFilter(true, false);
            }
        } catch (Throwable ignored) {}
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
