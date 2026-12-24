package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.HoleEatPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.portal.DimensionTransition;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;

/**
 * The black hole eats the End (2.0 part one; docs/the-living-seal.md, "The black hole"): from a little after it opens,
 * every block round the island's heart ({@link HoleGeometry#eats}) is torn loose and flies into it, nearest first, until
 * nothing is left: the island, its pillars and exit portal, the gateways, whatever players built. It works to one
 * schedule ({@link HoleGeometry#schedule}, a steady pace of blocks a tick) that it sends to every client in the End, which
 * flies each block in as it goes (client/hole/HoleEatClient, HoleArt); the edge itself is {@link EatFront}. Loose things
 * (mobs, items, crystals) are hauled in as the edge passes them; a tamed or named creature is spat out at the world's
 * spawn instead. Anything left behind (a chunk that wasn't loaded as the edge passed, a traveller's arrival platform) is
 * swept up as it is found, for as long as the hole is open. What it eats never comes back (but the console can have the
 * island itself made anew: {@link EndIsland}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class HoleEater {
    private HoleEater() {}

    /** The chunks it eats stay loaded while it eats (village/VillageTickets): everything within 13 chunks of 0, 0. */
    private static final String TICKET = "heroesevolved:hole_eat";
    private static final int TICKET_REACH = (int) Math.ceil(HoleGeometry.EAT_RADIUS / 16) + 1;
    /** How often it sweeps up what was left behind, the most it takes a sweep, and how many of those it shows flying. */
    static final int SWEEP_EVERY = 20, SWEEP_MOST = 2000, SWEEP_SHOWN = 12;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static @Nullable EatFront front;
    /** Players this world's schedule has been sent to (since they came into the End). */
    private static final Set<UUID> TOLD = new HashSet<>();
    /** Tests only: eat nothing outside this box. */
    static @Nullable BoundingBox only;
    private static BlockPos lastEaten = BlockPos.ZERO;

    /** It begins eating at game time {@code at} (Sylar's death, an old world's scene, the console). */
    public static void begin(ServerLevel end, long at) {
        HoleData data = HoleData.get(end.getServer());
        if (!data.open()) return;
        data.eatFrom(at);
        front = null;
        TOLD.clear();
        if (only == null) VillageTickets.hold(end, BlockPos.ZERO, TICKET, TICKET_REACH);
        // MUSIC HOOK (the user's own cue): the hole begins to eat the End.
        HeroesEvolved.LOGGER.info("The black hole will eat the End from {}", at);
    }

    /** When the console's Eat was first pressed (it asks twice: what was built there never comes back). */
    private static long armed = -1000;
    /** How long a first press of Eat waits for the second, in ticks. */
    static final int ARMED_TICKS = 200;

    /** The console's Eat: pressed twice within {@link #ARMED_TICKS}, it begins eating now. */
    public static String beginNow(MinecraftServer server) {
        HoleData data = HoleData.get(server);
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return "There is no End.";
        if (!data.open()) return "There is no black hole: open it first.";
        if (data.eats()) return status(server);
        long now = server.overworld().getGameTime();
        if (now - armed > ARMED_TICKS) {
            armed = now;
            return "The island, its pillars, portals and gateways and everything built round them go into the hole. The island can be"
                    + " brought back; what was built there can't. Press Eat again within 10 s to begin.";
        }
        armed = -1000;
        begin(end, now);
        return "The black hole is eating the End now. Bring the island back makes the island anew afterwards, not what was built on it.";
    }

    /** The console's reset: it stops (what it ate stays gone), and clients stop drawing it. */
    static void reset(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end != null) for (ServerPlayer p : end.players()) if (TOLD.contains(p.getUUID()))
            PacketDistributor.sendToPlayer(p, new HoleEatPayload(Vec3.ZERO, -1, new float[0]));
        TOLD.clear();
        front = null;
        VillageTickets.release(TICKET);
    }

    /** A line for the console. */
    public static String status(MinecraftServer server) {
        HoleData data = HoleData.get(server);
        if (!data.eats()) return "It is not eating the End.";
        long now = server.overworld().getGameTime();
        if (now < data.eatFrom()) return "It begins eating the End in " + (data.eatFrom() - now) / 20 + " s.";
        if (data.eatDone() >= 0) return String.format(java.util.Locale.ROOT, "It has eaten the End: %,d blocks, nothing left.", data.eaten());
        float[] schedule = data.schedule();
        int percent = schedule == null ? 0 : Math.round(100 * Math.min(1, (now - data.eatFrom()) / Math.max(1, HoleGeometry.length(schedule))));
        return String.format(java.util.Locale.ROOT, "It is eating the End: %d%%, %,d blocks so far.", percent, data.eaten());
    }

    /** Whether it has eaten everything (and so pulls anyone who comes into the End straight in). */
    public static boolean eaten(MinecraftServer server) { return HoleData.get(server).eatDone() >= 0; }

    // ------------------------------------------------------------------
    // Every tick (from BlackHole's, while the hole is open)
    // ------------------------------------------------------------------

    static void tick(ServerLevel end, HoleData data, long now) {
        if (!data.eats()) return;
        boolean done = data.eatDone() >= 0;
        if (!done && only == null) VillageTickets.hold(end, BlockPos.ZERO, TICKET, TICKET_REACH);
        if (now < data.eatFrom()) return;
        EatFront edge = front(end, data);
        float[] schedule = data.schedule();
        if (schedule == null) {
            schedule = HoleGeometry.schedule(edge.census(end, (int) Math.ceil(HoleGeometry.farthest(data.at(), end.getMinBuildHeight(), end.getMaxBuildHeight()))));
            data.schedule(schedule);
            TOLD.clear();
            HeroesEvolved.LOGGER.info("The black hole eats the End over {} ticks", Math.round(HoleGeometry.length(schedule)));
            narrate(end, "endgame.heroesevolved.hole.eats");
        }
        tell(end, data);
        double to = HoleGeometry.eatenTo(schedule, now - data.eatFrom());
        int[] ate = {0};
        edge.advance(end, to, (pos, d) -> { if (eat(end, pos)) ate[0]++; });
        if (now % SWEEP_EVERY == 0) {
            int[] shown = {0};
            Vec3 core = data.at();
            edge.stragglers(end, to, SWEEP_MOST, (pos, d) -> {
                BlockState state = end.getBlockState(pos);
                if (!eat(end, pos)) return;
                ate[0]++;
                if (shown[0]++ < SWEEP_SHOWN) SetPiecePayload.sendSeeded(end, Piece.END_HOLE_BIT, Vec3.atCenterOf(pos), core, 1, null, 0, Block.getId(state));
            });
        }
        data.ate(ate[0]);
        if (ate[0] > 0 && only == null) data.bitten(true);
        loose(end, data.at(), to);
        if (!done) {
            sound(end, data.at(), now, ate[0]);
            if (to == Double.MAX_VALUE && edge.passedAll()) {
                data.eatDone(now);
                VillageTickets.release(TICKET);
                narrate(end, "endgame.heroesevolved.hole.eaten");
                HeroesEvolved.LOGGER.info("The black hole has eaten the End: {} blocks", data.eaten());
            }
        }
    }

    private static EatFront front(ServerLevel end, HoleData data) {
        if (front == null || !front.core().equals(data.at())) {
            front = new EatFront(data.at(), end.getMinBuildHeight(), end.getMaxBuildHeight(), only);
            // A restart (or a new edge) meets everything already behind it again: it is air now, or left behind.
        }
        return front;
    }

    /** One block gone, without a drop or a neighbour's update (everything round it goes too). */
    private static boolean eat(ServerLevel end, BlockPos pos) {
        if (only != null && !only.isInside(pos)) return false;
        BlockState state = end.getBlockState(pos);
        if (state.isAir()) return false;
        end.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
        lastEaten = pos.immutable();
        return true;
    }

    /** One line of narration, in chat, to everyone in the End (a beat of the scene, not a character speaking). */
    private static void narrate(ServerLevel end, String key) {
        for (ServerPlayer p : end.players())
            p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Sends the schedule to everyone in the End who hasn't had it (it is the same for all of them). */
    static void tell(ServerLevel end, HoleData data) {
        float[] schedule = data.schedule();
        if (schedule == null || !data.eats()) return;
        HoleEatPayload payload = null;
        for (ServerPlayer p : end.players()) {
            if (!TOLD.add(p.getUUID())) continue;
            if (payload == null) payload = new HoleEatPayload(data.at(), data.eatFrom(), schedule);
            PacketDistributor.sendToPlayer(p, payload);
        }
    }

    /** The tearing: stone breaking where it eats, a low rumble from its heart, the ground shaking. */
    private static void sound(ServerLevel end, Vec3 core, long now, int ate) {
        if (ate > 0 && now % 3 == 0)
            end.playSound(null, lastEaten, end.random.nextBoolean() ? SoundEvents.DEEPSLATE_BREAK : SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 3, .5F + end.random.nextFloat() * .3F);
        if (now % 40 == 0) {
            end.playSound(null, core.x, core.y, core.z, SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 6, .35F);
            CameraShakePayload.sendAround(end, core, 220, .12F, 40);
        }
    }

    // ------------------------------------------------------------------
    // Loose things
    // ------------------------------------------------------------------

    /** Everything loose the edge has passed is hauled in and gone; a tamed or named creature is spat out at spawn. */
    private static void loose(ServerLevel end, Vec3 core, double to) {
        if (end.getGameTime() % 2 != 0) return;
        List<Entity> all = StreamSupport.stream(end.getAllEntities().spliterator(), false).toList();
        for (Entity e : all) {
            if (e instanceof Player || e.isRemoved() || e.isPassenger() || e instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity) continue;
            if (!HoleGeometry.eats(e.getBlockX(), e.getBlockZ())) continue;
            Vec3 mid = e.position().add(0, e.getBbHeight() / 2, 0);
            double d = mid.distanceTo(core);
            if (only != null && d > 24) continue;
            if (d > to) continue;
            if (kept(e)) { spit(end, e); continue; }
            if (d <= HoleGeometry.CORE) {
                SetPiecePayload.sendSeeded(end, Piece.END_HOLE_TAKE, core, e.position(), .6F, null, 0, 2);
                e.ejectPassengers();
                e.discard();
                continue;
            }
            // Faster the farther behind the edge it is.
            double speed = Math.min(HoleGeometry.MAX_SPEED, .3 + (Math.min(to, d + 60) - d) * .03);
            Vec3 step = core.subtract(mid).normalize().scale(Math.min(d, speed * 2));
            e.setPos(e.position().add(step));
            e.setDeltaMovement(Vec3.ZERO);
            e.fallDistance = 0;
        }
    }

    /** A creature someone cares for (tamed, or given a name). */
    static boolean kept(Entity e) {
        return e instanceof OwnableEntity owned && owned.getOwnerUUID() != null || e.hasCustomName() || e instanceof Mob mob && mob.isLeashed();
    }

    private static void spit(ServerLevel end, Entity e) {
        ServerLevel overworld = end.getServer().overworld();
        BlockPos spawn = overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, overworld.getSharedSpawnPos());
        SetPiecePayload.sendSeeded(end, Piece.END_HOLE_TAKE, e.position(), e.position(), .5F, null, 0, 2);
        e.changeDimension(new DimensionTransition(overworld, Vec3.atBottomCenterOf(spawn), Vec3.ZERO, e.getYRot(), e.getXRot(), DimensionTransition.DO_NOTHING));
    }

    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { TOLD.remove(event.getEntity().getUUID()); }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent event) { TOLD.remove(event.getEntity().getUUID()); }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) { TOLD.remove(event.getEntity().getUUID()); }

    /** Another world (or a test's new state): forget the edge, and a first press of Eat, timed by the last world's clock. */
    static void forget() { front = null; TOLD.clear(); armed = -1000; }
}
