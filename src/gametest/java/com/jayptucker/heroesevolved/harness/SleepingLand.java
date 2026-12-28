package com.jayptucker.heroesevolved.harness;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Wakes the land a test puts a creature on. Only the chunks under a test's plot are held for it. A creature further out is there, but as
 * long as its chunk hasn't been let in nothing finds it ({@code getEntitiesOfClass} skips it), and it doesn't tick. Whether it has been by
 * then depends on where the plot ends in its chunk and how busy the machine is, so such a test passed for months and then failed on somebody
 * else's change (a Frost Bolt at a cow thirty blocks out, December 2026). So when a test's own code adds a creature on land that isn't
 * awake, the land is held first, as {@link LoadedGround#hold} does it, and the test goes on.
 * <p>
 * Left alone: what the mod adds by itself, even while a test calls it (that is what is being tested), and other dimensions, whose chunks the
 * runner doesn't let go of after a batch. Those are {@code ASLEEP} lines in the results, which tools/test.py shows under a test that failed.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SleepingLand {
    private record Placed(Entity who, ServerLevel level, String where) { }

    private static final List<Placed> PLACED = new ArrayList<>();
    private static final Set<String> TOLD = new HashSet<>();

    private SleepingLand() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void joins(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(level.getServer() instanceof GameTestServer server)
                || !(event.getEntity() instanceof LivingEntity who) || who instanceof Player || level.isPositionEntityTicking(who.blockPosition()))
            return;
        List<StackWalker.StackFrame> ours = StackWalker.getInstance().walk(frames -> frames.filter(f -> f.getClassName().startsWith("com.jayptucker.")
                && !f.getClassName().startsWith(SleepingLand.class.getName())).toList());
        List<StackWalker.StackFrame> tests = ours.stream().filter(f -> f.getClassName().contains("GameTests")).toList();
        if (tests.isEmpty()) return;
        BlockPos at = who.blockPosition();
        if (level == server.overworld() && ofATest(ours.getFirst())) {
            level.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
            if (LoadedGround.ticking(level, at)) return;
        }
        PLACED.add(new Placed(who, level, place(tests.getLast())));
    }

    /** At the end of the tick, so a test that holds the land straight after is left out. */
    @SubscribeEvent
    public static void tickOver(ServerTickEvent.Post event) {
        if (PLACED.isEmpty()) return;
        for (Placed p : PLACED)
            if (!p.level.isPositionEntityTicking(p.who.blockPosition()) && TOLD.add(p.where))
                TestRunHarness.write("ASLEEP\t" + p.where + "\t" + EntityType.getKey(p.who.getType()).getPath());
        PLACED.clear();
    }

    /** Before another run on a server that stayed up. */
    static void again() { TOLD.clear(); }

    /** The class is a test's or a test's helper ({@code FirstTownTestSupport}), not the mod's. */
    private static boolean ofATest(StackWalker.StackFrame frame) { return frame.getClassName().contains("Test"); }

    /** {@code Class.method:line}. */
    private static String place(StackWalker.StackFrame frame) {
        String method = frame.getMethodName(), type = frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1);
        if (method.startsWith("lambda$")) method = method.substring(7, method.lastIndexOf('$'));
        int inner = type.indexOf('$');
        return (inner < 0 ? type : type.substring(0, inner)) + "." + method + ":" + frame.getLineNumber();
    }
}
