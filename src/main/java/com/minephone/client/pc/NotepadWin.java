package com.minephone.client.pc;

import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Bloc-notes : le texte est enregistré dans l'ordinateur. */
public class NotepadWin extends Win {
    private String text;
    private int scroll;

    public NotepadWin() {
        super("Sans titre - Bloc-notes", "notepad", 280, 190);
    }

    private String text() {
        if (text == null) text = os.set.getString("notes");
        return text;
    }

    private void persist() {
        os.set.putString("notes", text);
        os.save();
    }

    @Override
    public void render(GuiGraphics g, int x, int y, int w, int h, int mx, int my) {
        g.fill(x, y, x + w, y + 12, os.winBg());
        String[] menu = {"Fichier", "Modifier", "Affichage"};
        int mxp = x + 6;
        for (String m : menu) {
            Pc.scaled(g, m, mxp, y + 3, 0.75f, os.fg());
            mxp += Pc.font().width(m) - 2;
        }
        Pc.scaled(g, "🖶 Imprimer".replace("🖶", "▤"), x + w - 50, y + 3, 0.75f, Pc.accent());
        os.hit(x + w - 54, y, 54, 12, () -> com.minephone.client.ClientWifi.print(os.pos.asLong(), "text",
                text().split("\n")[0].length() > 40 ? text().split("\n")[0].substring(0, 40) : text().split("\n")[0], text(), 0));
        g.fill(x, y + 12, x + w, y + h, os.dark() ? 0xFF1E1E1E : 0xFFFFFFFF);
        int ty = y + 16 - scroll;
        String shown = text() + (os.focused == null && (System.currentTimeMillis() / 500) % 2 == 0 ? "|" : "");
        int lines = 0;
        for (String para : shown.split("\n", -1)) {
            for (String l : Pc.wrap(para.isEmpty() ? " " : para, w - 12)) {
                Pc.text(g, l, x + 6, ty, os.fg());
                ty += 10;
                lines++;
            }
        }
        g.fill(x, y + h - 10, x + w, y + h, os.winBg());
        Pc.scaled(g, "Ln " + lines + ", " + text().length() + " caractères   ·   UTF-8", x + 6, y + h - 8, 0.65f, os.sub());
    }

    @Override
    public boolean key(int key) {
        if (key == GLFW.GLFW_KEY_BACKSPACE && !text().isEmpty()) {
            text = text.substring(0, text.length() - 1);
            persist();
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            text = text() + "\n";
            persist();
        }
        return true;
    }

    @Override
    public boolean chr(char c) {
        if (c < 32 || c == '§' || text().length() > 4000) return true;
        text = text + c;
        persist();
        return true;
    }

    @Override
    public void scroll(double d) {
        scroll = Math.max(0, scroll - (int) (d * 10));
    }
}
