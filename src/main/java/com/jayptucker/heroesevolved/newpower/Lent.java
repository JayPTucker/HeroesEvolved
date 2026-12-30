package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * What a move takes off something for as long as it has hold of it: its weight, its voice, its will. Minecraft saves all three with the entity, so
 * one that was held when its chunk unloaded (or the server went down) came back hanging in the air, or dumb, or standing there for ever. What's been taken is
 * written on it, and if it's ever loaded like that it has it back. A thing that never had it to begin with isn't given it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public enum Lent {
    WEIGHT, VOICE, WILL;

    private static final String KEY = "heroesevolved_lent";

    private int bit() { return 1 << ordinal(); }
    private static int taken(Entity e) { return e.getPersistentData().getInt(KEY); }
    private boolean gone(Entity e) {
        return switch (this) { case WEIGHT -> e.isNoGravity(); case VOICE -> e.isSilent(); case WILL -> e instanceof Mob m && m.isNoAi(); };
    }
    private void set(Entity e, boolean gone) {
        switch (this) { case WEIGHT -> e.setNoGravity(gone); case VOICE -> e.setSilent(gone); case WILL -> { if (e instanceof Mob m) m.setNoAi(gone); } }
    }

    /** It's without it now. */
    public void take(Entity e) {
        if (gone(e)) return;
        set(e, true);
        e.getPersistentData().putInt(KEY, taken(e) | bit());
    }
    /** It has it again, if it was a move that took it. */
    public void back(Entity e) {
        int left = taken(e);
        if ((left & bit()) == 0 || this == WEIGHT && com.jayptucker.heroesevolved.combat.PowerCombos.hovering(e)) return;
        set(e, false);
        if ((left &= ~bit()) == 0) e.getPersistentData().remove(KEY); else e.getPersistentData().putInt(KEY, left);
    }

    /**
     * It's like that of its own accord: whoever writes down how something was, to put it back later, asks this. Asked plainly, somebody lifted while
     * another move had its will was written down as having none, and was given none back.
     */
    public boolean without(Entity e) { return gone(e) && (taken(e) & bit()) == 0; }

    @SubscribeEvent public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !event.loadedFromDisk() || taken(event.getEntity()) == 0) return;
        for (Lent what : values()) what.back(event.getEntity());
    }
}
