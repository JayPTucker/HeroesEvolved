package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.endgame.hole.EatFront;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * This client's side of the black hole eating the End (endgame/hole/HoleEater; network/HoleEatPayload): it walks the
 * same edge as the server ({@link EatFront}) a few ticks ahead, reads each block before the server takes it, and keeps a
 * share of them (as many as the particle setting allows) flying into the hole, each leaving exactly when the schedule
 * says it goes. HoleArt draws them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class HoleEatClient {
    /** A block flying in: where it was, what it was (and its colour from afar), the game time it left, its flight. */
    public record Flyer(Vec3 from, BlockState state, float[] color, double left, float flight, int turn, int seed) {}

    /** How many ticks ahead of the schedule it reads blocks (so they are read before the server's change arrives). */
    private static final int AHEAD = 3;
    /** The most blocks flying at once. */
    private static final int MOST = 900;

    private static Vec3 core = Vec3.ZERO;
    private static long start = -1;
    private static float[] schedule = new float[0];
    private static @Nullable EatFront front;
    private static @Nullable ClientLevel frontLevel;
    private static final List<Flyer> FLYING = new ArrayList<>();
    private static final List<Candidate> MET = new ArrayList<>();
    private static int turn;

    private record Candidate(BlockPos pos, BlockState state, double distance) {}

    private HoleEatClient() {}

    /** The server's word: it eats from game time {@code start} to {@code schedule} round {@code core} (-1: it stopped). */
    public static void eat(Vec3 core, long start, float[] schedule) {
        HoleEatClient.core = core;
        HoleEatClient.start = start;
        HoleEatClient.schedule = schedule;
        front = null;
        if (start < 0) FLYING.clear();
    }

    /** The blocks flying in now, and the heart they fly to. */
    public static List<Flyer> flying() { return FLYING; }
    public static Vec3 core() { return core; }
    /** The game tick it began (or begins) eating, or -1; and how long it takes, in ticks. */
    public static long start() { return start; }
    public static float length() { return HoleGeometry.length(schedule); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !level.dimension().equals(Level.END)) { if (start >= 0 || !FLYING.isEmpty()) forget(); return; }
        if (start < 0 || schedule.length == 0) return;
        long now = level.getGameTime();
        float ticks = now - start;
        if (front == null || frontLevel != level) {
            front = new EatFront(core, level.getMinBuildHeight(), level.getMaxBuildHeight(), null);
            frontLevel = level;
            // Come in after it began: what has already gone is not drawn again.
            if (ticks > 0) front.skip(HoleGeometry.eatenTo(schedule, ticks));
        }
        FLYING.removeIf(f -> now > f.left() + f.flight() + 1);
        if (front.passedAll()) return;
        double to = HoleGeometry.eatenTo(schedule, ticks + AHEAD);
        MET.clear();
        front.advance(level, to, (pos, d) -> {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) MET.add(new Candidate(pos.immutable(), state, d));
        });
        if (MET.isEmpty()) return;
        ParticleStatus setting = mc.options.particles().get();
        int budget = setting == ParticleStatus.ALL ? 14 : setting == ParticleStatus.DECREASED ? 7 : 3;
        // An even share of what goes this tick, spread along the edge.
        float stride = Math.max(1, MET.size() / (float) budget);
        turn++;
        for (float i = (turn * .37F) % stride; i < MET.size() && FLYING.size() < MOST; i += stride) {
            Candidate c = MET.get((int) i);
            Vec3 from = Vec3.atCenterOf(c.pos());
            int seed = c.pos().hashCode();
            int color = c.state().getMapColor(level, c.pos()).col;
            FLYING.add(new Flyer(from, c.state(), com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb(color == 0 ? 0x6E6A5A : color),
                    start + (double) HoleGeometry.leaves(schedule, c.distance()), HoleGeometry.flight(c.distance()), (seed & 1) == 0 ? 1 : -1, seed));
        }
    }

    private static void forget() { start = -1; schedule = new float[0]; front = null; frontLevel = null; FLYING.clear(); }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { forget(); }
}
