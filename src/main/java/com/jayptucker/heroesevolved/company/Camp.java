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
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.PlayerHomes;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.VillageThanks;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.village.Villagers;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
 * they are moved and turned into one of its assets. The camp is the {@code company_camp} blueprint ({@link CampLayout}):
 * a chain-link fence with floodlight masts on its corners and a gate on the south, three caged pens in the middle (they
 * are held in the middle one), tents, a command post, drone pads, a watchtower and the vans that will move them; two
 * guards walking a round of the pens, a Suppressor at the cell, and drones overhead (searchlights at night).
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
 * An operation of the place: its subject is null. Its blocks, and the ground it levels to stand on, are
 * {@link TemporaryBlocks}, which put back what was there even across a restart; broken, they drop nothing. What the player sees: {@code docs/company-notices.md}, "Where the taken are held".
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
    public static final int R = CampLayout.R;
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

    private record Pending(ServerLevel level, Taken.Person person, Vec3 taken, long due, String key, int[] attempt, Vec3[] candidate,
                           ServerPlayer captive) {}
    private static final List<Pending> PENDING = new ArrayList<>();
    private static int sequence;

    final Taken.Person person;
    final BlockPos center;
    /** Every block it put down, in the order it went down (taken down the other way round, the held before the holders). */
    final List<BlockPos> placed = new ArrayList<>();
    final Set<BlockPos> scenery = new HashSet<>();
    final List<BlockPos> bars = new ArrayList<>();
    /** The guards' round, clockwise from the north-west, and the camp's other marked spots (blueprint markers). */
    final List<BlockPos> patrol = new ArrayList<>(), pads = new ArrayList<>();
    BlockPos gate, cell, post;
    final List<BlockPos> guards = new ArrayList<>();
    Villager prisoner;
    CompanyAgentEntity suppressor;
    Stage stage = Stage.HOLDING;
    int stageAge;
    boolean open, everSeen;
    ServerPlayer freer;
    final Set<UUID> brokeIn = new HashSet<>(), fought = new HashSet<>();
    final int[] corner = new int[2], pause = new int[2];
    /** A captured player held here instead of a villager (capture/Capture); null for a villager's camp. */
    ServerPlayer captive;
    UUID captiveId;
    String captiveName;
    /** The field office's locker and the note with its code, where the doctor waits, and the bar that can be worked loose. */
    BlockPos locker, codeSign, doctorPost, looseBar;
    String code;
    final Set<UUID> knowsCode = new HashSet<>();
    CompanyAgentEntity doctor;
    /** Ticks the captive has been held; the bar's knocks; whether the doctor has spoken, let them go, they got out, the gear. */
    int heldFor, barHits;
    long lastKnock = -1000;
    boolean talked, released, out, gearClaimed, hinted;
    final ServerBossEvent bar = new ServerBossEvent(Component.literal("Company camp"), BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.PROGRESS);

    private Camp(ServerLevel level, Taken.Person person, BlockPos center) {
        super(level, null);
        this.person = person;
        this.center = center.immutable();
    }

    /** When the doctor comes to talk, when he gives the injection, and how long the camp waits for the gear after. */
    public static final int DOCTOR_AT = 400, INJECT_AT = 6000, GEAR_WAIT = 6000;
    /** Knocks to work the loose bar free, and the least time between them. */
    public static final int BAR_KNOCKS = 6, KNOCK_GAP = 8;

    /** Who is held: the villager's first name, or the captured player's. */
    public String who() { return captiveName != null ? captiveName : person.first(); }
    /** The captured player held here, or null. */
    public ServerPlayer captive() { return captive; }
    public boolean released() { return released; }
    public BlockPos locker() { return locker; }
    public BlockPos codeSign() { return codeSign; }
    public BlockPos looseBar() { return looseBar; }
    public String code() { return code; }
    public CompanyAgentEntity doctor() { return doctor; }
    public int heldFor() { return heldFor; }
    /** Brings the captive's injection {@code ticks} closer (tests, admin). */
    public void hurry(int ticks) { heldFor += ticks; }

    @Override public CompanyOps.Kind kind() { return CompanyOps.Kind.CAMP; }
    public Stage stage() { return stage; }
    public BlockPos center() { return center; }
    public Villager prisoner() { return prisoner; }
    public Taken.Person person() { return person; }
    public BlockPos gate() { return gate; }
    /** Where the taken stands in the cell. */
    public BlockPos cell() { return cell; }
    /** The guards' round, clockwise from the north-west. */
    public List<BlockPos> patrol() { return List.copyOf(patrol); }
    /** The drone pads' middles (the ground block). */
    public List<BlockPos> pads() { return List.copyOf(pads); }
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
                new Vec3[] {null}, null));
    }

    /**
     * The Company cuffed and hooded {@code captive} at {@code taken} ({@code capture/Capture}): a camp is pitched for
     * them as for a villager, however many stand already. False on game-test servers (tests call {@link #hold}).
     */
    public static boolean captured(ServerLevel level, ServerPlayer captive, Vec3 taken) {
        if (level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) return false;
        queue(level, captive, taken);
        return true;
    }

    /** Queues a camp for {@code captive} (tests call it directly, as {@link #captured} queues none on a game-test server). */
    static void queue(ServerLevel level, ServerPlayer captive, Vec3 taken) {
        PENDING.add(new Pending(level, null, taken, level.getGameTime() + PITCH_AFTER, "camp:" + (++sequence), new int[1],
                new Vec3[] {null}, captive));
    }

    /**
     * Forgets a camp still waiting to be pitched for {@code captive} (they logged out on the road, died, or were freed).
     * Matched by UUID: a respawned player is a new body.
     */
    public static void dropPending(ServerPlayer captive) {
        for (Pending p : List.copyOf(PENDING))
            if (p.captive != null && p.captive.getUUID().equals(captive.getUUID())) { VillageTickets.release(p.key); PENDING.remove(p); }
    }

    /** Whether a camp is waiting to be pitched for {@code captive}. */
    public static boolean pendingFor(ServerPlayer captive) {
        for (Pending p : PENDING) if (p.captive != null && p.captive.getUUID().equals(captive.getUUID())) return true;
        return false;
    }

    /** The camp holding {@code player}, or null. */
    public static Camp holding(ServerPlayer player) {
        for (Camp c : all()) if (c.captiveId != null && c.captiveId.equals(player.getUUID())) return c;
        return null;
    }

    /** The standing camp {@code pos} belongs to (its blocks, or inside its fence), or null. */
    public static Camp at(ServerLevel level, BlockPos pos) {
        for (Camp c : all())
            if (c.level == level && Math.abs(pos.getX() - c.center.getX()) <= R + 2 && Math.abs(pos.getZ() - c.center.getZ()) <= R + 2) return c;
        return null;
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
            // A captive who died on the road is nobody's to hold (the dead body stays until they respawn).
            if (p.captive != null && (p.captive.isRemoved() || !p.captive.isAlive())) { VillageTickets.release(p.key); PENDING.remove(p); continue; }
            if (!CompanyOps.ready(p.level, at)) {
                if (p.level.getGameTime() > p.due + 1200) {
                    VillageTickets.release(p.key);
                    PENDING.remove(p);
                    if (p.captive != null) com.jayptucker.heroesevolved.capture.Capture.dropped(p.captive);
                }
                else VillageTickets.hold(p.level, at, p.key);
                continue;
            }
            BlockPos ground = land(p.level, at.getX(), at.getZ(), at.getY());
            // (Uneven ground is put up with in the end. Somebody's door never is.)
            boolean home = PlayerHomes.near(p.level, new BoundingBox(ground).inflatedBy(R), PlayerHomes.BESIDE);
            if ((home || !suitable(p.level, ground)) && ++p.attempt[0] < (home ? 12 : 6)) {
                VillageTickets.release(p.key);
                p.candidate[0] = null;
                continue;
            }
            PENDING.remove(p);
            Camp pitched = home || wet(p.level, ground) ? null : p.captive != null ? hold(p.level, p.captive, ground, p.taken)
                    : pitch(p.level, p.person, ground, p.taken);
            if (pitched == null && p.captive != null) com.jayptucker.heroesevolved.capture.Capture.dropped(p.captive);
            VillageTickets.release(p.key);
        }
    }

    /** The {@code attempt}th place tried, round where they were taken: far from where any player lives, or as far as there is. */
    static Vec3 candidate(ServerLevel level, Vec3 taken, int attempt) {
        PlayerHomes.Near homes = PlayerHomes.round(level, new BoundingBox(BlockPos.containing(taken)).inflatedBy((int) FURTHEST + R), PlayerHomes.FAR);
        for (int look = 0; ; look++) {
            double a = level.random.nextDouble() * Math.PI * 2 + attempt * Math.PI / 3;
            double d = NEAREST + level.random.nextDouble() * (FURTHEST - NEAREST);
            Vec3 at = new Vec3(taken.x + Math.cos(a) * d, taken.y, taken.z + Math.sin(a) * d);
            int x = (int) Math.floor(at.x), z = (int) Math.floor(at.z);
            if (look == 60 || !homes.beside(x - R, z - R, x + R, z + R, look < 30 ? PlayerHomes.FAR : PlayerHomes.BESIDE)) return at;
        }
    }

    /**
     * The land at a column: its surface under any tree, never the canopy. {@link CompanyOps#ground} finds the first
     * place to stand near a height, and searched from where someone was taken that was often the top of a wood's
     * leaves, so camps were pitched on the treetops. A world with a ceiling has no sky to measure from, so it keeps
     * the old search.
     */
    public static BlockPos land(ServerLevel level, int x, int z, double nearY) {
        if (level.dimensionType().hasCeiling())
            return BlockPos.containing(CompanyOps.ground(level, x + .5, z + .5, nearY));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        // The heightmap without leaves still stops on a trunk: walk down it to the soil.
        while (p.getY() > level.getMinBuildHeight() && (level.getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS)
                || level.getBlockState(p).is(net.minecraft.tags.BlockTags.LEAVES)))
            p.move(0, -1, 0);
        return p.above().immutable();
    }

    /** How far the ground under the fence may rise and fall: the camp levels it, and more would show raw cuts. */
    static final int ROUGH = 4;

    /**
     * Ground fit for a camp: loaded out to where it eases into the land, fairly level across the fence, dry, no tree
     * standing in it, and no village there.
     */
    static boolean suitable(ServerLevel level, BlockPos at) {
        if (wet(level, at) || Villages.hasBell(level, at)) return false;
        int reach = R + 1 + CampLayout.FEATHER;
        for (int dx = -reach; dx <= reach; dx += 8)
            for (int dz = -reach; dz <= reach; dz += 8)
                if (!level.hasChunkAt(at.offset(dx, 0, dz))) return false;
        if (!level.hasChunkAt(at.offset(reach, 0, reach))) return false;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int dx = -R - 1; dx <= R + 1; dx++)
            for (int dz = -R - 1; dz <= R + 1; dz++) {
                int x = at.getX() + dx, z = at.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockState top = level.getBlockState(new BlockPos(x, y - 1, z));
                if (top.is(net.minecraft.tags.BlockTags.LOGS) || !top.getFluidState().isEmpty() || level.getBlockEntity(new BlockPos(x, y - 1, z)) != null)
                    return false;
                // A canopy over the yard is a tree in it too: the camp builds round leaves, so it would stand under them.
                if (Math.abs(dx) <= R && Math.abs(dz) <= R && level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) > y)
                    return false;
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
            }
        return hi - lo <= ROUGH && Math.abs(at.getY() - lo) <= ROUGH && Math.abs(at.getY() - hi) <= ROUGH;
    }

    private static boolean wet(ServerLevel level, BlockPos at) {
        return !level.getFluidState(at).isEmpty() || !level.getFluidState(at.below()).isEmpty();
    }

    /**
     * Pitches a camp holding {@code person} with its middle at {@code ground} now (tests, admin, and {@link #tick}).
     * {@code taken} is where they were taken (null: nowhere in particular). Null if it couldn't be.
     */
    public static Camp pitch(ServerLevel level, Taken.Person person, BlockPos ground, Vec3 taken) {
        return open(level, person, null, ground, taken);
    }

    /**
     * Pitches a camp holding the captured player {@code captive} in its cell, with its middle at {@code ground}, now
     * (tests, admin, and the pending tick). Null if it couldn't be.
     */
    public static Camp hold(ServerLevel level, ServerPlayer captive, BlockPos ground, Vec3 taken) {
        return open(level, null, captive, ground, taken);
    }

    private static Camp open(ServerLevel level, Taken.Person person, ServerPlayer captive, BlockPos ground, Vec3 taken) {
        if (!CompanyOps.ready(level, ground)) return null;
        Camp op = new Camp(level, person, ground);
        if (captive != null) {
            op.captive = captive;
            op.captiveId = captive.getUUID();
            op.captiveName = captive.getGameProfile().getName();
        }
        op.keep(ground, "camp");
        op.build();
        // Fences and bars have joined up with their neighbours: that is how they were placed (for expiry and restarts).
        for (BlockPos p : op.placed) TemporaryBlocks.settle(level, p);
        if (captive != null) op.prepare();
        if (captive == null ? !op.jail() : !op.lockUp()) { op.unbuild(); return null; }
        Vec3 c = Vec3.atBottomCenterOf(ground);
        for (int i = 0; i < op.guards.size(); i++) {
            // Searched from the floor up: from the usual two blocks above, a roof would be the first place to stand.
            Vec3 at = Vec3.atBottomCenterOf(op.guards.get(i));
            op.spawn(CompanyAgentEntity.Role.GUARD, CompanyOps.ground(level, at.x, at.z, at.y - 2), level.random.nextFloat() * 360);
            op.corner[i] = i * 2;
        }
        Vec3 by = Vec3.atBottomCenterOf(op.post);
        op.suppressor = op.spawn(CompanyAgentEntity.Role.SUPPRESSOR, CompanyOps.ground(level, by.x, by.z, by.y - 2), 180);
        if (captive != null && op.doctorPost != null) {
            Vec3 d = Vec3.atBottomCenterOf(op.doctorPost);
            String name = "Dr. " + DOCTORS[level.random.nextInt(DOCTORS.length)];
            op.doctor = op.spawn(CompanyAgentEntity.Role.GUARD, CompanyOps.ground(level, d.x, d.z, d.y - 2), 0,
                    a -> { a.setCustomName(Component.literal(name)); a.setCustomNameVisible(true); });
        }
        if (op.agents.isEmpty()) { op.release(); op.unbuild(); return null; }
        for (int i = 0; i < op.pads.size(); i++) {
            CompanyDrone d = op.launch(Vec3.atBottomCenterOf(op.pads.get(i)).add(0, 2, 0));
            if (d != null) op.patrol(d, i);
        }
        CompanyOps.add(op);
        op.announce(taken);
        HeroesEvolved.LOGGER.info("The Company holds {} in a camp at {}", captive != null ? op.captiveName : person.name(), ground);
        return op;
    }

    /**
     * The camp: the ground levelled to stand on, then the {@code company_camp} blueprint over it. Every block goes
     * through {@link TemporaryBlocks#scenery}, so all of it (the ground too) is put back when it packs up.
     */
    private void build() {
        Blueprint plan = Blueprint.load(CampLayout.BLUEPRINT);
        int base = center.getY() - 1;
        java.util.Map<Long, Integer> tops = level(base);
        // Where code reads the camp: from the markers, wherever a block went in or not.
        for (BlockPos o : plan.markerOffsets("patrol")) patrol.add(center.offset(o).above());
        patrol.sort(java.util.Comparator.comparingDouble(p -> clockwise(p)));
        for (BlockPos o : plan.markerOffsets("guard")) guards.add(center.offset(o));
        for (BlockPos o : plan.markerOffsets("drone")) pads.add(center.offset(o));
        for (BlockPos o : plan.markerOffsets("prisoner")) cell = center.offset(o);
        for (BlockPos o : plan.markerOffsets("suppressor")) post = center.offset(o);
        for (BlockPos o : plan.markerOffsets("cell:gate")) gate = center.offset(o);
        for (BlockPos o : plan.markerOffsets("locker")) locker = center.offset(o);
        for (BlockPos o : plan.markerOffsets("code")) codeSign = center.offset(o);
        for (BlockPos o : plan.markerOffsets("doctor")) doctorPost = center.offset(o);
        if (cell == null) cell = center;
        if (post == null) post = center.south(3);
        // Solid things first, then what hangs or stands on them (lamps, signs, carpets, ladders, buttons).
        List<Blueprint.Cell> cells = plan.cells();
        List<Blueprint.Cell> later = new ArrayList<>();
        Set<BlockPos> lowerDown = new HashSet<>();
        for (Blueprint.Cell c : cells) {
            if (held(c.state())) { later.add(c); continue; }
            place(plan, c, tops, base, lowerDown);
        }
        for (Blueprint.Cell c : later) place(plan, c, tops, base, lowerDown);
    }

    /** A cell of the plan, on the levelled pad (or, past it, on the ground where it is). */
    private void place(Blueprint plan, Blueprint.Cell c, java.util.Map<Long, Integer> tops, int base, Set<BlockPos> lowerDown) {
        BlockPos o = c.offset();
        int lift = 0;
        if (Math.max(Math.abs(o.getX()), Math.abs(o.getZ())) > R + 1) {
            Integer top = tops.get(BlockPos.asLong(o.getX(), 0, o.getZ()));
            if (top == null) return;
            lift = top - base;
        }
        BlockPos at = center.offset(o.getX(), o.getY() + lift, o.getZ());
        BlockState state = c.state();
        if (state.isAir() && level.getBlockState(at).isAir()) return;
        // A door's top half only over its bottom half.
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            var half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
            if (half == DoubleBlockHalf.UPPER && !lowerDown.contains(at.below())) return;
        }
        clearPlant(at);
        if (!put(at, state)) return;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) lowerDown.add(at);
        if (c.marker() != null && c.marker().startsWith("sign:")) plan.sign(level, at, c.marker());
        if (c.marker() != null && c.marker().equals("cell:bar")) bars.add(at);
    }

    /** Whether a block hangs on, or stands on, another: those go down last and come up first. */
    private static boolean held(BlockState s) {
        var b = s.getBlock();
        return b instanceof net.minecraft.world.level.block.LanternBlock || b instanceof net.minecraft.world.level.block.SignBlock
                || b instanceof net.minecraft.world.level.block.CarpetBlock || b instanceof net.minecraft.world.level.block.LadderBlock
                || b instanceof net.minecraft.world.level.block.ButtonBlock || b instanceof net.minecraft.world.level.block.BaseTorchBlock;
    }

    /**
     * What grows on the block and in its cell (both halves of a tall plant, a flower, snow) out of the way first, without
     * telling the neighbours: otherwise it pops when its ground changes, or takes its other half with it, unrecorded.
     */
    private void clearPlant(BlockPos at) {
        for (BlockPos p : new BlockPos[] {at.above(), at}) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !s.getFluidState().isEmpty() || level.getBlockEntity(p) != null
                    || !(s.getBlock() instanceof net.minecraft.world.level.block.BushBlock || s.canBeReplaced())) continue;
            if (s.getBlock() instanceof DoublePlantBlock) {
                boolean lower = s.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER;
                BlockPos top = lower ? p.above() : p, bottom = lower ? p : p.below();
                if (level.getBlockState(top).is(s.getBlock())) quiet(top);
                if (level.getBlockState(bottom).is(s.getBlock())) quiet(bottom);
            } else quiet(p);
        }
    }

    private void quiet(BlockPos at) {
        if (TemporaryBlocks.scenery(level, at, Blocks.AIR.defaultBlockState(), LASTS + 1200, true) && scenery.add(at.immutable()))
            placed.add(at.immutable());
    }

    /**
     * Levels the ground to {@code base} out to {@code R + 1}, then eases it back into the land over
     * {@link CampLayout#FEATHER} blocks: filled with the column's own soil, or cut down with its own top put back on.
     * Returns each column's ground height afterwards (key {@code asLong(dx, 0, dz)}), for what is drawn past the pad.
     */
    private java.util.Map<Long, Integer> level(int base) {
        java.util.Map<Long, Integer> tops = new java.util.HashMap<>();
        int reach = R + 1 + CampLayout.FEATHER;
        for (int dx = -reach; dx <= reach; dx++)
            for (int dz = -reach; dz <= reach; dz++) {
                int x = center.getX() + dx, z = center.getZ() + dz;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                BlockPos t = new BlockPos(x, top, z);
                BlockState surface = level.getBlockState(t);
                int out = Math.max(Math.abs(dx), Math.abs(dz)) - (R + 1);
                if (!surface.getFluidState().isEmpty() || surface.is(net.minecraft.tags.BlockTags.LOGS)
                        || surface.is(net.minecraft.tags.BlockTags.LEAVES) || level.getBlockEntity(t) != null) {
                    tops.put(BlockPos.asLong(dx, 0, dz), top);
                    continue;
                }
                int target = out <= 0 ? base : (int) Math.round(base + (top - base) * out / (double) (CampLayout.FEATHER + 1));
                // A hole or a spike far off the pad's height is left as it is, never filled or cut to the bottom.
                if (Math.abs(target - top) > ROUGH + 2) { tops.put(BlockPos.asLong(dx, 0, dz), top); continue; }
                tops.put(BlockPos.asLong(dx, 0, dz), target);
                if (target == top) continue;
                BlockState under = soil(level.getBlockState(t.below()), surface);
                if (!surface.isCollisionShapeFullBlock(level, t) || surface.is(Blocks.DIRT_PATH)) surface = Blocks.GRASS_BLOCK.defaultBlockState();
                clearPlant(t);
                if (target > top) {
                    // Raised: the old top buried as soil, then soil up to the new top.
                    put(t, under);
                    for (int y = top + 1; y < target; y++) put(new BlockPos(x, y, z), under);
                    put(new BlockPos(x, target, z), surface);
                } else {
                    // Cut down: from the top, so nothing is left standing on air.
                    for (int y = top; y > target; y--) put(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                    put(new BlockPos(x, target, z), surface);
                }
            }
        return tops;
    }

    /** What a column is filled with under its top: its own soil, or dirt when the block under it is stone or worse. */
    private static BlockState soil(BlockState under, BlockState surface) {
        if (under.is(net.minecraft.tags.BlockTags.DIRT) && !under.is(Blocks.GRASS_BLOCK) && !under.is(Blocks.MOSS_BLOCK)) return under;
        if (under.is(net.minecraft.tags.BlockTags.SAND) || under.is(Blocks.SANDSTONE) || under.is(Blocks.GRAVEL)) return under;
        if (surface.is(net.minecraft.tags.BlockTags.SAND)) return surface;
        return Blocks.DIRT.defaultBlockState();
    }

    /** How far round from the north-west a spot is, clockwise (for the guards' round). */
    private double clockwise(BlockPos p) {
        double a = Math.toDegrees(Math.atan2(p.getZ() - center.getZ(), p.getX() - center.getX()));
        return ((a + 135) % 360 + 360) % 360;
    }

    private boolean put(BlockPos at, BlockState state) {
        if (!TemporaryBlocks.scenery(level, at, state, LASTS + 1200)) return false;
        if (scenery.add(at.immutable())) placed.add(at.immutable());
        return true;
    }

    /** Every block it put down, back as it was: the last down first, so nothing is left hanging on air. */
    private void unbuild() {
        for (int i = placed.size() - 1; i >= 0; i--) TemporaryBlocks.restoreBlock(level, placed.get(i));
        placed.clear();
        scenery.clear();
    }

    /** Whether {@code at} is one of a standing camp's blocks: they drop nothing when broken. */
    public static boolean scenery(ServerLevel level, BlockPos at) {
        for (Camp c : all()) if (c.level == level && c.scenery.contains(at)) return true;
        return false;
    }

    /** The prisoner, in the cell: themselves as they were (a scene's body until they are free). */
    private boolean jail() {
        Villager v = Villagers.actor(level);
        if (v == null) return false;
        Vec3 c = Vec3.atBottomCenterOf(cell);
        v.moveTo(c.x, c.y, c.z, 180, 0);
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

    static final String[] DOCTORS = {"Varga", "Ostrander", "Lindqvist", "Halloran", "Mbeki", "Castellane", "Ruiz"};

    /** A captive's camp: the locker's code written on the desk note, and which bar at the back of the cell is loose. */
    private void prepare() {
        code = String.format("%04d", level.random.nextInt(10_000));
        if (codeSign != null && level.getBlockEntity(codeSign) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign) {
            var front = new net.minecraft.world.level.block.entity.SignText().setColor(net.minecraft.world.item.DyeColor.BLACK)
                    .setMessage(0, Component.literal("LOCKER"))
                    .setMessage(1, Component.literal(code.charAt(0) + " " + code.charAt(1) + " " + code.charAt(2) + " " + code.charAt(3)))
                    .setMessage(2, Component.literal("- - -"))
                    .setMessage(3, Component.literal("change it!"));
            sign.setText(front, true);
            sign.setWaxed(true);
            sign.setChanged();
            level.sendBlockUpdated(codeSign, sign.getBlockState(), sign.getBlockState(), 3);
        }
        pickLooseBar();
    }

    /** A lower bar in the back wall of the cell, away from the gate and the Suppressor. */
    private void pickLooseBar() {
        List<BlockPos> back = new ArrayList<>();
        for (BlockPos b : bars) if (b.getY() == cell.getY() && b.getZ() < cell.getZ() - 1 && Math.abs(b.getX() - cell.getX()) <= 1) back.add(b);
        if (back.isEmpty()) for (BlockPos b : bars) if (b.getY() == cell.getY()) back.add(b);
        looseBar = back.isEmpty() ? null : back.get(level.random.nextInt(back.size()));
        barHits = 0;
    }

    /** The captive, in the cell: hood off, gear taken. */
    private boolean lockUp() {
        if (captive == null || captive.isRemoved()) return false;
        moveInto(captive);
        com.jayptucker.heroesevolved.capture.Capture.arrived(captive);
        heldFor = 0;
        return true;
    }

    /** The captive, downed and cuffed again after getting loose: back in the cell, bars and gate as they were. */
    public void recapture(ServerPlayer p) {
        captive = p;
        moveInto(p);
        for (BlockPos b : bars) if (!level.getBlockState(b).is(Blocks.IRON_BARS)) level.setBlock(b, Blocks.IRON_BARS.defaultBlockState(), 3);
        BlockState g = level.getBlockState(gate);
        if (g.getBlock() instanceof FenceGateBlock && g.getValue(FenceGateBlock.OPEN)) level.setBlock(gate, g.setValue(FenceGateBlock.OPEN, false), 3);
        open = false;
        out = false;
        brokeIn.remove(p.getUUID());
        fought.remove(p.getUUID());
        for (CompanyAgentEntity a : agents) if (a.getTarget() == p) a.setTarget(null);
        pickLooseBar();
        if (stage == Stage.ALARM || stage == Stage.FREED) to(Stage.HOLDING);
        p.sendSystemMessage(Component.translatable("capture.heroesevolved.recaptured").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** The captive logged out or died: the camp packs up (their gear comes back to them by itself). */
    public void lost(ServerPlayer p) {
        if (over) return;
        captive = null;
        strike(null);
    }

    /** Into the cell, facing the gate (set on the server as well: a test's player has no connection to move it). */
    private void moveInto(ServerPlayer p) {
        Vec3 c = Vec3.atBottomCenterOf(cell);
        p.teleportTo(level, c.x, c.y, c.z, 0, 0);
        p.moveTo(c.x, c.y, c.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    boolean inCell(ServerPlayer p) {
        return Math.abs(p.getX() - (cell.getX() + .5)) <= 1.6 && Math.abs(p.getZ() - (cell.getZ() + .5)) <= 1.6
                && Math.abs(p.getY() - cell.getY()) <= 2;
    }

    /** A captive's camp, each tick: who sees them, the doctor's visits, and getting out. */
    private void keepCaptive(List<CompanyAgentEntity> standing) {
        ServerPlayer p = captive;
        if (p == null) return;
        if (p.isRemoved() || !p.isAlive()) return;
        if (p.level() != level || p.distanceToSqr(Vec3.atCenterOf(center)) > 256 * 256) { if (!out) gotOut(p); return; }
        heldFor++;
        if (!released && !out) {
            if (stage == Stage.HOLDING && age % 5 == 0) {
                boolean loud = com.jayptucker.heroesevolved.capture.Cuffs.struggling(p) || level.getGameTime() - lastKnock < 20;
                boolean in = inCell(p);
                if ((!in || loud) && (in ? seesIntoCell(p, standing) : seenBy(p, standing)) != null) captiveSeen(p);
            }
            if (stage == Stage.HOLDING) pace();
            doctorRounds(p);
        }
        if (!out && Vec3.atBottomCenterOf(center).subtract(p.position()).horizontalDistance() > FREE) gotOut(p);
    }

    /**
     * Who sees the captive in the cell: an agent near enough and looking their way, or a drone. The bars stop a ray but
     * not an eye, so sight into the cell asks only distance and the way he faces.
     */
    Entity seesIntoCell(ServerPlayer p, List<CompanyAgentEntity> standing) {
        CompanyDrone d = eyesOn(p);
        if (d != null) return d;
        for (CompanyAgentEntity a : standing) {
            if (a.outCold() || a.distanceTo(p) > INTO_CELL) continue;
            Vec3 look = Vec3.directionFromRotation(0, a.getYHeadRot()), to = p.position().subtract(a.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 1 || Math.toDegrees(Math.acos(Mth.clamp(look.dot(to.normalize()), -1, 1))) <= VIEW) return a;
        }
        return null;
    }

    /** How far an agent sees into the lit cell. */
    public static final double INTO_CELL = 12;

    /** In a captive's camp the Suppressor paces: out to the road and back, and while he looks away, they can struggle. */
    private void pace() {
        if (suppressor == null || !suppressor.isAlive() || suppressor.getTarget() != null) return;
        Vec3 home = Vec3.atBottomCenterOf(post);
        int phase = (age / 160) % 2;
        Vec3 to = phase == 0 ? home : CompanyOps.ground(level, home.x, home.z + 5, home.y);
        if (age % 10 == 0) suppressor.walkTo(to, 0.6);
    }

    private void captiveSeen(ServerPlayer p) {
        brokeIn.add(p.getUUID());
        everSeen = true;
        to(Stage.ALARM);
        CompanyAgentEntity a = standing().isEmpty() ? null : standing().getFirst();
        if (a != null) call(a, inCell(p) ? "The prisoner's working the cuffs! Get in there!" : "The prisoner's loose! Take them down!", 48);
        level.playSound(null, center, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 2, 0.5F);
        for (CompanyDrone d : drones()) d.track(p);
        for (CompanyAgentEntity g : standing()) g.setTarget(p);
    }

    /** The doctor's two visits: a talk through the bars at {@link #DOCTOR_AT}, the injection at {@link #INJECT_AT}. */
    private void doctorRounds(ServerPlayer p) {
        CompanyAgentEntity doc = doctor != null && doctor.isAlive() && !doctor.outCold() ? doctor : null;
        Vec3 front = Vec3.atBottomCenterOf(gate.south());
        if (!talked && heldFor >= DOCTOR_AT && heldFor < INJECT_AT - 200 && doc != null && stage == Stage.HOLDING) {
            if (doc.position().distanceTo(front) > 2) {
                // A path the camp's ground won't give him: he is simply there a while later.
                if (heldFor >= DOCTOR_AT + 300) doc.moveTo(front.x, front.y, front.z, doc.getYRot(), 0);
                else if (age % 10 == 0) doc.walkTo(front, 0.8);
            }
            else if (com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p) == null) {
                talked = true;
                doc.face(p);
                com.jayptucker.heroesevolved.story.dialogue.Dialogue.start(p, doc, doc.getCustomName(), 84, CampDoctor.talk(this),
                        () -> { if (doctorPost != null) doc.walkTo(Vec3.atBottomCenterOf(doctorPost), 0.7); });
            }
            return;
        }
        if (heldFor < INJECT_AT - 200) return;
        if (doc == null) {
            if (heldFor >= INJECT_AT + 400 && !standing().isEmpty()) inject(p, standing().getFirst());
            return;
        }
        BlockState g = level.getBlockState(gate);
        if (doc.position().distanceTo(p.position()) <= 2.5 && heldFor >= INJECT_AT) { inject(p, doc); return; }
        if (doc.position().distanceTo(front) <= 2.2 || heldFor >= INJECT_AT + 200) {
            if (g.getBlock() instanceof FenceGateBlock && !g.getValue(FenceGateBlock.OPEN)) {
                level.setBlock(gate, g.setValue(FenceGateBlock.OPEN, true), 3);
                level.playSound(null, gate, SoundEvents.FENCE_GATE_OPEN, SoundSource.BLOCKS, 1, 0.8F);
            }
            if (age % 10 == 0) doc.walkTo(p.position(), 0.7);
        } else if (age % 10 == 0) doc.walkTo(front, 0.8);
        if (heldFor >= INJECT_AT + 600) inject(p, doc);
    }

    /** The Shanti strain goes in, the cuffs come off, the gate stands open and the locker is unlocked. */
    private void inject(ServerPlayer p, CompanyAgentEntity by) {
        released = true;
        level.playSound(null, p.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1F, 0.6F);
        p.hurt(level.damageSources().generic(), 1);
        boolean took = com.jayptucker.heroesevolved.formula.ShantiService.infect(p, by);
        com.jayptucker.heroesevolved.capture.Cuffs.release(p, false);
        BlockState g = level.getBlockState(gate);
        if (g.getBlock() instanceof FenceGateBlock && !g.getValue(FenceGateBlock.OPEN)) level.setBlock(gate, g.setValue(FenceGateBlock.OPEN, true), 3);
        knowsCode.add(p.getUUID());
        speak(by, took ? "There. You're fixed, or you will be. Your things are in the office locker. Go home."
                : "Your blood won't take it. Pity. Your things are in the office locker. Go.", 16);
        p.sendSystemMessage(Component.translatable("capture.heroesevolved.injected", code).withStyle(ChatFormatting.DARK_PURPLE));
        for (CompanyAgentEntity a : agents) if (a.getTarget() == p) a.setTarget(null);
    }

    /** Out past the fence. Their gear is still in the locker: the camp stays a while for them to come and get it. */
    private void gotOut(ServerPlayer p) {
        out = true;
        if (!released && everSeen) CompanyAttention.raise(p, BROKE_IN, null, "escaped a Company camp");
        p.sendSystemMessage(Component.translatable(gearClaimed || !com.jayptucker.heroesevolved.capture.Capture.holdsGear(p)
                ? "capture.heroesevolved.out" : "capture.heroesevolved.out_gear").withStyle(ChatFormatting.GREEN));
        BandChatter.news(level, center, who() + " walked out of a Company camp. Good for them.", 12_000);
        to(Stage.FREED);
    }

    /** A captive's camp's locks. True when the click was the camp's (and nothing else should happen). */
    public boolean use(ServerPlayer p, BlockPos pos) {
        if (captiveId == null || over) return false;
        if (pos.equals(codeSign)) {
            if (knowsCode.add(p.getUUID()))
                p.sendSystemMessage(Component.translatable("capture.heroesevolved.code_read", code).withStyle(ChatFormatting.AQUA));
            return true;
        }
        if (pos.equals(locker)) { openLocker(p); return true; }
        if (pos.equals(gate) && p == captive && !released && !out) {
            p.displayClientMessage(Component.translatable("capture.heroesevolved.gate_locked").withStyle(ChatFormatting.GRAY), true);
            level.playSound(null, gate, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.8F, 0.6F);
            return true;
        }
        return false;
    }

    private void openLocker(ServerPlayer p) {
        ServerPlayer owner = captive != null && !captive.isRemoved() ? captive : null;
        if (gearClaimed || owner == null || !com.jayptucker.heroesevolved.capture.Capture.holdsGear(owner)) {
            p.displayClientMessage(Component.translatable("capture.heroesevolved.locker_empty").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (!released && !knowsCode.contains(p.getUUID())) {
            level.playSound(null, locker, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1, 0.5F);
            p.sendSystemMessage(Component.translatable("capture.heroesevolved.locker_keypad").withStyle(ChatFormatting.GRAY));
            return;
        }
        level.playSound(null, locker, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, 1.2F);
        gearClaimed = p == owner ? com.jayptucker.heroesevolved.capture.Capture.giveBack(owner, "capture.heroesevolved.gear_back")
                : com.jayptucker.heroesevolved.capture.Capture.spill(owner, level, locker);
        if (p != owner && gearClaimed) {
            p.sendSystemMessage(Component.translatable("capture.heroesevolved.locker_spilled", who()).withStyle(ChatFormatting.GREEN));
            owner.sendSystemMessage(Component.translatable("capture.heroesevolved.locker_friend", p.getDisplayName()).withStyle(ChatFormatting.GREEN));
        }
    }

    /** The captive knocking at a bar of the cell: the loose one gives after {@link #BAR_KNOCKS} knocks. */
    public boolean hit(ServerPlayer p, BlockPos pos) {
        if (captiveId == null || over || p != captive || released || out) return false;
        if (!level.getBlockState(pos).is(Blocks.IRON_BARS) || !bars.contains(pos)) return false;
        boolean loose = looseBar != null && (pos.equals(looseBar) || pos.equals(looseBar.above()));
        if (!loose) {
            if (!hinted) {
                hinted = true;
                p.displayClientMessage(Component.translatable("capture.heroesevolved.bar_solid").withStyle(ChatFormatting.GRAY), true);
            }
            return true;
        }
        long now = level.getGameTime();
        if (now - lastKnock < KNOCK_GAP) return true;
        lastKnock = now;
        barHits++;
        level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1.2F, 0.6F + barHits * 0.05F);
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                Blocks.IRON_BARS.defaultBlockState()), pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 6, .2, .2, .2, .05);
        if (barHits >= BAR_KNOCKS) {
            level.setBlock(looseBar, Blocks.AIR.defaultBlockState(), 3);
            if (level.getBlockState(looseBar.above()).is(Blocks.IRON_BARS)) level.setBlock(looseBar.above(), Blocks.AIR.defaultBlockState(), 3);
            level.playSound(null, looseBar, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.2F, 0.7F);
            p.sendSystemMessage(Component.translatable("capture.heroesevolved.bar_out").withStyle(ChatFormatting.GREEN));
        } else p.displayClientMessage(Component.translatable("capture.heroesevolved.bar_give", barHits, BAR_KNOCKS).withStyle(ChatFormatting.GRAY), true);
        return true;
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
            if (captiveId != null && p.getUUID().equals(captiveId)) continue;
            String said = captiveId != null
                    ? "On the band, a distress call: \"The Company's got " + captiveName + ". They're holding them at a camp, "
                      + (where.isEmpty() ? here : where + " (" + here + ")") + ". A doctor's with them. Somebody get them out.\""
                    : "On the band, a whisper: \"They didn't take " + person.first() + " far. A camp, "
                      + (where.isEmpty() ? here : where + " (" + here + ")") + ". Floodlights. They move them in the morning.\"";
            p.sendSystemMessage(Component.literal(said).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
        }
        if (near != null)
            BandChatter.news(level, near.bell(), "Floodlights out " + direction(Vec3.atCenterOf(near.bell()), c) + " of " + near.name()
                    + (captiveId != null ? ". They've got one of the gifted out there." : ". The Company's holding someone out there."), LASTS);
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
                if (captiveId != null) {
                    // Out: the camp keeps the locker a while for the gear, then packs up (and the gear comes back anyway).
                    hold();
                    ServerPlayer p = captive;
                    boolean away = p == null || p.isRemoved() || p.level() != level || p.distanceToSqr(Vec3.atCenterOf(center)) > 48 * 48;
                    if (gearClaimed && away && stageAge >= STRIKE_AFTER || stageAge >= GEAR_WAIT) strike(null);
                    break;
                }
                for (CompanyAgentEntity a : standing()) if (a.getTarget() == null && age % 10 == 0) a.walkTo(Vec3.atBottomCenterOf(center), 0.9);
                if (stageAge >= STRIKE_AFTER) strike(null);
            }
        }
        if (age >= LASTS) strike(captiveId != null ? "The camp packs up and is gone." :
                "The camp packs up and is gone, and " + person.first() + " with it. The Company still has them.");
    }

    private void hold() {
        List<CompanyAgentEntity> standing = standing();
        if (standing.isEmpty() && stage != Stage.STRUCK) {
            tell(Vec3.atCenterOf(center), 64, "The camp's guards are down. Open the cell and get " + who() + " out.");
            to(Stage.STRUCK);
        }
        if (stage == Stage.HOLDING && age % 10 == 0) patrol(standing);
        if (age % 5 == 0) watch(standing);
        if (!open && age % 5 == 0 && broken()) cellOpened();
        if (open && prisoner != null && age % 5 == 0) follow();
        if (captiveId != null) keepCaptive(standing);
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
            suppressor.walkTo(Vec3.atBottomCenterOf(post), 0.7);
    }

    /** Point {@code i} of the guards' round of the pens, clockwise from the north-west. */
    private Vec3 cornerAt(int i) {
        if (patrol.isEmpty()) return Vec3.atBottomCenterOf(center);
        Vec3 c = Vec3.atBottomCenterOf(patrol.get(Math.floorMod(i, patrol.size())));
        // From the floor up: from above, a roof would come first.
        return CompanyOps.ground(level, c.x, c.z, c.y - 2);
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
            if (p.isSpectator() || p.isCreative() || brokeIn.contains(p.getUUID()) || p.getUUID().equals(captiveId)) continue;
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
            if (a != null) call(a, "Intruder! Lock it down!", 48);
            level.playSound(null, center, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 2, 0.5F);
            for (CompanyDrone d : drones()) d.track(p);
        }
    }

    /** Whether the cell is open: its gate opened or gone, or a bar broken. */
    private boolean broken() {
        BlockState g = level.getBlockState(gate);
        if (!(g.getBlock() instanceof FenceGateBlock) || g.getValue(FenceGateBlock.OPEN)) return true;
        for (BlockPos b : bars) if (!level.getBlockState(b).is(Blocks.IRON_BARS)) return true;
        return false;
    }

    private void cellOpened() {
        open = true;
        if (captiveId != null) {
            // Opened from outside by a friend: that is breaking in, if a guard sees it.
            ServerPlayer by = nearest(Vec3.atCenterOf(gate), 6);
            if (by != null && by != captive && stage == Stage.HOLDING && seenBy(by, standing()) != null) alarm(by);
            return;
        }
        freer = nearest(prisoner != null ? prisoner.position() : Vec3.atCenterOf(cell), 8);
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
        if (person.power() == null) { freedPlain(actor, v, by, there); return; }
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

    /**
     * Someone with no gift is out (Trello #275/#276): they thank whoever got them out and ask to be walked to the nearest
     * town, follow them there, and move in when they arrive ({@code village/Settlers.escort}).
     */
    private void freedPlain(Villager actor, Villager v, ServerPlayer by, List<ServerPlayer> there) {
        Villager back = null;
        if (v != null) {
            v.moveTo(actor.getX(), actor.getY(), actor.getZ(), actor.getYRot(), 0);
            v.setVillagerData(actor.getVillagerData());
            v.setCustomName(Component.literal(person.first()));
            v.setPersistenceRequired();
            actor.discard();
            back = Villagers.enter(level, v);
        } else actor.discard();
        VillageThanks.pay(VillageMemory.Outcome.SAVED, by, there, false);
        if (everSeen && by != null) CompanyAttention.raise(by, CompanyAttention.FREED, null, "freed someone from a Company camp");
        String line = person.first() + " is free." + (everSeen ? "" : " Nobody saw a thing.");
        for (ServerPlayer p : there) p.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GREEN));
        VillageMemory.Village town = back == null ? null : com.jayptucker.heroesevolved.village.Settlers.nearestStanding(level, back.blockPosition());
        if (back != null) {
            level.playSound(null, back.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.4F, 1);
            if (town != null && by != null) {
                com.jayptucker.heroesevolved.village.Settlers.escort(level, back, by, town);
                com.jayptucker.heroesevolved.story.dialogue.Speech.say(by, back, Component.literal(person.first()), 100, "Thank you. Will you walk me to "
                        + town.name() + "? It's the nearest town, " + direction(back.position(), Vec3.atCenterOf(town.bell())) + " of here. I'll follow you.", false);
            } else if (by != null) {
                com.jayptucker.heroesevolved.story.dialogue.Speech.say(by, back, Component.literal(person.first()), 100, "Thank you. I'll find my own way from here.", false);
            }
        }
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
        if (captive != null && !captive.isRemoved()) {
            if (com.jayptucker.heroesevolved.capture.Cuffs.cuffed(captive)) com.jayptucker.heroesevolved.capture.Cuffs.release(captive, false);
            com.jayptucker.heroesevolved.capture.Capture.giveBack(captive, "capture.heroesevolved.gear_returned");
        }
        captiveId = null;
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
        if (p.getUUID().equals(captiveId)) return !released && brokeIn.contains(p.getUUID()) && !com.jayptucker.heroesevolved.capture.Downed.downed(p);
        if (fought.contains(p.getUUID())) return true;
        return stage == Stage.ALARM && brokeIn.contains(p.getUUID())
                && Vec3.atBottomCenterOf(center).subtract(p.position()).horizontalDistance() <= INSIDE + 12;
    }

    private void bar() {
        int s = left() / 20;
        String doing = switch (stage) {
            case HOLDING -> who() + " held";
            case ALARM -> "ALARM";
            case FREED -> captiveId != null ? who() + " out" : prisoner == null ? person.first() + " out" : person.first() + " held";
            case STRUCK -> "guards down";
        };
        if (captiveId != null) {
            int t = Math.max(0, INJECT_AT - heldFor) / 20;
            bar.setName(Component.literal("Company camp   " + doing + (released || out ? "" : "   Treatment in " + t / 60 + ":" + String.format("%02d", t % 60))));
        } else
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

    /** The camp's blocks drop nothing: it is no quarry of iron and sea lanterns, and it goes back as it was. */
    @SubscribeEvent
    public static void drops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (event.getLevel() instanceof ServerLevel level && scenery(level, event.getPos())) {
            event.getDrops().clear();
            event.setDroppedExperience(0);
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        for (Camp c : all()) c.unbuild();
        PENDING.clear();
    }

    /** For the admin status. */
    public String describe() {
        return (captiveId != null ? captiveName + " (a player)" : person.first()) + " held at " + center.toShortString() + ", " + stage.name().toLowerCase()
                + ", " + left() / 1200 + " min left" + (open ? ", cell open" : "");
    }
}
