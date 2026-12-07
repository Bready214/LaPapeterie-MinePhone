package com.minephone.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/** Champ de saisie minimal au style iOS (clavier physique, pavé numérique, émojis). */
public class TextField {
    public String value = "";
    public String placeholder;
    public int maxLen = 256;
    public boolean digits, secret;
    /** Bouton ☺ dans le champ : ouvre le clavier d'émojis du téléphone. */
    public boolean emoji;
    public Consumer<String> onEnter;
    /** Position au dernier rendu (pour placer le clavier d'émojis). */
    int ry, rh;

    public TextField(String placeholder) {
        this.placeholder = placeholder;
    }

    public TextField digits(int max) {
        digits = true;
        maxLen = max;
        return this;
    }

    public TextField emoji() {
        emoji = true;
        return this;
    }

    public void render(PhoneScreen os, GuiGraphics g, int x, int y, int w, int h, int bg) {
        var font = Ui.font();
        Ui.roundRect(g, x, y, w, h, Math.min(h / 2, 8), bg);
        ry = y;
        rh = h;
        boolean focus = os.focused == this;
        int tw = emoji ? w - 12 : w;
        String shown = secret ? "•".repeat(value.codePointCount(0, value.length())) : value;
        int ty = y + (h - 8) / 2;
        if (shown.isEmpty() && !focus) {
            g.drawString(font, Ui.clip(font, placeholder, tw - 10), x + 6, ty, Ui.GRAY, false);
        } else {
            // On retire des caractères entiers par la gauche (jamais une moitié d'émoji).
            String vis = shown;
            while (font.width(vis) > tw - 14 && vis.length() > 0) vis = vis.substring(vis.offsetByCodePoints(0, 1));
            g.drawString(font, vis, x + 6, ty, Ui.fg(), false);
            if (focus && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = x + 6 + font.width(vis);
                g.fill(cx, ty - 1, cx + 1, ty + 9, Ui.BLUE);
            }
        }
        os.hit(x, y, tw, h, () -> os.focused = this);
        if (emoji) {
            boolean open = os.emojiFor == this && focus;
            g.drawString(font, "☺", x + w - 12, ty, open ? Ui.BLUE : Ui.GRAY, false);
            os.hit(x + w - 14, y, 14, h, () -> {
                os.focused = this;
                os.emojiFor = os.emojiFor == this ? null : this;
            });
        }
    }

    /** Ajoute du texte (émojis compris) en respectant la longueur maximale. */
    public void insert(String s) {
        if (digits) return;
        if (value.length() + s.length() <= maxLen) value += s;
    }

    public boolean key(int key, int mods) {
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!value.isEmpty()) {
                if (Screen.hasControlDown()) value = "";
                else value = value.substring(0, value.offsetByCodePoints(value.length(), -1));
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
        // Un émoji arrive en deux moitiés : on ne garde pas une première moitié qui ne tiendrait pas entière.
        if (Character.isHighSurrogate(c) && value.length() + 2 > maxLen) return true;
        if (Character.isLowSurrogate(c) && (value.isEmpty() || !Character.isHighSurrogate(value.charAt(value.length() - 1)))) return true;
        if (value.length() < maxLen) value += c;
        return true;
    }
}
