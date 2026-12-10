package pl.mediablocks.client;

import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.util.Map;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cienka warstwa do modów WATERMeDIA (WATERMeDIA: Multimedia API + WATERMeDIA: Binaries).
 *
 * Używamy refleksji celowo: API WaterMedii 3.x jest nowe i zmieniało nazwy między wydaniami
 * (MediaAPI -> PlayerAPI, getMrl -> mrl, createPlayer -> player), a nie da się go zlinkować
 * w GitHub Actions bez zewnętrznego repozytorium. Dzięki temu mod ZAWSZE się kompiluje,
 * a w grze używa tego, co faktycznie jest zainstalowane. Brak WaterMedii = czytelny komunikat.
 */
public final class WM {

    private static final Logger LOG = LoggerFactory.getLogger("MediaBlocks/WM");

    private static final String[] API_CLASSES = {
            "org.watermedia.api.player.PlayerAPI",
            "org.watermedia.api.media.MediaAPI",
            "org.watermedia.api.player.MediaAPI"
    };

    private static final Map<Class<?>, Class<?>> WRAP = Map.of(
            int.class, Integer.class, long.class, Long.class, float.class, Float.class,
            double.class, Double.class, boolean.class, Boolean.class, short.class, Short.class,
            byte.class, Byte.class, char.class, Character.class);

    private static Class<?> api;
    private static boolean apiSearched;
    private static volatile String lastError = "";

    private WM() {
    }

    public static String lastError() {
        return lastError;
    }

    private static void fail(String msg) {
        lastError = msg;
        LOG.error(msg);
    }

    /** true, jeśli mod WATERMeDIA jest zainstalowany i ma API, którego używamy. */
    public static synchronized boolean available() {
        if (api != null) {
            return true;
        }
        if (!apiSearched) {
            apiSearched = true;
            for (String name : API_CLASSES) {
                try {
                    api = Class.forName(name);
                    break;
                } catch (ClassNotFoundException | LinkageError ignored) {
                    // próbujemy następnej nazwy
                }
            }
            if (api == null) {
                fail("Nie znaleziono WaterMedii. Zainstaluj mody: WATERMeDIA: Multimedia API oraz WATERMeDIA: Binaries.");
            } else {
                LOG.info("Znaleziono API WaterMedii: {}", api.getName());
            }
        }
        return api != null;
    }

    // ------------------------------------------------------------------ wywołania ogólne

    private static boolean compatible(Class<?>[] params, Object[] args) {
        if (params.length != args.length) {
            return false;
        }
        for (int i = 0; i < params.length; i++) {
            Class<?> p = params[i];
            if (p.isPrimitive()) {
                p = WRAP.get(p);
            }
            if (args[i] != null && !p.isInstance(args[i])) {
                return false;
            }
            if (args[i] == null && params[i].isPrimitive()) {
                return false;
            }
        }
        return true;
    }

    private static Object invoke(Method m, Object target, Object... args) {
        try {
            try {
                m.setAccessible(true);
            } catch (RuntimeException ignored) {
                // publiczne metody zadziałają i bez tego
            }
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            fail(m.getName() + " rzuciło: " + c);
            return null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(m.getName() + " nie udało się wywołać: " + e);
            return null;
        }
    }

    private static Method findStatic(Class<?> c, String[] names, Object... args) {
        for (Method m : c.getMethods()) {
            if (!Modifier.isStatic(m.getModifiers())) {
                continue;
            }
            for (String n : names) {
                if (m.getName().equals(n) && compatible(m.getParameterTypes(), args)) {
                    return m;
                }
            }
        }
        return null;
    }

    /** Wywołanie metody instancji po nazwie; zwraca null także dla metod void. */
    public static Object call(Object target, String name, Object... args) {
        if (target == null) {
            return null;
        }
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && compatible(m.getParameterTypes(), args)) {
                return invoke(m, target, args);
            }
        }
        return null;
    }

    private static boolean has(Object target, String name, int arity) {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == arity) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ MRL i odtwarzacz

    /** Rozpoczyna (asynchroniczne) rozpoznawanie linku. Zwraca obiekt MRL albo null. */
    public static Object mrl(String url) {
        if (!available()) {
            return null;
        }
        Method byUri = findStatic(api, new String[]{"mrl", "getMrl", "getMRL"}, URI.create(url));
        if (byUri != null) {
            return invoke(byUri, null, URI.create(url));
        }
        Method byString = findStatic(api, new String[]{"mrl", "getMrl", "getMRL"}, url);
        if (byString != null) {
            return invoke(byString, null, url);
        }
        fail("API WaterMedii nie ma metody mrl(URI/String) - zła wersja WaterMedii?");
        return null;
    }

    /** Nazwa statusu MRL: LOADED, LOADING, ... */
    public static String mrlStatus(Object mrl) {
        Object st = call(mrl, "status");
        if (st instanceof Enum<?> e) {
            return e.name();
        }
        return st == null ? "?" : st.toString();
    }

    /** Silnik audio Java Sound - niezależny od OpenAL Minecrafta. */
    private static Object jsEngine() {
        Method m = findStatic(api, new String[]{"jsEngine"});
        return m == null ? null : invoke(m, null);
    }

    /** Silnik obrazu AWT (BufferedImage w pamięci) - nie dotyka OpenGL/Vulkan Minecrafta. */
    private static Object awtEngine(Runnable onFrame) {
        for (Method m : api.getMethods()) {
            if (Modifier.isStatic(m.getModifiers()) && m.getName().equals("awtEngine") && m.getParameterCount() == 1) {
                Class<?> t = m.getParameterTypes()[0];
                Object cb = null;
                if (t.isInstance(onFrame)) {
                    cb = onFrame;
                } else if (t.isInterface()) {
                    cb = Proxy.newProxyInstance(t.getClassLoader(), new Class<?>[]{t}, (proxy, method, a) -> {
                        if (method.getDeclaringClass() == Object.class) {
                            return switch (method.getName()) {
                                case "hashCode" -> System.identityHashCode(proxy);
                                case "equals" -> proxy == a[0];
                                default -> "MediaBlocksFrameHook";
                            };
                        }
                        onFrame.run();
                        return null;
                    });
                }
                return invoke(m, null, cb);
            }
        }
        return null;
    }

    /** Uchwyt do odtwarzacza razem z silnikiem obrazu (żeby odczytać klatki). */
    public static final class Handle {
        public final Object player;
        public final Object videoEngine;
        public volatile int frameCallbacks;

        Handle(Object player, Object videoEngine) {
            this.player = player;
            this.videoEngine = videoEngine;
        }
    }

    /**
     * Tworzy odtwarzacz dla rozpoznanego MRL. Wideo: obraz do BufferedImage (AWT), dźwięk: Java Sound.
     * Radio (video=false): tylko dźwięk. Zwraca null przy niepowodzeniu (powód w lastError()).
     */
    public static Handle createPlayer(Object mrl, boolean video) {
        if (!available() || mrl == null) {
            return null;
        }
        final Object[] videoBox = new Object[1];
        final Handle[] handleBox = new Handle[1];

        Supplier<Object> gfx = () -> {
            if (!video) {
                return null;
            }
            Object e = awtEngine(() -> {
                Handle h = handleBox[0];
                if (h != null) {
                    h.frameCallbacks++;
                }
                FrameFlag.mark(videoBox[0]);
            });
            videoBox[0] = e;
            return e;
        };
        Supplier<Object> sfx = WM::jsEngine;

        Object player = null;
        Method four = findStatic(api, new String[]{"player", "createPlayer"}, mrl, 0, gfx, sfx);
        if (four != null) {
            player = invoke(four, null, mrl, 0, gfx, sfx);
        } else {
            Method three = findStatic(api, new String[]{"player", "createPlayer"}, mrl, gfx, sfx);
            if (three != null) {
                player = invoke(three, null, mrl, gfx, sfx);
            } else {
                fail("API WaterMedii nie ma metody player(mrl, ...) - zła wersja WaterMedii?");
                return null;
            }
        }
        if (player == null) {
            if (lastError.isEmpty()) {
                fail("WaterMedia nie utworzyła odtwarzacza (źródło niedostępne lub brak Binaries/FFmpeg).");
            }
            return null;
        }
        Handle h = new Handle(player, videoBox[0]);
        handleBox[0] = h;
        return h;
    }

    // ------------------------------------------------------------------ sterowanie

    public static boolean start(Handle h) {
        return Boolean.TRUE.equals(call(h.player, "start"));
    }

    public static void stop(Handle h) {
        call(h.player, "stop");
    }

    public static void volume(Handle h, int vol0to100) {
        call(h.player, "volume", Math.max(0, Math.min(100, vol0to100)));
    }

    /** Ogranicza rozmiar klatek (mniej pikseli do skopiowania = płynniejsza gra). */
    public static void capSize(Handle h, int w, int hh) {
        if (has(h.player, "scale", 2)) {
            call(h.player, "scale", w, hh);
        }
    }

    public static String playerStatus(Handle h) {
        Object st = call(h.player, "status");
        if (st instanceof Enum<?> e) {
            return e.name();
        }
        return st == null ? "?" : st.toString();
    }

    public static String playerError(Handle h) {
        Object ex = call(h.player, "exception");
        return ex instanceof Throwable t ? String.valueOf(t.getMessage() != null ? t.getMessage() : t.toString()) : "";
    }

    public static void release(Handle h) {
        if (h != null) {
            call(h.player, "release");
        }
    }

    /** Aktualny obraz z silnika AWT (lub null, jeśli jeszcze nie ma klatki). */
    public static BufferedImage image(Handle h) {
        Object e = h.videoEngine;
        if (e == null) {
            return null;
        }
        for (Method m : e.getClass().getMethods()) {
            if (m.getParameterCount() == 0 && BufferedImage.class.isAssignableFrom(m.getReturnType())) {
                Object r = invoke(m, e);
                if (r instanceof BufferedImage bi) {
                    return bi;
                }
            }
        }
        return null;
    }
}
