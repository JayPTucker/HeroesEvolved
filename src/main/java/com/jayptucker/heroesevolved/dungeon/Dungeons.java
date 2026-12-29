package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildFalls;
import com.jayptucker.heroesevolved.newworld.LandFirst;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.Starts;
import com.jayptucker.heroesevolved.reborn.Morning;
import com.jayptucker.heroesevolved.reborn.NineFifteen;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The dungeons that stand in the new world (docs/relics-and-dungeons.md, docs/agents/dungeons.md): chooses where each
 * goes, builds it as someone comes near, seals it ({@link Sealed}), runs its rooms in order ({@link Run}), and puts back
 * anyone who gets past a gate without opening it, however they did it. A new dungeon is a line in {@link #ALL}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Dungeons {
    public static final List<Dungeon> ALL = List.of(new Freighter(), new Lighthouse(), new Tunnel());

    /** How far from the first person in the world a dungeon goes, and how many places are looked at (one a tick). */
    static final int NEAREST = 450, FURTHEST = 850, TRIES = 40;
    /** How near someone comes before it is built, across the ground. */
    static final double BUILD_WITHIN = 150;
    /** And within how far its land begins to be made: its far end lies past what the first of them to come can see. */
    private static final double MAKE_WITHIN = 220;
    /** How much ground there is at least between a dungeon and what a town or one of the Bureau's places takes up, its banks of earth included: the story's walls of force reach 24. */
    static final int BESIDE = 16;
    /** And between one dungeon and the next. */
    static final int APART = 160;
    /** How long rooms already won stay won with nobody in it, and how long a cleared one sleeps. */
    static final long FORGETS = 24_000, WAKES_AGAIN = 72_000;
    /** How far round a dungeon someone's last good spot is remembered. */
    private static final double WATCHED = 48;

    private static final Map<String, Run> RUNS = new LinkedHashMap<>();
    /** The search for a place, by dungeon: how many have been looked at, and those that would do. */
    private static final Map<String, Search> SEARCHES = new HashMap<>();
    private static final class Search {
        final List<Look> good = new ArrayList<>();
        int looked;
        /** Once all have been looked at: where it would stand at the best of them, and what stands round there. */
        BlockPos origin;
        Starts round;
    }
    private record Look(BlockPos at, double score) {}
    /** Where each person near a dungeon last rightly stood, and the ticks they have been somewhere they shouldn't. */
    private static final Map<UUID, Vec3> GOOD = new HashMap<>();
    private static final Map<UUID, Integer> WRONG = new HashMap<>();
    private static final Set<String> WELCOMED = new HashSet<>();
    /** Who has been told what they are looking at, by the place off a room they found it in ({@link Dungeon.Side}). */
    private static final Set<String> FOUND = new HashSet<>();

    private Dungeons() {}

    public static Dungeon byName(String name) {
        for (Dungeon d : ALL) if (d.name().equals(name)) return d;
        return null;
    }
    /** The dungeon called {@code name} as it stands, or null if it isn't built. */
    public static Run run(String name) { return RUNS.get(name); }
    /** The dungeon whose rooms {@code at} is in, or null. */
    public static Run at(ServerLevel level, Vec3 at) {
        for (Run run : RUNS.values()) if (run.level == level && run.room(at) >= 0) return run;
        return null;
    }

    /** Whether {@code p} is anywhere inside one: its rooms, and the doorways between them ({@code mission/Missions}). */
    public static boolean in(ServerPlayer p) {
        Sealed.Area area = Sealed.at(p.level(), p.blockPosition());
        return area != null && RUNS.containsKey(area.name());
    }

    /**
     * Whether something may be moved to {@code to} from {@code from}: inside a dungeon only into rooms that are open.
     * An Endborn's fold asks it, and so should anything else of ours that moves a body by itself.
     */
    public static boolean mayReach(ServerLevel level, Vec3 from, Vec3 to) {
        Sealed.Area area = Sealed.at(level, BlockPos.containing(to));
        if (area == null) return true;
        Run run = RUNS.get(area.name());
        int room = run == null ? -1 : run.room(to);
        return room >= 0 && room <= run.open() && (run.room(from) >= 0 || room == 0 || run.cleared());
    }

    /** Where every dungeon of {@code level} stands, or will: nobody's force field may take one in ({@code forcefield/FieldGround}). */
    public static List<AABB> places(ServerLevel level) {
        List<AABB> out = new ArrayList<>();
        for (DungeonData.Site site : DungeonData.get(level.getServer()).sites.values()) {
            Dungeon plan = byName(site.name);
            if (plan == null || !plan.dimension().equals(level.dimension())) continue;
            out.add(ground(plan, site.origin));
        }
        return out;
    }
    /** Whether one of them stands, or will, within {@code r} blocks of {@code at} ({@code builds/BuildFalls}): until it is built nothing in the land shows it. */
    public static boolean near(ServerLevel level, BlockPos at, int r) {
        for (AABB place : places(level)) if (Math.hypot(at.getX() - Math.clamp(at.getX(), place.minX, place.maxX), at.getZ() - Math.clamp(at.getZ(), place.minZ, place.maxZ)) < r) return true;
        return false;
    }

    // ------------------------------------------------------------------ standing

    @SubscribeEvent public static void started(ServerStartedEvent event) { load(event.getServer()); }

    static void load(MinecraftServer server) {
        RUNS.clear();
        for (DungeonData.Site site : DungeonData.get(server).sites.values()) {
            Dungeon plan = byName(site.name);
            ServerLevel level = plan == null ? null : server.getLevel(plan.dimension());
            if (site.built && level != null) RUNS.put(site.name, new Run(plan, level, site));
        }
        seal(server);
    }

    /** Every room being fought ends before the world is saved, and its film with it: none of what it made is written down, or goes on in the next world. */
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        for (Run run : RUNS.values()) run.end();
        Morning.stop();
        NineFifteen.stop();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        RUNS.clear(); SEARCHES.clear(); GOOD.clear(); WRONG.clear(); WELCOMED.clear(); FOUND.clear();
        Sealed.server(List.of());
    }

    private static void seal(MinecraftServer server) {
        List<Sealed.Area> areas = new ArrayList<>();
        // Not a dungeon, and nothing on a screen says it is there: the rooms under the first town's lab.
        ServerLevel world = com.jayptucker.heroesevolved.newworld.NewWorld.world(server);
        var below = world == null ? null : com.jayptucker.heroesevolved.town.FirstTown.sealed(world);
        if (below != null) areas.add(below.area());
        for (Run run : RUNS.values()) areas.add(new Sealed.Area(run.site.name, run.level.dimension(), run.plan.blueprint(), run.site.origin));
        Sealed.server(areas);
    }

    /** What is sealed has changed besides the dungeons themselves ({@code town/FirstTown}): works it out again and tells everyone. */
    public static void reseal(MinecraftServer server) {
        seal(server);
        sync(server);
    }

    /** Builds {@code plan} with its anchor at {@code origin}: whole, sealed, its first room waiting. */
    public static Run build(ServerLevel level, Dungeon plan, BlockPos origin) {
        remove(level.getServer(), plan.name());
        DungeonData data = DungeonData.get(level.getServer());
        DungeonData.Site site = new DungeonData.Site(plan.name(), origin);
        data.sites.put(plan.name(), site);
        Run run = new Run(plan, level, site);
        run.build();
        RUNS.put(plan.name(), run);
        seal(level.getServer());
        sync(level.getServer());
        return run;
    }

    /** Starts it again from its first room, whole. */
    public static void reset(Run run) {
        run.build();
        sync(run.level.getServer());
    }

    /** Unseals it and forgets it; its blocks stay, as ordinary ones. */
    public static boolean remove(MinecraftServer server, String name) {
        Run run = RUNS.remove(name);
        if (run != null) run.end();
        stopSearch(name);
        DungeonData data = DungeonData.get(server);
        boolean was = data.sites.remove(name) != null;
        if (was) data.setDirty();
        seal(server);
        sync(server);
        return was || run != null;
    }

    // ------------------------------------------------------------------ the clients' picture

    /** Tells everyone what is sealed and where the pull on a compass is. */
    static void sync(MinecraftServer server) {
        if (server != null) for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p);
    }
    private static void sync(ServerPlayer player) { PacketDistributor.sendToPlayer(player, new SealedPayload(Sealed.server(), pull(player.getServer()), java.util.Optional.ofNullable(Lighthouse.lamp(player.getServer())))); }

    /** Where the freighter lies, whatever is still aboard her: the middle of her. Null before she has been given a place. */
    public static @org.jetbrains.annotations.Nullable GlobalPos freighter(MinecraftServer server) {
        DungeonData.Site site = DungeonData.get(server).sites.get(Freighter.NAME);
        return site == null ? null : GlobalPos.of(byName(Freighter.NAME).dimension(), site.origin.offset(FreighterGeometry.LENGTH / 2, 0, FreighterGeometry.WIDTH / 2));
    }
    /** Where the one called {@code name} has its door, or will; null before it has a place. */
    public static @org.jetbrains.annotations.Nullable BlockPos door(ServerLevel level, String name) {
        Dungeon plan = byName(name);
        DungeonData.Site site = DungeonData.get(level.getServer()).sites.get(name);
        if (site == null || !plan.dimension().equals(level.dimension())) return null;
        Blueprint blue = Blueprint.load(plan.blueprint());
        return site.origin.offset(-blue.anchorX, -blue.anchorY, -blue.anchorZ).offset(BlockPos.containing(plan.doorstep()));
    }
    /** What drags at every compass in the new world: the freighter's, until it is out of her. */
    public static java.util.Optional<GlobalPos> pull(MinecraftServer server) {
        return com.jayptucker.heroesevolved.item.Relics.available(server, com.jayptucker.heroesevolved.item.Relics.Relic.SHIPS_COMPASS) ? java.util.Optional.ofNullable(freighter(server)) : java.util.Optional.empty();
    }

    @SubscribeEvent public static void joined(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) { forget(event.getEntity().getUUID()); }
    @SubscribeEvent public static void crossed(PlayerEvent.PlayerChangedDimensionEvent event) { forget(event.getEntity().getUUID()); }
    @SubscribeEvent public static void woke(PlayerEvent.PlayerRespawnEvent event) { forget(event.getEntity().getUUID()); }
    private static void forget(UUID player) { GOOD.remove(player); WRONG.remove(player); }

    /** Whether {@code e} is one of the tall ones that mean nobody harm (Tomas, a watcher in a story): nothing that fights monsters goes for it. */
    public static boolean spared(net.minecraft.world.entity.@org.jetbrains.annotations.Nullable Entity e) { return e instanceof EndbornEntity tall && tall.harmless(); }
    @SubscribeEvent public static void target(LivingChangeTargetEvent event) { if (spared(event.getNewAboutToBeSetTarget())) event.setCanceled(true); }

    // ------------------------------------------------------------------ every tick

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Dungeon plan : ALL) find(server, plan);
        if (server.getTickCount() % 20 == 0) needles(server);
        for (Run run : List.copyOf(RUNS.values())) {
            boolean near = false;
            for (ServerPlayer p : run.level.players()) near |= watch(run, p);
            if (near || run.fight() != null) run.tick();
            else rest(run);
        }
    }

    /** The first time someone holds an ordinary compass where the freighter drags at it, they are told it isn't pointing home. */
    private static void needles(MinecraftServer server) {
        var pull = pull(server);
        if (pull.isEmpty()) return;
        ServerLevel level = server.getLevel(pull.get().dimension());
        if (level == null) return;
        for (ServerPlayer p : level.players()) {
            if (!drags(p.getMainHandItem()) && !drags(p.getOffhandItem()) || !DungeonData.get(server).notices(p)) continue;
            p.sendSystemMessage(Component.translatable("dungeon.heroesevolved.needle").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }
    private static boolean drags(net.minecraft.world.item.ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.COMPASS) && !stack.has(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER);
    }

    /** A turned hold drops people from one deck to the other, and never hurts them ({@link HoldTurn}). */
    @SubscribeEvent public static void fell(net.neoforged.neoforge.event.entity.living.LivingFallEvent event) {
        if (!event.getEntity().level().isClientSide && HoldTurn.caught(event.getEntity())) event.setCanceled(true);
    }

    /** Chooses a place for {@code plan} once someone is in its world, and builds it once they come near. */
    private static void find(MinecraftServer server, Dungeon plan) {
        if (RUNS.containsKey(plan.name())) return;
        ServerLevel level = server.getLevel(plan.dimension());
        if (level == null || level.players().isEmpty()) return;
        DungeonData data = DungeonData.get(server);
        DungeonData.Site site = data.sites.get(plan.name());
        if (site == null) { search(level, plan, data, plan.about(level)); return; }
        if (server.getTickCount() % 20 != 0 || !plan.stands(level)) return;
        AABB ground = ground(plan, site.origin);
        Vec3 middle = ground.getCenter();
        double near = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) near = Math.min(near, Math.hypot(p.getX() - middle.x, p.getZ() - middle.z));
        // (Built on land that wasn't made yet, she stopped the server until it was.)
        boolean wanted = plan.wanted(level);
        if ((near <= MAKE_WITHIN || wanted) && LandFirst.made(level, BlockPos.containing(ground.getMinPosition()), BlockPos.containing(ground.getMaxPosition())) && (near <= BUILD_WITHIN || wanted)) {
            // Somebody has built there, or lives near by, since the place was chosen: it goes somewhere else.
            BoundingBox box = box(plan, site.origin);
            if (somebodys(level, box) || PlayerHomes.near(level, box, PlayerHomes.FAR)) { remove(server, plan.name()); return; }
            build(level, plan, site.origin);
        }
    }

    /** Whether players have put down more than a torch or two in {@code box}. */
    private static boolean somebodys(ServerLevel level, BoundingBox box) {
        int[] n = {0};
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++)
            PlayerBuilt.each(level.getChunk(cx, cz), cell -> { BlockPos at = BlockPos.of(cell); if (box.isInside(at) && !level.getBlockState(at).isAir()) n[0]++; });
        return n[0] > 3;
    }

    /** What {@code plan} takes up, with its anchor at {@code origin}. */
    static AABB ground(Dungeon plan, BlockPos origin) {
        Blueprint blue = Blueprint.load(plan.blueprint());
        Vec3 corner = Vec3.atLowerCornerOf(origin.offset(-blue.anchorX, -blue.anchorY, -blue.anchorZ));
        return new AABB(corner, corner.add(blue.width(), blue.height(), blue.depth()));
    }

    /** A place for {@code plan} chosen at once (an admin going there before it has one): as {@link #search}, all of its looks together. */
    static BlockPos placeNow(ServerLevel level, Dungeon plan, Vec3 from) {
        stopSearch(plan.name());
        List<Look> good = new ArrayList<>();
        for (int i = 0; i < TRIES; i++) look(level, plan, somewhere(level, from), good);
        good.sort(BEST);
        List<BlockPos> origins = good.stream().map(l -> plan.anchor(level, l.at)).toList();
        // (One that nothing could ever stand by first: whether something does by another, the server has to wait to hear.)
        for (BlockPos o : origins) if (Starts.places(level, box(plan, o).inflatedBy(BESIDE), 0).isEmpty() && clear(level, plan, o, List.of())) return o;
        for (BlockPos o : origins) if (clear(level, plan, o, Starts.now(level, box(plan, o).inflatedBy(BESIDE), 0))) return o;
        return null;
    }
    private static BlockPos somewhere(ServerLevel level, Vec3 from) {
        double a = level.random.nextDouble() * Math.PI * 2, d = NEAREST + level.random.nextDouble() * (FURTHEST - NEAREST);
        int x = (int) (from.x + Math.cos(a) * d), z = (int) (from.z + Math.sin(a) * d);
        return new BlockPos(x, LandingSpots.height(level, x, z), z);
    }

    private static final Comparator<Look> BEST = Comparator.comparingDouble(Look::score).reversed();
    private static void look(ServerLevel level, Dungeon plan, BlockPos at, List<Look> good) {
        Double score = plan.judge(level, at);
        if (score != null) good.add(new Look(at, score));
    }

    /**
     * One place a tick, asked of the world's generator (no chunk is made): the best of {@link #TRIES} by the dungeon's own
     * {@link Dungeon#judge} that nothing stands on. The generator knows only the shape of the land: a level place by the water is where
     * towns and the Bureau's places are too, and one freighter in ten was put on top of one (December 2026).
     */
    static void search(ServerLevel level, Dungeon plan, DungeonData data, Vec3 from) {
        Search s = SEARCHES.computeIfAbsent(plan.name(), k -> new Search());
        if (s.looked < TRIES) {
            look(level, plan, somewhere(level, from), s.good);
            if (++s.looked == TRIES) s.good.sort(BEST);
            return;
        }
        // Sea all round, or something on all of them: look again from wherever they are by then.
        if (s.good.isEmpty()) { stopSearch(plan.name()); return; }
        if (s.round == null) {
            s.origin = plan.anchor(level, s.good.getFirst().at);
            s.round = new Starts(level, box(plan, s.origin).inflatedBy(BESIDE), 0);
        }
        if (!s.round.done()) return;
        boolean clear = clear(level, plan, s.origin, s.round.boxes());
        s.round.let();
        s.round = null;
        if (!clear) { s.good.removeFirst(); return; }
        stopSearch(plan.name());
        data.sites.put(plan.name(), new DungeonData.Site(plan.name(), s.origin));
        data.setDirty();
        sync(level.getServer());
    }
    static void stopSearch(String name) {
        Search s = SEARCHES.remove(name);
        if (s != null && s.round != null) s.round.let();
    }

    /** Whether {@code plan} could stand at {@code origin} with {@code standing} round there, clear of all of it, of every build that has come down and of wherever a player lives. */
    static boolean clear(ServerLevel level, Dungeon plan, BlockPos origin, List<BoundingBox> standing) {
        BoundingBox box = box(plan, origin), wide = box.inflatedBy(BESIDE);
        for (BoundingBox b : standing) if (b.intersects(wide.minX(), wide.minZ(), wide.maxX(), wide.maxZ())) return false;
        // Nor two of them within sight of each other: another has its place long before it is built.
        for (DungeonData.Site other : DungeonData.get(level.getServer()).sites.values()) {
            Dungeon there = other.name.equals(plan.name()) ? null : byName(other.name);
            if (there != null && box(there, other.origin).inflatedBy(APART).intersects(box.minX(), box.minZ(), box.maxX(), box.maxZ())) return false;
        }
        return !BuildFalls.near(level, box, BESIDE) && !PlayerHomes.near(level, box, PlayerHomes.FAR);
    }
    /** {@link #ground} in whole blocks. */
    static BoundingBox box(Dungeon plan, BlockPos origin) {
        AABB g = ground(plan, origin);
        return new BoundingBox((int) g.minX, (int) g.minY, (int) g.minZ, (int) g.maxX - 1, (int) g.maxY - 1, (int) g.maxZ - 1);
    }

    /** With nobody near: rooms won long ago are forgotten, and a cleared one wakes again in time. */
    private static void rest(Run run) {
        DungeonData.Site site = run.site;
        long now = run.level.getGameTime();
        boolean stale = !run.cleared() && site.open > 0 && now - site.touched > FORGETS;
        boolean slept = run.cleared() && now - site.clearedAt > WAKES_AGAIN;
        if (stale || slept) reset(run);
    }

    /** As far round {@code run} as whoever is near it is watched. */
    private static AABB about(Run run) {
        Blueprint blue = Blueprint.load(run.plan.blueprint());
        Vec3 corner = Vec3.atLowerCornerOf(run.corner);
        return new AABB(corner, corner.add(blue.width(), blue.height(), blue.depth())).inflate(WATCHED);
    }

    /**
     * Keeps {@code p} to the way through: into the first room from outside, and on only through gates that are open. Found
     * anywhere else (in a wall, past a shut gate, folded or thrown or dropped into a room from outside), they are put back
     * where they last rightly stood. Returns whether they are near enough for the rooms to run.
     */
    private static boolean watch(Run run, ServerPlayer p) {
        if (!about(run).contains(p.position())) {
            // (Only once they are away from every one of them: with the ship standing too, whoever climbed the lighthouse was thrown out of it.)
            if (RUNS.values().stream().noneMatch(other -> other.level == run.level && about(other).contains(p.position()))) GOOD.remove(p.getUUID());
            return false;
        }
        if (p.isSpectator() || p.isCreative() || !p.isAlive()) return true;
        Vec3 good = GOOD.get(p.getUUID()), barred = run.plan.bars(run, p, good);
        if (barred != null) { rightly(p, barred); return true; }
        int room = run.room(p.position());
        int from = good == null ? -1 : run.room(good);
        boolean outside = room < 0 && Sealed.at(run.level, p.blockPosition()) == null;
        // Someone who logs back in inside a room that is open is where they were.
        boolean back = good == null && p.tickCount < 40;
        boolean right = outside || room >= 0 && room <= run.open() && (from >= 0 || room == 0 || run.cleared() || back);
        if (right) {
            GOOD.put(p.getUUID(), p.position());
            WRONG.remove(p.getUUID());
            BlockPos cell = p.blockPosition().subtract(run.corner);
            Dungeon.Side side = room < 0 ? null : run.plan.side(cell.getX(), cell.getY(), cell.getZ());
            if (room == 0 && side == null && WELCOMED.add(p.getUUID() + run.plan.name())) p.sendSystemMessage(run.plan.welcome().copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            if (side != null && FOUND.add(p.getUUID() + side.id())) p.sendSystemMessage(Component.translatable("dungeon.heroesevolved." + side.id() + ".found").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return true;
        }
        // A step's grace: a body passing a corner of a wall it was pushed into comes out by itself.
        if (room < 0 && WRONG.merge(p.getUUID(), 1, Integer::sum) < 4) return true;
        Vec3 to = good != null ? good : run.world(run.plan.doorstep().x, run.plan.doorstep().y, run.plan.doorstep().z);
        WRONG.remove(p.getUUID());
        p.stopRiding();
        p.teleportTo(run.level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        GOOD.put(p.getUUID(), to);
        run.level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1, .5F);
        p.displayClientMessage(Component.translatable("dungeon.heroesevolved.put_back").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return true;
    }

    /** {@code p} was put at {@code at} by something that may (a scene, a door that turns people round): that is where they belong. */
    public static void rightly(ServerPlayer p, Vec3 at) {
        GOOD.put(p.getUUID(), at);
        WRONG.remove(p.getUUID());
        com.jayptucker.heroesevolved.forcefield.Fields.rightly(p, at);
    }

    // ------------------------------------------------------------------ what breaking a block posts before it asks

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void broken(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && Sealed.hard(level, event.getPos(), event.getState())) event.setCanceled(true);
    }

    /** A blast drops a block's loot before it asks for the change, so sealed ones are taken out of it here. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blast(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) event.getAffectedBlocks().removeIf(at -> Sealed.at(level, at) != null);
    }

    /** A fist on a breaker throws it as a hand would (nothing else happens to a sealed block that is hit). */
    @SubscribeEvent
    public static void struck(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState state = level.getBlockState(event.getPos());
        if (state.getBlock() instanceof LeverBlock lever && !state.getValue(LeverBlock.POWERED) && Sealed.at(level, event.getPos()) != null)
            lever.pull(state, level, event.getPos(), event.getEntity());
    }
}
