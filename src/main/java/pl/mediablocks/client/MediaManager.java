package pl.mediablocks.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import pl.mediablocks.MediaBlockEntity;
import pl.mediablocks.ModBlocks;

/** Zarządza odtwarzaczami po stronie klienta: jeden na blok, startuje blisko gracza, kończy gdy blok znika. */
public final class MediaManager {

    private static final int MAX_PLAYERS = 4;
    private static final Map<Long, TvPlayer> PLAYERS = new HashMap<>();
    private static final Map<Long, Boolean> REPORTED = new HashMap<>();
    private static long tickCounter;
    private static Object lastLevel;

    private MediaManager() {
    }

    public static Map<Long, TvPlayer> players() {
        return PLAYERS;
    }

    public static TvPlayer get(BlockPos pos) {
        return PLAYERS.get(pos.asLong());
    }

    /** Wołane co tick dla każdego załadowanego bloku (przez ticker bloku). */
    public static void tick(MediaBlockEntity be) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        long key = pos.asLong();
        boolean radio = be.getBlockState().is(ModBlocks.RADIO);
        double range = radio ? 24.0 : 40.0;
        double dist = Math.sqrt(mc.player.distanceToSqr(Vec3.atCenterOf(pos)));

        boolean want = be.isPlaying() && !be.getYoutubeUrl().isEmpty() && dist <= range;
        TvPlayer p = PLAYERS.get(key);

        if (!want) {
            if (p != null) {
                p.release();
                PLAYERS.remove(key);
                REPORTED.remove(key);
            }
            return;
        }
        if (p != null && !p.matches(be.getYoutubeUrl(), be.getPlayToken())) {
            p.release();
            PLAYERS.remove(key);
            REPORTED.remove(key);
            p = null;
        }
        if (p == null) {
            if (PLAYERS.size() >= MAX_PLAYERS) {
                return;
            }
            p = new TvPlayer(be.getYoutubeUrl(), be.getPlayToken(), !radio);
            PLAYERS.put(key, p);
        }
        p.touch(tickCounter);

        float att = dist <= 4.0 ? 1.0F : (float) Math.max(0.0, 1.0 - (dist - 4.0) / (range - 4.0));
        p.tick(be.getVolume() * att);

        if (p.failed() && REPORTED.put(key, Boolean.TRUE) == null && dist < 16.0) {
            mc.player.sendOverlayMessage(Component.literal("MediaBlocks: " + p.status()));
        }
    }

    /** Wołane raz na tick klienta: sprząta odtwarzacze bloków, które przestały istnieć. */
    public static void endTick() {
        tickCounter++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != lastLevel) {
            releaseAll();
            lastLevel = mc.level;
            return;
        }
        Iterator<Map.Entry<Long, TvPlayer>> it = PLAYERS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, TvPlayer> e = it.next();
            if (tickCounter - e.getValue().touched() > 3) {
                e.getValue().release();
                REPORTED.remove(e.getKey());
                it.remove();
            }
        }
    }

    public static void releaseAll() {
        for (TvPlayer p : PLAYERS.values()) {
            p.release();
        }
        PLAYERS.clear();
        REPORTED.clear();
    }

    /** Hook zamknięcia JVM: zatrzymuje dźwięk/FFmpeg, bez dotykania OpenGL. */
    public static void shutdown() {
        for (TvPlayer p : PLAYERS.values()) {
            p.releaseNative();
        }
    }
}
