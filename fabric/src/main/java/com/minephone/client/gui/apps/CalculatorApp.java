package com.minephone.client.gui.apps;

import com.minephone.client.gui.App;
import com.minephone.client.gui.Ui;
import net.minecraft.client.gui.GuiGraphics;

/** Calculette façon iOS. */
public class CalculatorApp extends App {
    private String display = "0";
    private double acc;
    private char op;
    private boolean fresh = true;

    private static String fmt(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "Erreur";
        if (v == Math.rint(v) && Math.abs(v) < 1e12) return String.valueOf((long) v);
        String s = String.format(java.util.Locale.FRENCH, "%.8f", v).replaceAll("0+$", "");
        return s.endsWith(",") ? s.substring(0, s.length() - 1) : s;
    }

    private double value() {
        try {
            return Double.parseDouble(display.replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void press(String k) {
        switch (k) {
            case "AC" -> {
                display = "0";
                acc = 0;
                op = 0;
                fresh = true;
            }
            case "±" -> display = fmt(-value());
            case "%" -> display = fmt(value() / 100);
            case "+", "−", "×", "÷" -> {
                compute();
                op = k.charAt(0);
                fresh = true;
            }
            case "=" -> {
                compute();
                op = 0;
                fresh = true;
            }
            case "," -> {
                if (fresh) {
                    display = "0,";
                    fresh = false;
                } else if (!display.contains(",")) display += ",";
            }
            default -> {
                if (fresh || display.equals("0")) display = k;
                else if (display.length() < 12) display += k;
                fresh = false;
            }
        }
    }

    private void compute() {
        double v = value();
        if (op == 0) acc = v;
        else acc = switch (op) {
            case '+' -> acc + v;
            case '−' -> acc - v;
            case '×' -> acc * v;
            default -> acc / v;
        };
        display = fmt(acc);
    }

    @Override
    public boolean chr(char c) {
        String m = switch (c) {
            case '*' -> "×";
            case '/' -> "÷";
            case '-' -> "−";
            case '.' -> ",";
            case '=' -> "=";
            default -> String.valueOf(c);
        };
        if ("0123456789+−×÷=,%".contains(m)) {
            press(m);
            return true;
        }
        return false;
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
            press("=");
            return true;
        }
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE) {
            display = display.length() > 1 ? display.substring(0, display.length() - 1) : "0";
            return true;
        }
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        String[][] rows = {{"AC", "±", "%", "÷"}, {"7", "8", "9", "×"}, {"4", "5", "6", "−"}, {"1", "2", "3", "+"}, {"0", ",", "="}};
        int gap = 5, bs = (w - gap * 5) / 4;
        int ky = y + h - 14 - rows.length * (bs + gap);
        float sc = display.length() > 8 ? 2f : 3f;
        Ui.scaled(g, display, x + w - 8 - font.width(display) * sc, ky - 10 - 8 * sc, sc, 0xFFFFFFFF, false);
        for (int r = 0; r < rows.length; r++) {
            int cx = x + gap;
            for (String k : rows[r]) {
                boolean zero = k.equals("0");
                int bw = zero ? bs * 2 + gap : bs;
                int col = "÷×−+=".contains(k) ? (op != 0 && k.charAt(0) == op && fresh ? 0xFFFFFFFF : Ui.ORANGE)
                        : r == 0 ? 0xFFA5A5A5 : 0xFF333333;
                int tc = r == 0 && !"÷".equals(k) ? 0xFF000000 : (col == 0xFFFFFFFF ? Ui.ORANGE : 0xFFFFFFFF);
                Ui.roundRect(g, cx, ky + r * (bs + gap), bw, bs, bs / 2, col);
                Ui.scaled(g, k, zero ? cx + bs / 2f : cx + bw / 2f, ky + r * (bs + gap) + bs / 2f - 6, 1.5f, tc, true);
                os.hit(cx, ky + r * (bs + gap), bw, bs, () -> press(k));
                cx += bw + gap;
            }
        }
    }

    @Override
    public boolean lightStatus() {
        return true;
    }
}
