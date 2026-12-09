package com.minephone.client.gui.apps;

import com.minephone.MinePhone;
import com.minephone.client.ClientPhone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

/**
 * Comptes « stars » fictifs (personnages de Minecraft) et publicités de MineGram.
 * Tout est local : les abonnements, j'aime et commentaires sont rangés dans les réglages du téléphone.
 */
public final class GramStars {
    public record Star(String key, String name, String bio, long followers, int following) {
        public String num() {
            return "star:" + key;
        }

        public ResourceLocation avatar() {
            return tex("av_" + key);
        }
    }

    public record Ad(String brand, String img, String text, String cta, String url) {}

    public static final List<Star> STARS = List.of(
            new Star("steve", "Steve Officiel", "Mineur depuis 2009 ⛏ | Bâtisseur | Ne creuse jamais tout droit vers le bas", 18_200_000, 312),
            new Star("alex", "Alex Aventures", "Exploratrice Biomes, voyages et couchers de soleil", 12_700_000, 488),
            new Star("herobrine", "Herobrine", "...", 21_300_000, 0),
            new Star("creeper", "Creeper Gang", "Sss… BOOM | Fan de feux d'artifice", 9_400_000, 3),
            new Star("allay", "Allay Music", "Je ramasse tout ce qui brille ✨ | Musique & blocs musicaux", 5_500_000, 120),
            new Star("enderman", "Enderman Mode", "Mannequin | Ne me regarde pas dans les yeux", 6_100_000, 66),
            new Star("villageois", "Villageois Pro", "Hmm. | Commerce équitable | 1 émeraude = 1 conseil", 4_800_000, 900),
            new Star("golem", "Golem Fitness", "Coach sportif Je protège le village depuis 2012", 3_200_000, 51),
            new Star("piglin", "Piglin Bling", "Tout ce qui est en or m'appartient", 2_700_000, 14),
            new Star("warden", "Warden ASMR", "Chuuut. Vidéos ASMR depuis les profondeurs", 1_900_000, 1));

    public static final List<Ad> ADS = List.of(
            new Ad("Pioches & Co", "ad_pickaxe", "La pioche en diamant qui ne s'use (presque) jamais. -20 % cette semaine !", "Acheter", "https://minecraft.wiki/w/Pickaxe"),
            new Ad("Potions Express", "ad_potion", "Livraison de potions en 5 minutes chrono, même dans le Nether.", "Commander", "https://minecraft.wiki/w/Potion"),
            new Ad("MineAir", "ad_elytra", "Voyage en élytres : le monde entier à portée d'ailes. Fusées offertes !", "Réserver", "https://minecraft.wiki/w/Elytra"),
            new Ad("Boulangerie du Village", "ad_bread", "Pain chaud tous les matins. 3 blés = 1 pain, comme toujours.", "Découvrir", "https://minecraft.wiki/w/Bread"));

    private static final String[][] POSTS = {
            // étoile, image, légende, heures écoulées, j'aime
            {"steve", "steve_selfie", "Nouvelle coupe, nouveau moi #selfie", "2", "1840000"},
            {"steve", "diamonds", "DIAMANTS !!! Après 3 heures de minage en couche -59", "26", "2310000"},
            {"steve", "house", "Ma petite maison est enfin finie. Rendez-vous pour la pendaison de crémaillère !", "70", "1520000"},
            {"alex", "alex_selfie", "Golden hour", "1", "1210000"},
            {"alex", "sunset", "Le plus beau coucher de soleil du monde ? Je pense que oui.", "20", "980000"},
            {"alex", "snow", "Toundra enneigée, -10°, aucun regret ❄", "50", "760000"},
            {"alex", "boat", "Traversée de l'océan en barque. Jour 3. Je ne vois plus la terre.", "96", "640000"},
            {"herobrine", "mystery", "Je vous vois.", "4", "3400000"},
            {"herobrine", "night", "Cette nuit, regardez bien derrière vous.", "40", "2900000"},
            {"creeper", "creeper", "Photo de profil sans exploser : réussi ✅", "6", "870000"},
            {"creeper", "flowers", "Je viens en paix. Promis. Approchez.", "60", "520000"},
            {"allay", "music", "Nouveau son dispo ! Je l'ai composé avec 12 blocs musicaux", "3", "450000"},
            {"enderman", "fashion", "Nouvelle collection automne. Noir, évidemment.", "9", "610000"},
            {"enderman", "end", "Retour à la maison. Ça fait du bien.", "80", "540000"},
            {"villageois", "village", "Hmm. Hmmm ! (Super journée au marché)", "12", "390000"},
            {"golem", "gym", "Jour de jambes. Aucune excuse.", "5", "280000"},
            {"piglin", "gold", "Mon trésor. Ne touchez à rien.", "15", "300000"},
            {"piglin", "nether", "Vue imprenable depuis ma terrasse. Lave incluse.", "72", "240000"},
            {"warden", "deepdark", "Chuuuut… écoutez le silence.", "30", "190000"},
            {"steve", "cake", "Joyeux anniversaire à moi ! Merci pour vos messages", "120", "2650000"},
    };

    private static final String[][] COMMENTS = {
            {"Alex Aventures", "Trop beau !!"}, {"Creeper Gang", "Sss… j'arrive"}, {"Villageois Pro", "Hmm."},
            {"Golem Fitness", "Respect"}, {"Piglin Bling", "C'est en or ?"}, {"Herobrine", "..."},
            {"Allay Music", "J'adore ✨"}, {"Steve Officiel", "Légendaire"}, {"Enderman Mode", "Stylé"},
            {"Warden ASMR", "chut"}, {"Zombie_92", "premier"}, {"Squelette_Archer", "Pas mal du tout"},
    };

    private static final long START = System.currentTimeMillis();
    private static List<CompoundTag> posts;

    private GramStars() {}

    public static ResourceLocation tex(String name) {
        return new ResourceLocation(MinePhone.MODID, "textures/gram/" + name + ".png");
    }

    /** Taille réelle (largeur, hauteur) des images, qui change avec le niveau de La Papeterie - Qualité. */
    private static final Map<ResourceLocation, int[]> SIZES = new HashMap<>();
    private static long sizesAt;

    private static int[] size(ResourceLocation tex) {
        long now = System.currentTimeMillis();
        if (now - sizesAt > 2000) { SIZES.clear(); sizesAt = now; } // relu après un changement de qualité
        return SIZES.computeIfAbsent(tex, t -> {
            try (var in = net.minecraft.client.Minecraft.getInstance().getResourceManager().open(t)) {
                byte[] h = in.readNBytes(24);
                int w = (h[16] & 255) << 24 | (h[17] & 255) << 16 | (h[18] & 255) << 8 | (h[19] & 255);
                int hh = (h[20] & 255) << 24 | (h[21] & 255) << 16 | (h[22] & 255) << 8 | (h[23] & 255);
                if (w > 0 && hh > 0) return new int[]{w, hh};
            } catch (Exception ignored) {
            }
            return new int[]{80, 100};
        });
    }

    /** Dessine une photo dans la zone, recadrée au centre au format de la zone : jamais déformée. */
    public static void photo(net.minecraft.client.gui.GuiGraphics g, String name, int x, int y, int w, int h) {
        ResourceLocation tex = tex(name);
        int[] s = size(tex);
        float k = Math.max(w / (float) s[0], h / (float) s[1]);
        int sw = Math.max(1, Math.round(w / k)), sh = Math.max(1, Math.round(h / k));
        g.blit(tex, x, y, w, h, (s[0] - sw) / 2f, (s[1] - sh) / 2f, sw, sh, s[0], s[1]);
    }

    public static boolean isStar(String num) {
        return num != null && num.startsWith("star:");
    }

    public static Star star(String num) {
        String k = num.startsWith("star:") ? num.substring(5) : num;
        for (Star s : STARS) if (s.key().equals(k)) return s;
        return null;
    }

    /** Publications des stars, sous la même forme que les vraies (avec "img" au lieu d'une photo). */
    public static List<CompoundTag> posts() {
        if (posts == null) {
            posts = new ArrayList<>();
            long id = -1;
            for (String[] p : POSTS) {
                Star s = star(p[0]);
                CompoundTag t = new CompoundTag();
                t.putLong("id", id--);
                t.putString("f", s.num());
                t.putString("name", s.name());
                t.putString("img", p[1]);
                t.putString("cap", p[2]);
                t.putLong("ts", START - Long.parseLong(p[3]) * 3600_000L);
                t.putLong("fakeLikes", Long.parseLong(p[4]));
                t.putBoolean("star", true);
                ListTag com = new ListTag();
                Random r = new Random(id * 31);
                int n = 3 + r.nextInt(4);
                for (int i = 0; i < n; i++) {
                    String[] c = COMMENTS[r.nextInt(COMMENTS.length)];
                    if (c[0].equals(s.name())) continue;
                    CompoundTag ct = new CompoundTag();
                    ct.putString("f", "");
                    ct.putString("name", c[0]);
                    ct.putString("tx", c[1]);
                    ct.putLong("ts", t.getLong("ts") + (i + 1) * 600_000L);
                    com.add(ct);
                }
                t.put("com", com);
                t.putInt("fakeCom", 1200 + r.nextInt(40000));
                posts.add(t);
            }
            posts.sort((a, b) -> Long.compare(b.getLong("ts"), a.getLong("ts")));
        }
        // Commentaires ajoutés par le joueur (rangés dans les réglages)
        CompoundTag mine = ClientPhone.settings().getCompound("gcom");
        for (CompoundTag p : posts) {
            ListTag com = p.getList("com", Tag.TAG_COMPOUND);
            com.removeIf(t -> ((CompoundTag) t).getBoolean("mine"));
            for (Tag x : mine.getList(String.valueOf(p.getLong("id")), Tag.TAG_STRING)) {
                CompoundTag ct = new CompoundTag();
                ct.putString("f", ClientPhone.gramKey);
                ct.putString("name", ClientPhone.gramMe.isEmpty() ? net.minecraft.client.Minecraft.getInstance().getUser().getName() : ClientPhone.gramMe);
                ct.putString("tx", x.getAsString());
                ct.putLong("ts", System.currentTimeMillis());
                ct.putBoolean("mine", true);
                com.add(ct);
            }
        }
        return posts;
    }

    // ---------- Interactions locales ----------

    public static boolean following(String num) {
        return ClientPhone.settings().getCompound("gstar").getBoolean(num);
    }

    public static void toggleFollow(String num) {
        CompoundTag f = ClientPhone.settings().getCompound("gstar");
        if (f.getBoolean(num)) f.remove(num);
        else f.putBoolean(num, true);
        ClientPhone.settings().put("gstar", f);
        ClientPhone.saveSettings();
    }

    public static boolean liked(long id) {
        return ClientPhone.settings().getCompound("glike").getBoolean(String.valueOf(id));
    }

    public static void toggleLike(long id, boolean onlyAdd) {
        CompoundTag l = ClientPhone.settings().getCompound("glike");
        String k = String.valueOf(id);
        if (l.getBoolean(k)) {
            if (onlyAdd) return;
            l.remove(k);
        } else l.putBoolean(k, true);
        ClientPhone.settings().put("glike", l);
        ClientPhone.saveSettings();
    }

    public static void comment(long id, String tx) {
        CompoundTag c = ClientPhone.settings().getCompound("gcom");
        ListTag l = c.getList(String.valueOf(id), Tag.TAG_STRING);
        l.add(StringTag.valueOf(tx));
        c.put(String.valueOf(id), l);
        ClientPhone.settings().put("gcom", c);
        ClientPhone.saveSettings();
    }

    public static String count(long n) {
        if (n >= 1_000_000) return String.format(Locale.FRENCH, "%.1f M", n / 1_000_000.0).replace(",0", "");
        if (n >= 10_000) return String.format(Locale.FRENCH, "%.1f k", n / 1000.0).replace(",0", "");
        return String.valueOf(n);
    }
}
