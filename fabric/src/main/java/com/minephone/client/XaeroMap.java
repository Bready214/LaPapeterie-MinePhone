package com.minephone.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

import java.lang.reflect.Method;

/**
 * Affiche la carte de Xaero's World Map comme le fait sa minimap : on dessine directement les textures
 * déjà calculées par Xaero (une texture de 64×64 blocs par MapTileChunk, 8×8 par région de 512 blocs).
 * Aucun recalcul de notre côté ; les régions explorées mais pas en mémoire sont demandées au chargeur de Xaero.
 * Ne dépend que de Xaero's World Map (pas de la minimap). Sans lui, draw() renvoie false.
 */
public final class XaeroMap {
    private XaeroMap() {}

    private static boolean tried, ok;
    private static Method mSession, mProcessor, mCave, mPaused, mExists, mRegion, mSaveLoad, mRequest, mNext, mSetNext,
            mLoadState, mReqd, mChunk, mLeaf, mGl, mWorld, mDim, mLayers, mBump;

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        try {
            Class<?> ws = Class.forName("xaero.map.WorldMapSession");
            mSession = ws.getMethod("getCurrentSession");
            mProcessor = ws.getMethod("getMapProcessor");
            Class<?> mp = Class.forName("xaero.map.MapProcessor");
            mCave = mp.getMethod("getCurrentCaveLayer");
            mPaused = mp.getMethod("isRenderingPaused");
            mExists = mp.getMethod("regionExists", int.class, int.class, int.class);
            mRegion = mp.getMethod("getMapRegion", int.class, int.class, int.class, boolean.class);
            mSaveLoad = mp.getMethod("getMapSaveLoad");
            mWorld = mp.getMethod("getMapWorld");
            Class<?> reg = Class.forName("xaero.map.region.MapRegion");
            Class<?> lev = Class.forName("xaero.map.region.LeveledRegion");
            Class<?> sl = Class.forName("xaero.map.file.MapSaveLoad");
            mRequest = sl.getMethod("requestLoad", reg, String.class, boolean.class);
            mNext = sl.getMethod("getNextToLoadByViewing");
            mSetNext = sl.getMethod("setNextToLoadByViewing", lev);
            mLoadState = reg.getMethod("getLoadState");
            mReqd = lev.getMethod("reloadHasBeenRequested");
            mChunk = reg.getMethod("getChunk", int.class, int.class);
            mLeaf = Class.forName("xaero.map.region.MapTileChunk").getMethod("getLeafTexture");
            mGl = Class.forName("xaero.map.region.texture.RegionTexture").getMethod("getGlColorTexture");
            mDim = Class.forName("xaero.map.world.MapWorld").getMethod("getCurrentDimension");
            mLayers = Class.forName("xaero.map.world.MapDimension").getMethod("getLayeredMapRegions");
            mBump = Class.forName("xaero.map.region.LayeredRegionManager").getMethod("bumpLoadedRegion", reg);
            ok = true;
        } catch (Throwable e) {
            ok = false;
        }
        return ok;
    }

    private static boolean shTried;
    private static Method mEnsure, mBright, mLight;
    private static java.lang.reflect.Field fShader;

    /** Le shader « minimap_world_map » de Xaero, tel que l'utilise sa minimap. */
    private static net.minecraft.client.renderer.ShaderInstance shader() {
        try {
            if (!shTried) {
                shTried = true;
                Class<?> ls = Class.forName("xaero.lib.client.graphics.shader.LibShaders");
                mEnsure = ls.getMethod("ensureShaders");
                fShader = ls.getField("MINIMAP_WORLD_MAP");
                Class<?> wm = Class.forName("xaero.lib.client.graphics.shader.WorldMapShader");
                mBright = wm.getMethod("setBrightness", float.class);
                mLight = wm.getMethod("setWithLight", boolean.class);
            }
            if (fShader == null) return null;
            mEnsure.invoke(null);
            Object s = fShader.get(null);
            if (s == null) return null;
            mBright.invoke(s, 1f);
            mLight.invoke(s, false);
            return (net.minecraft.client.renderer.ShaderInstance) s;
        } catch (Throwable e) {
            fShader = null;
            return null;
        }
    }

    public static boolean available() {
        return init() && processor() != null;
    }

    private static Object processor() {
        try {
            Object s = mSession.invoke(null);
            return s == null ? null : mProcessor.invoke(s);
        } catch (Throwable e) {
            return null;
        }
    }

    /**
     * Dessine la carte dans (x, y, w, h), centrée sur le point (cx, cz) du monde, à ppb pixels par bloc.
     * Le découpage (scissor) est à la charge de l'appelant. Renvoie false si Xaero n'est pas disponible.
     */
    public static boolean draw(GuiGraphics g, int x, int y, int w, int h, float ppb, double cx, double cz) {
        if (!init()) return false;
        Object proc = processor();
        if (proc == null) return false;
        try {
            if ((boolean) mPaused.invoke(proc)) return true;
            int cave = (int) mCave.invoke(proc);
            Object layers = null;
            try {
                layers = mLayers.invoke(mDim.invoke(mWorld.invoke(proc)));
            } catch (Throwable ignored) {}
            Object saveLoad = mSaveLoad.invoke(proc);
            boolean requested = false;
            double bx0 = cx - w / 2.0 / ppb, bz0 = cz - h / 2.0 / ppb, bx1 = cx + w / 2.0 / ppb, bz1 = cz + h / 2.0 / ppb;
            int c0x = (int) Math.floor(bx0 / 64), c1x = (int) Math.floor(bx1 / 64), c0z = (int) Math.floor(bz0 / 64), c1z = (int) Math.floor(bz1 / 64);
            g.flush();
            // Shader de carte de Xaero (xaerolib) : l'alpha des textures code la lumière, pas la transparence
            net.minecraft.client.renderer.ShaderInstance sh = shader();
            if (sh != null) RenderSystem.setShader(() -> sh);
            else RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            Matrix4f m = g.pose().last().pose();
            float size = 64 * ppb;
            int lastRx = Integer.MIN_VALUE, lastRz = 0;
            Object region = null;
            for (int chx = c0x; chx <= c1x; chx++) {
                for (int chz = c0z; chz <= c1z; chz++) {
                    int rx = chx >> 3, rz = chz >> 3;
                    if (rx != lastRx || rz != lastRz) {
                        lastRx = rx;
                        lastRz = rz;
                        region = mRegion.invoke(proc, cave, rx, rz, (boolean) mExists.invoke(proc, cave, rx, rz));
                        if (region != null) {
                            synchronized (region) {
                                byte st = (byte) mLoadState.invoke(region);
                                // Région explorée mais pas en mémoire : on la fait charger par Xaero (une par image)
                                if (st == 0 && !requested && !(boolean) mReqd.invoke(region)) {
                                    mRequest.invoke(saveLoad, region, "minephone_gps", false);
                                    if (mNext.invoke(saveLoad) == null) mSetNext.invoke(saveLoad, region);
                                    requested = true;
                                }
                            }
                            if (layers != null) try {
                                mBump.invoke(layers, region);
                            } catch (Throwable ignored) {}
                        }
                    }
                    if (region == null) continue;
                    Object chunk = mChunk.invoke(region, chx & 7, chz & 7);
                    if (chunk == null) continue;
                    Object leaf = mLeaf.invoke(chunk);
                    if (leaf == null) continue;
                    int tex = (int) mGl.invoke(leaf);
                    if (tex == -1 || tex == 0) continue;
                    float sx = (float) (x + w / 2.0 + (chx * 64 - cx) * ppb), sy = (float) (y + h / 2.0 + (chz * 64 - cz) * ppb);
                    RenderSystem.setShaderTexture(0, tex);
                    BufferBuilder bb = Tesselator.getInstance().getBuilder();
                    bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                    bb.vertex(m, sx, sy, 0).uv(0, 0).endVertex();
                    bb.vertex(m, sx, sy + size, 0).uv(0, 1).endVertex();
                    bb.vertex(m, sx + size, sy + size, 0).uv(1, 1).endVertex();
                    bb.vertex(m, sx + size, sy, 0).uv(1, 0).endVertex();
                    BufferUploader.drawWithShader(bb.end());
                }
            }
            RenderSystem.enableBlend();
            return true;
        } catch (Throwable e) {
            RenderSystem.enableBlend();
            return false;
        }
    }
}
