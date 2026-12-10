package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Notes : enregistrées dans le téléphone (elles le suivent même sans SIM). */
public class NotesApp extends App {
    private int editing = -1;
    private String text = "";
    private int scroll;

    @Override
    public boolean scroll(double mx, double my, double d) {
        scroll = Math.max(0, scroll - (int) (d * 14));
        return true;
    }

    private List<String> notes() {
        List<String> l = new ArrayList<>();
        for (Tag t : ClientPhone.phone.getList("notes", Tag.TAG_STRING)) l.add(t.getAsString());
        return l;
    }

    private void save(List<String> l) {
        ListTag t = new ListTag();
        for (String s : l) t.add(StringTag.valueOf(s));
        ClientPhone.saveNotes(t);
    }

    private void commit() {
        if (editing < 0) return;
        List<String> l = notes();
        if (text.isBlank()) {
            if (editing < l.size()) l.remove(editing);
        } else if (editing < l.size()) l.set(editing, text);
        else l.add(0, text);
        save(l);
        editing = -1;
    }

    @Override
    public boolean back() {
        if (editing >= 0) {
            commit();
            return true;
        }
        return false;
    }

    @Override
    public void close() {
        commit();
    }

    @Override
    public boolean chr(char c) {
        if (editing < 0 || c < 32 || c == '§') return editing >= 0;
        if (text.length() < 2000) text += c;
        return true;
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        if (editing < 0) return false;
        if (key == GLFW.GLFW_KEY_BACKSPACE && !text.isEmpty()) text = text.substring(0, text.length() - 1);
        else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) text += "\n";
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (editing >= 0) {
            navBar(g, "", "Notes", this::commit, "Imprimer", () -> {
                String txt = text;
                String title = txt.split("\n")[0];
                com.minephone.client.ClientWifi.print(0, "text", title.length() > 40 ? title.substring(0, 40) : title, txt, 0);
            });
            int ty = y + TOP + 26;
            String shown = text + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
            boolean first = true; // première ligne en gras, comme le titre d'une note iOS
            for (String para : shown.split("\n", -1)) {
                for (String l : Ui.wrap(font, para, w - 16)) {
                    if (ty < y + h - 14) g.drawString(font, (first ? "§l" : "") + l, x + 8, ty, Ui.fg(), false);
                    ty += 10;
                }
                first = false;
            }
            return;
        }
        largeTitle(g, "Notes", y + TOP + 6);
        List<String> l = notes();
        int top = y + TOP + 28, bot = y + h - 34;
        scroll = Math.max(0, Math.min(scroll, l.size() * 26 - (bot - top)));
        os.pushClip(g, x, top, x + w, bot);
        int ry = top - scroll;
        Ui.roundRect(g, x + 6, ry, w - 12, Math.max(20, l.size() * 26), 8, Ui.card());
        for (int i = 0; i < l.size(); i++) {
            String n = l.get(i);
            String title = n.split("\n")[0];
            Ui.text(g, Ui.clip(font, title, w - 24), x + 12, ry + 4, Ui.fg());
            String rest = n.contains("\n") ? n.substring(n.indexOf('\n') + 1).replace('\n', ' ') : "Aucun texte supplémentaire";
            g.drawString(font, Ui.clip(font, rest, w - 24), x + 12, ry + 14, Ui.sub(), false);
            if (i < l.size() - 1) g.fill(x + 12, ry + 25, x + w - 6, ry + 26, Ui.sep());
            int k = i;
            if (ry + 26 > top && ry < bot) os.hit(x + 6, Math.max(ry, top), w - 12, Math.min(ry + 26, bot) - Math.max(ry, top), () -> {
                editing = k;
                text = l.get(k);
            });
            ry += 26;
        }
        os.popClip(g);
        if (l.isEmpty()) Ui.centered(g, "Aucune note", x + w / 2, top + 6, Ui.sub());
        g.drawString(font, l.size() + " notes", x + w / 2 - font.width(l.size() + " notes") / 2, y + h - 24, Ui.sub(), false);
        Ui.scaled(g, "✎", x + w - 16, y + h - 28, 1.4f, Ui.ORANGE, true);
        os.hit(x + w - 28, y + h - 32, 24, 18, () -> {
            editing = Integer.MAX_VALUE;
            text = "";
        });
    }
}
