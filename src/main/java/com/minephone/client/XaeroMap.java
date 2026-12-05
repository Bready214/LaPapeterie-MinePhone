package com.minephone.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Method;

/**
 * Lecture facultative de la carte de Xaero's World Map (par réflexion) : tout ce que le joueur a exploré,
 * même loin des tronçons chargés. Sans Xaero, ou pour une zone qu'il n'a pas en mémoire, renvoie 0.
 * Région 512 blocs → 8×8 MapTileChunk de 64 → 4×4 MapTile de 16 → 16×16 MapBlock.
 */
public final class XaeroMap {
    private XaeroMap() {}

    private static boolean tried, ok;
    private static Method mSession, mProcessor, mLeaf, mCave, mRegLoaded, mChunk, mTile, mTileLoaded, mBlock, mState, mHeight;
    private static Object processor;
    private static long procT;
    private static int cave;
    // cache du dernier tronçon lu
    private static int tcx = Integer.MIN_VALUE, tcz;
    private static Object tile;
    private static final BlockPos.MutableBlockPos MP = new BlockPos.MutableBlockPos();

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        try {
            Class<?> ws = Class.forName("xaero.map.WorldMapSession");
            mSession = ws.getMethod("getCurrentSession");
            mProcessor = ws.getMethod("getMapProcessor");
            Class<?> mp = Class.forName("xaero.map.MapProcessor");
            mLeaf = mp.getMethod("getLeafMapRegion", int.class, int.class, int.class, boolean.class);
            mCave = mp.getMethod("getCurrentCaveLayer");
            Class<?> reg = Class.forName("xaero.map.region.MapRegion");
            mRegLoaded = reg.getMethod("isLoaded");
            mChunk = reg.getMethod("getChunk", int.class, int.class);
            Class<?> ch = Class.forName("xaero.map.region.MapTileChunk");
            mTile = ch.getMethod("getTile", int.class, int.class);
            Class<?> t = Class.forName("xaero.map.region.MapTile");
            mTileLoaded = t.getMethod("isLoaded");
            mBlock = t.getMethod("getBlock", int.class, int.class);
            Class<?> px = Class.forName("xaero.map.region.MapPixel");
            mState = px.getMethod("getState");
            Class<?> b = Class.forName("xaero.map.region.MapBlock");
            mHeight = b.getMethod("getHeight");
            ok = true;
        } catch (Throwable e) {
            ok = false;
        }
        return ok;
    }

    public static boolean available() {
        return init();
    }

    /** À appeler une fois par image avant une série de color(). */
    public static boolean begin() {
        if (!init()) return false;
        long now = System.currentTimeMillis();
        if (now - procT > 1000 || processor == null) {
            procT = now;
            try {
                Object s = mSession.invoke(null);
                processor = s == null ? null : mProcessor.invoke(s);
                cave = processor == null ? 0 : (int) mCave.invoke(processor);
            } catch (Throwable e) {
                processor = null;
            }
            tcx = Integer.MIN_VALUE;
            tile = null;
        }
        return processor != null;
    }

    private static Object tile(int cx, int cz) {
        if (cx == tcx && cz == tcz) return tile;
        tcx = cx;
        tcz = cz;
        tile = null;
        try {
            Object r = mLeaf.invoke(processor, cave, cx >> 5, cz >> 5, false);
            if (r == null || !(boolean) mRegLoaded.invoke(r)) return null;
            Object c = mChunk.invoke(r, (cx >> 2) & 7, (cz >> 2) & 7);
            if (c == null) return null;
            Object t = mTile.invoke(c, cx & 3, cz & 3);
            if (t == null || !(boolean) mTileLoaded.invoke(t)) return null;
            tile = t;
        } catch (Throwable ignored) {}
        return tile;
    }

    /** Hauteur connue de Xaero, ou Integer.MIN_VALUE. */
    public static int height(int x, int z) {
        Object t = tile(x >> 4, z >> 4);
        if (t == null) return Integer.MIN_VALUE;
        try {
            Object b = mBlock.invoke(t, x & 15, z & 15);
            return b == null ? Integer.MIN_VALUE : (int) mHeight.invoke(b);
        } catch (Throwable e) {
            return Integer.MIN_VALUE;
        }
    }

    /** Couleur ARGB (ombrée) du bloc vu du dessus, ou 0 si Xaero ne connaît pas l'endroit. */
    public static int color(int x, int z) {
        var lv = Minecraft.getInstance().level;
        if (lv == null) return 0;
        Object t = tile(x >> 4, z >> 4);
        if (t == null) return 0;
        try {
            Object b = mBlock.invoke(t, x & 15, z & 15);
            if (b == null) return 0;
            BlockState st = (BlockState) mState.invoke(b);
            if (st == null) return 0;
            int y = (int) mHeight.invoke(b);
            MP.set(x, y, z);
            int col = st.getMapColor(lv, MP).col;
            if (col == 0) return 0;
            int hn = height(x, z - 1);
            float shade = hn == Integer.MIN_VALUE || !st.getFluidState().isEmpty() ? 1f : y > hn ? 1.12f : y < hn ? 0.82f : 1f;
            int r = Math.min(255, (int) (((col >> 16) & 255) * shade)), g = Math.min(255, (int) (((col >> 8) & 255) * shade)),
                    bb = Math.min(255, (int) ((col & 255) * shade));
            return 0xFF000000 | r << 16 | g << 8 | bb;
        } catch (Throwable e) {
            return 0;
        }
    }
}
