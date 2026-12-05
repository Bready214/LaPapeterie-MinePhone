package com.minephone.client.gui.apps;

import com.cinemamod.mcef.MCEF;
import com.cinemamod.mcef.MCEFBrowser;
import com.minephone.MinePhone;
import com.minephone.client.ClientPhone;
import com.minephone.client.gui.App;
import com.minephone.client.gui.TextField;
import com.minephone.client.gui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Internet (et YouTube) : un vrai navigateur Chromium (MCEF) au format portrait. */
public class BrowserApp extends App {
    private static final float RES = 2.4f;
    static final String MOBILE_UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
    private String mobileFor = "";
    private static int counter;

    private final String home;
    private final boolean appMode;
    private String pending;
    private MCEFBrowser browser;
    private ResourceLocation tex;
    private int resW, resH, bx, by, bw, bh, wantW, wantH, stable;
    private final TextField url = new TextField("Rechercher ou saisir un site");
    private int ticks;
    private long lastSwipe;
    private static BrowserApp current;
    /** Un champ de saisie de la page a le focus (signalé par la page via la console). */
    public static volatile boolean webInput;
    private static final String FOCUS_JS = "(function(){if(window.__mpFocus)return;window.__mpFocus=1;"
            + "var f=function(){var a=document.activeElement;var t=a&&(a.tagName==='INPUT'||a.tagName==='TEXTAREA'||a.isContentEditable);"
            + "console.log('MPFOCUS|'+(t?1:0));};document.addEventListener('focusin',f,true);document.addEventListener('focusout',function(){setTimeout(f,0);},true);f();})();";

    /** Volume appliqué tout de suite au navigateur ouvert (boutons de volume). */
    public static com.cinemamod.mcef.MCEFBrowser currentBrowser() {
        return current == null ? null : current.browser;
    }

    public static void applyVolumeCurrent() {
        if (current != null && current.browser != null) com.minephone.client.BackgroundMedia.applyVolume(current.browser);
    }

    /** Clé de lecture en arrière-plan (null = navigateur fermé en quittant l'appli). */
    private final String persist;

    public BrowserApp(String home, boolean appMode) {
        this(home, appMode, null);
    }

    public BrowserApp(String home, boolean appMode, String persist) {
        this.persist = persist;
        this.home = home;
        this.appMode = appMode;
        url.maxLen = 1024;
        url.onEnter = v -> {
            go(normalize(v));
            os.focused = null;
        };
    }

    @Override
    public void open(String arg) {
        pending = arg.isEmpty() ? home : normalize(arg);
        url.value = pending;
    }

    public static String normalize(String s) {
        s = s.trim();
        if (s.isEmpty()) return "";
        if (s.matches("(?i)^[a-z]+://.*")) return s;
        if (!s.contains(" ") && s.contains(".")) return "https://" + s;
        return "https://www.google.com/search?q=" + java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
    }

    private void go(String u) {
        if (u.isEmpty()) return;
        url.value = u;
        if (browser != null) browser.loadURL(u);
        else pending = u;
    }

    private void layout() {
        bx = x;
        by = y + TOP;
        bw = w;
        bh = h - TOP - (appMode ? 12 : 34);
    }

    private void ensure() {
        if (browser == null && persist != null) {
            var bg = com.minephone.client.BackgroundMedia.get(persist);
            if (bg != null) {
                browser = bg.browser;
                tex = bg.tex;
                resW = bg.resW;
                resH = bg.resH;
                return;
            }
        }
        if (browser != null || !ClientPhone.internet()) return;
        if (!MCEF.isInitialized()) return;
        layout();
        resW = Math.max(200, (int) (bw * RES));
        resH = Math.max(200, (int) (bh * RES));
        try {
            browser = MCEF.createBrowser(pending == null ? home : pending, false, resW, resH);
            if (persist == null) {
                com.minephone.client.MobileUa.mark(browser);
                browser.loadURL(pending == null ? home : pending);
            }
            tex = new ResourceLocation(MinePhone.MODID, "phone_browser/" + counter++);
            var r = browser.getRenderer();
            Minecraft.getInstance().getTextureManager().register(tex, new AbstractTexture() {
                @Override
                public int getId() {
                    return r.getTextureID();
                }

                @Override
                public void load(ResourceManager m) {}

                @Override
                public void releaseId() {}
            });
            if (persist != null) com.minephone.client.BackgroundMedia.put(persist, browser, tex, resW, resH, persist);
        } catch (Throwable t) {
            MinePhone.LOGGER.warn("Navigateur indisponible : {}", t.toString());
        }
    }

    @Override
    public void tick() {
        current = this;
        if (browser != null && ticks % 5 == 0) com.minephone.client.BackgroundMedia.applyVolume(browser);
        if (browser != null && ++ticks % 10 == 0 && os.focused != url) {
            String cur = browser.getURL();
            browser.executeJavaScript(FOCUS_JS, cur == null ? "" : cur, 0);
            // YouTube Music : page d'erreur (« Une erreur s'est produite », hors ligne, plantage du rendu)
            // → rechargement automatique, au plus toutes les 15 s.
            if (persist != null && ticks % 60 == 0) {
                browser.executeJavaScript("(function(){try{var t=(document.body&&document.body.innerText)||'';"
                        + "var bad=/erreur s.est produite|something went wrong|une erreur est survenue|r\u00e9essayer|try again|aw, snap|oh non/i.test(t.substring(0,3000))"
                        + "||document.querySelector('ytmusic-message-renderer,yt-player-error-message-renderer,.ytp-error');"
                        + "if(bad&&!window.__mpReload){window.__mpReload=1;setTimeout(function(){location.reload();},1500);}}catch(e){}})();", cur, 0);
            }
            if (persist == null && cur != null && !cur.isEmpty() && !cur.equals(mobileFor)) {
                mobileFor = cur;
                // Version mobile : user-agent Android (YouTube y sert des vidéos lisibles par Chromium, pas le HLS d'iOS) (détection côté JS) et viewport à la largeur de l'écran.
                browser.executeJavaScript("(function(){try{var ua='" + MOBILE_UA + "';"
                        + "Object.defineProperty(navigator,'userAgent',{get:function(){return ua}});"
                        + "Object.defineProperty(navigator,'platform',{get:function(){return 'Linux armv8l'}});"
                        + "Object.defineProperty(navigator,'maxTouchPoints',{get:function(){return 5}});"
                        + "var m=document.querySelector('meta[name=viewport]');if(!m){m=document.createElement('meta');m.name='viewport';"
                        + "(document.head||document.documentElement).appendChild(m);}"
                        + "m.content='width=device-width, initial-scale=1';}catch(e){}})();", cur, 0);
            }
            if (cur != null && !cur.isEmpty()) url.value = cur;
        }
    }

    @Override
    public boolean landscapeOk() {
        return home.contains("youtube");
    }

    @Override
    public void close() {
        webInput = false;
        if (current == this) current = null;
        if (persist != null) {
            // La musique continue : le navigateur reste ouvert en arrière-plan.
            if (browser != null) browser.setFocus(false);
            browser = null;
            return;
        }
        if (browser != null) {
            browser.close();
            browser = null;
        }
        if (tex != null) Minecraft.getInstance().getTextureManager().release(tex);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        layout();
        ensure();
        if (browser != null) {
            // Rotation paysage/portrait : la page est redimensionnée à la nouvelle taille (YouTube Music compris).
            int rw = Math.max(200, (int) (bw * RES)), rh = Math.max(200, (int) (bh * RES));
            // seulement quand la forme change vraiment et que la taille est stable (pas pendant l'animation de rotation)
            if (rw == wantW && rh == wantH) stable++;
            else {
                wantW = rw;
                wantH = rh;
                stable = 0;
            }
            if ((rw > rh) != (resW > resH) && stable >= 10) {
                resW = rw;
                resH = rh;
                browser.resize(rw, rh);
                var bg = persist == null ? null : com.minephone.client.BackgroundMedia.get(persist);
                if (bg != null) {
                    bg.resW = rw;
                    bg.resH = rh;
                }
            }
        }
        g.fill(x, y, x + w, y + h, appMode ? 0xFF0F0F0F : Ui.bg());
        if (browser != null) {
            g.blit(tex, bx, by, bw, bh, 0f, 0f, resW, resH, resW, resH);
        } else {
            String msg = !ClientPhone.internet() ? "Pas de connexion Internet"
                    : !MCEF.isInitialized() ? "Préparation du navigateur…" : "Chargement…";
            Ui.centered(g, msg, x + w / 2, y + h / 2, Ui.sub());
            if (!ClientPhone.internet())
                Ui.centered(g, "Active le Wi-Fi dans Réglages", x + w / 2, y + h / 2 + 12, Ui.sub());
        }
        // Zone navigateur (clics transmis à Chromium)
        os.hit(bx, by, bw, bh, () -> {});
        if (appMode) {
            g.fill(x, y + h - 12, x + w, y + h, 0xFF0F0F0F);
            return;
        }
        int ty = y + h - 34;
        g.fill(x, ty, x + w, y + h, Ui.dark() ? 0xFF1C1C1E : 0xFFF2F2F7);
        url.render(os, g, x + 6, ty + 3, w - 12, 16, Ui.dark() ? 0xFF2C2C2E : 0xFFE3E3E8);
        String[] icons = {"‹", "›", "⟳", "⌂"};
        for (int i = 0; i < 4; i++) {
            int cx = x + w * (2 * i + 1) / 8;
            Ui.centered(g, icons[i], cx, ty + 22, Ui.BLUE);
            int k = i;
            os.hit(cx - w / 8, ty + 20, w / 4, 12, () -> {
                if (browser == null) return;
                switch (k) {
                    case 0 -> browser.goBack();
                    case 1 -> browser.goForward();
                    case 2 -> browser.reload();
                    default -> go(home);
                }
            });
        }
    }

    // ---------- Entrées transmises au navigateur ----------

    private boolean inside(double mx, double my) {
        return browser != null && Ui.in(mx, my, bx, by, bw, bh);
    }

    private int bxOf(double mx) {
        return (int) ((mx - bx) * resW / bw);
    }

    private int byOf(double my) {
        return (int) ((my - by) * resH / bh);
    }

    /** Appelé par l'écran avant les zones cliquables. */
    public boolean press(double mx, double my, int button) {
        if (!inside(mx, my)) return false;
        os.focused = null;
        browser.setFocus(true);
        browser.sendMousePress(bxOf(mx), byOf(my), button);
        return true;
    }

    @Override
    public void release(double mx, double my) {
        if (inside(mx, my)) browser.sendMouseRelease(bxOf(mx), byOf(my), 0);
    }

    public void mouseMoved(double mx, double my) {
        if (inside(mx, my)) browser.sendMouseMove(bxOf(mx), byOf(my));
    }

    @Override
    public boolean drag(double mx, double my, double dx, double dy) {
        if (!inside(mx, my)) return false;
        browser.sendMouseMove(bxOf(mx), byOf(my));
        return true;
    }

    @Override
    public boolean scroll(double mx, double my, double d) {
        if (!inside(mx, my) || browser == null) return false;
        String cu = browser.getURL();
        if (cu != null && cu.contains("/shorts")) {
            // YouTube Shorts ignore la molette : on fait défiler nous-mêmes le conteneur de la vidéo visible.
            long now = System.currentTimeMillis();
            if (now - lastSwipe < 400) return true;
            lastSwipe = now;
            browser.executeJavaScript("(function(){var d=" + (d < 0 ? 1 : -1) + ";var h=innerHeight;"
                    + "var v=[].slice.call(document.querySelectorAll('video')).filter(function(x){var r=x.getBoundingClientRect();return r.bottom>h*0.3&&r.top<h*0.7;})[0];"
                    + "var e=v;while(e&&e!==document.body){var o=getComputedStyle(e).overflowY;if(e.scrollHeight>e.clientHeight+10&&(o==='auto'||o==='scroll'))break;e=e.parentElement;}"
                    + "if(!e||e===document.body)e=document.scrollingElement||document.documentElement;"
                    + "e.scrollBy({top:d*(e.clientHeight||h),behavior:'smooth'});})();", browser.getURL(), 0);
            return true;
        }
        browser.sendMouseWheel(bxOf(mx), byOf(my), d, 0);
        return true;
    }

    @Override
    public boolean key(int key, int scan, int mods) {
        if (browser == null) return false;
        int k = numpad(key);
        browser.sendKeyPress(k, k == key ? scan : org.lwjgl.glfw.GLFW.glfwGetKeyScancode(k), mods);
        return true;
    }

    public boolean keyReleased(int key, int scan, int mods) {
        if (browser == null) return false;
        int k = numpad(key);
        browser.sendKeyRelease(k, k == key ? scan : org.lwjgl.glfw.GLFW.glfwGetKeyScancode(k), mods);
        return true;
    }

    /**
     * MCEF ne reconnaît pas les touches du pavé numérique : on les envoie comme les touches
     * équivalentes du clavier principal (le caractère, lui, arrive par chr()).
     */
    public static int numpad(int key) {
        if (key >= org.lwjgl.glfw.GLFW.GLFW_KEY_KP_0 && key <= org.lwjgl.glfw.GLFW.GLFW_KEY_KP_9)
            return org.lwjgl.glfw.GLFW.GLFW_KEY_0 + key - org.lwjgl.glfw.GLFW.GLFW_KEY_KP_0;
        return switch (key) {
            case org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER -> org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_KP_DECIMAL -> org.lwjgl.glfw.GLFW.GLFW_KEY_PERIOD;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_KP_DIVIDE -> org.lwjgl.glfw.GLFW.GLFW_KEY_SLASH;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_KP_SUBTRACT -> org.lwjgl.glfw.GLFW.GLFW_KEY_MINUS;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ADD, org.lwjgl.glfw.GLFW.GLFW_KEY_KP_EQUAL -> org.lwjgl.glfw.GLFW.GLFW_KEY_EQUAL;
            case org.lwjgl.glfw.GLFW.GLFW_KEY_KP_MULTIPLY -> org.lwjgl.glfw.GLFW.GLFW_KEY_8;
            default -> key;
        };
    }

    @Override
    public boolean chr(char c) {
        if (browser == null || c == 0) return false;
        browser.sendKeyTyped(c, 0);
        return true;
    }

    @Override
    public boolean back() {
        if (browser != null && browser.canGoBack()) {
            browser.goBack();
            return true;
        }
        return false;
    }

    @Override
    public boolean lightStatus() {
        return appMode || Ui.dark();
    }
}
