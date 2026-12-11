package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.entity.QuakeDebrisEntity;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/**
 * The Ossuary coming apart. Each phase breaks the room, on a schedule the drawing shares
 * ({@link WitherGeometry#CHANNEL_RUN} and the constants beside it): when the vessel breaks, the star's light runs down
 * the floor's channels, the east and west arcs of the wall fall into the breach, and the middle rib, with nothing
 * under its feet, cracks and comes down along the rim as new cover; at Critical Mass the channels fill with fire, the
 * floor cracks open in ember, four more arcs go and the hide between the ribs is torn off and drunk by the star.
 *
 * <p>From then on the fight uses what broke: the Undertow drags the room toward a fallen arc ({@link #broken} says
 * which are open), and Vaultfall tears a bare rib out of the vault ({@link #tear}) and leaves its scar ({@link #vaultLanded}).
 *
 * <p>The fight also leaves scars that stay until the room is rebuilt: a pillar the charge hits is broken to a stump,
 * a slam shatters the paving under it, and a beam's end glows and cools to dark stone.
 *
 * <p>Everything runs on the arena's own clock ({@link WitherArena#tick}), so a test can step it, and nothing here is
 * remembered past {@link #reset}: the blueprint puts the whole room back before the next attempt.
 */
public final class Ossuary {
    private record Task(long at, Runnable run) {}
    private static final List<Task> TASKS = new ArrayList<>();
    /** Scorched blocks still glowing, and the clock tick each cools on. */
    private static final Map<BlockPos, Long> COOLING = new HashMap<>();
    private static final Set<Integer> STUMPS = new HashSet<>();
    /** The ribs Vaultfall has pulled down, by where they stood along the spine. */
    private static final Set<Integer> FALLEN = new HashSet<>();
    private static int broken = 1;
    private static long clock;
    private Ossuary() {}

    /** Stone the fight may scar: the paving, the wall and the pillars' brick. Never glass, lamps, bone or a marker's cell. */
    private static final Set<Block> STONE = Set.of(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS,
            Blocks.POLISHED_BLACKSTONE, Blocks.BLACKSTONE, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES,
            Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.SMOOTH_BASALT, Blocks.COBBLED_DEEPSLATE, Blocks.TUFF);

    public static int broken() { return broken; }
    public static boolean stump(int pillar) { return STUMPS.contains(pillar); }
    public static int pending() { return TASKS.size(); }
    /** Whether the rib at {@code z} still stands in the vault: each can be pulled down once. */
    public static boolean ribStands(int z) { return !FALLEN.contains(z); }
    public static int ribsDown() { return FALLEN.size(); }
    /** The hide is off and nothing of the room is still falling: its bare ribs can be pulled. */
    public static boolean bare() { return broken >= 3 && TASKS.isEmpty(); }
    /** The room's state in a line, for the admin console's live status. */
    public static String status() {
        String room = broken >= 3 ? "Room at Critical Mass: hide shed, six arcs of wall down, floor burning" : broken == 2
                ? "Room broken with the vessel: east and west wall down, a rib along each rim" : "Room whole";
        return room + (STUMPS.isEmpty() ? "" : ", " + STUMPS.size() + " pillar(s) broken to stumps")
                + (FALLEN.isEmpty() ? "" : ", " + FALLEN.size() + " rib(s) pulled down") + (TASKS.isEmpty() ? "" : ", still falling") + ". ";
    }

    static void reset() {
        TASKS.clear(); COOLING.clear(); STUMPS.clear(); FALLEN.clear(); broken = 1;
    }

    static void tick(ServerLevel cage, long now) {
        clock = now;
        if (!TASKS.isEmpty()) {
            List<Task> due = new ArrayList<>();
            for (Iterator<Task> it = TASKS.iterator(); it.hasNext();) { Task task = it.next(); if (task.at <= now) { due.add(task); it.remove(); } }
            due.sort(Comparator.comparingLong(Task::at));
            for (Task task : due) task.run.run();
        }
        if (!COOLING.isEmpty()) for (var it = COOLING.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            if (entry.getValue() > now) continue;
            if (cage.getBlockState(entry.getKey()).is(Blocks.MAGMA_BLOCK)) cage.setBlock(entry.getKey(), Blocks.BLACKSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            it.remove();
        }
    }
    private static void later(int ticks, Runnable run) { TASKS.add(new Task(clock + Math.max(1, ticks), run)); }

    // ---------------------------------------------------------------- what each phase breaks

    /** The room answers a phase change. A phase skipped (an operator, a burst) still breaks what it would have. */
    static void phase(ServerLevel cage, Map<String, List<BlockPos>> markers, int phase, long now, RiftWitherEntity boss) {
        clock = now;
        for (int next = broken + 1; next <= Math.min(3, phase); next++) {
            if (next == 2) vessel(cage, markers, boss);
            else critical(cage, markers, boss);
        }
        broken = Math.max(broken, Math.min(3, phase));
    }

    private static void vessel(ServerLevel cage, Map<String, List<BlockPos>> markers, RiftWitherEntity boss) {
        channels(cage, markers, Blocks.PURPLE_STAINED_GLASS.defaultBlockState(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        for (int i = 0; i < WitherGeometry.BREACHES.length; i++) if (WitherGeometry.BREACHES[i][2] == 2) collapse(cage, i, WitherGeometry.WALL_AT);
        for (int side : new int[]{1, -1}) ribFall(cage, markers, side, boss);
    }

    private static void critical(ServerLevel cage, Map<String, List<BlockPos>> markers, RiftWitherEntity boss) {
        channels(cage, markers, Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), Blocks.LAVA.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState());
        fissures(cage, markers);
        int stagger = 0;
        for (int i = 0; i < WitherGeometry.BREACHES.length; i++) if (WitherGeometry.BREACHES[i][2] == 3) collapse(cage, i, WitherGeometry.WALL_AT + 5 * stagger++);
        shed(cage, markers, boss);
    }

    /** The star's light runs down the channels from the dais to the wall: the glass, what burns under it, and the lamps. */
    private static void channels(ServerLevel cage, Map<String, List<BlockPos>> markers, BlockState glass, BlockState bed, BlockState node) {
        Vec3 middle = WitherGeometry.floor();
        for (String marker : List.of("wither:bed", "wither:channel", "wither:node")) {
            BlockState state = marker.endsWith("bed") ? bed : marker.endsWith("node") ? node : glass;
            for (BlockPos at : markers.getOrDefault(marker, List.of())) {
                double r = Math.sqrt(at.distToCenterSqr(middle.x, at.getY() + .5, middle.z));
                int when = (int) Math.round(r / WitherGeometry.RADIUS * WitherGeometry.CHANNEL_RUN);
                later(1 + when, () -> { if (cage.hasChunkAt(at)) cage.setBlock(at, state, Block.UPDATE_ALL); });
            }
        }
    }

    /** The floor cracks open from the dais outward: fissures of ember that stay (the Ossuary's cracks burn light, not feet: {@code WitherEvents.hotFloor}). */
    private static void fissures(ServerLevel cage, Map<String, List<BlockPos>> markers) {
        Vec3 middle = WitherGeometry.floor();
        for (BlockPos at : markers.getOrDefault("wither:fissure", List.of())) {
            double r = Math.sqrt(at.distToCenterSqr(middle.x, at.getY() + .5, middle.z));
            int when = 2 + (int) Math.round(r / WitherGeometry.RADIUS * WitherGeometry.FISSURE_RUN);
            later(when, () -> {
                if (!cage.hasChunkAt(at) || !cage.getBlockState(at.above()).isAir()) return;
                if ((at.getX() * 31 + at.getZ()) % 5 == 0)
                    QuakeDebrisEntity.launch(cage, cage.getBlockState(at), Vec3.atCenterOf(at).add(0, .6, 0), new Vec3(0, .32, 0));
                cage.setBlock(at, Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            });
        }
        later(2, () -> cage.playSound(null, middle.x, middle.y, middle.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 4F, .5F));
    }

    /**
     * An arc of the wall falls outward into the breach, from its middle to its ends over {@link WitherGeometry#WALL_FALL}
     * ticks, with the lip of the floor in front of it; a pier stays under each rib's foot.
     */
    private static void collapse(ServerLevel cage, int index, int start) {
        BlockPos origin = WitherGeometry.ORIGIN;
        float[] arc = WitherGeometry.BREACHES[index];
        double middle = Math.toRadians((arc[0] + arc[1]) / 2);
        Vec3 out = new Vec3(Math.cos(middle), 0, Math.sin(middle));
        Vec3 face = WitherGeometry.floor().add(out.scale(WitherGeometry.RADIUS + 1.5)).add(0, 4, 0);
        int reach = (int) WitherGeometry.WALL + 4, top = origin.getY() + 3 + WitherGeometry.WALL_HEIGHT + 1;
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            boolean wall = WitherGeometry.inBreach(index, x, z);
            // The floor's lip crumbles with it, raggedly.
            double r = Math.sqrt(x * x + z * z);
            boolean lip = !wall && r > WitherGeometry.RADIUS - 1.2 && r <= WitherGeometry.RADIUS + .5 && inArc(arc, x, z) && !WitherGeometry.pier(x, z)
                    && Math.floorMod(x * 73 + z * 31 + index * 7, 10) < 3;
            if (!wall && !lip) continue;
            int when = start + (int) Math.round(WitherGeometry.breachOrder(index, x, z) * WitherGeometry.WALL_FALL);
            int cx = x, cz = z;
            later(when, () -> {
                BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
                boolean inner = Math.sqrt(cx * cx + cz * cz) < WitherGeometry.RADIUS + 1.7;
                for (int y = top; y >= origin.getY(); y--) {
                    at.set(origin.getX() + cx, y, origin.getZ() + cz);
                    BlockState state = cage.getBlockState(at);
                    if (state.isAir()) continue;
                    // A few of its stones are thrown outward and down; the rest are simply gone into the dark.
                    if (inner && Math.floorMod(cx * 13 + y * 7 + cz * 29, 9) == 0)
                        QuakeDebrisEntity.launch(cage, state, Vec3.atCenterOf(at), out.scale(.22 + (y & 3) * .05).add(0, .12, 0));
                    cage.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            });
        }
        later(start, () -> {
            SetPiecePayload.sendSeeded(cage, Piece.WITHER_COLLAPSE, face, face.add(out), (float) (Math.toRadians(arc[1] - arc[0]) / 2 * (WitherGeometry.RADIUS + 1.5)), null, 0, index);
            cage.playSound(null, face.x, face.y, face.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3F, .5F);
            cage.playSound(null, face.x, face.y, face.z, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.HOSTILE, 4F, .45F);
            CameraShakePayload.sendAround(cage, face, 80, .5F, WitherGeometry.WALL_FALL + 6);
        });
        later(start + WitherGeometry.WALL_FALL / 2, () -> cage.playSound(null, face.x, face.y, face.z, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.HOSTILE, 4F, .4F));
    }
    private static boolean inArc(float[] arc, double x, double z) {
        double off = Math.toDegrees(Math.atan2(z, x)) - (arc[0] + arc[1]) / 2;
        off -= 360 * Math.round(off / 360);
        return Math.abs(off) <= (arc[1] - arc[0]) / 2;
    }

    /**
     * One side of the middle rib: it cracks {@link WitherGeometry#RIB_BREAK} up, the length below is drawn falling
     * ({@code WITHER_RIBFALL}, the same {@link WitherGeometry#ribFall}), and the real bone is set down along the rim as
     * the drawing lands. The hide beside it tears away with it. Nobody is hurt: whoever stands where it lands is put
     * down just inside it.
     */
    private static void ribFall(ServerLevel cage, Map<String, List<BlockPos>> markers, int side, RiftWitherEntity boss) {
        BlockPos origin = WitherGeometry.ORIGIN;
        Vec3 landing = WitherGeometry.floor().add(side * WitherGeometry.FALLEN_R, 0, 0);
        Vec3 crack = WitherGeometry.floor().add(side * (WitherGeometry.WALL - 1.5), WitherGeometry.RIB_BREAK - 3, 0);
        later(WitherGeometry.RIB_CRACK, () -> {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = 26; x <= (int) WitherGeometry.WALL + 3; x++) for (int z = -1; z <= 1; z++)
                for (int y = origin.getY() + 3 + WitherGeometry.WALL_HEIGHT; y <= origin.getY() + WitherGeometry.RIB_BREAK; y++) {
                    at.set(origin.getX() + side * x, y, origin.getZ() + z);
                    if (!cage.getBlockState(at).isAir()) cage.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            // The hide either side of it tears away and is drunk by the star.
            int torn = 0;
            for (BlockPos skin : markers.getOrDefault("wither:skin", List.of())) {
                if (Integer.signum(skin.getX() - origin.getX()) != side || Math.abs(skin.getZ() - origin.getZ()) > 5
                        || skin.getY() > origin.getY() + WitherGeometry.RIB_BREAK + 7 || cage.getBlockState(skin).isAir()) continue;
                cage.setBlock(skin, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                torn++;
            }
            Vec3 core = boss != null && boss.isAlive() ? boss.core() : WitherGeometry.center();
            if (torn > 0) SetPiecePayload.sendSeeded(cage, Piece.WITHER_SHED, crack.add(0, -4, 0), core, 6, null, 0, 16);
            SetPiecePayload.sendSeeded(cage, Piece.WITHER_RIBFALL, landing, landing.add(side, 0, 0), 1, null, 0, WitherGeometry.RIB_FALL);
            cage.playSound(null, crack.x, crack.y, crack.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 5F, .4F);
            cage.playSound(null, crack.x, crack.y, crack.z, SoundEvents.SKELETON_HURT, SoundSource.HOSTILE, 4F, .3F);
            CameraShakePayload.sendAround(cage, crack, 80, .35F, 10);
        });
        later(WitherGeometry.RIB_CRACK + WitherGeometry.RIB_FALL, () -> {
            clearLanding(cage, side, boss);
            Blueprint.load("wither_rib_fallen").place(cage, origin.offset(side * WitherGeometry.FALLEN_R, 0, 0), side > 0 ? Rotation.NONE : Rotation.CLOCKWISE_180);
            Vec3 ground = landing.add(0, .05, 0);
            SetPiecePayload.send(cage, Piece.WITHER_IMPACT, ground, ground, 5, boss);
            WitherMoves.debris(cage, ground.add(-side * 2.5, 0, 0), 1, 5, 14, .6, side * 911);
            CameraShakePayload.sendAround(cage, landing, 90, .7F, 24);
            cage.playSound(null, landing.x, landing.y, landing.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3F, .5F);
            cage.playSound(null, landing.x, landing.y, landing.z, SoundEvents.BONE_BLOCK_FALL, SoundSource.HOSTILE, 5F, .35F);
            cage.playSound(null, landing.x, landing.y, landing.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2F, .35F);
        });
    }
    /** Whoever stands where the rib lands (the Wither too) is set down just inside it, toward the middle of the floor. */
    private static void clearLanding(ServerLevel cage, int side, RiftWitherEntity boss) {
        Vec3 floor = WitherGeometry.floor();
        double x0 = floor.x + side * (WitherGeometry.FALLEN_R - 3.5), x1 = floor.x + side * (WitherGeometry.FALLEN_R + 2.5);
        AABB box = new AABB(Math.min(x0, x1), floor.y - .5, floor.z - WitherGeometry.FALLEN_HALF - 1.5, Math.max(x0, x1), floor.y + 4, floor.z + WitherGeometry.FALLEN_HALF + 1.5);
        Set<LivingEntity> caught = new LinkedHashSet<>(cage.getEntitiesOfClass(LivingEntity.class, box));
        if (boss != null) for (ServerPlayer p : boss.everyone()) if (p.level() == cage && p.getBoundingBox().intersects(box)) caught.add(p);
        if (boss != null && boss.isAlive() && boss.getBoundingBox().intersects(box)) caught.add(boss);
        for (LivingEntity e : caught) {
            if (e instanceof HungerHeart) continue;
            double clear = WitherGeometry.FALLEN_R - 4 - e.getBbWidth() / 2;
            Vec3 to = new Vec3(floor.x + side * clear, Math.max(e.getY(), floor.y), e.getZ());
            if (e instanceof ServerPlayer p) {
                p.teleportTo(to.x, to.y, to.z);
                if (p.position().distanceToSqr(to) > .09) p.setPos(to);
                p.setDeltaMovement(-side * .5, .3, 0); p.hurtMarked = true;
            } else e.setPos(to);
        }
    }

    /**
     * The hide between the ribs is torn off from the crown down and drunk by the star: real blocks leave as the drawing
     * ({@code WITHER_SHED}) carries flakes of it to the star, a sheet every four ticks.
     */
    private static void shed(ServerLevel cage, Map<String, List<BlockPos>> markers, RiftWitherEntity boss) {
        List<BlockPos> skin = new ArrayList<>(markers.getOrDefault("wither:skin", List.of()));
        if (skin.isEmpty()) return;
        int lowest = skin.stream().mapToInt(BlockPos::getY).min().orElse(0), highest = skin.stream().mapToInt(BlockPos::getY).max().orElse(1);
        Map<Integer, List<BlockPos>> sheets = new TreeMap<>();
        for (BlockPos at : skin) {
            double high = 1 - (at.getY() - lowest) / (double) Math.max(1, highest - lowest);
            double ragged = (Math.floorMod(at.getX() * 7 + at.getZ() * 13, 16) - 8) / 100D;
            int when = (int) Math.round(Math.clamp(high + ragged, 0, 1) * (WitherGeometry.SHED_RUN - 1));
            sheets.computeIfAbsent(when / 4, k -> new ArrayList<>()).add(at);
        }
        sheets.forEach((sheet, cells) -> later(WitherGeometry.SHED_AT + sheet * 4, () -> {
            double x = 0, y = 0, z = 0, spread = 0;
            int gone = 0;
            for (BlockPos at : cells) {
                if (!cage.hasChunkAt(at) || cage.getBlockState(at).isAir()) continue;
                cage.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                x += at.getX() + .5; y += at.getY() + .5; z += at.getZ() + .5; gone++;
            }
            if (gone == 0) return;
            Vec3 middle = new Vec3(x / gone, y / gone, z / gone);
            for (BlockPos at : cells) spread = Math.max(spread, Math.sqrt(at.distToCenterSqr(middle.x, middle.y, middle.z)));
            Vec3 core = boss != null && boss.isAlive() ? boss.core() : WitherGeometry.center();
            // A ring of the vault at this height: the flakes leave from all round it.
            SetPiecePayload.sendSeeded(cage, Piece.WITHER_SHED, new Vec3(WitherGeometry.floor().x, middle.y, WitherGeometry.floor().z), core,
                    (float) Math.clamp(spread, 4, 40), null, 0, Math.min(48, 10 + gone / 12));
            if (sheet % 3 == 0) cage.playSound(null, core.x, middle.y, core.z, SoundEvents.WOOL_BREAK, SoundSource.HOSTILE, 5F, .4F);
        }));
        Vec3 high = WitherGeometry.floor().add(0, 30, 0);
        later(WitherGeometry.SHED_AT, () -> {
            cage.playSound(null, high.x, high.y, high.z, SoundEvents.ELYTRA_FLYING, SoundSource.HOSTILE, 3F, .5F);
            CameraShakePayload.sendAround(cage, high, 90, .3F, WitherGeometry.SHED_RUN);
        });
    }

    // ---------------------------------------------------------------- the scars a fight leaves

    /**
     * A slam shatters the paving under it: a dark core of fused stone where it landed, a pale ring of pulverised rubble
     * round that, and cracks running out past the blow's reach. All of it flush with the floor: the telegraphs are
     * drawn on a flat floor, and a hovering body catches on anything that rises.
     */
    public static void slam(ServerLevel cage, Vec3 ground, double radius, int seed) {
        if (!cage.dimension().equals(WitherGeometry.DIMENSION)) return;
        int floorY = (int) Math.floor(WitherGeometry.floor().y) - 1, reach = (int) Math.ceil(radius + 2);
        Random random = new Random(seed);
        double[] cracks = new double[5];
        for (int i = 0; i < cracks.length; i++) cracks[i] = i * Math.PI * 2 / cracks.length + random.nextDouble() * .8;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
            at.set((int) Math.floor(ground.x) + x, floorY, (int) Math.floor(ground.z) + z);
            double d = Math.sqrt(x * x + z * z);
            BlockState state = cage.getBlockState(at);
            if (!STONE.contains(state.getBlock()) || !cage.getBlockState(at.above()).isAir()) continue;
            double chance = Math.floorMod(at.getX() * 31 + at.getZ() * 17 + seed, 100) / 100D;
            BlockState scar = null;
            if (d < 1.9) scar = Blocks.SMOOTH_BASALT.defaultBlockState();
            else if (d < radius * .62 + chance * .9) scar = (chance < .55 ? Blocks.COBBLED_DEEPSLATE : chance < .8 ? Blocks.TUFF : Blocks.BLACKSTONE).defaultBlockState();
            else if (d < radius + 2.5) {
                double angle = Math.atan2(z, x);
                for (double crack : cracks) {
                    double off = Math.abs(Math.atan2(Math.sin(angle - crack), Math.cos(angle - crack)));
                    if (off * d < .6) { scar = (chance < .7 ? Blocks.COBBLED_DEEPSLATE : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS).defaultBlockState(); break; }
                }
            }
            if (scar != null && !state.is(scar.getBlock())) cage.setBlock(at, scar, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Vaultfall tears the rib at {@code z} out of the vault: its bone, and the lanterns and chains hung from it (the
     * blueprint marks them {@code wither:rib}). The drawing ({@code WITHER_VAULTFALL}, on {@link WitherGeometry#vault}
     * and {@link WitherGeometry#vaultFallen}) carries it down from this tick, and {@link #vaultLanded} leaves what it
     * broke. False if that rib is already down.
     */
    static boolean tear(ServerLevel cage, Map<String, List<BlockPos>> markers, int z) {
        if (!FALLEN.add(z)) return false;
        int line = WitherGeometry.ORIGIN.getZ() + z;
        for (BlockPos at : markers.getOrDefault("wither:rib", List.of())) {
            if (Math.abs(at.getZ() - line) > 1 || !cage.hasChunkAt(at) || cage.getBlockState(at).isAir()) continue;
            cage.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /**
     * The torn rib has struck the floor along its whole line: a pale scar of crushed bone pressed into the paving
     * (flush, like every scar), splinters either side of it, and any pillar that stood under it broken to a stump.
     */
    static void vaultLanded(ServerLevel cage, int z) {
        if (!cage.dimension().equals(WitherGeometry.DIMENSION)) return;
        BlockPos origin = WitherGeometry.ORIGIN;
        int floorY = origin.getY() + 2, half = (int) Math.ceil(WitherGeometry.vaultChord(z));
        BlockState bone = Blocks.BONE_BLOCK.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.X);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -half; x <= half; x++) for (int dz = -2; dz <= 2; dz++) {
            at.set(origin.getX() + x, floorY, origin.getZ() + z + dz);
            BlockState state = cage.getBlockState(at);
            if (!STONE.contains(state.getBlock()) || !cage.getBlockState(at.above()).isAir()) continue;
            double chance = Math.floorMod(x * 31 + (z + dz) * 17 + z * 7, 100) / 100D;
            BlockState scar = null;
            if (dz == 0) scar = chance < .5 ? bone : (chance < .8 ? Blocks.CALCITE : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
            else if (Math.abs(dz) == 1) scar = chance < .45 ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : chance < .68 ? Blocks.TUFF.defaultBlockState()
                    : chance < .8 ? Blocks.CALCITE.defaultBlockState() : null;
            else if (chance < .16) scar = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            if (scar != null && !state.is(scar.getBlock())) cage.setBlock(at, scar, Block.UPDATE_CLIENTS);
        }
        for (int i = 0; i < WitherGeometry.PILLARS.length; i++) {
            int[] pillar = WitherGeometry.PILLARS[i];
            if (Math.abs(pillar[1] - z) > WitherGeometry.VAULT_HALF + pillar[2] || !STUMPS.add(i)) continue;
            topple(cage, i, new Vec3(0, 0, pillar[1] >= z ? 1 : -1));
        }
    }

    /** A beam's end: the stone it struck glows, then cools to dark stone after {@link WitherGeometry#SCORCH_COOL} ticks. */
    public static void scorch(ServerLevel cage, Vec3 from, Vec3 end) {
        if (!cage.dimension().equals(WitherGeometry.DIMENSION)) return;
        Vec3 dir = end.subtract(from);
        if (dir.lengthSqr() < 1e-4) return;
        BlockPos hit = BlockPos.containing(end.add(dir.normalize().scale(.3)));
        for (BlockPos at : BlockPos.betweenClosed(hit.offset(-1, -1, -1), hit.offset(1, 1, 1))) {
            if (at.distManhattan(hit) > 1 && Math.floorMod(at.getX() * 5 + at.getY() * 3 + at.getZ() * 7, 3) != 0) continue;
            BlockState state = cage.getBlockState(at);
            if (!STONE.contains(state.getBlock()) || !exposed(cage, at)) continue;
            BlockPos keep = at.immutable();
            cage.setBlock(keep, Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            COOLING.put(keep, clock + WitherGeometry.SCORCH_COOL + Math.floorMod(at.getX() + at.getZ(), 20));
        }
    }
    private static boolean exposed(ServerLevel cage, BlockPos at) {
        for (var side : net.minecraft.core.Direction.values()) if (cage.getBlockState(at.relative(side)).isAir()) return true;
        return false;
    }

    /**
     * Ribbreaker hit stone at {@code front}, travelling along {@code dir}. A pillar is broken down to a stump
     * {@link WitherGeometry#STUMP} blocks above its plinth (still cover, and still stone to crash into); a wall or a
     * fallen rib only cracks.
     */
    public static void crash(ServerLevel cage, Vec3 front, Vec3 dir) {
        if (!cage.dimension().equals(WitherGeometry.DIMENSION)) return;
        Vec3 floor = WitherGeometry.floor();
        for (int i = 0; i < WitherGeometry.PILLARS.length; i++) {
            int[] pillar = WitherGeometry.PILLARS[i];
            double dx = front.x - (floor.x + pillar[0]), dz = front.z - (floor.z + pillar[1]);
            if (Math.max(Math.abs(dx), Math.abs(dz)) > pillar[2] + 4.5) continue;
            if (STUMPS.add(i)) topple(cage, i, dir);
            return;
        }
        BlockPos middle = BlockPos.containing(front);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-2, -2, -2), middle.offset(2, 2, 2))) {
            BlockState state = cage.getBlockState(at);
            if (state.is(Blocks.POLISHED_BLACKSTONE_BRICKS) && Math.floorMod(at.getX() * 3 + at.getY() * 5 + at.getZ() * 7, 3) != 0)
                cage.setBlock(at.immutable(), Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
    private static void topple(ServerLevel cage, int index, Vec3 dir) {
        int[] pillar = WitherGeometry.PILLARS[index];
        BlockPos origin = WitherGeometry.ORIGIN;
        int base = origin.getY() + 4, half = pillar[2], thrown = 0;      // the plinth is at +3; the shaft starts above it
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = -half; x <= half; x++) for (int z = -half; z <= half; z++) {
            int keep = WitherGeometry.STUMP + Math.floorMod(x * 5 + z * 3 + index, 3) - 1;
            for (int y = base + pillar[3] + 2; y >= base + keep; y--) {
                at.set(origin.getX() + pillar[0] + x, y, origin.getZ() + pillar[1] + z);
                BlockState state = cage.getBlockState(at);
                if (state.isAir()) continue;
                if (thrown < 18 && Math.floorMod(x * 7 + y * 3 + z * 11, 3) == 0) {
                    QuakeDebrisEntity.launch(cage, state, Vec3.atCenterOf(at), dir.scale(.25 + (y & 3) * .07).add((x - z) * .03, .22 + (y & 1) * .1, (z + x) * .03));
                    thrown++;
                }
                cage.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // What fell lies against the far side of its plinth (touching it, so nothing loose snags the Wither).
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
        boolean alongX = Math.abs(flat.x) > Math.abs(flat.z);
        int step = alongX ? (int) Math.signum(flat.x) : (int) Math.signum(flat.z);
        for (int k = -half; k <= half; k++) {
            int x = pillar[0] + (alongX ? step * (half + 2) : k), z = pillar[1] + (alongX ? k : step * (half + 2));
            if (Math.sqrt(x * x + z * z) > WitherGeometry.RADIUS - 2) continue;
            at.set(origin.getX() + x, origin.getY() + 3, origin.getZ() + z);
            if (!cage.getBlockState(at).isAir()) continue;
            cage.setBlock(at, (Math.floorMod(k, 2) == 0 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICK_SLAB).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        Vec3 top = Vec3.atCenterOf(origin.offset(pillar[0], 4 + WitherGeometry.STUMP, pillar[1]));
        cage.playSound(null, top.x, top.y, top.z, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.HOSTILE, 4F, .5F);
        cage.playSound(null, top.x, top.y, top.z, SoundEvents.STONE_BREAK, SoundSource.HOSTILE, 4F, .4F);
    }
}
