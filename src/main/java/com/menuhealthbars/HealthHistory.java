package com.menuhealthbars;

import java.util.IdentityHashMap;
import java.util.Map;
import net.runelite.api.NPC;

/** Only observed values are stored. NPC indices and names can be reused. */
final class HealthHistory
{
    private final Map<NPC, Reading> readings = new IdentityHashMap<>();

    static final class Reading
    {
        private final int id;
        final int ratio;
        final int scale;

        private Reading(int id, int ratio, int scale)
        {
            this.id = id;
            this.ratio = ratio;
            this.scale = scale;
        }
    }

    Reading observe(NPC npc, int id, int ratio, int scale)
    {
        if (ratio == 0 || npc.isDead())
        {
            forget(npc);
            return null;
        }
        Reading previous = readings.get(npc);
        if (previous != null && previous.id != id)
        {
            forget(npc);
            previous = null;
        }
        if (scale <= 0 || ratio < 0 || ratio > scale)
        {
            return previous;
        }
        if (previous != null && previous.ratio == ratio && previous.scale == scale)
        {
            return previous;
        }
        Reading current = new Reading(id, ratio, scale);
        readings.put(npc, current);
        return current;
    }

    void forget(NPC npc)
    {
        readings.remove(npc);
    }

    void clear()
    {
        readings.clear();
    }
}
