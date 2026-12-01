package com.minephone.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Champ de saisie minimal au style iOS (clavier physique). */
public class TextField {
    public String value = "";
    public String placeholder;
    public int maxLen = 256;
    public boolean digits, secret;
    public Consumer<String> onEnter;

    public TextField(String placeholder) {
        this.placeholder = placeholder;
    }

    public TextField digits(int max) {
        digits = true;
        maxLen = max;
        return this;
    }

    public void render(PhoneScreen os, GuiGraphics g, int x, int y, int w, int h, int bg) {
        var font = Ui.font();
        Ui.roundRect(g, x, y, w, h, Math.min(h / 2, 8), bg);
        boolean focus = os.focused == this;
        String shown = secret ? "•".repeat(value.length()) : value;
        int ty = y + (h - 8) / 2;
        if (shown.isEmpty() && !focus) {
            g.drawString(font, Ui.clip(font, placeholder, w - 10), x + 6, ty, Ui.GRAY, false);
        } else {
            String vis = shown;
            while (font.width(vis) > w - 14 && vis.length() > 0) vis = vis.substring(1);
            g.drawString(font, vis, x + 6, ty, Ui.fg(), false);
            if (focus && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = x + 6 + font.width(vis);
                g.fill(cx, ty - 1, cx + 1, ty + 9, Ui.BLUE);
            }
        }
        os.hit(x, y, w, h, () -> os.focused = this);
    }

    public boolean key(int key, int mods) {
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!value.isEmpty()) {
                if (Screen.hasControlDown()) value = "";
                else value = value.substring(0, value.length() - 1);
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (onEnter != null) onEnter.accept(value);
            return true;
        }
        if (key == GLFW.GLFW_KEY_V && Screen.hasControlDown()) {
            String clip = net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard();
            for (char c : clip.toCharArray()) chr(c);
            return true;
        }
        return key != GLFW.GLFW_KEY_ESCAPE;
    }

    public boolean chr(char c) {
        if (c < 32 || c == 127 || c == '§') return true;
        if (digits && !Character.isDigit(c)) return true;
        if (value.length() < maxLen) value += c;
        return true;
    }
}
