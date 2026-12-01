package com.minephone.client.gui.apps;

import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** Serpent : flèches/ZQSD ou touche les bords de l'écran. */
public class SnakeApp extends App {
    private static final int GW = 14, GH = 20;
    private final Deque<int[]> body = new ArrayDeque<>();
    private int dx = 1, dy = 0, ndx = 1, ndy = 0, ax, ay, score, tick;
    private boolean dead = true, started;
    private final Random rnd = new Random();

    private void reset() {
        body.clear();
        for (int i = 0; i < 3; i++) body.addFirst(new int[]{3 + i, GH / 2});
        dx = ndx = 1;
        dy = ndy = 0;
        score = 0;
        dead = false;
        started = true;
        apple();
    }

    private void apple() {
        do {
            ax = rnd.nextInt(GW);
            ay = rnd.nextInt(GH);
        } while (occupied(ax, ay));
    }

    private boolean occupied(int px, int py) {
        for (int[] b : body) if (b[0] == px && b[1] == py) return true;
        return false;
    }

    @Override
    public void tick() {
        if (dead || ++tick % Math.max(2, 5 - score / 5) != 0) return;
        dx = ndx;
        dy = ndy;
        int[] head = body.peekFirst();
        int nx = head[0] + dx, ny = head[1] + dy;
        if (nx < 0 || ny < 0 || nx >= GW || ny >= GH || occupied(nx, ny)) {
            dead = true;
            if (score > ClientPhone.setting("hs_serpent", 0)) {
                ClientPhone.settings().putInt("hs_serpent", score);
                ClientPhone.saveSettings();
            }
            return;
        }
        body.addFirst(new int[]{nx, ny});
        if (nx == ax && ny == ay) {
            score++;
            apple();
        } else body.removeLast();
    }

    private void dir(int x2, int y2) {
        if (x2 == -dx && y2 == -dy) return;
        ndx = x2;
        ndy = y2;
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        switch (key) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_Z -> dir(0, -1);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> dir(0, 1);
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_Q -> dir(-1, 0);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> dir(1, 0);
            case GLFW.GLFW_KEY_SPACE -> {
                if (dead) reset();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, 0xFF0F2412);
        int cell = Math.min((w - 8) / GW, (h - TOP - 50) / GH);
        int gx = x + (w - cell * GW) / 2, gy = y + TOP + 26;
        Ui.text(g, "Score " + score, x + 8, y + TOP + 6, 0xFFB8F5B0);
        String hs = "Record " + ClientPhone.setting("hs_serpent", 0);
        Ui.text(g, hs, x + w - 8 - font.width(hs), y + TOP + 6, 0xFFB8F5B0);
        g.fill(gx - 1, gy - 1, gx + cell * GW + 1, gy + cell * GH + 1, 0xFF3E7A3A);
        for (int i = 0; i < GW; i++)
            for (int j = 0; j < GH; j++)
                g.fill(gx + i * cell, gy + j * cell, gx + i * cell + cell, gy + j * cell + cell, (i + j) % 2 == 0 ? 0xFFA8D86E : 0xFFA0D066);
        g.fill(gx + ax * cell + 1, gy + ay * cell + 1, gx + ax * cell + cell - 1, gy + ay * cell + cell - 1, 0xFFE53935);
        int k = 0;
        for (int[] b : body)
            g.fill(gx + b[0] * cell, gy + b[1] * cell, gx + b[0] * cell + cell, gy + b[1] * cell + cell, k++ == 0 ? 0xFF2E5CB8 : 0xFF4A7BE0);
        if (dead) {
            g.fill(x, y + h / 2 - 24, x + w, y + h / 2 + 24, 0xC0000000);
            Ui.centered(g, started ? "Perdu ! Score " + score : "Serpent", x + w / 2, y + h / 2 - 12, 0xFFFFFFFF);
            Ui.centered(g, "Clique ou Espace pour jouer", x + w / 2, y + h / 2 + 4, 0xFFB8F5B0);
            os.hit(x, y + TOP, w, h - TOP - 12, this::reset);
        } else {
            os.hit(x, gy, w / 4, cell * GH, () -> dir(-1, 0));
            os.hit(x + w * 3 / 4, gy, w / 4, cell * GH, () -> dir(1, 0));
            os.hit(x + w / 4, gy, w / 2, cell * GH / 2, () -> dir(0, -1));
            os.hit(x + w / 4, gy + cell * GH / 2, w / 2, cell * GH / 2, () -> dir(0, 1));
        }
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
