package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.FallenLight;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.reborn.RedLamp;
import com.jayptucker.heroesevolved.reborn.Undercroft;
import com.jayptucker.heroesevolved.signal.Passing;
import com.jayptucker.heroesevolved.signal.PassingPayload;
import com.jayptucker.heroesevolved.signal.SignalFight;
import com.jayptucker.heroesevolved.signal.SignalGeometry;
import com.jayptucker.heroesevolved.signal.SignalLever;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;

/**
 * The tunnel the 9:14 never came out of: Redshift's dungeon (docs/the-nine-fourteen.md). A line to walk with the light of a train still
 * going round on it, the crash itself, held, and the hall on the other side of it, where somebody stands with his arm up.
 */
public final class Tunnel extends Dungeon {
    public static final String NAME = "tunnel";

    @Override public String name() { return NAME; }
    @Override public String blueprint() { return "the_nine_fourteen"; }
    @Override public ResourceKey<Level> dimension() { return NewWorld.WORLD; }
    @Override public List<Room> rooms() { return ROOMS; }
    @Override public List<Side> sides() { return SIDES; }
    @Override public Vec3 doorstep() { return DOORSTEP; }
    @Override public Component title() { return Component.translatable("dungeon.heroesevolved.tunnel.name"); }
    @Override public Component welcome() { return Component.translatable("dungeon.heroesevolved.tunnel.welcome"); }
    @Override public @Nullable Vec3 bars(Run run, ServerPlayer p, @Nullable Vec3 good) { return RedLamp.bars(run, p); }
    @Override public boolean stands(ServerLevel level) { return RedLamp.stands(level.getServer()); }
    @Override public boolean wanted(ServerLevel level) { return RedLamp.wanted(level.getServer()); }
    @Override public Vec3 about(ServerLevel level) { BlockPos bell = FirstTown.bell(level); return bell == null ? super.about(level) : Vec3.atCenterOf(bell); }

    @Override public BlockState gate(int room, int x, int y, int z) {
        if (room == TRAIN_ROOM && x < FALL_END - 1) return Blocks.AIR.defaultBlockState();     // the heading is dug; only its end is boarded
        int n = Math.floorMod(x * 31 + y * 17 + z * 13, 5);
        return n == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : n < 3 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, room == TRAIN_ROOM ? Direction.Axis.Z : Direction.Axis.X);
    }

    @Override public Fight wake(Run run, int room) {
        return switch (room) {
            case ON_THE_LINE -> new Line(run);
            case TRAIN_ROOM -> new Held(run);
            case IN_THE_HALL -> SignalFight.begin(run);
            default -> null;
        };
    }

    // ------------------------------------------------------------------ what stands in it, and how the train hangs

    /** What is there whether or not anybody is fighting: the levers, and what everybody near has been told of the train. */
    private static final class Kept {
        final Run run;
        /** By the second hole and the third, and the points in the hall. */
        final SignalLever[] levers = new SignalLever[3];
        final Set<UUID> told = new HashSet<>();
        TrainPayload train;
        Kept(Run run) { this.run = run; train = run.cleared() ? ARRIVED : TrainPayload.FIRST; }

        void keep() {
            for (int i = 0; i < levers.length; i++) {
                if (levers[i] != null && !levers[i].isRemoved()) continue;
                Vec3 at = Vec3.atBottomCenterOf(run.marked(i < 2 ? "lever:" + (i + 1) : "points").getFirst());
                if (run.level.isPositionEntityTicking(BlockPos.containing(at))) levers[i] = SignalLever.stand(run, i < 2 ? SignalLever.Kind.SIGNAL : SignalLever.Kind.POINTS, i, at, 90);
            }
            Vec3 middle = run.world((HALL + LINE_END) / 2., FEET, MZ);
            Set<UUID> near = new HashSet<>();
            for (ServerPlayer p : run.level.players()) if (p.distanceToSqr(middle) < 180 * 180) {
                near.add(p.getUUID());
                if (told.add(p.getUUID())) PacketDistributor.sendToPlayer(p, new TrainPayload(train.hang(), train.on(), 0, train.off()));
            }
            told.retainAll(near);
        }
        void gone() { for (SignalLever l : levers) if (l != null) l.discard(); }
    }
    private static final TrainPayload ARRIVED = new TrainPayload(TrainPayload.Hang.ARRIVED, 0, 0, ~0);
    private static final Map<Run, Kept> KEPT = new WeakHashMap<>();
    private static Kept kept(Run run) { return KEPT.computeIfAbsent(run, Kept::new); }
    /** Lever {@code i}: by the second hole in the wall, by the third, and the points in the hall. Null while nobody is near enough for it. */
    public static @Nullable SignalLever lever(Run run, int i) { return kept(run).levers[i]; }
    public static TrainPayload train(Run run) { return kept(run).train; }
    /** The train is this far on now, for everybody near. */
    public static void train(Run run, TrainPayload now) {
        Kept kept = kept(run);
        kept.train = now;
        kept.told.clear();
        for (ServerPlayer p : run.level.players()) if (p.distanceToSqr(run.world((HALL + LINE_END) / 2., FEET, MZ)) < 180 * 180) { kept.told.add(p.getUUID()); PacketDistributor.sendToPlayer(p, now); }
    }
    @Override public void tick(Run run) { kept(run).keep(); }

    // ------------------------------------------------------------------ the line

    /** From hole to hole while the light goes by; and one gap too long for that, unless somebody holds it at red for the rest. */
    private static final class Line extends Fought {
        private final Passing light = new Passing(run, false, (e, n) -> { e.hurt(run.level.damageSources().magic(), LINE_HURT); Passing.thrown(e); });
        private final Set<String> told = new HashSet<>();
        private int next = 70, last, more = 200;
        Line(Run run) {
            super(run, ON_THE_LINE);
            out(1 + extra());
            say("line");
        }
        private void out(int n) {
            List<BlockPos> at = run.marked("spawn:line");
            int first = run.level.random.nextInt(at.size());
            for (int i = 0; i < n; i++) spawn(at.get((first + i) % at.size()), EndbornEntity.Kind.STRIDER, false);
        }
        private void once(String key) { if (told.add(key)) say(key); }
        @Override public boolean tick() {
            ticks++;
            List<ServerPlayer> here = run.fighters(room);
            if (here.isEmpty()) return false;
            double x0 = run.world(0., 0, 0).x;
            boolean out = here.stream().anyMatch(p -> p.getX() - x0 > GAP_FROM && p.getX() - x0 < GAP_TO), red = false;
            for (int i = 0; i < 2; i++) { SignalLever l = lever(run, i); red |= l != null && l.held(); }
            if (red) once("line.red");
            if (here.stream().anyMatch(p -> p.getX() - x0 > REFUGES[1] - 3)) once("line.gap");
            light.red(red);
            if (light.phase() == PassingPayload.Phase.QUIET && !red && (--next <= 0 || out && next > SOON - SINGS && (next = SOON - SINGS) > 0)) {
                // One side of the bore, never the same one three times; and once somebody is out where there is no hole, both.
                int n = run.level.random.nextInt(2);
                if (last == 2 || last == -2) n = last > 0 ? 0 : 1;
                last = n == 1 ? Math.max(1, last + 1) : Math.min(-1, last - 1);
                int lines = out ? 3 : 1 << n;
                light.sings(lines, lines, SINGS);
                next = EVERY - SINGS;
            }
            light.tick();
            if (standing() < 1 + extra() / 2 && --more <= 0) { more = 240; out(1); }
            return here.stream().allMatch(p -> p.getX() - x0 >= GAP_TO);
        }
        @Override public void stop() { super.stop(); light.quiet(); }
        @Override public String describe() { return "The line: " + standing() + " standing, the 9:14 " + light.phase().name().toLowerCase(Locale.ROOT) + (light.red() ? " (held at red)" : ""); }
    }

    // ------------------------------------------------------------------ the train that never arrived

    /** Nobody to fight. They walk round it, and what there is to be seen is said once. */
    private static final class Held extends Fought {
        private final Set<String> told = new HashSet<>();
        Held(Run run) { super(run, TRAIN_ROOM); say("train"); }
        @Override public boolean tick() {
            ticks++;
            Vec3 corner = run.world(0., 0, 0), chair = Vec3.atBottomCenterOf(run.marked("chair").getFirst());
            for (ServerPlayer p : run.fighters(room)) {
                Vec3 at = p.position().subtract(corner);
                if (ticks > 60 && p.position().distanceToSqr(chair) < 9 && told.add("chair")) say("train.chair");
                else if (ticks > 60 && told.contains("chair") && at.x > 168 && told.add("windows")) say("train.windows");
                if (at.z > CZ + 4 && at.x < 170) return true;
            }
            return false;
        }
        @Override public String describe() { return "The train: nobody has been round it yet"; }
    }

    // ------------------------------------------------------------------ after him

    /** The 9:14 has arrived, with nobody in it. What everybody in there gets. */
    public static void beaten(Run run, List<ServerPlayer> winners) {
        ServerLevel level = run.level;
        Vec3 at = run.world(SignalGeometry.SEAM, FEET, MZ);
        // With the story, Hugh has it, and it is his to give ({@code reborn/RedLamp}). Without, whoever had it has set it down.
        ItemStack lamp = RedLamp.theirs(level.getServer()) ? null : Relics.mint(level.getServer(), Relics.Relic.RED_SIGNAL_LAMP, "the tunnel, when the dust had gone");
        if (lamp != null) {
            ItemEntity item = new ItemEntity(level, at.x, at.y + .2, at.z, lamp);
            item.setDefaultPickUpDelay();
            item.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(item);
        }
        level.addFreshEntity(FallenLight.piece(level, at.add(0, 1, 0)));
        ExperienceOrb.award(level, at.add(0, 1, 0), 260);
        for (ServerPlayer p : winners) {
            p.sendSystemMessage(Component.translatable(lamp == null ? "dungeon.heroesevolved.tunnel.beaten" : "dungeon.heroesevolved.tunnel.beaten.lamp").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            MasteryService.awardWorldEvent(p, 170);
            BossRematch.won(p, BossRematch.Boss.SIGNALMAN);
        }
        train(run, ARRIVED);
        Dungeons.sync(level.getServer());
        RedLamp.arrived(run, winners);
    }

    // ------------------------------------------------------------------ where it stands

    /** Dry land the whole length of it, level where the cutting is, and the higher over the rest of it the better: it goes into a hill. */
    @Override public Double judge(ServerLevel level, BlockPos at) {
        if (!Undercroft.free(level, at)) return null;
        int sea = level.getSeaLevel(), door = at.getY();
        double over = 0;
        int n = 0, low = door, high = door;
        for (int dx = -MOUTH; dx <= LONG - MOUTH; dx += 16) for (int dz = -14; dz <= 14; dz += 14) {
            int y = LandingSpots.height(level, at.getX() + dx, at.getZ() + dz);
            if (y <= sea + 1) return null;
            if (dx <= 0) { low = Math.min(low, y); high = Math.max(high, y); continue; }
            if (y < door - 5) return null;
            over += Math.min(24, y - door);
            n++;
        }
        if (high - low > 9) return null;
        return over / n * .8 - (high - low) * 2;
    }
    @Override public BlockPos anchor(ServerLevel level, BlockPos at) { return new BlockPos(at.getX(), LandingSpots.height(level, at.getX() - 12, at.getZ()) - 1, at.getZ()); }

    /** How far the ground goes to meet the land round it. */
    private static final int SKIRT = 14;
    private static final int KEEP = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Banks the land up to the cutting's walls and over the roof of the rest, and opens the sky over the cutting. */
    @Override public void ground(ServerLevel level, BlockPos origin) {
        Blueprint plan = Blueprint.load(blueprint());
        int x0 = origin.getX() - MOUTH, z0 = origin.getZ() - CZ, surface = origin.getY();
        for (int x = -SKIRT; x < LONG + SKIRT; x++) for (int z = -SKIRT; z < WIDE + SKIRT; z++) {
            BlockPos column = new BlockPos(x0 + x, 0, z0 + z);
            // How far this is from the cutting, and from the ground over the tunnel.
            double cut = Math.max(Math.max(-x, x - (MOUTH + 1)), Math.abs(z - CZ) - 10), roof = Math.max(Math.max(MOUTH + 1 - x, x - (LONG - 3)), Math.max(-z, z - WIDE + 1));
            if (cut <= SKIRT) {
                int up = surface + (int) Math.floor(Math.max(0, cut) * 1.1) + (x > MOUTH ? 2 : 0);
                for (int y = surface + 60; y > surface; y--) {
                    BlockPos p = column.atY(y);
                    if (plan.draws(x, y - surface + GROUND, z)) continue;
                    BlockState s = level.getBlockState(p);
                    if (!s.isAir() && (y > up || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES))) level.setBlock(p, Blocks.AIR.defaultBlockState(), KEEP);
                }
                BlockPos edge = column.atY(up);
                if (!plan.draws(x, up - surface + GROUND, z)) turf(level, edge);
            }
            double off = Math.max(0, Math.min(cut, roof));
            if (off > SKIRT) continue;
            int down = surface + (roof < cut && roof <= 0 ? 1 : 0) - (int) Math.floor(off * .55);
            if (x >= 109 + 5 || x <= 101 - 5 || z < CZ + 8) fill(level, plan, column, x, z, down, surface);
        }
        // The shaft stands out of the ground by itself: what leans on it is cleared.
        for (int x = 98; x <= 112; x++) for (int z = CZ + 5; z < WIDE + 4; z++) for (int y = surface + 34; y > surface; y--) {
            BlockPos p = new BlockPos(x0 + x, y, z0 + z);
            if (plan.draws(x, y - surface + GROUND, z)) continue;
            BlockState s = level.getBlockState(p);
            if (!s.isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), KEEP);
        }
        for (int x = 98; x <= 112; x++) for (int z = CZ + 5; z < WIDE + 4; z++) fill(level, plan, new BlockPos(x0 + x, 0, z0 + z), x, z, surface, surface);
    }
    /** Earth from {@code top} down to whatever is there, with grass on it. */
    private static void fill(ServerLevel level, Blueprint plan, BlockPos column, int x, int z, int top, int surface) {
        for (int y = top; y > surface - 26; y--) {
            BlockPos p = column.atY(y);
            if (plan.draws(x, y - surface + GROUND, z)) break;
            BlockState s = level.getBlockState(p);
            if (s.isFaceSturdy(level, p, Direction.UP) && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES)) { turf(level, p); break; }
            level.setBlock(p, y == top ? grass(level) : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
    private static void turf(ServerLevel level, BlockPos p) {
        if (level.getBlockState(p).is(BlockTags.DIRT) && level.getBlockState(p.above()).isAir()) level.setBlock(p, grass(level), Block.UPDATE_CLIENTS);
    }
    private static BlockState grass(ServerLevel level) { return (level.random.nextInt(9) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState(); }

    @Override public void furnish(Run run) {
        Kept was = KEPT.remove(run);
        if (was != null) was.gone();
        for (BlockPos at : run.marked("lectern:register")) TunnelBooks.lay(run, at);
        for (String table : List.of("hut", "way"))
            for (BlockPos at : run.marked("chest:" + table))
                if (run.level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest)
                    chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "chests/tunnel_" + table)), run.level.random.nextLong());
    }
}
