package com.minephone.client;

import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.handler.CefRequestHandlerAdapter;
import org.cef.handler.CefResourceRequestHandler;
import org.cef.handler.CefResourceRequestHandlerAdapter;
import org.cef.misc.BoolRef;
import org.cef.network.CefRequest;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Envoie un vrai user-agent Android (YouTube y sert des vidéos lisibles par Chromium, pas le HLS d'iOS) pour les navigateurs du téléphone : les sites servent leur version mobile. */
public final class MobileUa {
    public static final String UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
    private static final Set<CefBrowser> MOBILE = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    private static boolean installed;

    private MobileUa() {}

    private static final CefResourceRequestHandler HANDLER = new CefResourceRequestHandlerAdapter() {
        @Override
        public boolean onBeforeResourceLoad(CefBrowser b, CefFrame f, CefRequest r) {
            r.setHeaderByName("User-Agent", UA, true);
            return false;
        }
    };

    public static void mark(CefBrowser b) {
        if (b == null) return;
        MOBILE.add(b);
        if (installed) return;
        installed = true;
        try {
            com.cinemamod.mcef.MCEF.getClient().getHandle().addRequestHandler(new CefRequestHandlerAdapter() {
                @Override
                public CefResourceRequestHandler getResourceRequestHandler(CefBrowser br, CefFrame f, CefRequest r, boolean nav, boolean dl, String init, BoolRef dis) {
                    return MOBILE.contains(br) ? HANDLER : null;
                }
            });
        } catch (Throwable ignored) {}
    }
}
