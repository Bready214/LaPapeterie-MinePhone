package com.minephone.video;

import org.jcodec.api.FrameGrab;
import org.jcodec.api.PictureWithMetadata;
import org.jcodec.common.DemuxerTrack;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.Packet;
import org.jcodec.common.model.Picture;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;

/** Lit une vidéo MP4 (H.264) image par image, et son piste audio PCM. */
public final class Mp4Reader implements AutoCloseable {
    private final SeekableByteChannel ch;
    private final FrameGrab grab;

    public Mp4Reader(File f) throws Exception {
        ch = NIOUtils.readableChannel(f);
        grab = FrameGrab.createFrameGrab(ch);
    }

    /** Durée totale en secondes (0 si inconnue). */
    public double duration() {
        try {
            return grab.getVideoTrack().getMeta().getTotalDuration();
        } catch (Exception e) {
            return 0;
        }
    }

    /** Image suivante convertie en 0xAARRGGBB dans {@code dst} (redimensionné si besoin), ou -1 à la fin. Renvoie l'instant (s). */
    public double next(Frame dst) throws Exception {
        PictureWithMetadata pm = grab.getNativeFrameWithMetadata();
        if (pm == null || pm.getPicture() == null) return -1;
        toArgb(pm.getPicture(), dst);
        return pm.getTimestamp();
    }

    public static final class Frame {
        public int w, h;
        public int[] argb = new int[0];
    }

    static void toArgb(Picture p, Frame f) {
        int w = p.getCroppedWidth(), h = p.getCroppedHeight();
        if (f.argb.length != w * h) f.argb = new int[w * h];
        f.w = w;
        f.h = h;
        byte[] Y = p.getPlaneData(0), U = p.getPlaneData(1), V = p.getPlaneData(2);
        int yw = p.getPlaneWidth(0), cw = p.getPlaneWidth(1);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int yy = Y[y * yw + x] + 128, u = U[(y >> 1) * cw + (x >> 1)], v = V[(y >> 1) * cw + (x >> 1)];
                int r = yy + ((359 * v) >> 8), g = yy - ((88 * u + 183 * v) >> 8), b = yy + ((454 * u) >> 8);
                r = r < 0 ? 0 : Math.min(255, r);
                g = g < 0 ? 0 : Math.min(255, g);
                b = b < 0 ? 0 : Math.min(255, b);
                f.argb[y * w + x] = 0xFF000000 | r << 16 | g << 8 | b;
            }
    }

    @Override
    public void close() {
        try {
            ch.close();
        } catch (Exception ignored) {}
    }

    /** Son entier de la vidéo (16 bits, 48 kHz mono), vide s'il n'y en a pas. */
    public static short[] audio(File f) {
        try (SeekableByteChannel c = NIOUtils.readableChannel(f)) {
            MP4Demuxer d = MP4Demuxer.createMP4Demuxer(c);
            if (d.getAudioTracks().isEmpty()) return new short[0];
            DemuxerTrack t = d.getAudioTracks().get(0);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            Packet pk;
            while ((pk = t.nextFrame()) != null) {
                ByteBuffer b = pk.getData();
                byte[] a = new byte[b.remaining()];
                b.get(a);
                bo.write(a);
            }
            byte[] all = bo.toByteArray();
            short[] s = new short[all.length / 2];
            for (int i = 0; i < s.length; i++) s[i] = (short) ((all[2 * i] & 0xFF) | all[2 * i + 1] << 8);
            return s;
        } catch (Exception e) {
            return new short[0];
        }
    }

    /** Durée en secondes d'un fichier (0 si illisible). */
    public static double durationOf(File f) {
        try (Mp4Reader r = new Mp4Reader(f)) {
            return r.duration();
        } catch (Exception e) {
            return 0;
        }
    }
}
