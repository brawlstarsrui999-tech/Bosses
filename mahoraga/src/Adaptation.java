package twix.mahoraga;

import java.util.HashMap;
import java.util.Map;

/** One independent damage history per Minecraft damage type and boss. */
final class Adaptation {
    private static final class History {
        int hits, percent;
        long until;
        void expire(long now) {
            if (percent > 0 && now >= until) hits = percent = 0;
        }
    }
    private final Map<String, History> types = new HashMap<>();
    private int landed;

    int resistance(String type, long now) {
        History h = types.get(type);
        if (h == null) return 0;
        h.expire(now);
        return h.percent;
    }

    // Called after positive, uncancelled damage. At cap the timer is never extended.
    int received(String type, long now) {
        History h = types.computeIfAbsent(type, k -> new History());
        h.expire(now);
        if (h.percent == 60 || ++h.hits < 3) return 0;
        h.hits = 0;
        h.until = now + 30000;
        return h.percent += 15;
    }

    boolean landedHit() {
        if (++landed < 3) return false;
        landed = 0;
        return true;
    }
}
