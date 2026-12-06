package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.VillageThanks;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.village.Villagers;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Where the taken are held (December 2026). When the Company takes someone with a gift ({@link Taken}), it holds them
 * for a day in a camp out in the wild, {@link #NEAREST} to {@link #FURTHEST} blocks from where they were taken, before
 * they are moved and turned into one of its assets. A fence, four floodlights and a cell in the middle; two guards
 * walking the fence, a Suppressor at the cell, and drones overhead (searchlights at night).
 * <ul>
 *   <li><b>Finding it:</b> the band whispers where it is (to anyone with a radio, and anyone who saw them taken), the
 *   villages talk about the lights, and at night its floodlights sweep the sky ({@link Piece#COMPANY_CAMP_LIGHTS}).</li>
 *   <li><b>Getting them out:</b> open the cell's gate (or break a bar), and they follow you; get them past the fence and
 *   they are free ({@link #FREE}): they go home with their gift, their village's guardian.</li>
 *   <li><b>Unseen or not:</b> a guard sees only what is in front of him ({@link #SIGHT}, half as far crouching, closer at
 *   night outside the lights); a drone sees what its light finds. Seen inside the fence and the camp is alarmed: they
 *   fight, and the Company remembers who broke in. Get them out unseen and nobody files a thing.</li>
 *   <li><b>Too late:</b> a day after it was pitched it packs up, every block back as it was, and they are still the
 *   Company's: they come again with a raid.</li>
 * </ul>
 * An operation of the place: its subject is null. Its blocks are {@link TemporaryBlocks}, which put back what was there
 * even across a restart. What the player sees: {@code docs/company-notices.md}, "Where the taken are held".
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Camp extends CompanyOps.Op {
    /** On the camp's prisoner. Loaded from a save without its camp, they are still the Company's: turned away. */
    public static final String PRISONER = HeroesEvolved.MOD_ID + "_camp_prisoner";
    /** It stands a day; it is pitched this long after they are taken. */
    public static final int LASTS = 24_000, PITCH_AFTER = 200;
    /** How far from where they were taken. */
    public static final double NEAREST = 96, FURTHEST = 160;
    /** The fence runs this far out from the middle (a square {@code 2R + 1} across); its opening faces south. */
    public static final int R = 7;
    /** Past this from the middle, they are out of the camp and free. */
    public static final double FREE = R + 6;
    /** How far a guard sees, by day or under the lights, and at night out in the dark; half as far for anyone crouching. */
    public static final double SIGHT = 20, DARK_SIGHT = 10;
    /** A guard's field of view, either side of where he looks (degrees). */
    public static final float VIEW = 70;
    /** Anyone seen this near the middle has broken in. */
    public static final double INSIDE = R + 3;
    /** Never more than this many camps at once. */
    public static final int MOST = 2;
    /** Broke in and was seen. */
    public static final float BROKE_IN = 10;
    /** Once they are free, or every guard is down, the camp packs up this long after. */
    public static final int STRIKE_AFTER = 200;
    /** How often its lights are sent at night: a second short of their set piece's length, so they cross-fade. */
    static final int LIGHTS_EVERY = 200;

    public enum Stage { HOLDING, ALARM, FREED, STRUCK }

    private record Pending(ServerLevel level, Taken.Person person, Vec3 taken, long due, String key, int[] attempt, Vec3[] candidate) {}
    private static final List<Pending> PENDING = new ArrayList<>();
    private static int sequence;

    final Taken.Person person;
    final BlockPos center;
    final List<BlockPos> placed = new ArrayList<>();
    final List<BlockPos> bars = new ArrayList<>();
    BlockPos gate;
    Villager prisoner;
    CompanyAgentEntity suppressor;
    Stage stage = Stage.HOLDING;
    int stageAge;
    boolean open, everSeen;
    ServerPlayer freer;
    final Set<UUID> brokeIn = new HashSet<>(), fought = new HashSet<>();
    final int[] corner = new int[2], pause = new int[2];
    final ServerBossEvent bar = new ServerBossEvent(Component.literal("Company camp"), BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.PROGRESS);

    private Camp(ServerLevel level, Taken.Person person, BlockPos center) {
        super(level, null);
        this.person = person;
        this.center = center.immutable();
    }

    @Override public CompanyOps.Kind kind() { return CompanyOps.Kind.CAMP; }
    public Stage stage() { return stage; }
    public BlockPos center() { return center; }
    public Villager prisoner() { return prisoner; }
    public Taken.Person person() { return person; }
    public BlockPos gate() { return gate; }
    public boolean opened() { return open; }
    /** Whether anyone was seen breaking in. */
    public boolean seen() { return everSeen; }
    /** Ticks left before it packs up. */
    public int left() { return Math.max(0, LASTS - age); }

    @Override boolean holds(Entity e) { return e != null && e == prisoner; }
    @Override List<Entity> held() { return prisoner == null ? List.of() : List.of(prisoner); }

    // ------------------------------------------------------------------
    // Pitching it
    // ------------------------------------------------------------------

    /**
     * The Company took {@code person} at {@code taken}: they will be held a day in a camp out in the wild. Game-test
     * servers pitch none by themselves (a camp a hundred blocks off would land in another test); tests call {@link #pitch}.
     */
    public static void taken(ServerLevel level, Taken.Person person, Vec3 taken) {
        if (person == null || level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) return;
        if (all().size() + PENDING.size() >= MOST) return;
        PENDING.add(new Pending(level, person, taken, level.getGameTime() + PITCH_AFTER, "camp:" + (++sequence), new int[1],
                new Vec3[] {null}));
    }

    /** Camps standing now. */
    public static List<Camp> all() {
        List<Camp> out = new ArrayList<>();
        for (CompanyOps.Op op : CompanyOps.all()) if (op instanceof Camp c && !c.over()) out.add(c);
        return out;
    }

    /** Camps waiting to be pitched (tests, admin). */
    public static int pending() { return PENDING.size(); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        for (Pending p : List.copyOf(PENDING)) {
            if (p.level.getServer() != event.getServer() || p.level.getGameTime() < p.due) continue;
            if (p.candidate[0] == null) p.candidate[0] = candidate(p.level, p.taken, p.attempt[0]);
            BlockPos at = BlockPos.containing(p.candidate[0]);
            if (!CompanyOps.ready(p.level, at)) {
                if (p.level.getGameTime() > p.due + 1200) { VillageTickets.release(p.key); PENDING.remove(p); }
                else VillageTickets.hold(p.level, at, p.key);
                continue;
            }
            BlockPos ground = BlockPos.containing(CompanyOps.ground(p.level, at.getX() + .5, at.getZ() + .5, at.getY()));
            if (!suitable(p.level, ground) && ++p.attempt[0] < 6) {
                VillageTickets.release(p.key);
                p.candidate[0] = null;
                continue;
            }
            PENDING.remove(p);
            if (!wet(p.level, ground)) pitch(p.level, p.person, ground, p.taken);
            VillageTickets.release(p.key);
        }
    }

    /** The {@code attempt}th place tried, round where they were taken. */
    private static Vec3 candidate(ServerLevel level, Vec3 taken, int attempt) {
        double a = level.random.nextDouble() * Math.PI * 2 + attempt * Math.PI / 3;
        double d = NEAREST + level.random.nextDouble() * (FURTHEST - NEAREST);
        return new Vec3(taken.x + Math.cos(a) * d, taken.y, taken.z + Math.sin(a) * d);
    }

    /** Ground fit for a camp: fairly level across the fence, dry, no trees in it, and no village there. */
    static boolean suitable(ServerLevel level, BlockPos at) {
        if (wet(level, at) || Villages.hasBell(level, at)) return false;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -R; dx <= R; dx += 2)
            for (int dz = -R; dz <= R; dz += 2) {
                int x = at.getX() + dx, z = at.getZ() + dz;
                if (!level.hasChunkAt(new BlockPos(x, at.getY(), z))) return false;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
            }
        return hi - lo <= 3;
    }

    private static boolean wet(ServerLevel level, BlockPos at) {
        return !level.getFluidState(at).isEmpty() || !level.getFluidState(at.below()).isEmpty();
    }

    /**
     * Pitches a camp holding {@code person} with its middle at {@code ground} now (tests, admin, and {@link #tick}).
     * {@code taken} is where they were taken (null: nowhere in particular). Null if it couldn't be.
     */
    public static Camp pitch(ServerLevel level, Taken.Person person, BlockPos ground, Vec3 taken) {
        if (!CompanyOps.ready(level, ground)) return null;
        Camp op = new Camp(level, person, ground);
        op.keep(ground, "camp");
        op.build();
        // Fences and bars have joined up with their neighbours: that is how they were placed (for expiry and restarts).
        for (BlockPos p : op.placed) TemporaryBlocks.settle(level, p);
        if (!op.jail()) { op.unbuild(); return null; }
        Vec3 c = Vec3.atBottomCenterOf(ground);
        Vec3[] posts = {c.add(R - 1.5, 0, -R + 1.5), c.add(-R + 1.5, 0, R - 1.5)};
        for (int i = 0; i < 2; i++) {
            // Searched from the floor up: from the usual two blocks above, the canopy's roof is the first place to stand.
            Vec3 at = CompanyOps.ground(level, posts[i].x, posts[i].z, c.y - 2);
            op.spawn(CompanyAgentEntity.Role.GUARD, at, level.random.nextFloat() * 360);
            op.corner[i] = i * 2;
        }
        Vec3 by = CompanyOps.ground(level, c.x, c.z + 2.5, c.y - 2);
        op.suppressor = op.spawn(CompanyAgentEntity.Role.SUPPRESSOR, by, 0);
        if (op.agents.isEmpty()) { op.release(); op.unbuild(); return null; }
        for (int i = 0; i < 2; i++) {
            CompanyDrone d = op.launch(c.add(i * 4 - 2, 1, -R + 2));
            if (d != null) op.patrol(d, i);
        }
        CompanyOps.add(op);
        op.announce(taken);
        HeroesEvolved.LOGGER.info("The Company holds {} in a camp at {}", person.name(), ground);
        return op;
    }

    /** The fence, its four floodlights, the guards' canopy and the cell. */
    private void build() {
        BlockState fence = Blocks.DARK_OAK_FENCE.defaultBlockState(), light = Blocks.SEA_LANTERN.defaultBlockState(),
                cloth = Blocks.GRAY_WOOL.defaultBlockState(), bars = Blocks.IRON_BARS.defaultBlockState();
        // Each column's ground is read before anything goes up: the corner posts stand on the fence, not on top of it.
        java.util.Map<Long, BlockPos> feet = new java.util.HashMap<>();
        for (int dx = -R; dx <= R; dx++)
            for (int dz = -R; dz <= R; dz++) {
                if (Math.abs(dx) != R && Math.abs(dz) != R) continue;
                // The way in: a gap three wide in the south side.
                if (dz == R && Math.abs(dx) <= 1) continue;
                BlockPos foot = top(dx, dz);
                feet.put(BlockPos.asLong(dx, 0, dz), foot);
                put(foot, fence);
            }
        for (int sx : new int[] {-R, R})
            for (int sz : new int[] {-R, R}) {
                BlockPos foot = feet.get(BlockPos.asLong(sx, 0, sz));
                put(foot.above(), fence);
                put(foot.above(2), fence);
                put(foot.above(3), light);
            }
        // The guards' canopy: four posts and a grey cloth roof in the north-east corner.
        int y = top(R - 3, -R + 2).getY();
        for (int[] post : new int[][] {{R - 4, -R + 1}, {R - 1, -R + 1}, {R - 4, -R + 3}, {R - 1, -R + 3}}) {
            put(new BlockPos(center.getX() + post[0], y, center.getZ() + post[1]), fence);
            put(new BlockPos(center.getX() + post[0], y + 1, center.getZ() + post[1]), fence);
        }
        for (int dx = R - 4; dx <= R - 1; dx++)
            for (int dz = -R + 1; dz <= -R + 3; dz++) put(new BlockPos(center.getX() + dx, y + 2, center.getZ() + dz), cloth);
        // The cell: iron bars round the middle, two high, and a gate on its south side.
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos p = center.offset(dx, 0, dz);
                if (dx == 0 && dz == 1) {
                    gate = p.immutable();
                    put(p, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.SOUTH));
                    continue;
                }
                if (put(p, bars)) this.bars.add(p.immutable());
                put(p.above(), bars);
            }
    }

    /** Ground level at {@code (dx, dz)} from the middle: where something stands there. */
    private BlockPos top(int dx, int dz) {
        int x = center.getX() + dx, z = center.getZ() + dz;
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    private boolean put(BlockPos at, BlockState state) {
        if (!TemporaryBlocks.place(level, at, state, LASTS + 1200, null)) return false;
        placed.add(at.immutable());
        return true;
    }

    /** Every block it put down, back as it was. */
    private void unbuild() {
        for (BlockPos p : placed) TemporaryBlocks.restoreBlock(level, p);
        placed.clear();
    }

    /** The prisoner, in the cell: themselves as they were (a scene's body until they are free). */
    private boolean jail() {
        Villager v = Villagers.actor(level);
        if (v == null) return false;
        Vec3 c = Vec3.atBottomCenterOf(center);
        v.moveTo(c.x, c.y, c.z, level.random.nextFloat() * 360, 0);
        if (!person.was().isEmpty())
            VillagerData.CODEC.parse(NbtOps.INSTANCE, person.was()).result().ifPresent(v::setVillagerData);
        v.setCustomName(Component.literal(person.first()));
        v.setPersistenceRequired();
        v.addTag(PRISONER);
        v.addTag(CompanyOps.PRISONER_TAG);
        CompanyOps.LIVE.add(v.getUUID());
        if (!level.addFreshEntity(v)) { CompanyOps.LIVE.remove(v.getUUID()); return false; }
        prisoner = v;
        return true;
    }

    private void release() {
        if (prisoner != null) { CompanyOps.LIVE.remove(prisoner.getUUID()); prisoner.discard(); }
    }

    /** Word of where it is: to whoever saw them taken, and on the band to anyone with a radio. */
    private void announce(Vec3 taken) {
        Vec3 c = Vec3.atCenterOf(center);
        VillageMemory.Village near = nearestVillage();
        String where = near == null ? "" : Math.round(Math.sqrt(near.bell().distSqr(center)) / 10.0) * 10 + " blocks "
                + direction(Vec3.atCenterOf(near.bell()), c) + " of " + near.name();
        Set<ServerPlayer> told = new java.util.LinkedHashSet<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            if (taken != null && p.position().distanceToSqr(taken) <= 96 * 96 || p.position().distanceToSqr(c) <= 96 * 96) told.add(p);
        }
        told.addAll(EmergencyBand.withRadio(level.players().stream()
                .filter(p -> p.position().distanceToSqr(c) <= EmergencyBand.range() * (double) EmergencyBand.range()).toList()));
        for (ServerPlayer p : told) {
            String here = Math.round(Math.sqrt(p.blockPosition().distSqr(center)) / 10.0) * 10 + " blocks " + direction(p.position(), c) + " of you";
            p.sendSystemMessage(Component.literal("On the band, a whisper: \"They didn't take " + person.first() + " far. A camp, "
                    + (where.isEmpty() ? here : where + " (" + here + ")") + ". Floodlights. They move them in the morning.\"")
                    .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        }
        if (near != null)
            BandChatter.news(level, near.bell(), "Floodlights out " + direction(Vec3.atCenterOf(near.bell()), c) + " of " + near.name()
                    + ". The Company's holding someone out there.", LASTS);
    }

    private VillageMemory.Village nearestVillage() {
        VillageMemory.Village best = null;
        for (VillageMemory.Village v : VillageMemory.all(level))
            if (v.bell().distSqr(center) <= 640 * 640 && (best == null || v.bell().distSqr(center) < best.bell().distSqr(center))) best = v;
        return best;
    }

    /** Which way {@code to} lies from {@code from}, as a person would say it: "north-east". */
    public static String direction(Vec3 from, Vec3 to) {
        double a = Math.toDegrees(Math.atan2(to.x - from.x, -(to.z - from.z)));
        String[] names = {"north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west"};
        return names[Math.floorMod(Math.round((float) (a / 45)), 8)];
    }

    // ------------------------------------------------------------------
    // Holding them
    // ------------------------------------------------------------------

    @Override boolean lostTrack() {
        return super.lostTrack() || CompanyOps.lost(prisoner);
    }

    @Override void tick() {
        stageAge++;
        if (age % 10 == 0) bar();
        if (age % LIGHTS_EVERY == 1 && CompanyOps.dark(level))
            SetPiecePayload.send(level, Piece.COMPANY_CAMP_LIGHTS, Vec3.atBottomCenterOf(center), Vec3.atBottomCenterOf(center), 32F, null);
        if (age % 40 == 0) for (int i = 0; i < drones.size(); i++) patrol(drones.get(i), i);
        if (prisoner != null && (!prisoner.isAlive() || prisoner.isRemoved()) && !CompanyOps.lost(prisoner) && stage != Stage.FREED) {
            died();
            return;
        }
        switch (stage) {
            // With its guards down it still stands until they are out (or the day is up).
            case HOLDING, ALARM, STRUCK -> hold();
            case FREED -> {
                for (CompanyAgentEntity a : standing()) if (a.getTarget() == null && age % 10 == 0) a.walkTo(Vec3.atBottomCenterOf(center), 0.9);
                if (stageAge >= STRIKE_AFTER) strike(null);
            }
        }
        if (age >= LASTS) strike("The camp packs up and is gone, and " + person.first() + " with it. The Company still has them.");
    }

    private void hold() {
        List<CompanyAgentEntity> standing = standing();
        if (standing.isEmpty() && stage != Stage.STRUCK) {
            tell(Vec3.atCenterOf(center), 64, "The camp's guards are down. Open the cell and get " + person.first() + " out.");
            to(Stage.STRUCK);
        }
        if (stage == Stage.HOLDING && age % 10 == 0) patrol(standing);
        if (age % 5 == 0) watch(standing);
        if (!open && age % 5 == 0 && broken()) cellOpened();
        if (open && prisoner != null && age % 5 == 0) follow();
        if (prisoner != null && Vec3.atBottomCenterOf(center).subtract(prisoner.position()).horizontalDistance() > FREE) freed();
    }

    /** The two guards walk the fence, corner to corner, the opposite ways round, stopping to look at each. */
    private void patrol(List<CompanyAgentEntity> standing) {
        for (int i = 0; i < 2; i++) {
            if (i >= agents.size()) break;
            CompanyAgentEntity a = agents.get(i);
            if (!standing.contains(a) || a.getTarget() != null || a == suppressor) continue;
            Vec3 to = cornerAt(corner[i]);
            if (a.position().subtract(to).horizontalDistanceSqr() <= 2.25) {
                if (++pause[i] >= 4) { pause[i] = 0; corner[i] = Math.floorMod(corner[i] + (i == 0 ? 1 : -1), 4); }
            } else a.walkTo(to, 0.7);
        }
        if (suppressor != null && standing.contains(suppressor) && suppressor.getTarget() == null)
            suppressor.walkTo(Vec3.atBottomCenterOf(center).add(0, 0, 2.5), 0.7);
    }

    /** Inside corner {@code i} of the fence, clockwise from the north-west. */
    private Vec3 cornerAt(int i) {
        double d = R - 1.5;
        double[][] k = {{-d, -d}, {d, -d}, {d, d}, {-d, d}};
        Vec3 c = Vec3.atBottomCenterOf(center);
        // From the floor up: the north-east corner is under the canopy, whose roof would come first from above.
        return CompanyOps.ground(level, c.x + k[i][0], c.z + k[i][1], c.y - 2);
    }

    private void patrol(CompanyDrone d, int i) {
        if (d == null || !d.isAlive()) return;
        boolean dark = CompanyOps.dark(level);
        d.light(dark);
        if (dark) d.sweep(Vec3.atBottomCenterOf(center), R + 8 + i * 4, 11);
        else d.orbit(Vec3.atBottomCenterOf(center), R + 5 + i * 3, 14);
    }

    /** Whoever a guard or a drone sees inside sets off the alarm. */
    private void watch(List<CompanyAgentEntity> standing) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative() || brokeIn.contains(p.getUUID())) continue;
            if (Vec3.atBottomCenterOf(center).subtract(p.position()).horizontalDistance() > INSIDE) continue;
            if (seenBy(p, standing) == null) continue;
            alarm(p);
        }
    }

    /** Who sees {@code p}: a guard looking their way, or a drone; null if nobody. */
    Entity seenBy(ServerPlayer p, List<CompanyAgentEntity> standing) {
        if (CompanyAttention.hidden(p)) return null;
        CompanyDrone d = eyesOn(p);
        if (d != null) return d;
        boolean lit = Vec3.atBottomCenterOf(center).subtract(p.position()).horizontalDistance() <= R + 1;
        double reach = (lit || !CompanyOps.dark(level) ? SIGHT : DARK_SIGHT) * (p.isCrouching() ? .5 : 1);
        for (CompanyAgentEntity a : standing) {
            if (a.outCold() || a.distanceTo(p) > reach || !a.hasLineOfSight(p)) continue;
            Vec3 look = Vec3.directionFromRotation(0, a.getYHeadRot()), to = p.position().subtract(a.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 1 || Math.toDegrees(Math.acos(Mth.clamp(look.dot(to.normalize()), -1, 1))) <= VIEW) return a;
        }
        return null;
    }

    private void alarm(ServerPlayer p) {
        brokeIn.add(p.getUUID());
        everSeen = true;
        CompanyAttention.raise(p, BROKE_IN, null, "broke into a Company camp");
        if (stage == Stage.HOLDING) {
            to(Stage.ALARM);
            CompanyAgentEntity a = standing().isEmpty() ? null : standing().getFirst();
            if (a != null) speak(a, "Intruder! Lock it down!", 48);
            level.playSound(null, center, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 2, 0.5F);
            for (CompanyDrone d : drones()) d.track(p);
        }
    }

    /** Whether the cell is open: its gate opened or gone, or a bar broken. */
    private boolean broken() {
        BlockState g = level.getBlockState(gate);
        if (!g.is(Blocks.SPRUCE_FENCE_GATE) || g.getValue(FenceGateBlock.OPEN)) return true;
        for (BlockPos b : bars) if (!level.getBlockState(b).is(Blocks.IRON_BARS)) return true;
        return false;
    }

    private void cellOpened() {
        open = true;
        freer = nearest(prisoner != null ? prisoner.position() : Vec3.atCenterOf(center), 8);
        if (prisoner != null) Shouts.say(level, prisoner, freer != null ? "You came for me? Get me out of here!" : "The door! Somebody's here!", 80);
        level.playSound(null, gate, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1, 0.8F);
        // Opening it under a guard's eyes is breaking in.
        if (freer != null && stage == Stage.HOLDING && seenBy(freer, standing()) != null) alarm(freer);
    }

    /** Once out, they keep close to whoever came for them (or the nearest of anyone), unless carried. */
    private void follow() {
        if (EntityCarryService.isBeingCarried(prisoner)) return;
        ServerPlayer lead = freer != null && !freer.isRemoved() && freer.distanceTo(prisoner) <= 24 ? freer : nearest(prisoner.position(), 24);
        if (lead == null) return;
        freer = lead;
        if (lead.distanceTo(prisoner) > 2.5)
            prisoner.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(lead.position(), 0.75F, 1));
    }

    private ServerPlayer nearest(Vec3 at, double within) {
        ServerPlayer best = null;
        for (ServerPlayer p : level.players())
            if (!p.isSpectator() && p.position().distanceToSqr(at) <= within * within && (best == null || p.position().distanceToSqr(at) < best.position().distanceToSqr(at)))
                best = p;
        return best;
    }

    /**
     * Out past the fence: free. They become who they were, their gift awake and good, and go home to guard it. Whoever
     * brought them out is thanked by the one rule; if anyone was seen breaking in, the Company knows who did it.
     */
    private void freed() {
        Villager actor = prisoner;
        prisoner = null;
        CompanyOps.LIVE.remove(actor.getUUID());
        ServerPlayer by = freer != null && !freer.isRemoved() ? freer : nearest(actor.position(), 32);
        List<ServerPlayer> there = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(actor) <= 32 * 32) there.add(p);
        Villager v = EntityType.VILLAGER.create(level);
        Villager back = null;
        if (v != null) {
            v.moveTo(actor.getX(), actor.getY(), actor.getZ(), actor.getYRot(), 0);
            v.setVillagerData(actor.getVillagerData());
            v.setPersistenceRequired();
            actor.discard();
            back = Villagers.enter(level, v);
            if (back != null) {
                GiftedVillagers.give(back, person.power());
                Renegades.guard(back, person.power(), person.home(), Rarity.roll(back.getRandom(), Rarity.UNCOMMON), person.name(), false);
                level.playSound(null, back.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.4F, 1);
            }
        } else actor.discard();
        Taken.remove(level, person.id());
        VillageThanks.pay(VillageMemory.Outcome.SAVED, by, there, false);
        if (everSeen && by != null) CompanyAttention.raise(by, CompanyAttention.FREED, null, "freed someone from a Company camp");
        String line = person.first() + " is free. They're going home to " + person.village() + ", and their gift will guard it."
                + (everSeen ? "" : " Nobody saw a thing.");
        for (ServerPlayer p : there) p.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GREEN));
        BandChatter.news(level, person.home(), person.first() + " is back! Walked out of a Company camp, they say.", 24_000);
        to(Stage.FREED);
    }

    private void died() {
        Taken.remove(level, person.id());
        tell(Vec3.atCenterOf(center), 64, person.first() + " didn't make it out. The Company packs up its camp.");
        prisoner = null;
        to(Stage.FREED);
    }

    private void to(Stage next) {
        stage = next;
        stageAge = 0;
    }

    /** It packs up: the guards go, the blocks go back, and anyone still in the cell goes with them. */
    void strike(String line) {
        if (over) return;
        if (line != null) tell(Vec3.atCenterOf(center), 64, line);
        release();
        prisoner = null;
        for (CompanyAgentEntity a : agents) CompanyOps.leave(a);
        unbuild();
        to(Stage.STRUCK);
        finish(0);
    }

    @Override void callOff() { strike(null); }

    @Override void finish(long rest) {
        super.finish(rest);
        bar.removeAllPlayers();
    }

    @Override void hurtBy(ServerPlayer p, CompanyAgentEntity agent) {
        fought.add(p.getUUID());
        if (!brokeIn.contains(p.getUUID())) alarm(p);
    }

    @Override void down(CompanyAgentEntity agent, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer p) fought.add(p.getUUID());
    }

    @Override boolean stops(CompanyAgentEntity agent, ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return false;
        if (fought.contains(p.getUUID())) return true;
        return stage == Stage.ALARM && brokeIn.contains(p.getUUID())
                && Vec3.atBottomCenterOf(center).subtract(p.position()).horizontalDistance() <= INSIDE + 12;
    }

    private void bar() {
        int s = left() / 20;
        String doing = switch (stage) {
            case HOLDING -> person.first() + " held";
            case ALARM -> "ALARM";
            case FREED -> prisoner == null ? person.first() + " out" : person.first() + " held";
            case STRUCK -> "guards down";
        };
        bar.setName(Component.literal("Company camp   " + doing + "   Moves them in " + s / 60 + ":" + String.format("%02d", s % 60)));
        bar.setProgress(Mth.clamp(left() / (float) LASTS, 0, 1));
        bar.setColor(stage == Stage.ALARM ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.WHITE);
        Vec3 c = Vec3.atCenterOf(center);
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (p.isRemoved() || p.position().distanceToSqr(c) > 80 * 80) bar.removePlayer(p);
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.position().distanceToSqr(c) <= 64 * 64) bar.addPlayer(p);
    }

    /** Brings its end {@code ticks} closer (tests, previews, admin). */
    public void age(int ticks) { age += ticks; }

    /** Packs every camp up and drops any waiting to be pitched (admin, tests). Returns how many. */
    public static int clear() {
        int n = PENDING.size();
        for (Pending p : PENDING) VillageTickets.release(p.key);
        PENDING.clear();
        for (Camp c : all()) { c.strike(null); n++; }
        return n;
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        for (Camp c : all()) c.unbuild();
        PENDING.clear();
    }

    /** For the admin status. */
    public String describe() {
        return person.first() + " held at " + center.toShortString() + ", " + stage.name().toLowerCase()
                + ", " + left() / 1200 + " min left" + (open ? ", cell open" : "");
    }
}
