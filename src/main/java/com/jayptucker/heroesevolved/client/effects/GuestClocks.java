package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The clock under each guest's feet: a player a time traveller brought into their time (a touch, or the server's
 * {@code fieldsCatchPlayers}) wears one, for everyone to see, while the traveller's field holds them. Read from the
 * field picture ({@link ClientTimeFlow#guests}), which every player is sent; drawn by {@code TimeArt.guests} as a set
 * piece (shapes, through {@code EffectShaders}, so it holds under a shader pack). It builds in when they come in and
 * shrinks away when they walk out or the field ends.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class GuestClocks {
    /** Ticks it takes to build in, and to shrink away. */
    public static final int BUILD = 10, GONE = 6;
    /** How far below a guest's feet the ground can be and still carry the clock; higher up, it rides at their feet. */
    private static final double REACH = 2.5;

    /**
     * One guest's clock: who, since when, whether its field is stopped (violet) or slowed (amber), where the ground under
     * them was last tick, and (once they are no longer a guest) the tick it started to go, with where they last stood.
     */
    public static final class Clock {
        public final int entity;
        public final long since;
        public boolean stopped;
        public double ground;
        public long gone = -1;
        public Vec3 last;

        Clock(int entity, long since) { this.entity = entity; this.since = since; }
    }

    private static final Map<Integer, Clock> CLOCKS = new HashMap<>();
    private static ClientLevel world;

    private GuestClocks() {}

    public static boolean live() { return !CLOCKS.isEmpty(); }

    public static List<Clock> clocks() { return new ArrayList<>(CLOCKS.values()); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (world != mc.level) { world = mc.level; CLOCKS.clear(); }
        if (world == null || mc.isPaused()) return;
        long now = world.getGameTime();
        Map<Integer, Integer> guests = ClientTimeFlow.guests();
        for (var entry : guests.entrySet()) {
            Entity guest = world.getEntity(entry.getKey());
            if (guest == null || guest.isRemoved()) continue;
            Clock clock = CLOCKS.get(entry.getKey());
            if (clock == null || clock.gone >= 0) CLOCKS.put(entry.getKey(), clock = new Clock(entry.getKey(), now));
            clock.stopped = ClientTimeFlow.stoppedBy(entry.getValue());
            clock.last = guest.position();
            clock.ground = ground(world, guest);
        }
        // No longer a guest (walked out, or the field ended): the clock shrinks away where they last stood.
        CLOCKS.values().removeIf(clock -> {
            if (guests.containsKey(clock.entity) && world.getEntity(clock.entity) != null) return false;
            if (clock.gone < 0) clock.gone = now;
            return now - clock.gone > GONE;
        });
    }

    /** The top of the ground under {@code guest}, as far as {@link #REACH} below their feet, else their feet. */
    private static double ground(ClientLevel level, Entity guest) {
        if (guest.onGround()) return guest.getY();
        BlockPos.MutableBlockPos at = BlockPos.containing(guest.getX(), guest.getY(), guest.getZ()).mutable();
        for (int i = 0; i <= Math.ceil(REACH); i++, at.move(Direction.DOWN)) {
            if (!level.hasChunkAt(at)) break;
            VoxelShape shape = level.getBlockState(at).getCollisionShape(level, at);
            if (shape.isEmpty()) continue;
            double top = at.getY() + shape.max(Direction.Axis.Y);
            if (top <= guest.getY() + 1e-3 && guest.getY() - top <= REACH) return top;
        }
        return guest.getY();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { CLOCKS.clear(); world = null; }
}
