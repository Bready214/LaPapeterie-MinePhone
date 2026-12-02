package com.minephone.client;

import com.minephone.client.gui.PhoneScreen;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import com.minephone.network.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.*;
import java.util.function.Function;

/** Groupes de discussion côté client (iMessage « msg », MineChats « snap », MineGram « gram »). */
public final class Groups {
    private static final Map<String, List<CompoundTag>> BY_APP = new HashMap<>();

    private Groups() {}

    public static boolean is(String id) {
        return id != null && id.startsWith("grp:");
    }

    public static List<CompoundTag> of(String app) {
        return BY_APP.getOrDefault(app, List.of());
    }

    public static CompoundTag get(String app, String id) {
        for (CompoundTag g : of(app)) if (g.getString("id").equals(id)) return g;
        return null;
    }

    public static String name(String app, String id) {
        CompoundTag g = get(app, id);
        return g == null ? "Groupe" : g.getString("n");
    }

    public static List<String> members(String app, String id) {
        List<String> l = new ArrayList<>();
        CompoundTag g = get(app, id);
        if (g != null) for (Tag x : g.getList("m", Tag.TAG_STRING)) l.add(x.getAsString());
        return l;
    }

    /** Paquets serveur : « grp » (liste) et « grp_open » (groupe créé : on l'ouvre). */
    public static void handle(String action, CompoundTag t) {
        String app = t.getString("app");
        if (action.equals("grp")) {
            List<CompoundTag> l = new ArrayList<>();
            for (Tag x : t.getList("l", Tag.TAG_COMPOUND)) l.add((CompoundTag) x);
            BY_APP.put(app, l);
        } else if (action.equals("grp_open") && Minecraft.getInstance().screen instanceof PhoneScreen ps) {
            String appId = switch (app) {
                case "msg" -> "messages";
                case "snap" -> "minechats";
                default -> "minegram";
            };
            ps.launch(appId, t.getString("id"));
        }
    }

    public static void create(String app, String name, Collection<String> members) {
        CompoundTag t = ClientPhone.action("grp_create");
        t.putString("app", app);
        t.putString("n", name);
        ListTag m = new ListTag();
        for (String s : members) m.add(StringTag.valueOf(s));
        t.put("m", m);
        Net.toServer(t);
    }

    public static void leave(String app, String id) {
        CompoundTag t = ClientPhone.action("grp_leave");
        t.putString("app", app);
        t.putString("id", id);
        Net.toServer(t);
    }

    /** Écran « Nouveau groupe » commun aux trois messageries. */
    public static final class Picker {
        public final TextField name = new TextField("Nom du groupe");
        public final Set<String> picked = new LinkedHashSet<>();
        private int scroll;

        public Picker() {
            name.maxLen = 30;
        }

        public void reset() {
            name.value = "";
            picked.clear();
            scroll = 0;
        }

        public void scroll(double d) {
            scroll = Math.max(0, scroll - (int) (d * 14));
        }

        /**
         * @param who    candidats (clé → nom affiché)
         * @param accent couleur de l'appli
         * @param onDone appelé après la création
         */
        public void render(PhoneScreen os, GuiGraphics g, String app, int x, int y, int w, int h,
                           List<String> who, Function<String, String> label, int accent, Runnable onDone) {
            var font = Ui.font();
            int field = Ui.dark() ? 0xFF2C2C2E : 0xFFEFEFF4;
            name.render(os, g, x + 8, y + 4, w - 16, 16, field);
            Ui.scaled(g, "MEMBRES (" + picked.size() + ")", x + 10, y + 26, 0.7f, Ui.sub(), false);
            int top = y + 36, bot = y + h - 28;
            os.pushClip(g, x, top, x + w, bot);
            int ry = top - scroll;
            for (String k : who) {
                if (ry + 20 > top && ry < bot) {
                    boolean on = picked.contains(k);
                    Ui.circle(g, x + 16, ry + 9, 6, on ? accent : (Ui.dark() ? 0xFF3A3A3C : 0xFFD1D1D6));
                    if (on) Ui.centered(g, "✔", x + 16, ry + 5, 0xFFFFFFFF);
                    g.drawString(font, Ui.clip(font, label.apply(k), w - 40), x + 28, ry + 5, Ui.fg(), false);
                    os.hit(x, Math.max(ry, top), w, 20, () -> {
                        if (!picked.remove(k)) picked.add(k);
                    });
                }
                ry += 20;
            }
            if (who.isEmpty()) Ui.centered(g, "Personne à ajouter", x + w / 2, top + 20, Ui.sub());
            os.popClip(g);
            scroll = Math.max(0, Math.min(scroll, who.size() * 20 - (bot - top)));
            boolean ok = !picked.isEmpty();
            Ui.roundRect(g, x + 8, bot + 6, w - 16, 18, 9, ok ? accent : 0xFF8E8E93);
            Ui.centered(g, "Créer le groupe", x + w / 2, bot + 11, 0xFFFFFFFF);
            if (ok) os.hit(x + 8, bot + 6, w - 16, 18, () -> {
                create(app, name.value.trim(), picked);
                os.focused = null;
                onDone.run();
            });
        }
    }
}
