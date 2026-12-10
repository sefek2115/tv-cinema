package pl.mediablocks.client;

import java.awt.image.BufferedImage;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Jeden odtwarzacz YouTube (WaterMedia) przypisany do jednego bloku.
 * Wszystkie metody wołamy z głównego wątku gry.
 */
public final class TvPlayer {

    private static int serial = 0;
    private static final long RESOLVE_TIMEOUT_MS = 120_000;

    public final String url;
    public final int token;
    public final boolean video;

    private Object mrl;
    private WM.Handle handle;
    private final long created = System.currentTimeMillis();
    private long startedAt;
    private boolean failed;
    private boolean released;
    private String status = "Łączenie z WaterMedią…";
    private int lastVolume = -1;
    private long lastUpload;
    private long touched;

    private DynamicTexture texture;
    private Identifier textureId;
    private int texW;
    private int texH;
    private int[] pixels = new int[0];

    public TvPlayer(String url, int token, boolean video) {
        this.url = url;
        this.token = token;
        this.video = video;
    }

    public boolean matches(String otherUrl, int otherToken) {
        return url.equals(otherUrl) && token == otherToken;
    }

    public String status() {
        return status;
    }

    public boolean failed() {
        return failed;
    }

    public long touched() {
        return touched;
    }

    public void touch(long tick) {
        this.touched = tick;
    }

    private void fail(String msg) {
        failed = true;
        status = "Błąd: " + msg;
    }

    /** Wołane co tick: rozpoznaje link, tworzy odtwarzacz, ustawia głośność. volume01 to 0..1 (po tłumieniu odległością). */
    public void tick(float volume01) {
        if (released || failed) {
            return;
        }
        if (handle == null) {
            if (mrl == null) {
                if (!WM.available()) {
                    fail(WM.lastError());
                    return;
                }
                mrl = WM.mrl(url);
                if (mrl == null) {
                    fail(WM.lastError().isEmpty() ? "nie udało się rozpoznać linku" : WM.lastError());
                    return;
                }
                status = "Rozpoznawanie linku (pierwszy raz może potrwać)…";
            }
            String st = WM.mrlStatus(mrl);
            if (st.equals("LOADED")) {
                handle = WM.createPlayer(mrl, video);
                if (handle == null) {
                    fail(WM.lastError().isEmpty() ? "nie udało się utworzyć odtwarzacza" : WM.lastError());
                    return;
                }
                if (video) {
                    WM.capSize(handle, 854, 480);
                }
                WM.volume(handle, Math.round(volume01 * 100F));
                lastVolume = Math.round(volume01 * 100F);
                if (!WM.start(handle)) {
                    fail("odtwarzacz odmówił startu");
                    return;
                }
                startedAt = System.currentTimeMillis();
                status = "Buforowanie…";
            } else if (st.equals("FAILED") || st.equals("ERROR") || st.equals("BLOCKED") || st.equals("INVALID")) {
                fail("link nieobsługiwany (" + st + ")");
            } else if (System.currentTimeMillis() - created > RESOLVE_TIMEOUT_MS) {
                fail("przekroczono czas rozpoznawania linku (" + st + ")");
            }
            return;
        }

        int vol = Math.round(volume01 * 100F);
        if (vol != lastVolume) {
            WM.volume(handle, vol);
            lastVolume = vol;
        }
        String ps = WM.playerStatus(handle);
        switch (ps) {
            case "ERROR" -> fail(WM.playerError(handle));
            case "PLAYING" -> status = "Odtwarzanie";
            case "ENDED" -> status = "Film zakończony";
            case "BUFFERING", "LOADING", "WAITING" -> status = "Buforowanie…";
            default -> status = ps;
        }
    }

    /**
     * Kopiuje najnowszą klatkę do tekstury Minecrafta. Wołane z wątku renderującego.
     * Zwraca id tekstury albo null, jeśli nie ma jeszcze żadnej klatki.
     */
    public Identifier pollTexture() {
        if (!video || handle == null || released) {
            return textureId;
        }
        long now = System.currentTimeMillis();
        boolean fresh = FrameFlag.consume(handle.videoEngine);
        // jeśli silnik nie wywołuje hooka onFrame, odświeżamy co ~33 ms
        boolean polling = handle.frameCallbacks == 0 && startedAt != 0 && now - startedAt > 1500 && now - lastUpload > 33;
        if (!fresh && !polling && texture != null) {
            return textureId;
        }
        BufferedImage img = WM.image(handle);
        if (img == null) {
            return textureId;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        if (w <= 0 || h <= 0) {
            return textureId;
        }
        if (texture == null || texW != w || texH != h) {
            recreateTexture(w, h);
        }
        if (pixels.length != w * h) {
            pixels = new int[w * h];
        }
        img.getRGB(0, 0, w, h, pixels, 0, w);
        NativeImage ni = texture.getPixels();
        if (ni == null) {
            return textureId;
        }
        int i = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                ni.setPixel(x, y, pixels[i++] | 0xFF000000);
            }
        }
        texture.upload();
        lastUpload = now;
        return textureId;
    }

    private void recreateTexture(int w, int h) {
        dropTexture();
        texW = w;
        texH = h;
        texture = new DynamicTexture(() -> "mediablocks_tv", new NativeImage(w, h, false));
        textureId = Identifier.fromNamespaceAndPath("mediablocks", "dyn/tv_" + (++serial));
        Minecraft.getInstance().getTextureManager().register(textureId, texture);
    }

    private void dropTexture() {
        if (texture != null && textureId != null) {
            Minecraft.getInstance().getTextureManager().release(textureId);
        }
        texture = null;
        textureId = null;
    }

    public void stopPlayback() {
        if (handle != null) {
            WM.stop(handle);
        }
    }

    /** Zwalnia odtwarzacz i teksturę. Tylko z głównego wątku (nigdy z callbacku WaterMedii). */
    public void release() {
        if (released) {
            return;
        }
        released = true;
        if (handle != null) {
            WM.release(handle);
            handle = null;
        }
        dropTexture();
    }

    /** Bezpieczne zwolnienie przy zamykaniu gry (bez dotykania OpenGL). */
    public void releaseNative() {
        if (!released && handle != null) {
            WM.release(handle);
            handle = null;
        }
        released = true;
    }
}
