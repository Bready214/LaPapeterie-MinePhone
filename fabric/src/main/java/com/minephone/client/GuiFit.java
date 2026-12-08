package com.minephone.client;

import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/**
 * Si la taille d'interface de Minecraft est trop grande pour un écran du mod, on la baisse (d'un cran entier,
 * texte net) tant que l'écran est ouvert : tout reste visible et cliquable. Rétablie à la fermeture.
 */
public final class GuiFit {
    private static boolean lowered;

    private GuiFit() {}

    public static void init() {
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.BEFORE_INIT.register((mc, s, w, h) -> {
            onInit(s);
            net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.remove(s).register(GuiFit::onClose);
        });
        // BEFORE_INIT tourne avant que Screen.init(mc, w, h) écrive width/height : la taille corrigée est écrasée,
        // on relance donc l'init avec la bonne taille (le 2e passage ne change plus rien).
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
            Window win = mc.getWindow();
            if (need(s) != null && (w != win.getGuiScaledWidth() || h != win.getGuiScaledHeight()))
                s.resize(mc, win.getGuiScaledWidth(), win.getGuiScaledHeight());
        });
    }

    /** Taille minimale (en points d'interface) voulue par un écran, ou null s'il n'est pas concerné. */
    private static int[] need(Screen s) {
        String n = s.getClass().getName();
        if (!n.startsWith("com.minephone.")) return null;
        if (n.endsWith("PhoneScreen")) return new int[]{200, 342};
        return new int[]{480, 300};
    }

    static void onInit(Screen scr) {
        Minecraft mc = Minecraft.getInstance();
        Window win = mc.getWindow();
        int[] n = need(scr);
        int normal = win.calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
        if (n == null && !lowered) return; // écran d'un autre mod : on n'y touche pas
        int scale = normal;
        if (n != null) while (scale > 1 && (win.getWidth() / scale < n[0] || win.getHeight() / scale < n[1])) scale--;
        if (scale != (int) win.getGuiScale()) {
            win.setGuiScale(scale);
            lowered = scale != normal;
            scr.width = win.getGuiScaledWidth();
            scr.height = win.getGuiScaledHeight();
        }
    }

    static void onClose(Screen scr) {
        if (!lowered) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null && mc.screen != scr) return;
        lowered = false;
        mc.execute(() -> {
            if (mc.screen == null) {
                Window win = mc.getWindow();
                win.setGuiScale(win.calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode()));
            }
        });
    }
}
