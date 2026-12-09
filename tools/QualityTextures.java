import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;

/**
 * La Papeterie - MinePhone : textures par niveau de La Papeterie - Qualité.
 * Les dessins de référence sont ceux du niveau Réaliste (512 px de large, dessinés de zéro) ;
 * les autres niveaux en sont tirés par moyenne de zone (aucun agrandissement, aucun flou) :
 * realistic/ultra 512, very_high 256, high 128, assets (moyenne) 64, low 32. Plus de 16x16 (very_low retiré).
 * Les outils (adresse, voirie), qui n'existaient qu'en 16x16, sont dessinés ici en 512.
 * Usage : java tools/QualityTextures.java <racine du dépôt>
 */
public class QualityTextures {
    static final String[] DIRS = {"item", "block", "gram"};
    static final String TEX = "assets/minephone/textures/";

    public static void main(String[] a) throws Exception {
        for (String root : new String[]{"src/main/resources", "fabric/src/main/resources"}) {
            Path res = Paths.get(a[0], root);
            if (!Files.isDirectory(res)) continue;
            Path q = res.resolve("lapapeterie_quality");
            // Les icônes plates de l'inventaire sont plafonnées à 128 (Réaliste = Très haute = Haute) : on n'y touche plus.
            // Les dessins 512 des outils (tool()) restent ici pour référence.
            int n = 0;
            for (String d : DIRS) {
                Path real = q.resolve("realistic").resolve(TEX + d);
                Path base = res.resolve(TEX + d);
                try (var s = Files.list(real)) {
                    for (Path p : s.sorted().toList()) {
                        String f = p.getFileName().toString();
                        BufferedImage im = ImageIO.read(p.toFile());
                        if (im.getWidth() < 512) continue; // icône plate déjà plafonnée
                        String rel = TEX + d + "/" + f;
                        if (d.equals("gram") && !f.startsWith("av_")) {
                            // photos MineGram : niveaux carrés tirés du Réaliste ; la base garde son format 80x100
                            write(sharpen(down(im, 2), 0.20), q.resolve("very_high").resolve(rel));
                            write(sharpen(down(im, 4), 0.30), q.resolve("high").resolve(rel));
                            write(sharpen(down(im, 16), 0.45), q.resolve("low").resolve(rel));
                            n++;
                            continue;
                        }
                        write(sharpen(down(im, 2), 0.20), q.resolve("very_high").resolve(rel));
                        write(sharpen(down(im, 4), 0.30), q.resolve("high").resolve(rel));
                        write(sharpen(down(im, 8), 0.40), base.resolve(f));
                        write(sharpen(down(im, 16), 0.45), q.resolve("low").resolve(rel));
                        Files.deleteIfExists(q.resolve("very_low").resolve(rel));
                        n++;
                    }
                }
            }
            // fonds d'écran (gui/wall) : l'actuel reste au sommet (pas de 2x sans vrai détail), Basse en demi-taille
            try (var s = Files.list(res.resolve(TEX + "gui/wall"))) {
                for (Path p : s.sorted().toList()) {
                    BufferedImage im = ImageIO.read(p.toFile());
                    write(down(im, 2), q.resolve("low").resolve(TEX + "gui/wall/" + p.getFileName()));
                    n++;
                }
            }
            for (String d : DIRS) deleteEmpty(q.resolve("very_low").resolve(TEX + d));
            System.out.println(root + " : " + n + " textures");
        }
    }

    static void deleteEmpty(Path p) throws Exception {
        while (p != null && Files.isDirectory(p)) {
            try (var s = Files.list(p)) { if (s.findAny().isPresent()) return; }
            Files.delete(p); p = p.getParent();
            if (p.getFileName().toString().equals("lapapeterie_quality")) return;
        }
    }

    /** Réduction par moyenne de zone, pondérée par l'opacité (pas de halo sur les bords transparents). */
    static BufferedImage down(BufferedImage s, int k) {
        int w = s.getWidth() / k, h = s.getHeight() / k;
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            double r = 0, g = 0, b = 0, al = 0;
            for (int j = 0; j < k; j++) for (int i = 0; i < k; i++) {
                int c = s.getRGB(x * k + i, y * k + j); double aa = (c >>> 24) / 255.0;
                r += (c >> 16 & 255) * aa; g += (c >> 8 & 255) * aa; b += (c & 255) * aa; al += aa;
            }
            double A = al / (k * k);
            // bords nets : pixel à moitié couvert → opaque, sinon transparent (rendu « cutout » de Minecraft)
            int alpha = A < 0.35 ? 0 : A > 0.65 ? 255 : (int) Math.round(A * 255);
            if (al == 0) { o.setRGB(x, y, 0); continue; }
            o.setRGB(x, y, alpha << 24 | cl(r / al) << 16 | cl(g / al) << 8 | cl(b / al));
        }
        return o;
    }

    /** Accentuation légère (masque flou 3x3) : rend les détails lisibles à petite taille. */
    static BufferedImage sharpen(BufferedImage s, double k) {
        int w = s.getWidth(), h = s.getHeight();
        BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int c = s.getRGB(x, y);
            if ((c >>> 24) == 0) { o.setRGB(x, y, 0); continue; }
            double[] sum = new double[3]; int n = 0;
            for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) {
                int xx = x + i, yy = y + j;
                if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue;
                int d = s.getRGB(xx, yy); if ((d >>> 24) == 0) continue;
                sum[0] += d >> 16 & 255; sum[1] += d >> 8 & 255; sum[2] += d & 255; n++;
            }
            int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            o.setRGB(x, y, (c & 0xff000000) | cl(r + (r - sum[0] / n) * k) << 16 | cl(g + (g - sum[1] / n) * k) << 8 | cl(b + (b - sum[2] / n) * k));
        }
        return o;
    }

    static int cl(double v) { return (int) Math.max(0, Math.min(255, Math.round(v))); }

    static void write(BufferedImage im, Path p) throws Exception {
        Files.createDirectories(p.getParent()); ImageIO.write(im, "png", p.toFile());
    }

    // ---------- outils : manche en bois en diagonale + emblème, même style que la zone météo ----------
    static BufferedImage tool(boolean voirie) {
        BufferedImage im = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = im.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        // ombre portée du manche
        g.setColor(new Color(0, 0, 0, 50));
        g.setStroke(new BasicStroke(30f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(84, 452, 300, 236));
        // manche : bois veiné
        Shape handle = new BasicStroke(26f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(new Line2D.Double(78, 444, 296, 226));
        g.setPaint(new GradientPaint(70, 230, new Color(150, 98, 52), 100, 260, new Color(92, 56, 26), true));
        g.fill(handle);
        Shape old = g.getClip(); g.clip(handle);
        Random rnd = new Random(voirie ? 7 : 3);
        for (int i = 0; i < 26; i++) {
            double off = rnd.nextGaussian() * 7;
            g.setColor(new Color(60, 34, 14, 40 + rnd.nextInt(60)));
            g.setStroke(new BasicStroke(1.2f + rnd.nextFloat() * 1.5f));
            double t0 = rnd.nextDouble() * 0.6;
            double x0 = 78 + 218 * t0, y0 = 444 - 218 * t0;
            double len = 40 + rnd.nextDouble() * 120;
            g.draw(new Line2D.Double(x0 + off * 0.7, y0 + off * 0.7, x0 + len * 0.707 + off * 0.7, y0 - len * 0.707 + off * 0.7));
        }
        g.setColor(new Color(255, 230, 190, 70)); g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(74, 436, 290, 220));
        g.setClip(old);
        // bague métallique
        g.setStroke(new BasicStroke(34f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setPaint(new GradientPaint(270, 230, new Color(215, 218, 222), 300, 260, new Color(110, 114, 120)));
        g.draw(new Line2D.Double(268, 254, 292, 230));
        g.setColor(new Color(70, 72, 78)); g.setStroke(new BasicStroke(2));
        g.draw(new Line2D.Double(256, 248, 274, 266)); g.draw(new Line2D.Double(286, 218, 304, 236));
        if (voirie) cone(g); else plaque(g);
        g.dispose();
        return im;
    }

    /** Plaque de rue bleue à liseré vert, numéro blanc (adresse). */
    static void plaque(Graphics2D g) {
        AffineTransform t = g.getTransform();
        g.translate(352, 148);
        g.rotate(Math.toRadians(-8));
        RoundRectangle2D sh = new RoundRectangle2D.Double(-118, -84, 236, 168, 26, 26);
        g.setColor(new Color(0, 0, 0, 60)); g.translate(8, 10); g.fill(sh); g.translate(-8, -10);
        g.setPaint(new GradientPaint(0, -84, new Color(36, 78, 170), 0, 84, new Color(18, 46, 120)));
        g.fill(sh);
        g.setColor(new Color(236, 240, 246)); g.setStroke(new BasicStroke(9));
        g.draw(new RoundRectangle2D.Double(-100, -66, 200, 132, 16, 16));
        g.setColor(new Color(22, 120, 70)); g.setStroke(new BasicStroke(5));
        g.draw(new RoundRectangle2D.Double(-118 + 3, -84 + 3, 230, 162, 24, 24));
        g.setColor(new Color(245, 247, 250));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 104));
        FontMetrics fm = g.getFontMetrics(); String s = "12";
        g.drawString(s, -fm.stringWidth(s) / 2f, 36);
        // reflet émaillé
        g.setColor(new Color(255, 255, 255, 46));
        g.fill(new RoundRectangle2D.Double(-110, -78, 220, 56, 20, 20));
        // vis
        for (int sx : new int[]{-1, 1}) {
            g.setPaint(new RadialGradientPaint(sx * 86 - 2, -52, 10, new float[]{0, 1}, new Color[]{new Color(240, 240, 240), new Color(120, 124, 130)}));
            g.fill(new Ellipse2D.Double(sx * 86 - 7, -59, 14, 14));
        }
        g.setTransform(t);
    }

    /** Cône de chantier orange à bandes réfléchissantes (voirie). */
    static void cone(Graphics2D g) {
        AffineTransform t = g.getTransform();
        g.translate(356, 176);
        // socle
        g.setColor(new Color(0, 0, 0, 55)); g.fill(new Ellipse2D.Double(-96, 78, 200, 34));
        g.setPaint(new GradientPaint(-90, 0, new Color(60, 62, 66), 90, 0, new Color(28, 29, 32)));
        g.fill(new RoundRectangle2D.Double(-96, 62, 192, 34, 12, 12));
        // corps
        Path2D body = new Path2D.Double();
        body.moveTo(-14, -150); body.lineTo(14, -150); body.lineTo(70, 66); body.lineTo(-70, 66); body.closePath();
        g.setPaint(new GradientPaint(-70, 0, new Color(255, 128, 34), 70, 0, new Color(196, 70, 10)));
        g.fill(body);
        Shape old = g.getClip(); g.clip(body);
        g.setPaint(new GradientPaint(-70, 0, new Color(250, 252, 255), 70, 0, new Color(188, 196, 206)));
        g.fill(new Rectangle2D.Double(-80, -84, 160, 34));
        g.fill(new Rectangle2D.Double(-80, -8, 160, 34));
        g.setColor(new Color(255, 255, 255, 60));
        g.fill(new Rectangle2D.Double(-30, -160, 18, 230));
        g.setClip(old);
        g.setColor(new Color(120, 40, 4, 160)); g.setStroke(new BasicStroke(3));
        g.draw(body);
        g.setTransform(t);
    }
}
