package com.minephone.client.pc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Champ de saisie de l'ordinateur. */
public class PcField {
    public String value = "";
    public final String placeholder;
    public int maxLen = 200;
    public boolean digits, secret;
    public Consumer<String> onEnter;

    public PcField(String placeholder) {
        this.placeholder = placeholder;
    }

    public PcField max(int n) {
        maxLen = n;
        return this;
    }

    public void render(ComputerScreen os, GuiGraphics g, int x, int y, int w, int h) {
        var font = com.minephone.client.Hd.font();
        boolean focus = os.focused == this;
        Pc.round(g, x, y, w, h, 4, os.dark() ? 0xFF2B2B2B : 0xFFFFFFFF);
        Pc.outline(g, x, y, w, h, focus ? Pc.accent() : (os.dark() ? 0xFF444444 : 0xFFCCCCCC));
        if (focus) g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, Pc.accent());
        String shown = secret ? "•".repeat(value.length()) : value;
        int ty = y + (h - 8) / 2;
        if (shown.isEmpty() && !focus) {
            g.drawString(font, Pc.clip(placeholder, w - 10), x + 5, ty, 0xFF8A8A8A, false);
        } else {
            String vis = shown;
            while (font.width(vis) > w - 12 && !vis.isEmpty()) vis = vis.substring(1);
            g.drawString(font, vis, x + 5, ty, os.fg(), false);
            if (focus && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = x + 5 + font.width(vis);
                g.fill(cx, ty - 1, cx + 1, ty + 9, os.fg());
            }
        }
        os.hit(x, y, w, h, () -> os.focused = this);
    }

    public boolean key(int key) {
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!value.isEmpty()) value = Screen.hasControlDown() ? "" : value.substring(0, value.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (onEnter != null) onEnter.accept(value);
            return true;
        }
        if (key == GLFW.GLFW_KEY_V && Screen.hasControlDown()) {
            for (char c : Minecraft.getInstance().keyboardHandler.getClipboard().toCharArray()) chr(c);
            return true;
        }
        return key != GLFW.GLFW_KEY_ESCAPE;
    }

    public boolean chr(char c) {
        if (c < 32 || c == '§') return true;
        if (digits && !Character.isDigit(c)) return true;
        if (value.length() < maxLen) value += c;
        return true;
    }
}
