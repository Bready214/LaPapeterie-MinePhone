package com.minephone.client;

import com.cinemamod.mcef.MCEFBrowser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Navigateurs qui continuent de tourner quand on quitte l'appli ou qu'on range le téléphone
 * (YouTube Music) : la musique ne se coupe pas. Fermés à la déconnexion ou avec ✕.
 */
public final class BackgroundMedia {
    public static final class Entry {
        public final MCEFBrowser browser;
        public final ResourceLocation tex;
        public final int resW, resH;
        public final String app;
        public boolean paused;

        Entry(MCEFBrowser browser, ResourceLocation tex, int resW, int resH, String app) {
            this.browser = browser;
            this.tex = tex;
            this.resW = resW;
            this.resH = resH;
            this.app = app;
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    private BackgroundMedia() {}

    public static Entry get(String key) {
        return ENTRIES.get(key);
    }

    public static void put(String key, MCEFBrowser b, ResourceLocation tex, int w, int h, String app) {
        ENTRIES.put(key, new Entry(b, tex, w, h, app));
    }

    public static boolean playing() {
        return !ENTRIES.isEmpty();
    }

    public static Map<String, Entry> all() {
        return ENTRIES;
    }

    /** Lecture / pause de la vidéo ou musique de la page. */
    public static void togglePause(String key) {
        Entry e = ENTRIES.get(key);
        if (e == null) return;
        e.paused = !e.paused;
        e.browser.executeJavaScript("(function(){var m=document.querySelectorAll('video,audio');"
                + "for(var i=0;i<m.length;i++){" + (e.paused ? "m[i].pause();" : "m[i].play();") + "}})();", "", 0);
    }

    /** Applique le volume « Médias » du téléphone à toutes les vidéos/musiques d'une page. */
    public static void applyVolume(MCEFBrowser b) {
        if (b == null) return;
        float v = ClientPhone.setting("mediaVol", 80) / 100f * ClientBt.hostFactor();
        b.executeJavaScript(volumeJs(v), "", 0);
    }

    /**
     * Volume imposé par la page elle-même : chaque lecteur qui démarre, change de piste ou remonte son volume
     * (nouveau morceau, publicité, rechargement) est ramené tout de suite au volume du téléphone.
     */
    public static String volumeJs(float v) {
        // Le volume et le « muet » des lecteurs sont verrouillés : la page (normalisation YouTube, pubs, TikTok
        // qui démarre en muet…) ne peut plus les changer, seul le téléphone les règle → aucun saut de volume.
        return "(function(){window.__mpVol=" + v + ";"
                + "if(!window.__mpHook){window.__mpHook=1;var P=HTMLMediaElement.prototype;"
                + "var dv=Object.getOwnPropertyDescriptor(P,'volume'),dm=Object.getOwnPropertyDescriptor(P,'muted');"
                + "window.__mpSet=function(e){try{dv.set.call(e,window.__mpVol);dm.set.call(e,false);}catch(x){}};"
                + "Object.defineProperty(P,'volume',{configurable:true,get:function(){return dv.get.call(this);},set:function(){window.__mpSet(this);}});"
                + "Object.defineProperty(P,'muted',{configurable:true,get:function(){return false;},set:function(){window.__mpSet(this);}});"
                + "var p=P.play;P.play=function(){window.__mpSet(this);return p.apply(this,arguments);};"
                + "['play','playing','loadstart','loadeddata','canplay','volumechange'].forEach(function(n){document.addEventListener(n,function(e){var t=e.target;"
                + "if(t&&(t.tagName==='VIDEO'||t.tagName==='AUDIO')&&(t.muted||Math.abs(dv.get.call(t)-window.__mpVol)>0.003))window.__mpSet(t);},true);});}"
                + "var m=document.querySelectorAll('video,audio');for(var i=0;i<m.length;i++){window.__mpSet(m[i]);}})();";
    }

    public static void applyVolumeAll() {
        for (Entry e : ENTRIES.values()) applyVolume(e.browser);
        com.minephone.client.gui.apps.BrowserApp.applyVolumeCurrent();
    }

    public static void next(String key) {
        Entry e = ENTRIES.get(key);
        if (e == null) return;
        e.browser.executeJavaScript("(function(){var b=document.querySelector('.next-button,[aria-label*=\"Suivant\"],[aria-label*=\"Next\"]');"
                + "if(b)b.click();})();", "", 0);
    }

    public static void stop(String key) {
        Entry e = ENTRIES.remove(key);
        if (e == null) return;
        e.browser.close();
        Minecraft.getInstance().getTextureManager().release(e.tex);
    }

    public static void stopAll() {
        for (String k : ENTRIES.keySet().toArray(new String[0])) stop(k);
    }
}
