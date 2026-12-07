package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Envol : clique ou Espace pour battre des ailes et passer entre les tuyaux. */
public class FlyApp extends App {
    private float by, vy, prevBy;
    private final List<float[]> pipes = new ArrayList<>(); // x relatif, centre du passage (relatif)
    private int score, ticks;
    private boolean playing, dead;
    private final Random rnd = new Random();

    private int gap() {
        return Math.max(46, h / 5);
    }

    private void flap() {
        if (dead) {
            playing = false;
            dead = false;
            return;
        }
        if (!playing) {
            playing = true;
            score = 0;
            pipes.clear();
            by = prevBy = h / 2f;
            vy = 0;
        }
        vy = -3.6f;
    }

    @Override
    public void tick() {
        ticks++;
        if (!playing || dead) return;
        prevBy = by;
        vy += 0.5f;
        by += vy;
        int gap = gap();
        if (pipes.isEmpty() || pipes.get(pipes.size() - 1)[0] < w - 75)
            pipes.add(new float[]{w + 10, TOP + gap + rnd.nextInt(Math.max(1, h - TOP - gap * 2 - 20))});
        for (float[] p : pipes) {
            float ox = p[0];
            p[0] -= 2.2f;
            if (ox >= 10 && p[0] < 10) score++;
            if (p[0] < 30 && p[0] > -2 && Math.abs(by - p[1]) > gap / 2f - 6) die();
        }
        pipes.removeIf(p -> p[0] < -30);
        if (by > h - 20 || by < TOP) die();
    }

    private void die() {
        dead = true;
        if (score > ClientPhone.setting("hs_envol", 0)) {
            ClientPhone.settings().putInt("hs_envol", score);
            ClientPhone.saveSettings();
        }
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_UP) {
            flap();
            return true;
        }
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(x, y, x + w, y + h, 0xFF4EC0E9, 0xFFBDE9F7);
        for (int i = 0; i < 3; i++) {
            int cx = x + Math.floorMod((int) (i * 70 - ticks * 0.3f), w + 60) - 30;
            Ui.roundRect(g, cx, y + 40 + i * 30, 36, 12, 6, 0xC0FFFFFF);
        }
        int gap = gap();
        for (float[] p : pipes) {
            int px = x + (int) p[0];
            int top = y + (int) (p[1] - gap / 2f), bot = y + (int) (p[1] + gap / 2f);
            g.fill(px, y, px + 24, top, 0xFF5EBA3B);
            g.fill(px - 2, top - 8, px + 26, top, 0xFF4A9E2C);
            g.fill(px, bot, px + 24, y + h - 12, 0xFF5EBA3B);
            g.fill(px - 2, bot, px + 26, bot + 8, 0xFF4A9E2C);
        }
        g.fill(x, y + h - 14, x + w, y + h, 0xFFDED895);
        g.fill(x, y + h - 14, x + w, y + h - 11, 0xFF73BF2E);
        float yy = playing ? prevBy + (by - prevBy) * pt : h / 2f + (float) Math.sin(ticks * 0.2) * 4;
        int bx = x + 22, byy = y + (int) yy;
        Ui.roundRect(g, bx - 7, byy - 6, 15, 12, 5, 0xFFFFD60A);
        g.fill(bx + 2, byy - 3, bx + 5, byy, 0xFFFFFFFF);
        g.fill(bx + 3, byy - 2, bx + 5, byy, 0xFF000000);
        g.fill(bx + 6, byy, bx + 10, byy + 3, 0xFFFF7A00);
        g.fill(bx - 6, byy + ((ticks / 3) % 2 == 0 ? -1 : 1), bx - 1, byy + 3, 0xFFF0C000);
        Ui.scaled(g, String.valueOf(score), x + w / 2f, y + TOP + 10, 2f, 0xFFFFFFFF, true);
        if (!playing || dead) {
            Ui.roundRect(g, x + 16, y + h / 2 - 30, w - 32, 56, 8, 0xE0FFFFFF);
            Ui.centered(g, dead ? "Perdu !" : "Envol", x + w / 2, y + h / 2 - 22, 0xFF333333);
            Ui.centered(g, "Record : " + ClientPhone.setting("hs_envol", 0), x + w / 2, y + h / 2 - 8, 0xFF666666);
            Ui.centered(g, "Clique pour voler", x + w / 2, y + h / 2 + 8, 0xFF0A84FF);
        }
        os.hit(x, y + TOP, w, h - TOP - 12, this::flap);
    }
}
