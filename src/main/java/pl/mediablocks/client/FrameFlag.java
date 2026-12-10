package pl.mediablocks.client;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** Znacznik "przyszła nowa klatka" ustawiany z wątku dekodera (hook onFrame silnika AWT). */
final class FrameFlag {

    private static final Map<Object, Boolean> DIRTY = Collections.synchronizedMap(new WeakHashMap<>());

    private FrameFlag() {
    }

    static void mark(Object engine) {
        if (engine != null) {
            DIRTY.put(engine, Boolean.TRUE);
        }
    }

    static boolean consume(Object engine) {
        return engine != null && DIRTY.remove(engine) != null;
    }
}
