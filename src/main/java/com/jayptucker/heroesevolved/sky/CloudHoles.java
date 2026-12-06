package com.jayptucker.heroesevolved.sky;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.CloudHolePayload;
import com.jayptucker.heroesevolved.network.CloudHolePayload.Style;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Holes in the clouds (Trello #221): a shot fired at the sky punches through where it crosses the clouds, a nuke or a
 * great meteor tears a wide hole and shoves the cloud into a ring round it, and a tornado clears an eye above itself.
 * (Flying through a cloud is seen by each client from the flyers' own movement: {@code client/sky/ClientCloudHoles}.)
 * <p>
 * The one question "does this tear the clouds" is asked here: {@link #cue} sorts the visual cues every power already
 * sends ({@code AbilityEffects.send}, {@code SetPiecePayload.sendSeeded}) by the tables below, and the tornado, meteor
 * and admin paths call {@link #blast}, {@link #shot} and {@link #storm}. The server only says where the hole runs; each
 * client cuts the part that crosses its own clouds, vanilla's or Create: Sky's.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CloudHoles {
    private CloudHoles() {}

    /** How far off a viewer still sees a hole: about as far as either renderer draws its clouds. */
    public static final double REACH = 768;
    /** How steeply a shot must climb to reach the clouds: about 40 degrees above level. */
    public static final double STEEP = 0.64;
    /** How far past its end a shot at the sky carries up through the clouds, in blocks. */
    public static final double SHOT_CARRY = 640;
    /** Lifetimes in ticks (the hole opens, keeps widening, drifts with the wind, then fills back in over its last third). */
    public static final int SHOT_LIFE = 1200, STORM_LIFE = 600, BLAST_LIFE = 2400, NUKE_LIFE = 3600;
    /** How often one source may tear the sky again, in ticks: held beams and tornadoes are re-sent every few ticks. */
    public static final int SHOT_EVERY = 30, STORM_EVERY = 40;

    /** A shot's two sizes: the hole it starts as and the one it widens to, in blocks. */
    private record Size(float r0, float r1) {}
    private static final Size LIGHT = new Size(6, 22), HEAVY = new Size(10, 34);

    /** Cues drawn from a hand to where they end: aimed steeply at the sky, they carry on up through the clouds. */
    private static final Map<Kind, Size> SHOT_KINDS = new EnumMap<>(Kind.class);
    private static final Map<Piece, Size> SHOT_PIECES = new EnumMap<>(Piece.class);
    /** Cues that are a nuclear-scale blast: a wide hole straight up with its cloud shoved into a ring. */
    private static final Set<Kind> NUKE_KINDS = EnumSet.of(Kind.NUCLEAR_SHOCKWAVE);
    private static final Set<Piece> NUKE_PIECES = EnumSet.of(Piece.WITHER_DETONATE);
    /** Cues that are a burst where they happen (a sonic boom): a round hole along their path, ringed by the cloud it threw out. */
    private static final Set<Piece> BURST_PIECES = EnumSet.of(Piece.FLIGHT_BARRIER);
    /** A burst's hole: from 8 blocks it widens to 30 in 3 seconds, and fills in after 45. */
    public static final int BURST_LIFE = 900;

    static {
        for (Kind k : new Kind[]{Kind.QUAKE_BEAM, Kind.ELECTRIC_ARC, Kind.ELECTRIC_STREAM, Kind.CRYO_BOLT, Kind.FIRE_BOLT,
                Kind.FIRE_STREAM, Kind.BLUE_FLAME, Kind.RADIATION_BEAM, Kind.FLIGHT_PRESSURE_WAVE, Kind.CRYO_RIME_STREAM,
                Kind.SPEED_BOLT, Kind.SONIC_WAVE})
            SHOT_KINDS.put(k, LIGHT);
        for (Kind k : new Kind[]{Kind.NUCLEAR_RAY, Kind.ELECTRIC_SKY_BOLT, Kind.FLIGHT_SKYBURST, Kind.PYRO_LANCE})
            SHOT_KINDS.put(k, HEAVY);
        for (Piece p : new Piece[]{Piece.PYRO_SPEAR, Piece.PYRO_BREATH, Piece.RAD_BEAM, Piece.ELECTRO_ARC, Piece.ELECTRO_CURRENT,
                Piece.SONIC_SCREAM, Piece.SONIC_SHRIEK, Piece.VIBE_STREAM, Piece.CRYO_BLAST, Piece.FORCE_PUSH})
            SHOT_PIECES.put(p, LIGHT);
        for (Piece p : new Piece[]{Piece.PYRO_LANCE, Piece.RAD_LANCE, Piece.ELECTRO_STRIKE, Piece.ELECTRO_LANCE, Piece.FLIGHT_SKYBURST})
            SHOT_PIECES.put(p, HEAVY);
    }

    /** Source key -> game time it last tore the sky (throttles re-sent cues). */
    private static final Map<Long, Long> RECENT = new HashMap<>();
    private static int sent;
    private static String last = "none yet";
    /** The last holes torn (newest last), for the admin console and the tests. */
    private static final java.util.ArrayDeque<CloudHolePayload> TORN = new java.util.ArrayDeque<>();

    // ---------------------------------------------------------------- the cues every power already sends

    /** An {@code AbilityEffects} cue went out: does it tear the clouds? */
    public static void cue(ServerLevel level, Kind kind, Vec3 origin, Vec3 target, double scale) {
        if (NUKE_KINDS.contains(kind)) { blast(level, origin, scale, true); return; }
        Size size = SHOT_KINDS.get(kind);
        if (size != null) aimed(level, kind.ordinal(), origin, target, size);
    }

    /** A set piece went out: does it tear the clouds? */
    public static void cue(ServerLevel level, Piece piece, Vec3 origin, Vec3 target, float scale) {
        if (NUKE_PIECES.contains(piece)) { blast(level, target, scale, true); return; }
        if (BURST_PIECES.contains(piece)) { burst(level, origin, target.subtract(origin)); return; }
        Size size = SHOT_PIECES.get(piece);
        if (size != null) aimed(level, 4096 + piece.ordinal(), origin, target, size);
    }

    private static void aimed(ServerLevel level, int source, Vec3 origin, Vec3 target, Size size) {
        Vec3 run = target.subtract(origin);
        double length = run.length();
        if (length < 2 || run.y / length < STEEP) return;
        long key = ((long) source << 40) ^ ((long) Mth.floor(origin.x / 8) << 20) ^ Mth.floor(origin.z / 8);
        if (!due(level, key, SHOT_EVERY)) return;
        shot(level, origin, target, size.r0, size.r1);
    }

    // ---------------------------------------------------------------- the three kinds of hole

    /**
     * A shot that climbs from {@code from} toward {@code to}: carried on {@link #SHOT_CARRY} blocks past its end, it
     * punches a narrow hole wherever that line crosses the clouds.
     */
    public static void shot(ServerLevel level, Vec3 from, Vec3 to, float r0, float r1) {
        Vec3 dir = to.subtract(from).normalize();
        send(level, new CloudHolePayload(Style.CLEAR.ordinal(), from, to.add(dir.scale(SHOT_CARRY)), r0, r1, 240, SHOT_LIFE),
                "shot at the sky from " + at(from));
    }

    /**
     * A blast of {@code radius} blocks at {@code at} tears the clouds straight above it, wider than the blast itself;
     * {@code ring} (a nuke, a great meteor, the Wither's star) also shoves the cloud it cleared into a ring round the hole.
     */
    public static void blast(ServerLevel level, Vec3 at, double radius, boolean ring) {
        float r1 = (float) Mth.clamp(radius * 2.5, 40, 180);
        send(level, new CloudHolePayload((ring ? Style.RING : Style.CLEAR).ordinal(), column(at, -1), column(at, 1),
                r1 * .3F, r1, 140, ring ? NUKE_LIFE : BLAST_LIFE), (ring ? "shockwave" : "blast") + " at " + at(at));
    }

    /**
     * A burst at {@code at} heading along {@code heading} (a sonic boom): a short round hole along that line, thrown out
     * into a ring round it. Out of the clouds it cuts nothing, as every hole only cuts the clouds it crosses.
     */
    public static void burst(ServerLevel level, Vec3 at, Vec3 heading) {
        Vec3 dir = heading.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : heading.normalize();
        send(level, new CloudHolePayload(Style.RING.ordinal(), at.subtract(dir.scale(6)), at.add(dir.scale(6)), 8, 30, 60, BURST_LIFE),
                "burst at " + at(at));
    }

    /**
     * A tornado of {@code radius} at {@code at}, owned by entity {@code owner}, clears an eye in the clouds over itself;
     * re-sent while it runs (at most every {@link #STORM_EVERY} ticks), so the eye follows it and closes behind.
     */
    public static void storm(ServerLevel level, int owner, Vec3 at, double radius) {
        if (!due(level, 0x5707L << 44 ^ owner, STORM_EVERY)) return;
        float r1 = (float) Mth.clamp(radius * 1.6 + 12, 20, 90);
        send(level, new CloudHolePayload(Style.CLEAR.ordinal(), column(at, -1), column(at, 1), r1 * .5F, r1, 200, STORM_LIFE),
                "storm's eye at " + at(at));
    }

    /** Fills every hole in every viewer's sky at once (the admin console's Clear). */
    public static int clear(MinecraftServer server) {
        int n = server.getPlayerList().getPlayerCount();
        CloudHolePayload wipe = new CloudHolePayload(Style.WIPE.ordinal(), Vec3.ZERO, Vec3.ZERO, 0, 0, 0, 0);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) PacketDistributor.sendToPlayer(p, wipe);
        RECENT.clear();
        return n;
    }

    /** For the admin console: how many holes have been torn since the server started, and the last one. */
    public static String describe() {
        return sent + " hole(s) torn since the server started; last: " + last + ".";
    }

    /** The last holes torn on this server, oldest first (at most 32). */
    public static java.util.List<CloudHolePayload> recent() {
        return java.util.List.copyOf(TORN);
    }

    // ---------------------------------------------------------------- sending

    /** Whether this world has a sky to tear: the Nether and anything else with a ceiling, or no sky light, has none. */
    public static boolean hasSky(ServerLevel level) {
        return level.dimensionType().hasSkyLight() && !level.dimensionType().hasCeiling();
    }

    private static void send(ServerLevel level, CloudHolePayload hole, String what) {
        if (!hasSky(level)) return;
        sent++;
        last = what;
        if (TORN.size() >= 32) TORN.removeFirst();
        TORN.addLast(hole);
        Vec3 mid = hole.a().add(hole.b()).scale(.5);
        for (ServerPlayer viewer : level.players()) {
            // Horizontal distance to the hole's line, so a column's height or a long shot never hides it.
            double dx = viewer.getX() - Mth.clamp(viewer.getX(), Math.min(hole.a().x, hole.b().x), Math.max(hole.a().x, hole.b().x));
            double dz = viewer.getZ() - Mth.clamp(viewer.getZ(), Math.min(hole.a().z, hole.b().z), Math.max(hole.a().z, hole.b().z));
            if (dx * dx + dz * dz <= REACH * REACH || viewer.position().distanceToSqr(mid) <= REACH * REACH)
                PacketDistributor.sendToPlayer(viewer, hole);
        }
    }

    private static boolean due(ServerLevel level, long key, int every) {
        long now = level.getGameTime();
        if (RECENT.size() > 512) RECENT.values().removeIf(t -> now - t > 200 || t > now);
        Long was = RECENT.get(key);
        if (was != null && now - was < every && now >= was) return false;
        RECENT.put(key, now);
        return true;
    }

    /** The bottom ({@code -1}) or top ({@code 1}) of a column through the whole sky above and below {@code at}. */
    private static Vec3 column(Vec3 at, int end) {
        return new Vec3(at.x, end < 0 ? at.y - 64 : 2048, at.z);
    }

    private static String at(Vec3 v) {
        return Mth.floor(v.x) + ", " + Mth.floor(v.y) + ", " + Mth.floor(v.z);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        RECENT.clear();
        TORN.clear();
        sent = 0;
        last = "none yet";
    }
}
