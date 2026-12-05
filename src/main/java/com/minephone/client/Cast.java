package com.minephone.client;

import com.minephone.network.Net;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Côté client du « cast » : liste des écrans CinemaTV proches et envoi de la vidéo YouTube en cours. */
public final class Cast {
    private Cast() {}

    public static boolean open, loading;
    public static final List<CompoundTag> screens = new ArrayList<>();
    private static long pendingPos;
    private static String pendingUrl;
    /** Écran sur lequel on diffuse en ce moment (0 = aucun). */
    public static long castingTo;

    private static final Pattern ID = Pattern.compile("(?:[?&]v=|/shorts/|youtu[.]be/)([A-Za-z0-9_-]{6,})");

    /** Identifiant de la vidéo YouTube de cette page, ou null. */
    public static String videoId(String url) {
        if (url == null || !url.contains("youtu")) return null;
        Matcher m = ID.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    public static void ask() {
        open = true;
        loading = true;
        screens.clear();
        CompoundTag t = new CompoundTag();
        t.putString("a", "cast_list");
        Net.toServer(t);
    }

    public static void list(ListTag l) {
        screens.clear();
        for (int i = 0; i < l.size(); i++) screens.add(l.getCompound(i));
        screens.sort((a, b) -> Integer.compare(a.getInt("d"), b.getInt("d")));
        loading = false;
        if (auto != null) {
            var cb = auto;
            auto = null;
            open = false;
            cb.accept(screens.isEmpty() ? null : screens.get(0));
        }
    }

    private static java.util.function.Consumer<CompoundTag> auto;

    /** Pour Lumi : cherche les écrans proches et rappelle avec le plus proche (null = aucun). */
    public static void nearest(java.util.function.Consumer<CompoundTag> cb) {
        auto = cb;
        loading = true;
        screens.clear();
        CompoundTag t = new CompoundTag();
        t.putString("a", "cast_list");
        Net.toServer(t);
    }

    /** Le média du téléphone en cours (YouTube Music, YouTube…) : son navigateur, ou null. */
    public static org.cef.browser.CefBrowser playingBrowser() {
        for (var e : BackgroundMedia.all().values())
            if (e.browser != null && videoId(e.browser.getURL()) != null) return e.browser;
        // musique lancée par Lumi : elle joue depuis la page de recherche (pas d'identifiant dans l'adresse)
        for (var e : BackgroundMedia.all().values())
            if (e.browser != null && e.browser.getURL() != null && e.browser.getURL().contains("youtube.com")) return e.browser;
        return null;
    }

    /** Choix d'un écran : on demande d'abord à la page où en est la vidéo (réponse « MPCAST|secondes »). */
    public static void send(org.cef.browser.CefBrowser b, long pos) {
        String id = videoId(b.getURL());
        pendingPos = pos;
        pendingUrl = id == null ? null : "https://www.youtube.com/watch?v=" + id;
        pendingAsk = true;
        // le lecteur donne lui-même le morceau en cours (YouTube Music : la page reste sur la recherche)
        b.executeJavaScript("(function(){var v=document.querySelector('video');var t=v?Math.floor(v.currentTime||0):0;var id='';"
                + "try{var p=document.getElementById('movie_player');if(p&&p.getVideoData)id=p.getVideoData().video_id||'';}catch(e){}"
                + "if(v)v.pause();console.log('MPCAST|'+t+'|'+id);})();", b.getURL(), 0);
        open = false;
    }

    private static boolean pendingAsk;

    static void time(String msg) {
        if (!pendingAsk) return;
        pendingAsk = false;
        String[] parts = msg.split("[|]");
        String secs = parts[0];
        if (parts.length > 1 && parts[1].matches("[A-Za-z0-9_-]{6,}")) pendingUrl = "https://www.youtube.com/watch?v=" + parts[1];
        if (pendingUrl == null) {
            Lumi.say("Je ne trouve pas le morceau en cours.", null);
            return;
        }
        int s = 0;
        try {
            s = Integer.parseInt(secs.trim());
        } catch (Exception ignored) {}
        push(pendingPos, pendingUrl + (s > 2 ? "&t=" + s + "s" : ""));
        castingTo = pendingPos;
        pendingUrl = null;
    }

    public static void stop() {
        if (castingTo != 0) push(castingTo, "");
        castingTo = 0;
        open = false;
    }

    private static void push(long pos, String url) {
        CompoundTag t = new CompoundTag();
        t.putString("a", "cast");
        t.putLong("pos", pos);
        t.putString("url", url);
        Net.toServer(t);
    }
}
