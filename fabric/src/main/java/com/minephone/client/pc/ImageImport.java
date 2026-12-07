package com.minephone.client.pc;

import com.minephone.client.ClientWifi;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;

/** Importe une image du vrai PC du joueur (sélecteur de fichiers Windows) dans les Photos de l'ordinateur du jeu. */
public final class ImageImport {
    private ImageImport() {}

    public static volatile String status = "";

    public static void pick(ComputerScreen os, boolean wall) {
        long pc = os.pos.asLong();
        status = "Choix du fichier…";
        Thread th = new Thread(() -> {
            try {
                String path;
                try (var stack = org.lwjgl.system.MemoryStack.stackPush()) {
                    var filters = stack.mallocPointer(4);
                    filters.put(stack.UTF8("*.png")).put(stack.UTF8("*.jpg")).put(stack.UTF8("*.jpeg")).put(stack.UTF8("*.bmp")).flip();
                    path = org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog("Importer une image", null, filters, "Images", false);
                }
                if (path == null) {
                    status = "";
                    return;
                }
                BufferedImage src = ImageIO.read(new File(path));
                if (src == null) {
                    status = "Format d'image non reconnu";
                    return;
                }
                byte[] jpg = encode(src);
                if (jpg == null) {
                    status = "Image trop lourde";
                    return;
                }
                Minecraft.getInstance().execute(() -> {
                    CompoundTag t = new CompoundTag();
                    t.putLong("pc", pc);
                    t.putByteArray("img", jpg);
                    t.putBoolean("wall", wall);
                    ClientWifi.send("pc_photo_import", t);
                    status = "Image importée";
                });
            } catch (Throwable e) {
                status = "Import impossible";
            }
        }, "MinePhone-Import");
        th.setDaemon(true);
        th.start();
    }

    /** Réduit l'image (côté max 960 puis moins si besoin) et l'encode en JPEG de moins de 60 Ko. */
    private static byte[] encode(BufferedImage src) throws Exception {
        for (int max : new int[]{960, 800, 640, 480, 360}) {
            float s = Math.min(1f, max / (float) Math.max(src.getWidth(), src.getHeight()));
            int w = Math.max(1, Math.round(src.getWidth() * s)), h = Math.max(1, Math.round(src.getHeight() * s));
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(src, 0, 0, w, h, null);
            g.dispose();
            for (float q : new float[]{0.88f, 0.75f, 0.6f}) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageWriter wr = ImageIO.getImageWritersByFormatName("jpg").next();
                ImageWriteParam p = wr.getDefaultWriteParam();
                p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                p.setCompressionQuality(q);
                try (var ios = ImageIO.createImageOutputStream(out)) {
                    wr.setOutput(ios);
                    wr.write(null, new IIOImage(img, null, null), p);
                }
                wr.dispose();
                if (out.size() < 60000) return out.toByteArray();
            }
        }
        return null;
    }

    /** Réponse du serveur : la photo importée devient le fond d'écran. */
    public static void wallReceived(long pid) {
        if (Minecraft.getInstance().screen instanceof ComputerScreen cs) {
            cs.set.putLong("wallPhoto", pid);
            cs.save();
        }
    }
}
