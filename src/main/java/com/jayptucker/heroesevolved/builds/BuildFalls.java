package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.hazard.HazardDamage;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.network.BuildFallPayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.LandingAhead;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.radiation.NuclearShields;
import com.jayptucker.heroesevolved.reborn.CrashSite;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.Scars;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Builds from the old world coming down in the new one (docs/falling-builds.md). Once whoever built one is on their feet
 * there and the pieces of the End are down, it falls out of the sky some way off, on open ground nobody has touched:
 * whole and burning as it comes (drawn by {@code client/effects/setpiece/BuildArt} from this clock), then a crater, and
 * the {@link Wreck} set down in it under the dust ({@link SetDown}). It comes once. A build still in the sky when the server
 * stops, or whose owner leaves before it starts, comes again later; one that has struck is finished first.
 * <p>
 * However big it is: finding it ground ({@link BuildGround}), breaking it up and drawing it are done off the server's thread,
 * and its ground is loaded, its picture sent and its blocks set down a little each tick.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildFalls {
    /** How long one that isn't great is in the sky, and how long clients get to build it before it starts down. */
    public static final int FALL = BuildGeometry.FALL, READY = 30;
    /** The first comes this long after its owner is up in the new world (after the End's pieces), the next as long after that. */
    static final int FIRST = 1400, NEXT = 900;
    /** How far from its owner it comes down, and how near anybody it never does. */
    static final int NEAR = 120, FAR = 260, NOBODY_WITHIN = 80;
    /** Ticks from its strike until its crater is dug (a great one digs none) and the wreck goes in. */
    static final int DUG = 14, DUSTY = 6;
    /** How long in each tick its ground may be looked over, and its wreck set down, in nanoseconds; and slices of its picture sent to each player. */
    private static final long LOOKED = 4_000_000, SET = 10_000_000;
    private static final int SENT = 2;
    /** Chunks whose light is sent again in a tick. */
    private static final int LIT = 6;
    /** How long its ground may take to load before it looks for other ground, in milliseconds. */
    private static final long PATIENCE = 60_000;
    /** How often at most a great one gets its tries back for ground that was taken while it looked. */
    private static final int REFUSED = 8;
    /** How far round a place somebody has built on it looks no more, in blocks. */
    private static final int SPOILT = 24;
    /** How far into the ground a great one's floor is driven. */
    private static final int DRIVEN = 2;
    /** How long it smokes, to be found by. */
    static final int SMOKES = 8400;

    enum Stage { READ, LOOK, LOAD, SKY, DIG, SET, LIGHT, DONE }

    static final class Fall {
        final ServerLevel level;
        /** The build it is, marked as down once it is; null for a test drop, which can be done again. */
        final @Nullable Builds.Build build;
        final ServerPlayer owner;
        final int id;
        private final CompletableFuture<@Nullable BuildCopy> reading;
        /** Its copy, once it is read; and how it looks as it comes. */
        BuildCopy copy;
        private CompletableFuture<BuildSky.Picture> picture;
        private int near, far;
        Stage stage = Stage.READ;
        @Nullable Vec3 land;
        /** Where it starts from. */
        @Nullable Vec3 from;
        int tries;
        /** The same, before it last began to look. */
        int before;
        /** How often it has been given them back, for ground that was taken while it looked. */
        private int refused;
        /** Whether what it found is dry land. */
        private boolean dry;
        /** Ground it was refused, for somebody had been there or something of the world's stands there: it doesn't look there again. */
        final List<BuildGround.Taken> spoilt = new ArrayList<>();
        @Nullable CompletableFuture<BuildGround.@Nullable Found> looking;
        @Nullable BuildGround.Claim claim;
        private @Nullable HeldChunks ground;
        long start, struck;
        /** How long it is in the sky. */
        int ticks = FALL;
        /** Who sees it come, and how much of its picture they have. */
        private List<ServerPlayer> seers = List.of();
        private int sent;
        private @Nullable CompletableFuture<SetDown.Sorted> breaking;
        @Nullable Wreck wreck;
        @Nullable SetDown setting;
        /** Who it struck and hasn't been hurt yet, players last. */
        private final List<LivingEntity> under = new ArrayList<>();
        /** Who was sent a piece of its ground while it was being changed, and when all of it is lit as it should be. */
        private final List<Sent> dark = new ArrayList<>();
        private @Nullable CompletableFuture<Void> lit;
        /** Since when it has waited for that, or for its claim. */
        long waited;
        /** What stands of it, once set down, and which of that are chests and the like. */
        final List<BlockPos> set = new ArrayList<>();
        final Set<BlockPos> stores = new HashSet<>();

        Fall(ServerLevel level, CompletableFuture<@Nullable BuildCopy> reading, @Nullable Builds.Build build, ServerPlayer owner, int near, int far) {
            this.level = level; this.reading = reading; this.build = build; this.owner = owner; this.near = near; this.far = far; this.id = ++sequence;
        }

        /** Its copy is read: how much ground it needs, and what it looks like. */
        void read(BuildCopy read) {
            copy = read;
            if (great()) { near = Math.max(near, round() + 40); far = Math.max(far, near + 140); }
            var registries = level.registryAccess();
            picture = CompletableFuture.supplyAsync(() -> BuildSky.Picture.of(BuildLook.falling(read, registries)), BuildWork.AWAY);
            stage = Stage.LOOK;
        }

        boolean great() { return copy.shape().great(); }
        /** How far round its middle its wreck may lie. */
        int round() { return Wreck.round(copy); }
        /** How near its middle nobody may be. */
        int nobody() { return great() ? Math.max(NOBODY_WITHIN, round() + 24) : Math.min(NOBODY_WITHIN, near); }
        /** How far from its middle it reaches as it comes down. */
        double reach() { return copy.across() / 2.0; }
        /** How much of a great meteor's crater it digs. */
        float strike() { return great() ? 1 : Mth.clamp(copy.across() * .3F + 2, 6, 11) / MeteorGeometry.crater(true); }
        /** How far from its middle nobody is safe. */
        float blast() { return great() ? (float) Math.hypot(copy.shape().x1() - copy.shape().x0() + 1, copy.shape().z1() - copy.shape().z0() + 1) / 2 + 6 : MeteorGeometry.blast(true) * strike(); }

        /** Where it will come down, as soon as it is known. */
        private @Nullable Vec3 spot() { return land != null ? land : claim != null ? Vec3.atBottomCenterOf(claim.at) : null; }

        private void let() {
            if (ground != null) ground.letAll();
            if (claim != null) claim.let();
            ground = null;
            claim = null;
        }
    }

    private record Sent(ServerPlayer to, ChunkPos chunk) {}
    private record Smoke(ServerLevel level, List<BlockPos> from, long until) {}
    /** Where one came down since the server started, a test's too. */
    private record Landed(ServerLevel level, BuildGround.Taken on) {}

    private static int sequence;
    private static final List<Fall> FALLS = new ArrayList<>();
    private static final List<Smoke> SMOKING = new ArrayList<>();
    private static final List<Landed> LANDED = new ArrayList<>();
    /** When each player's next may come. */
    private static final Map<UUID, Long> WHEN = new HashMap<>();
    /** Builds whose fall broke off: what went wrong would go wrong again, a crater at a time, so they wait for the next start. */
    private static final Set<Builds.Build> BROKE = new HashSet<>();
    private static @Nullable Fall last;

    private BuildFalls() {}

    // ------------------------------------------------------------------
    // Who one comes for
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        long from = System.nanoTime();
        tick(event.getServer());
        slowest = Math.max(slowest, System.nanoTime() - from);
    }

    static void tick(MinecraftServer server) {
        for (Fall f : List.copyOf(FALLS)) if (f.level.getServer() == server) {
            try { step(f); }
            catch (RuntimeException broken) {
                HeroesEvolved.LOGGER.error("A falling build broke off{}", f.build == null ? "" : ": " + f.build.name + " comes again once the server has been started again", broken);
                if (f.build != null) BROKE.add(f.build);
                f.stage = Stage.DONE;
            }
            if (f.stage == Stage.DONE) { FALLS.remove(f); f.let(); }
        }
        long now = server.overworld().getGameTime();
        if (now % 6 == 0) smoke();
        if (now % 20 != 0) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) due(p, now);
    }

    /** Whether one of {@code p}'s builds is due, and if so it starts: they crossed, are up, and nothing of theirs is falling. */
    static boolean due(ServerPlayer p, long now) {
        ServerLevel world = NewWorld.world(p.getServer());
        if (world == null || p.level() != world || !p.isAlive() || Landfall.falling(p)) return false;
        NewWorldData.Crossed crossed = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        if (crossed == null || !crossed.landed()) return false;
        List<Builds.Build> owed = Builds.get(p.getServer()).owed(p.getUUID());
        if (owed.isEmpty()) return false;
        Long when = WHEN.putIfAbsent(p.getUUID(), now + FIRST);
        if (when == null || now < when) return false;
        for (Builds.Build b : owed) {
            if (BROKE.contains(b)) continue;
            if (FALLS.stream().anyMatch(f -> f.build == b || f.build != null && f.owner.getUUID().equals(p.getUUID()))) continue;
            WHEN.put(p.getUUID(), now + NEXT);
            FALLS.add(new Fall(world, BuildKeeper.later(p.getServer(), b.name), b, p, NEAR, FAR));
            return true;
        }
        return false;
    }

    /** The console: {@code b} comes down not far from {@code p}, wherever they are, as often as wanted. */
    public static void drop(ServerPlayer p, Builds.Build b) { FALLS.add(new Fall(p.serverLevel(), BuildKeeper.later(p.getServer(), b.name), null, p, 70, 130)); }

    /** The same with a copy that isn't kept (tests). */
    static Fall drop(ServerPlayer p, BuildCopy copy) {
        Fall f = new Fall(p.serverLevel(), CompletableFuture.completedFuture(copy), null, p, 70, 130);
        FALLS.add(f);
        return f;
    }

    /** Tests, previews: {@code copy} starts down on {@code land} now, over {@code p}. */
    static Fall dropAt(ServerPlayer p, BuildCopy copy, Vec3 land) {
        Fall f = drop(p, copy);
        f.read(copy);
        on(f, land);
        launch(f);
        return f;
    }

    public static int falling() { return FALLS.size(); }

    /** One in the sky now: which, where it will land, and in how many ticks. */
    public record Coming(int id, Vec3 land, int ticks) {}
    public static List<Coming> coming(ServerLevel level) {
        return FALLS.stream().filter(f -> f.level == level && f.stage == Stage.SKY && f.land != null)
                .map(f -> new Coming(f.id, f.land, (int) Math.max(0, f.start + f.ticks - level.getGameTime()))).toList();
    }

    /** The console's cancel: nothing more comes down now; one that has struck is finished. */
    public static int cancel() {
        int n = 0;
        for (Fall f : List.copyOf(FALLS)) {
            if (f.stage == Stage.DIG || f.stage == Stage.SET) finish(f); else if (f.stage != Stage.LIGHT) n++;
            if (f.stage == Stage.SKY) for (ServerPlayer p : f.level.players()) PacketDistributor.sendToPlayer(p, BuildFallPayload.gone(f.id));
            f.let();
        }
        FALLS.clear();
        WHEN.replaceAll((id, when) -> when + NEXT);
        return n;
    }

    // ------------------------------------------------------------------
    // One fall
    // ------------------------------------------------------------------

    private static void step(Fall f) {
        long now = f.level.getGameTime();
        switch (f.stage) {
            case READ -> {
                if (!f.reading.isDone()) return;
                BuildCopy copy = f.reading.join();
                if (copy == null) { HeroesEvolved.LOGGER.warn("There is no copy of {} to come down", f.build == null ? "a build (a test)" : "the build " + f.build.name); f.stage = Stage.DONE; }
                else f.read(copy);
            }
            case LOOK -> look(f);
            case LOAD -> load(f);
            case SKY -> {
                hold(f);
                send(f);
                if (now == f.start) f.level.playSound(null, f.owner.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 1.4F, .5F);
                if (now >= f.start + f.ticks) strike(f);
            }
            // (A great one's breaking up may still be going on: the dust hides it.)
            case DIG -> { under(f); if (now - f.struck >= (f.great() ? DUSTY : DUG) && f.breaking.isDone()) begin(f); }
            case SET -> { under(f); if (f.setting.step(SET)) settled(f); }
            case LIGHT -> light(f);
            default -> { }
        }
    }

    /** Somewhere for it to come down is looked for, off this thread; then its ground is held. */
    private static void look(Fall f) {
        if (f.owner.hasDisconnected()) { f.stage = Stage.DONE; return; }
        if (f.claim != null) {
            boolean late = Util.getMillis() - f.waited > PATIENCE;
            if (!late && !f.claim.done()) return;
            BlockPos at = f.claim.at;
            boolean free = !late && f.claim.free();
            // (The most level ground there is, is often a town's: it chose the same again and again, until it had no tries left. What stands there is
            // remembered, and what it took to find that out doesn't count: there is one place less to be refused each time.)
            if (!late && !free) { f.spoilt.addAll(f.claim.stand()); f.tries = f.before; }
            f.claim.let();
            f.claim = null;
            if (!free) return;
            if (!free(f, at)) { refused(f, at); return; }
            on(f, Vec3.atBottomCenterOf(at));
            f.stage = Stage.LOAD;
            return;
        }
        if (f.looking == null) {
            List<BuildGround.Taken> taken = wrecks(f.level);
            taken.addAll(f.spoilt);
            for (ServerPlayer p : f.level.players()) taken.add(new BuildGround.Taken(p.getX(), p.getZ(), f.nobody() - f.round() - BuildGround.BESIDE));
            // (Those still falling have no other place yet than where they will be.)
            if (NewWorld.WORLD.equals(f.level.dimension())) for (BlockPos p : LandingAhead.taken(f.level)) taken.add(new BuildGround.Taken(p.getX(), p.getZ(), f.nobody() - f.round() - BuildGround.BESIDE));
            for (Fall o : FALLS) if (o != f && o.level == f.level && o.spot() != null) taken.add(new BuildGround.Taken(o.spot().x, o.spot().z, o.round()));
            // (Nothing in the land shows where these are to stand.)
            for (AABB b : Dungeons.places(f.level)) taken.add(BuildGround.Taken.of(BoundingBox.fromCorners(BlockPos.containing(b.getMinPosition()), BlockPos.containing(b.getMaxPosition()))));
            if (CrashSite.ground(f.level) instanceof BoundingBox b) taken.add(BuildGround.Taken.of(b));
            Vec3 from = f.owner.position();
            int near = f.near, far = f.far, across = f.copy.across(), round = f.round(), tries = f.tries;
            long seed = f.level.random.nextLong();
            f.before = tries;
            FirstTown.Stands town = FirstTown.stands(f.level);
            PlayerHomes.Near homes = PlayerHomes.round(f.level, new BoundingBox(f.owner.blockPosition()).inflatedBy(far + round + BuildGround.FURTHER), PlayerHomes.BESIDE);
            f.looking = CompletableFuture.supplyAsync(() -> BuildGround.find(f.level, from, near, far, across, round, taken, town, homes, seed, tries), BuildWork.AWAY);
        }
        if (!f.looking.isDone()) return;
        BuildGround.Found found = f.looking.join();
        f.looking = null;
        if (found == null) {
            HeroesEvolved.LOGGER.warn("Found nowhere for a build {} blocks wide to come down near {}{}", f.copy.across(), f.owner.getGameProfile().getName(), f.build == null ? "" : "; it will try again");
            // (One the console dropped comes once, or not at all.)
            if (f.build == null) say(f.owner, Component.translatable("newworld.heroesevolved.build.nowhere"));
            WHEN.put(f.owner.getUUID(), f.level.getServer().overworld().getGameTime() + NEXT);
            f.stage = Stage.DONE;
            return;
        }
        f.tries = found.tries();
        f.dry = found.dry();
        if (!free(f, found.at())) { refused(f, found.at()); return; }
        if (f.great()) { f.claim = new BuildGround.Claim(f.level, found.at(), f.round()); f.waited = Util.getMillis(); return; }
        on(f, Vec3.atBottomCenterOf(found.at()));
        f.stage = Stage.LOAD;
    }

    /**
     * {@code at} was free when {@code f} began to look, and isn't now: somebody walked there, or a dungeon chose its place meanwhile (the lighthouse does, in
     * the very seconds after the first of them lands). A great one has often used up all of its tries by then, so it has them back, and looks elsewhere.
     */
    private static void refused(Fall f, BlockPos at) {
        if (!f.great() || ++f.refused > REFUSED) return;
        f.spoilt.add(new BuildGround.Taken(at.getX(), at.getZ(), 0));
        f.tries = f.before;
    }

    /** {@code f} will come down on {@code land}: its ground is held from now on. */
    private static void on(Fall f, Vec3 land) {
        int r = Wreck.side(f.copy) + 1;
        BlockPos at = BlockPos.containing(land);
        f.land = land;
        f.ground = new HeldChunks(f.level, at.offset(-r, 0, -r), at.offset(r, 0, r));
    }

    /** All of its ground is loaded, a little each tick, and looked over; if somebody has been there, it looks for other ground. */
    private static void load(Fall f) {
        for (long from = System.nanoTime(); !f.ground.over() && System.nanoTime() - from < LOOKED; ) {
            LevelChunk chunk = f.ground.next();
            if (chunk == null) { if (f.ground.waited() > PATIENCE) again(f); return; }
            if (!BuildGround.untouched(f.level, chunk, f.great())) {
                f.spoilt.add(new BuildGround.Taken(chunk.getPos().getMiddleBlockX(), chunk.getPos().getMiddleBlockZ(), SPOILT));
                again(f);
                return;
            }
        }
        if (!f.ground.over() || !f.picture.isDone()) return;
        BlockPos at = BlockPos.containing(f.land);
        BuildGround.Lie lie = BuildGround.lie(f.level, at.getX(), at.getZ(), f.copy.across());
        f.land = new Vec3(f.land.x, lie.middle(), f.land.z);
        if (!free(f, at)) { refused(f, at); again(f); return; }
        // (A ravine or a pond nobody was told of. A great one's ground is made to fit.)
        if (!f.great() && (f.dry && lie.wet() || lie.rough() > BuildGround.steepest(f.copy.across(), f.tries) + 3)) {
            f.spoilt.add(new BuildGround.Taken(at.getX(), at.getZ(), 0));
            again(f);
            return;
        }
        launch(f);
    }

    /** Where every build that has come down in {@code level} lies: nothing shows that before its ground is loaded, and a great one takes seconds to find other ground. */
    private static List<BuildGround.Taken> wrecks(ServerLevel level) {
        List<BuildGround.Taken> out = new ArrayList<>();
        for (Landed l : LANDED) if (l.level == level) out.add(l.on);
        if (NewWorld.WORLD.equals(level.dimension())) for (Builds.Build b : Builds.get(level.getServer()).all()) if (b.fell && b.at != null) out.add(new BuildGround.Taken(b.at.getX(), b.at.getZ(), Wreck.round(b.size)));
        return out;
    }

    /** Whether a build lies, or is about to come down, within {@code r} blocks of {@code at}: nobody lands there. */
    public static boolean near(ServerLevel level, BlockPos at, int r) { return near(level, new BoundingBox(at), r); }
    /** The same of all of {@code ground} (its heights don't matter): nothing is built over one. */
    public static boolean near(ServerLevel level, BoundingBox ground, int r) {
        List<BuildGround.Taken> taken = wrecks(level);
        for (Fall f : FALLS) if (f.level == level && f.spot() != null) taken.add(new BuildGround.Taken(f.spot().x, f.spot().z, f.round()));
        return taken.stream().anyMatch(t -> Math.hypot(t.x() - Math.clamp(t.x(), ground.minX(), ground.maxX()), t.z() - Math.clamp(t.z(), ground.minZ(), ground.maxZ())) < t.round() + r);
    }

    private static void again(Fall f) { f.let(); f.land = null; f.stage = Stage.LOOK; }

    /** The rest of its ground as it loads, for one that didn't wait for it. */
    private static void hold(Fall f) { if (f.ground != null) while (!f.ground.over() && f.ground.next() != null); }

    /** Whether nobody, nobody's home, no other build on its way, nothing of the first town's (nor anywhere at its doors), no dungeon and no place of the story's, built yet or not, is where {@code f} would come down. */
    static boolean free(Fall f, BlockPos at) {
        int r = f.round(), nobody = f.nobody();
        for (ServerPlayer p : f.level.players()) if (Math.hypot(p.getX() - at.getX(), p.getZ() - at.getZ()) < nobody) return false;
        for (Fall o : FALLS) if (o != f && o.level == f.level && o.spot() != null && Math.hypot(o.spot().x - at.getX(), o.spot().z - at.getZ()) < r + o.round() + BuildGround.BESIDE) return false;
        BoundingBox ground = new BoundingBox(at).inflatedBy(r);
        if (PlayerHomes.round(f.level, ground, PlayerHomes.BESIDE).beside(ground.minX(), ground.minZ(), ground.maxX(), ground.maxZ(), PlayerHomes.BESIDE)) return false;
        return !FirstTown.near(f.level, at, r + BuildGround.TOWN_BESIDE) && !Sealed.near(f.level, at, r) && !Dungeons.near(f.level, at, r + BuildGround.BESIDE) && !CrashSite.near(f.level, at, r + BuildGround.BESIDE);
    }

    private static void launch(Fall f) {
        BuildSky.Picture picture = f.picture.join();
        // (All of it sent and built before it starts down.)
        f.start = f.level.getGameTime() + READY + (f.great() ? picture.slices().length / SENT + Math.min(200, picture.blocks() / 2500) : 0);
        f.ticks = BuildGeometry.ticks(f.reach());
        f.stage = Stage.SKY;
        last = f;
        f.from = BuildGeometry.from(f.owner.position(), f.land, f.level.random.nextBoolean() ? 1 : -1, f.reach());
        f.seers = List.copyOf(f.level.players());
        BuildFallPayload fall = new BuildFallPayload(f.id, f.from, f.land, f.start, f.ticks, f.blast(), f.great() ? picture.middle() - DRIVEN : 0, f.great());
        for (ServerPlayer p : f.seers) PacketDistributor.sendToPlayer(p, fall);
        send(f);
        NewWorldGen.Rules rules = NewWorldGen.rules();
        // (Asked once here: what is worked out from it on another thread is remembered already.)
        Salvage.fates(f.copy, rules);
        double heading = Math.atan2(f.land.z - f.from.z, f.land.x - f.from.x);
        long seed = f.level.random.nextLong();
        BlockPos foot = BlockPos.containing(f.land).below(DRIVEN);
        f.breaking = CompletableFuture.supplyAsync(() -> SetDown.Sorted.of(Wreck.of(f.copy, rules, seed, heading), foot), BuildWork.AWAY);
        if (f.build != null) say(f.owner, Component.translatable("newworld.heroesevolved.build.coming"));
        HeroesEvolved.LOGGER.info("{} comes down at {}: {} blocks, drawn in {} ({} KB, each {} blocks a side)", f.build == null ? "A build (a test)" : "The build " + f.build.name, BlockPos.containing(f.land).toShortString(),
                f.copy.blocks(), picture.blocks(), picture.bytes() / 1024, picture.grain());
    }

    /** A little more of what it looks like to whoever will see it. */
    private static void send(Fall f) {
        BuildSky.Picture picture = f.picture.join();
        for (int i = 0; i < SENT && f.sent < picture.slices().length; i++, f.sent++) for (ServerPlayer p : f.seers) if (!p.hasDisconnected()) PacketDistributor.sendToPlayer(p, picture.slice(-f.id, f.sent));
    }

    private static void strike(Fall f) {
        f.struck = f.level.getGameTime();
        f.stage = Stage.DIG;
        BlockPos at = BlockPos.containing(f.land);
        Meteors.crash(f.level, f.land, f.strike(), !f.great(), p -> f.setting != null && f.setting.has(p));
        if (f.great()) {
            float blast = f.blast();
            f.under.addAll(f.level.getEntitiesOfClass(LivingEntity.class, new AABB(f.land, f.land).inflate(blast, 48, blast), e -> e.isAlive() && !e.isSpectator()));
            f.under.sort(Comparator.comparingInt(e -> e instanceof ServerPlayer ? 1 : 0));
            under(f);
        }
        CameraShakePayload.sendAround(f.level, f.land, 110 + (f.great() ? f.reach() * 1.5 : 0), 1, 45);
        f.level.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.WEATHER, 4, .6F);
        f.level.playSound(null, at, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.WEATHER, 4, .5F);
    }

    /**
     * Whoever a great one lands on, all over where it does (its strike's own blast reaches only its middle): hurt, and thrown out
     * from under it. Players at once, and the beasts of the field, who may be hundreds, over the next ticks.
     */
    private static void under(Fall f) {
        float blast = f.blast();
        for (long from = System.nanoTime(); !f.under.isEmpty() && (f.under.getLast() instanceof ServerPlayer || System.nanoTime() - from < LOOKED); ) {
            LivingEntity e = f.under.removeLast();
            Vec3 out = e.position().subtract(f.land).multiply(1, 0, 1);
            double d = out.length();
            if (d > blast || !e.isAlive()) continue;
            float harm = (float) (40 - 22 * d / blast);
            if (e instanceof ServerPlayer) harm = NuclearShields.cover(e, f.land, harm, MeteorGeometry.COVER);
            if (harm > 0) e.hurt(HazardDamage.source(f.level, HazardDamage.METEOR), harm);
            if (NuclearShields.shielded(e)) continue;
            out = d < .1 ? new Vec3(1, 0, 0) : out.scale(1 / d);
            e.push(out.x * 2.2, 1, out.z * 2.2);
            e.igniteForSeconds(4);
            e.hurtMarked = true;
        }
    }

    /** Its wreck starts to go in. */
    private static void begin(Fall f) {
        SetDown.Sorted sorted = f.breaking.join();
        BlockPos at = BlockPos.containing(f.land);
        f.wreck = sorted.wreck();
        f.setting = f.great() ? new SetDown(f.level, sorted, at, f.set, f.stores) : new SetDown(f.level, f.wreck, at, f.set, f.stores);
        f.stage = Stage.SET;
    }

    /**
     * A game sent a chunk whose light hasn't caught up yet never hears of the rest of it (vanilla leaves that to the game itself,
     * which can't know), and shows it black for good: it is remembered here, and sent its light once that is right.
     */
    @SubscribeEvent
    public static void sent(ChunkWatchEvent.Sent event) {
        for (Fall f : FALLS) if (f.level == event.getLevel() && (f.stage == Stage.DIG || f.stage == Stage.SET || f.stage == Stage.LIGHT) && f.ground.has(event.getPos())) f.dark.add(new Sent(event.getPlayer(), event.getPos()));
    }

    private static void light(Fall f) {
        if (f.lit == null) {
            var engine = f.level.getChunkSource().getLightEngine();
            f.lit = CompletableFuture.allOf(f.ground.all().mapToObj(c -> engine.waitForPendingTasks(ChunkPos.getX(c), ChunkPos.getZ(c))).toArray(CompletableFuture[]::new));
            f.waited = Util.getMillis();
        }
        if (!f.lit.isDone() && Util.getMillis() - f.waited < PATIENCE) return;
        for (int i = 0; i < LIT && !f.dark.isEmpty(); i++) {
            Sent s = f.dark.removeLast();
            if (!s.to.hasDisconnected() && s.to.level() == f.level) s.to.connection.send(new ClientboundLightUpdatePacket(s.chunk, f.level.getChunkSource().getLightEngine(), null, null));
        }
        if (f.dark.isEmpty()) f.stage = Stage.DONE;
    }

    /** It is all there, and it is theirs. */
    private static void settled(Fall f) {
        f.stage = Stage.LIGHT;
        for (ServerPlayer p : f.seers) if (f.great() && !p.hasDisconnected()) PacketDistributor.sendToPlayer(p, BuildFallPayload.down(f.id));
        smoulder(f, f.set);
        BlockPos at = BlockPos.containing(f.land);
        LANDED.add(new Landed(f.level, new BuildGround.Taken(at.getX(), at.getZ(), f.round())));
        if (f.great()) Scars.crater(f.level, at, Math.min(64, (int) f.blast()));
        if (f.build != null) {
            Builds.get(f.level.getServer()).fell(f.build, at);
            say(f.owner, Component.translatable("newworld.heroesevolved.build.down" + (f.wreck.inside.stacks() > 0 ? ".chests" : ""), way(f.owner.position(), f.land),
                    Math.max(10, (int) Math.round(f.owner.position().subtract(f.land).horizontalDistance() / 10) * 10)));
        }
        HeroesEvolved.LOGGER.info("{} blocks of {} are left, of {} that could have come and {} in all, at {}; in its {} chests and the like, {} of {} stacks are ash. Set down in {} ticks, {} changes, {} ms at most in one", f.wreck.came(),
                f.build == null ? "a build (a test)" : f.build.name, f.wreck.could, f.copy.blocks(), at.toShortString(), f.stores.size(), f.wreck.inside.ash(), f.wreck.inside.stacks(),
                f.level.getGameTime() - f.struck, f.setting.changed, f.setting.slowest / 1_000_000);
    }

    /** Everything left to do of {@code f}, at once (it has struck). */
    private static void finish(Fall f) {
        if (f.stage == Stage.DIG) begin(f);
        if (f.stage == Stage.SET) { f.setting.step(Long.MAX_VALUE); settled(f); }
        f.stage = Stage.DONE;
        f.let();
    }

    /** The compass direction of {@code to} from {@code from}, in words. */
    public static Component way(Vec3 from, Vec3 to) {
        String[] ways = {"south", "southwest", "west", "northwest", "north", "northeast", "east", "southeast"};
        double yaw = Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
        return Component.translatable("newworld.heroesevolved.way." + ways[Math.floorMod((int) Math.round(yaw / 45), 8)]);
    }

    private static void say(ServerPlayer p, Component line) { p.sendSystemMessage(line.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)); }

    // ------------------------------------------------------------------
    // Its smoke
    // ------------------------------------------------------------------

    private static void smoulder(Fall f, List<BlockPos> all) {
        RandomSource random = f.level.random;
        List<BlockPos> from = new ArrayList<>();
        int most = Math.clamp(f.copy.across() / 12, 6, 24);
        for (int i = 0; i < 400 && from.size() < most && !all.isEmpty(); i++) {
            BlockPos p = all.get(random.nextInt(all.size()));
            if (f.level.canSeeSky(p.above()) && !from.contains(p)) from.add(p);
        }
        if (!from.isEmpty()) SMOKING.add(new Smoke(f.level, from, f.level.getGameTime() + SMOKES));
    }

    private static void smoke() {
        SMOKING.removeIf(s -> s.level.getGameTime() > s.until);
        for (Smoke s : SMOKING) for (BlockPos p : s.from) {
            if (s.level.random.nextInt(3) == 0) continue;
            for (ServerPlayer seer : s.level.players()) if (seer.blockPosition().distSqr(p) < 300 * 300)
                s.level.sendParticles(seer, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, p.getX() + .2 + s.level.random.nextDouble() * .6, p.getY() + 1, p.getZ() + .2 + s.level.random.nextDouble() * .6, 0, 0, .09, 0, 1);
        }
    }

    // ------------------------------------------------------------------

    /** Before anything is saved: one that has struck is finished; one still in the sky comes again. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stopping(ServerStoppingEvent event) {
        for (Fall f : List.copyOf(FALLS)) if (f.stage == Stage.DIG || f.stage == Stage.SET) finish(f); else f.let();
        FALLS.clear();
        SMOKING.clear();
        LANDED.clear();
        BROKE.clear();
        WHEN.clear();
        last = null;
    }

    /** The last fall begun (tests, previews). */
    static @Nullable Fall last() { return last; }
    /** The newest on its way, whether or not it is in the sky yet (tests). */
    static Fall newest() { return FALLS.getLast(); }
    /** The longest any tick of theirs took, in nanoseconds (tests). */
    static long slowest;
    static boolean down(Fall f) { return f.stage == Stage.LIGHT || f.stage == Stage.DONE; }
    /** Tests: {@code p}'s next may come now. */
    static void hurry(ServerPlayer p) { WHEN.put(p.getUUID(), -1000L); }
}
