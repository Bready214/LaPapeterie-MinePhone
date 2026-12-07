package com.minephone.video;

import org.jcodec.codecs.h264.H264Encoder;
import org.jcodec.common.AudioFormat;
import org.jcodec.common.Codec;
import org.jcodec.common.MuxerTrack;
import org.jcodec.common.VideoCodecMeta;
import org.jcodec.common.io.NIOUtils;
import org.jcodec.common.io.SeekableByteChannel;
import org.jcodec.common.model.ColorSpace;
import org.jcodec.common.model.Packet;
import org.jcodec.common.model.Picture;
import org.jcodec.common.model.Size;
import org.jcodec.containers.mp4.muxer.MP4Muxer;
import org.jcodec.containers.mp4.muxer.PCMMP4MuxerTrack;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Écrit une vraie vidéo MP4 : image H.264 + son PCM 48 kHz mono. Java pur (JCodec). */
public final class Mp4Writer implements AutoCloseable {
    public static final int RATE = 48000;
    public final int w, h, fps;
    private final SeekableByteChannel ch;
    private final MP4Muxer muxer;
    private final H264Encoder enc;
    private final MuxerTrack video;
    private final PCMMP4MuxerTrack audio;
    private final Picture pic;
    private final ByteBuffer out;
    private int frameNo;

    public Mp4Writer(File f, int w, int h, int fps) throws IOException {
        this.w = w;
        this.h = h;
        this.fps = fps;
        ch = NIOUtils.writableChannel(f);
        muxer = MP4Muxer.createMP4MuxerToChannel(ch);
        enc = H264Encoder.createH264Encoder();
        enc.setKeyInterval(fps * 2);
        video = muxer.addVideoTrack(Codec.H264, VideoCodecMeta.createSimpleVideoCodecMeta(new Size(w, h), ColorSpace.YUV420J));
        audio = muxer.addPCMAudioTrack(AudioFormat.MONO_S16_LE(RATE));
        pic = Picture.create(w, h, ColorSpace.YUV420J);
        out = ByteBuffer.allocate(w * h * 3);
    }

    public int frames() {
        return frameNo;
    }

    /** Image au format 0xAARRGGBB, déjà à la taille w × h. */
    public void addFrame(int[] argb) throws IOException {
        byte[] Y = pic.getPlaneData(0), U = pic.getPlaneData(1), V = pic.getPlaneData(2);
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int c = argb[row + x], r = c >> 16 & 0xFF, g = c >> 8 & 0xFF, b = c & 0xFF;
                Y[row + x] = (byte) (((77 * r + 150 * g + 29 * b) >> 8) - 128);
            }
        }
        int cw = w / 2;
        for (int y = 0; y < h / 2; y++)
            for (int x = 0; x < cw; x++) {
                int i = 2 * y * w + 2 * x;
                int r = 0, g = 0, b = 0;
                for (int k : new int[]{i, i + 1, i + w, i + w + 1}) {
                    int c = argb[k];
                    r += c >> 16 & 0xFF;
                    g += c >> 8 & 0xFF;
                    b += c & 0xFF;
                }
                r >>= 2;
                g >>= 2;
                b >>= 2;
                U[y * cw + x] = (byte) Math.max(-128, Math.min(127, (-43 * r - 85 * g + 128 * b) >> 8));
                V[y * cw + x] = (byte) Math.max(-128, Math.min(127, (128 * r - 107 * g - 21 * b) >> 8));
            }
        out.clear();
        var ef = enc.encodeFrame(pic, out);
        ByteBuffer data = NIOUtils.clone(ef.getData());
        video.addFrame(Packet.createPacket(data, frameNo, fps, 1, frameNo, ef.isKeyFrame() ? Packet.FrameType.KEY : Packet.FrameType.INTER, null));
        frameNo++;
    }

    /** Termine le fichier avec le son (échantillons 16 bits). */
    public void finish(short[] pcm) throws IOException {
        if (pcm != null && pcm.length > 0) {
            ByteBuffer b = ByteBuffer.allocate(pcm.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (short s : pcm) b.putShort(s);
            b.flip();
            audio.addSamples(b);
        }
        muxer.finish();
        ch.close();
    }

    @Override
    public void close() throws IOException {
        ch.close();
    }
}
