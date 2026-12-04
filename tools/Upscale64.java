import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * La Papeterie - passe les textures en 64x64 (qualité par défaut).
 * Usage : java Upscale64.java <racine du dépôt>
 * - textures de src/main/resources/assets/<ns>/textures dont la largeur divise 64 (<64) ;
 * - agrandissement Scale2x (EPX) répété : bords lissés, palette conservée ;
 * - l'original est gardé dans src/main/resources/lapapeterie_quality/very_low (16x16 ou moins) ou low (32x32) : niveaux de La Papeterie - Qualité.
 */
public class Upscale64 {
    public static void main(String[] a) throws Exception {
        Path res = Paths.get(a[0], "src/main/resources");
        Path assets = res.resolve("assets");
        Path quality = res.resolve("lapapeterie_quality");
        List<Path> pngs;
        try (Stream<Path> s = Files.walk(assets)) {
            pngs = s.filter(p -> p.toString().endsWith(".png") && p.toString().replace('\\', '/').contains("/textures/")).collect(Collectors.toList());
        }
        int done = 0, skipped = 0;
        for (Path p : pngs) {
            BufferedImage img = ImageIO.read(p.toFile());
            if (img == null) { skipped++; continue; }
            int w = img.getWidth();
            if (w >= 64 || 64 % w != 0) { skipped++; continue; }
            Path backup = quality.resolve(w < 32 ? "very_low" : "low").resolve(res.relativize(p));
            if (!Files.exists(backup)) { Files.createDirectories(backup.getParent()); Files.copy(p, backup); }
            BufferedImage out = toArgb(img);
            for (int f = 64 / w; f > 1; f /= 2) out = scale2x(out);
            ImageIO.write(out, "png", p.toFile());
            done++;
        }
        System.out.println("64x64 : " + done + " textures, ignorées : " + skipped);
    }

    static BufferedImage toArgb(BufferedImage i) {
        BufferedImage o = new BufferedImage(i.getWidth(), i.getHeight(), BufferedImage.TYPE_INT_ARGB);
        o.getGraphics().drawImage(i, 0, 0, null);
        return o;
    }

    static BufferedImage scale2x(BufferedImage s) {
        int w = s.getWidth(), h = s.getHeight();
        BufferedImage o = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = s.getRGB(x, y);
            int A = s.getRGB(x, Math.max(y - 1, 0)), B = s.getRGB(Math.min(x + 1, w - 1), y);
            int C = s.getRGB(Math.max(x - 1, 0), y), D = s.getRGB(x, Math.min(y + 1, h - 1));
            int e0 = p, e1 = p, e2 = p, e3 = p;
            if (A != D && C != B) {
                if (C == A) e0 = A;
                if (A == B) e1 = B;
                if (D == C) e2 = C;
                if (B == D) e3 = D;
            }
            o.setRGB(2 * x, 2 * y, e0); o.setRGB(2 * x + 1, 2 * y, e1);
            o.setRGB(2 * x, 2 * y + 1, e2); o.setRGB(2 * x + 1, 2 * y + 1, e3);
        }
        return o;
    }
}
