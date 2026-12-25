package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.reborn.QuestWalls;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * The wall round a quest place ({@link QuestWalls} says which, and when it stands). Until True Blue has gone through it once it
 * stands whoever is there; from then on it draws aside by itself while everyone the quest takes is near, and shuts when they
 * aren't. It stops people and shots; the place's own creatures walk through it.
 */
public final class StoryField extends ForceField {
    /** One quest place and its wall, as the story has them. */
    public interface Place {
        /** The world it stands in and its shape, or null while there is none. */
        @Nullable ServerLevel level(MinecraftServer server);
        @Nullable Shape shape(MinecraftServer server);
        int skins();
        int colour();
        /** Whether it is drawn aside now: torn once, and everyone it takes near it; or an admin lets them past without. */
        boolean opens(MinecraftServer server);
        void told(ServerPlayer p);
        void broken(ServerLevel level, TrueBlue.Run by);
        Vec3 doorstep(ServerPlayer p);
    }

    /** Until the two of them can do it again once they have been at a quest's wall, in ticks: there is a fight waiting behind it. */
    private static final int RESTS = 20 * 15;
    private static final Map<Place, StoryField> LIVE = new HashMap<>();

    private final Place place;
    private @Nullable TrueBlue.Run rested;

    private StoryField(ServerLevel level, Shape shape, Place place) { super(level, shape); this.place = place; }

    /** The wall of {@code place} as it stands, or null if there is none. */
    public static @Nullable StoryField of(Place place) { return LIVE.get(place); }

    static void tick(MinecraftServer server) {
        for (Place place : QuestWalls.ALL) {
            StoryField f = LIVE.get(place);
            ServerLevel level = place.level(server);
            Shape shape = level == null ? null : place.shape(server);
            if (shape == null || f != null && f.level != level) {
                if (f == null) continue;
                f.stands(false);
                if (!f.seen() || f.level != level) { Fields.remove(f); LIVE.remove(place); }
                continue;
            }
            boolean stands = !place.opens(server);
            if (f == null) {
                f = new StoryField(level, shape, place);
                LIVE.put(place, f);
                Fields.add(f);
                if (stands) f.stood();
            }
            f.reshape(shape);
            f.stands(stands);
        }
        QuestWalls.tick(server);
    }
    static void stopped() { LIVE.clear(); }

    @Override int skins() { return place.skins(); }
    @Override int colour() { return place.colour(); }
    @Override boolean passes(Entity e) { return false; }
    @Override boolean stopsBodies() { return false; }
    @Override boolean stops(TrueBlue.Run run) {
        if (!shut()) return false;
        if (rested != run) { rested = run; for (ServerPlayer p : run.players()) PowerCombos.rest(p, RESTS); }
        return true;
    }
    @Override void told(ServerPlayer p) { place.told(p); }
    @Override void broken(TrueBlue.Run by) { place.broken(level, by); }
    @Override Vec3 doorstep(ServerPlayer p) { return place.doorstep(p); }
}
