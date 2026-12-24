package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.TimeFlowPayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * How fast time runs where, and who moves through it faster than the world. Every slowed- or stopped-time field
 * (Between Seconds, Still World, a speedster's Perception) is gathered here into one picture, which the clients get as
 * one small {@link TimeFlowPayload}: rain, particles, lit fuses, the dust lifted off the ground, the rings fast things
 * leave in thick air and the blur of anyone moving through it are all drawn from it.
 * <p>
 * The rules that belong to slowed time as a whole live here too: a speedster at speed is dragged (as if running in
 * water) rather than frozen or left free, and a fuse burns slowly enough to be answered.
 */
public final class TimeFlow {
    /** A speedster running in slowed time keeps this share of their speed: still fast, but the air is thick as water. */
    public static final double DRAG_SLOW = 0.55;
    /** And in stopped time, where it is thicker still. */
    public static final double DRAG_STOP = 0.4;
    /** In slowed time a fuse (a swelling creeper, lit TNT) burns at most once every this many ticks: six times slower. */
    public static final int FUSE_INTERVAL = 6;
    /** How someone moving faster than the world looks: not at all, a speedster's gold, or a time traveller's amber. */
    public static final int NONE = 0, SPEED = 1, TIME = 2;
    /**
     * What a field is of: a time traveller's or a speedster's, or a Redshift's held light ({@code redshift/SlowLight}):
     * small, never server-wide, one of several circles along a road, ember instead of amber, and without the blocks. Or a time
     * traveller's with a reach of its own, whatever the server's is (Held Breath, the Thirteenth Hour, slow air that goes with them).
     */
    public static final int TIMES = 0, LIGHT = 1, OWN = 2;
    /** A refresh, so a player who logs in, changes world or lost a packet catches up. */
    private static final int REFRESH = 20;

    /** How far a field reaches ({@code fieldReach} in the config): an area round where it began, or the whole server. */
    public enum Reach { AREA, SERVER }

    /** Which other players a field catches ({@code fieldsCatchPlayers}): all, only those the caster could hurt, or none. */
    public enum Catches { ALWAYS, PVP, NEVER }

    /**
     * One field: whose, where it began (it stays there until it ends), how far it reaches and how slow (an interval of 0
     * is stopped).
     */
    public record Field(UUID owner, int ownerEntity, ResourceKey<Level> dimension, Vec3 center, double radius, int interval, int kind) {
        public Field(UUID owner, int ownerEntity, ResourceKey<Level> dimension, Vec3 center, double radius, int interval) {
            this(owner, ownerEntity, dimension, center, radius, interval, TIMES);
        }
        public boolean stopped() { return interval == 0; }
    }

    /** Fields reach every entity and player on the server, in every world, instead of an area. */
    public static boolean serverWide() { return HeroesEvolvedConfig.COMMON.timeFieldReach.get() == Reach.SERVER; }

    /** How far Between Seconds and Still World reach across the ground, kept to an area. */
    public static double radius() { return HeroesEvolvedConfig.COMMON.timeFieldRadius.get(); }

    /** How far a speedster's Perception reaches across the ground, kept to an area. */
    public static double perceptionRadius() { return HeroesEvolvedConfig.COMMON.timeFieldPerceptionRadius.get(); }

    /**
     * The one reach question every field asks: does a field begun at {@code center} in {@code dimension} reach {@code at}
     * in {@code level}? Server-wide, anywhere. Kept to an area, the same world and within {@code radius} across the
     * ground, at any height, so flying up or digging down never takes anyone out of it. Each service once kept its own
     * copy (a sphere of 50 here, 64 blocks for the chat hints there).
     */
    public static boolean reaches(ResourceKey<Level> dimension, Vec3 center, double radius, Level level, Vec3 at) {
        return serverWide() || level.dimension().equals(dimension) && within(center, radius, at.x, at.z);
    }

    /**
     * Whether a move from {@code start} to {@code end} touches the field, so a shot fast enough to cross its edge in one
     * tick is still caught at the edge.
     */
    public static boolean crosses(ResourceKey<Level> dimension, Vec3 center, double radius, Level level, Vec3 start, Vec3 end) {
        if (serverWide()) return true;
        if (!level.dimension().equals(dimension)) return false;
        if (within(center, radius, start.x, start.z)) return true;
        double px = end.x - start.x, pz = end.z - start.z, length = px * px + pz * pz;
        if (length < 1e-12) return false;
        double along = Math.clamp(((center.x - start.x) * px + (center.z - start.z) * pz) / length, 0, 1);
        return within(center, radius, start.x + px * along, start.z + pz * along);
    }

    /** Within {@code radius} of {@code center} across the ground: the area's shape, which the clients ask too. */
    public static boolean within(Vec3 center, double radius, double x, double z) {
        double dx = x - center.x, dz = z - center.z;
        return dx * dx + dz * dz <= radius * radius;
    }

    /**
     * Whether {@code player} moves freely through {@code owner}'s field by the server's {@code fieldsCatchPlayers}: never
     * with ALWAYS, always with NEVER, and with PVP whoever the owner may not harm ({@link Allies#spares}: an ally, or
     * anyone while PvP is off). A spared player is made the owner's guest ({@link TemporalSharing#spare}).
     */
    public static boolean spares(ServerPlayer owner, ServerPlayer player) {
        if (owner == player) return false;
        return switch (HeroesEvolvedConfig.COMMON.timeFieldsCatchPlayers.get()) {
            case ALWAYS -> false;
            case NEVER -> true;
            case PVP -> Allies.spares(owner, player);
        };
    }

    private static TimeFlowPayload last;
    private static long lastSent;
    /** Every live field, gathered once a server tick for the place question (block ticks ask thousands of times a tick). */
    private static List<Field> placed = List.of();
    private static int placedTick = -1;
    private static MinecraftServer placedServer;

    private TimeFlow() {}

    /** Every live field on the server. */
    public static List<Field> fields(MinecraftServer server) {
        List<Field> fields = new ArrayList<>();
        TimeSlowService.describe(server, fields);
        TimeStopService.describe(server, fields);
        AdvancedTechniques.describe(fields);
        com.jayptucker.heroesevolved.redshift.SlowLight.describe(fields);
        return fields;
    }

    /**
     * Time's interval at a place, for what isn't a creature: block ticks, machines, growth, blasts. 1 where time runs,
     * {@code n} where a field slows it to one tick in {@code n} (the slowest field there), 0 where it is stopped. The same
     * reach as every other question ({@link #reaches}), from the fields gathered once a tick.
     */
    public static int interval(ServerLevel level, double x, double z) { return interval(level, x, z, true); }

    /** As above for blocks and machines, which held light passes over too quickly to slow. */
    public static int blocks(ServerLevel level, double x, double z) { return interval(level, x, z, false); }

    private static int interval(ServerLevel level, double x, double z, boolean light) {
        if (!anyField(level.getServer())) return 1;
        int interval = 1;
        for (Field field : placed) {
            if (field.kind() == LIGHT && !light) continue;
            if (!(serverWide() && field.kind() == TIMES || level.dimension().equals(field.dimension()) && within(field.center(), field.radius(), x, z))) continue;
            if (field.stopped()) return 0;
            interval = Math.max(interval, field.interval());
        }
        return interval;
    }

    /** Whether any field is live on the server this tick, from the same once-a-tick gathering as {@link #interval}. */
    public static boolean anyField(MinecraftServer server) {
        if (placedServer != server || placedTick != server.getTickCount()) {
            placed = fields(server);
            placedTick = server.getTickCount();
            placedServer = server;
        }
        return !placed.isEmpty();
    }

    /**
     * Whether what sits at {@code pos} (a machine, a random tick) misses this tick: always where time is stopped, and
     * all but one tick in {@code n} where it is slowed, staggered by place so a field's machines don't all run at once.
     */
    public static boolean skips(ServerLevel level, net.minecraft.core.BlockPos pos) {
        int interval = blocks(level, pos.getX() + 0.5, pos.getZ() + 0.5);
        if (interval == 1) return false;
        return interval == 0 || Math.floorMod(level.getGameTime() + pos.hashCode(), interval) != 0;
    }

    /** Forgets the fields gathered for the place question (a field started or ended mid-tick, a test resets). */
    public static void regather() { placedTick = -1; }

    /** The admin console's line: the settings, then each live field (whose, stopped or how slow, where, how far). */
    public static String status(MinecraftServer server) {
        StringBuilder out = new StringBuilder(serverWide() ? "Reach: whole server. "
                : "Reach: " + Math.round(radius()) + " blocks round where each began (Perception "
                + Math.round(perceptionRadius()) + "). ");
        out.append("Catches players: ").append(HeroesEvolvedConfig.COMMON.timeFieldsCatchPlayers.get()).append(". ");
        List<Field> fields = fields(server);
        if (fields.isEmpty()) return out.append("No field is running.").toString();
        out.append(fields.size()).append(" running:");
        for (int i = 0; i < Math.min(fields.size(), 4); i++) {
            Field field = fields.get(i);
            ServerPlayer owner = owner(server, field);
            out.append(i == 0 ? " " : "; ").append(owner == null ? "someone offline" : owner.getName().getString())
                    .append(field.stopped() ? " stopped" : " slowed to 1/" + field.interval())
                    .append(" at ").append(net.minecraft.core.BlockPos.containing(field.center()).toShortString())
                    .append(" in ").append(field.dimension().location().getPath());
        }
        if (fields.size() > 4) out.append("; and ").append(fields.size() - 4).append(" more");
        out.append('.');
        int held = TimeBlasts.held(), going = TimeBlasts.going();
        if (held + going > 0) out.append(" Blasts: ").append(held).append(" held, ").append(going).append(" going off slowly.");
        return out.toString();
    }

    /** Whether {@code player} holds any field: Between Seconds, Still World or Perception. */
    public static boolean holds(ServerPlayer player) {
        return TimeSlowService.hasActiveField(player) || TimeStopService.hasActiveField(player)
                || AdvancedTechniques.perceiving(player) || com.jayptucker.heroesevolved.redshift.SlowLight.holds(player);
    }

    /** Ends every field {@code player} holds, with its closing cue (an operator calling time); true if there was one. */
    public static boolean end(ServerPlayer player) {
        if (!holds(player)) return false;
        TimeStopService.stop(player);
        TimeSlowService.stop(player);
        AdvancedTechniques.stopPerception(player);
        com.jayptucker.heroesevolved.redshift.SlowLight.end(player);
        return true;
    }

    /** Ends every field on the server whose owner can be found; how many owners lost theirs. */
    public static int endAll(MinecraftServer server) {
        int ended = 0;
        for (Field field : fields(server)) {
            ServerPlayer player = owner(server, field);
            if (player != null && end(player)) ended++;
        }
        return ended;
    }

    /**
     * A field's owner: online, or (a game-test or another mod's fake player) the entity in the field's world, or the
     * player each service kept as it began the field (a fake player is in neither).
     */
    static ServerPlayer owner(MinecraftServer server, Field field) {
        ServerPlayer listed = server.getPlayerList().getPlayer(field.owner());
        if (listed != null) return listed;
        var level = server.getLevel(field.dimension());
        if (level != null && level.getEntity(field.owner()) instanceof ServerPlayer player) return player;
        ServerPlayer kept = TimeSlowService.owner(server, field.owner());
        if (kept == null) kept = TimeStopService.owner(server, field.owner());
        if (kept == null) kept = AdvancedTechniques.perceiver(field.owner());
        return kept != null ? kept : com.jayptucker.heroesevolved.redshift.SlowLight.owner(field.owner());
    }

    /** Who holds a field, by id: online, or (a game test's, another mod's fake player) kept by the service that began it. Null if neither. */
    static ServerPlayer ownerOf(MinecraftServer server, UUID id) {
        for (Field field : fields(server)) if (field.owner().equals(id)) return owner(server, field);
        return server.getPlayerList().getPlayer(id);
    }

    /** A speedster, or a Mimic channeling one. */
    public static boolean speedster(ServerPlayer player) {
        if (SpeedService.awakened(player)) return true;
        return ModAbilities.SUPERSPEED_ID.equals(MimicryService.channel(player));
    }

    /** At speed: the run's stride is on, not a speedster standing about. */
    public static boolean running(ServerPlayer player) {
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(SpeedService.STRIDE);
    }

    public static boolean slowedAround(ServerPlayer player) {
        return TimeSlowService.reaches(player) || AdvancedTechniques.perceptionReaches(player);
    }

    public static boolean stoppedAround(ServerPlayer player) { return TimeStopService.reaches(player); }

    /**
     * The share of their speed a running speedster keeps in someone else's slowed or stopped time. Their own Perception
     * never drags at them: starting it must not feel like Accelerate switching off (Trello, November 2026). 1 for
     * everyone else, who is slowed by the field's own rule instead.
     */
    public static double drag(ServerPlayer player) {
        // Another Redshift at a run wades through held light too; in stopped time light doesn't move, so neither do they.
        boolean light = com.jayptucker.heroesevolved.redshift.RedshiftService.running(player);
        if (!light && (!speedster(player) || !running(player))) return 1;
        Field held = holding(player);
        return held == null || light && held.stopped() ? 1 : held.stopped() ? DRAG_STOP : DRAG_SLOW;
    }

    /**
     * The field that holds {@code player}: someone else's (never their own), reaching where they stand, whose owner they
     * don't move with (a guest, invited, spared or joined, moves freely in it). Stopped time first, then the slowest.
     * Null when no field holds them. A runner is dragged by it ({@link #drag}), and a time user may join it with their
     * own slow or stop ({@link TemporalSharing#press}). Two fields at once are two answers: the one they stand in wins.
     */
    public static Field holding(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return null;
        Field strongest = null;
        for (Field field : fields(player.getServer())) {
            if (field.owner().equals(player.getUUID()) || TemporalSharing.movesWith(field.owner(), player)
                    || !(field.kind() != TIMES ? player.level().dimension().equals(field.dimension()) && within(field.center(), field.radius(), player.getX(), player.getZ())
                            : reaches(field.dimension(), field.center(), field.radius(), player.level(), player.position()))
                    || field.kind() == LIGHT && owner(player.getServer(), field) instanceof ServerPlayer runner && com.jayptucker.heroesevolved.redshift.SlowLight.spares(runner, player)) continue;
            if (strongest == null || field.stopped() && !strongest.stopped()
                    || !strongest.stopped() && !field.stopped() && field.interval() > strongest.interval()) strongest = field;
        }
        return strongest;
    }

    /**
     * Who moves faster than the world round them, and how they look doing it: whoever holds a field, a guest sharing
     * one, and any speedster at speed. Everyone else in a field is slowed (or stopped) with it.
     */
    public static int style(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || !(slowedAround(player) || stoppedAround(player))) return NONE;
        boolean speedster = speedster(player);
        boolean free = TimeSlowService.hasActiveField(player) || TimeStopService.hasActiveField(player)
                || AdvancedTechniques.perceiving(player) || TemporalSharing.shared(player) || speedster && running(player);
        if (!free) return NONE;
        return speedster ? SPEED : TIME;
    }

    /**
     * How {@code player} shows in the picture: null if they move with the world, else their style and, for a time
     * traveller's guest standing in that traveller's own field, the traveller, under whose clock they move (their clients
     * draw it under the guest's feet). A guest who walks out of the field, or whose host's field ends, loses it.
     */
    public static TimeFlowPayload.Mover mover(List<Field> fields, ServerPlayer player) {
        int style = style(player);
        if (style == NONE) return null;
        ServerPlayer host = TemporalSharing.host(player);
        boolean inside = false;
        if (host != null)
            for (Field field : fields)
                if (field.owner().equals(host.getUUID()) && field.interval() != 1
                        && reaches(field.dimension(), field.center(), field.radius(), player.level(), player.position())) inside = true;
        return new TimeFlowPayload.Mover(player.getId(), style, inside ? host.getId() : -1);
    }

    /** A fuse's interval in a field of {@code interval}: never quicker than {@link #FUSE_INTERVAL} once time is slowed. */
    public static int fuse(int interval) {
        return interval > 1 ? Math.max(interval, FUSE_INTERVAL) : interval;
    }

    /** Sends the picture when it changes (a field starts or ends, someone starts or stops moving through it), and once a second. */
    public static void tick(MinecraftServer server) {
        List<Field> fields = fields(server);
        if (fields.isEmpty() && last == null) return;
        List<TimeFlowPayload.Mover> movers = new ArrayList<>();
        if (!fields.isEmpty())
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                TimeFlowPayload.Mover mover = mover(fields, player);
                if (mover != null) movers.add(mover);
            }
        TimeFlowPayload payload = TimeFlowPayload.of(serverWide(), fields, movers);
        long now = server.overworld().getGameTime();
        if (payload.sameAs(last) && now - lastSent < REFRESH) return;
        // Nothing left: one empty picture clears every client, then nothing more is sent until time bends again.
        last = fields.isEmpty() ? null : payload;
        lastSent = now;
        PacketDistributor.sendToAllPlayers(payload);
    }

    /** A player who joins (or arrives from another world) is told at once. */
    public static void catchUp(ServerPlayer player) {
        if (last != null) PacketDistributor.sendToPlayer(player, last);
    }

    public static void clear() { last = null; lastSent = 0; placed = List.of(); placedTick = -1; placedServer = null; }
}
