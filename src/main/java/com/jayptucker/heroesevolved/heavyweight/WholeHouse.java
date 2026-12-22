package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.heavyweight.HouseStore.Cell;
import com.jayptucker.heroesevolved.heavyweight.HouseStore.House;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.HousePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * The Whole House: get your fingers under your own home and move it. "Your own" is everything players put down
 * ({@link PlayerBuilt}) that is joined to the bed you wake up in. Ten seconds of lifting, then it is over your head and
 * you walk; pressed again it goes down in front of you, just as it was, the ground it now stands in having gone to fill
 * the hole it left.
 *
 * <p>It is written with the world the moment it leaves the ground ({@link HouseStore}), and taken off that record only once
 * it stands again, so nothing that ends the carry (a death, a disconnect, a crash) can lose any of it: it goes back where
 * it stood. It never leaves a town, a story's place or ground its owner may not edit, and never with somebody else in it
 * or somebody else's bed.</p>
 */
public final class WholeHouse {
    /** Changes nothing round it: no neighbour is told, nothing drops, and what is taken is moved, not broken. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_MOVE_BY_PISTON;
    private static final double NEAR = 4, STILL = 1.2, DRAIN = 2;
    /** How much of its foot has to have ground under it, how far off it is still sent to people, and how often they are asked. */
    private static final double STANDS = .4, SEEN = 176;
    private static final int LOOKS = 5, ASKS = 12;

    /** The homes in somebody's arms now; any other on record is left from before the server stopped. */
    private static final Set<UUID> HELD = new HashSet<>();

    private WholeHouse() {}

    // ---- Which house

    record Found(BlockPos corner, BlockPos size, int ground, Set<BlockPos> cells) {
        AABB box() { return AABB.encapsulatingFullBlocks(corner, corner.offset(size).offset(-1, -1, -1)); }
    }
    private static Found refuse(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable("heavyweight.heroesevolved.house_not", Component.translatable("heavyweight.heroesevolved.house_" + key)), true); return null; }

    /** The home whose bed this player wakes up in, or null (and they are told why not). */
    static Found find(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos bed = p.getRespawnPosition();
        if (bed == null || !level.dimension().equals(p.getRespawnDimension()) || !level.hasChunkAt(bed) || !PlayerBuilt.is(level, bed)
                || !(level.getBlockState(bed).getBlock() instanceof BedBlock || level.getBlockState(bed).getBlock() instanceof RespawnAnchorBlock)
                || !bed.closerToCenterThan(p.position(), HOUSE_SIDE * 1.5)) { say(p, "heavyweight.heroesevolved.house_none"); return null; }
        if (Ground.copied(level, bed)) return refuse(p, "story");
        if (Villages.inVillage(level, bed)) return refuse(p, "town");
        Set<BlockPos> cells = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(bed.immutable()));
        cells.add(bed.immutable());
        int x0 = bed.getX(), y0 = bed.getY(), z0 = bed.getZ(), x1 = x0, y1 = y0, z1 = z0;
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (cells.contains(near)) continue;
                if (!level.hasChunkAt(near)) return refuse(p, "big");
                if (!PlayerBuilt.is(level, near)) continue;
                BlockPos cell = near.immutable();
                BlockState state = level.getBlockState(cell);
                if (state.getDestroySpeed(level, cell) < 0 || TemporaryBlocks.isTemporary(level, cell)) return refuse(p, "attached");
                cells.add(cell); next.add(cell);
                x0 = Math.min(x0, cell.getX()); y0 = Math.min(y0, cell.getY()); z0 = Math.min(z0, cell.getZ());
                x1 = Math.max(x1, cell.getX()); y1 = Math.max(y1, cell.getY()); z1 = Math.max(z1, cell.getZ());
                if (cells.size() > HOUSE_MOST || x1 - x0 >= HOUSE_SIDE || y1 - y0 >= HOUSE_SIDE || z1 - z0 >= HOUSE_SIDE) return refuse(p, "big");
            }
        }
        BlockPos corner = new BlockPos(x0, y0, z0), size = new BlockPos(x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1);
        for (int i = 0; i < 8; i++) if (!WorldMutationPolicy.mayAffect(p, level, corner.offset((i & 1) * (size.getX() - 1), (i >> 1 & 1) * (size.getY() - 1), (i >> 2) * (size.getZ() - 1)))) return refuse(p, "claim");
        for (ServerPlayer other : p.server.getPlayerList().getPlayers())
            if (other != p && level.dimension().equals(other.getRespawnDimension()) && other.getRespawnPosition() != null && cells.contains(other.getRespawnPosition())) return refuse(p, "shared");
        return new Found(corner, size, Math.clamp(p.blockPosition().getY() - y0, 0, size.getY()), cells);
    }
    /** Somebody who can't be carried is in there. */
    private static boolean occupied(ServerPlayer p, AABB box) {
        return !p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, t -> t != p && t.isAlive() && !t.isSpectator() && (t instanceof Player || t instanceof AbstractVillager)).isEmpty();
    }

    static boolean carries(ServerPlayer p) { return Casts.running(p, Carry.class) != null; }
    /** Lifting one or under one: both hands are taken. */
    static boolean busy(ServerPlayer p) { return carries(p) || Casts.running(p, Lifting.class) != null; }

    /** How much slower they walk: hardly at all while they lift, slowly under it, not a step as it goes down. Zero with no house. */
    static double slows(ServerPlayer p) {
        Carry carry = Casts.running(p, Carry.class);
        return carry != null ? carry.setting > 0 || carry.age < HOUSE_RISES ? -1 : -.52 : busy(p) ? -.85 : 0;
    }

    static boolean canUse(ServerPlayer p) {
        if (busy(p)) return true;
        if (Load.lifted(p) > 0) { say(p, "heavyweight.heroesevolved.full"); return false; }
        if (!p.onGround()) { say(p, "heavyweight.heroesevolved.ground"); return false; }
        Found f = find(p);
        if (f == null) return false;
        AABB box = f.box();
        if (box.contains(p.position().add(0, .5, 0))) { say(p, "heavyweight.heroesevolved.house_inside"); return false; }
        if (box.distanceToSqr(p.position()) > NEAR * NEAR) { say(p, "heavyweight.heroesevolved.house_near"); return false; }
        if (occupied(p, box)) { refuse(p, "people"); return false; }
        return true;
    }
    static boolean lift(ServerPlayer p) {
        Found f = find(p);
        if (f == null) return false;
        Casts.start(new Lifting(p, f));
        return true;
    }
    /** The key again: let go of it, or set it down. */
    static boolean again(ServerPlayer p) {
        if (Casts.stop(p, Lifting.class)) return true;
        Carry carry = Casts.running(p, Carry.class);
        if (carry == null) return false;
        carry.set();
        return true;
    }

    // ---- Up

    /** Ten seconds with your fingers under it. */
    static final class Lifting extends Casts.Cast {
        private final Found found;
        private final Vec3 from;
        private boolean up;
        Lifting(ServerPlayer p, Found found) { super(p, NewPowers.HEAVYWEIGHT); this.found = found; from = p.position(); }

        @Override protected boolean tick() {
            if (age == 1) {
                pose(p, ArmPose.HEAVY_PUSH, HOUSE_LIFTS + 6);
                flag(p, STRAIN, true);
                say(p, "heavyweight.heroesevolved.house_lifting");
                sendAll(level, found.box().getCenter(), HousePayload.ready(p.getId(), found.corner, found.ground, found.cells.stream().map(c -> new Cell(c.subtract(found.corner), level.getBlockState(c), null)).toList()));
            }
            if (p.position().distanceToSqr(from) > STILL * STILL) return false;
            double k = age / (double) HOUSE_LIFTS;
            if (age % 20 == 10) {
                sound(p, found.box().getCenter(), cue(PowerCue.CHARGE), .5F + (float) k * .7F, .8F - (float) k * .2F);
                sound(p, p.position(), SoundEvents.WOOD_PLACE, .6F + (float) k * .5F, .5F);
                shake(p, p.position(), 14, (float) (.08 + .3 * k), 8);
            }
            if (age < HOUSE_LIFTS) return true;
            House house = take(p, found);
            if (house == null) return false;
            up = true;
            Casts.start(new Carry(p, house));
            return false;
        }
        @Override protected void end() {
            flag(p, STRAIN, false);
            ArmPosePayload.clearIf(p, ArmPose.HEAVY_PUSH);
            if (!up) sendAll(level, p.position(), HousePayload.gone(p.getId()));
        }
    }

    /** It leaves the ground: on record first, whole, and only then out of the world. */
    private static House take(ServerPlayer p, Found was) {
        Found f = find(p);
        if (f == null) return null;
        if (!f.cells.equals(was.cells)) { refuse(p, "changed"); return null; }
        if (occupied(p, f.box())) { refuse(p, "people"); return null; }
        ServerLevel level = p.serverLevel();
        // Whoever guards the ground is asked as for a break by hand, here and there about it: this one is real.
        List<BlockPos> order = new ArrayList<>(f.cells);
        order.sort(Comparator.comparingInt((BlockPos c) -> c.getY()).thenComparingLong(BlockPos::asLong));
        for (int i = 0; i < ASKS; i++) if (!WorldMutationPolicy.canEdit(p, level, order.get((int) ((long) i * (order.size() - 1) / (ASKS - 1))))) { refuse(p, "claim"); return null; }
        List<Cell> cells = new ArrayList<>();
        for (BlockPos at : order) {
            BlockEntity holds = level.getBlockEntity(at);
            cells.add(new Cell(at.subtract(f.corner), level.getBlockState(at), holds == null ? null : holds.saveWithFullMetadata(level.registryAccess())));
        }
        List<CompoundTag> bodies = new ArrayList<>();
        List<Entity> inside = new ArrayList<>();
        for (Entity e : level.getEntities((Entity) null, f.box().inflate(.6), e -> comes(e, f))) {
            CompoundTag tag = new CompoundTag();
            if (e.save(tag)) { bodies.add(tag); inside.add(e); }
        }
        House h = new House(UUID.randomUUID(), f.corner, f.size, was.ground, cells, bodies);
        HouseStore store = HouseStore.get(level);
        store.houses.put(h.id(), h);
        store.setDirty();
        HELD.add(h.id());
        for (Entity e : inside) { e.getPassengers().forEach(Entity::discard); e.discard(); }
        // From the top down, each one's contents first: a chest that is taken away spills what is in it.
        for (int i = order.size() - 1; i >= 0; i--) level.removeBlockEntity(order.get(i));
        for (int i = order.size() - 1; i >= 0; i--) level.setBlock(order.get(i), Blocks.AIR.defaultBlockState(), QUIET);
        for (BlockPos at : order) { PlayerBuilt.clear(level, at, at); runs(level, at); }
        return h;
    }
    /** What stands or hangs in it, and goes where it goes. */
    private static boolean comes(Entity e, Found f) {
        if (e.isPassenger() || !e.isAlive()) return false;
        if (e instanceof HangingEntity hung) return f.cells.contains(hung.getPos().relative(hung.getDirection().getOpposite()));
        if (!(e instanceof ArmorStand || e instanceof Animal || e instanceof Boat || e instanceof AbstractMinecart || e instanceof ItemEntity)) return false;
        for (int i = 0; i < 4; i++) if (f.cells.contains(e.blockPosition().below(i))) return true;
        return false;
    }
    /** Water beside where it stood finds out. */
    private static void runs(ServerLevel level, BlockPos at) {
        for (Direction way : Direction.values()) {
            var fluid = level.getFluidState(at.relative(way));
            if (!fluid.isEmpty()) level.scheduleTick(at.relative(way), fluid.getType(), fluid.getType().getTickDelay(level));
        }
    }

    // ---- Carried

    static final class Carry extends Casts.Cast {
        private final House house;
        private final Set<UUID> told = new HashSet<>();
        private BlockPos spot;
        private String wrong = "blocks";
        private int setting;
        private boolean down;
        Carry(ServerPlayer p, House house) { super(p, NewPowers.HEAVYWEIGHT); this.house = house; }

        @Override protected boolean tick() {
            if (age == 1) {
                for (ServerPlayer near : level.getPlayers(o -> o.distanceToSqr(p) < SEEN * SEEN)) told.add(near.getUUID());
                sendAll(level, p.position(), HousePayload.up(p.getId()));
                pose(p, ArmPose.HEAVY_HOUSE, 60);
                flag(p, HOUSE, true);
                say(p, "heavyweight.heroesevolved.house_up");
                sound(p, p.position(), cue(PowerCue.HEAVY), 1.5F, .8F);
                shake(p, p.position(), 24, .9F, 14);
            }
            // Whoever has only now come near enough to see it.
            if (age % 20 == 0) for (ServerPlayer near : level.getPlayers(o -> o.distanceToSqr(p) < SEEN * SEEN)) if (told.add(near.getUUID())) {
                send(near, HousePayload.ready(p.getId(), house.corner(), house.ground(), house.cells()));
                send(near, HousePayload.up(p.getId()));
                if (spot != null) send(near, HousePayload.spot(p.getId(), spot, wrong == null));
            }
            if (age % 30 == 0) pose(p, ArmPose.HEAVY_HOUSE, 60);
            p.setSprinting(false);
            if (setting > 0) {
                if (--setting > 0) return true;
                // Somebody may have walked in under it on its way down.
                wrong = fits(p, house, spot);
                if (wrong != null) { sendAll(level, p.position(), HousePayload.up(p.getId())); no(); return true; }
                down = true;
                put(level, p, house, spot, true);
                return false;
            }
            if (age % LOOKS == 1) {
                BlockPos now = spot(p, house);
                String why = fits(p, house, now);
                if (!now.equals(spot) || (why == null) != (wrong == null)) sendAll(level, p.position(), HousePayload.spot(p.getId(), now, why == null));
                spot = now; wrong = why;
            }
            if (OverexertionService.drain(p, DRAIN / 20)) return true;
            // Their legs give: down where they stand if it fits, or back where it came from.
            if (wrong != null) return false;
            setting = HOUSE_SETS;
            sendAll(level, p.position(), HousePayload.down(p.getId(), spot));
            return true;
        }
        private void no() { p.displayClientMessage(Component.translatable("heavyweight.heroesevolved.house_no_room", Component.translatable("heavyweight.heroesevolved.house_no_room_" + wrong)), true); }
        void set() {
            if (setting > 0 || age < HOUSE_RISES || spot == null) return;
            spot = spot(p, house); wrong = fits(p, house, spot);
            if (wrong != null) { no(); return; }
            setting = HOUSE_SETS;
            sendAll(level, p.position(), HousePayload.down(p.getId(), spot));
            sound(p, p.position(), cue(PowerCue.CHARGE), 1, .7F);
        }
        @Override protected void end() {
            flag(p, HOUSE, false);
            ArmPosePayload.clearIf(p, ArmPose.HEAVY_HOUSE);
            if (!down) { back(level, house); say(p, "heavyweight.heroesevolved.house_back"); }
            HELD.remove(house.id());
            for (ServerPlayer near : level.players()) if (told.contains(near.getUUID())) send(near, HousePayload.gone(p.getId()));
            if (!down) return;
            say(p, "heavyweight.heroesevolved.house_down");
            Vec3 at = Vec3.atBottomCenterOf(spot.offset(house.size().getX() / 2, house.ground(), house.size().getZ() / 2));
            thud(p, at, 10);
            sound(p, at, cue(PowerCue.HEAVY), 1.4F, .9F);
            shake(p, at, 40, 1.1F, 14);
            Load.lighten(p);
        }
    }

    /** Where it would go down: square in front of them, on the ground as it lies there. */
    static BlockPos spot(ServerPlayer p, House h) {
        Vec3 dir = StyleHits.level(p);
        double ahead = Math.abs(dir.x) * h.size().getX() / 2.0 + Math.abs(dir.z) * h.size().getZ() / 2.0 + 2;
        Vec3 middle = p.position().add(dir.scale(ahead));
        List<Double> tops = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            tops.add(Ground.floor(p.serverLevel(), middle.add(x * h.size().getX() * .4, 4, z * h.size().getZ() * .4), 9).y);
        tops.sort(null);
        return new BlockPos((int) Math.round(middle.x - h.size().getX() / 2.0), (int) Math.ceil(tops.get(4) - .01) - h.ground(), (int) Math.round(middle.z - h.size().getZ() / 2.0));
    }

    /** Null if it can stand with its lowest corner at {@code corner}; or what is wrong, as the player is told it. */
    static String fits(ServerPlayer p, House h, BlockPos corner) {
        ServerLevel level = p.serverLevel();
        BlockPos far = corner.offset(h.size()).offset(-1, -1, -1);
        for (int i = 0; i < 8; i++) if (!WorldMutationPolicy.mayAffect(p, level, new BlockPos((i & 1) == 0 ? corner.getX() : far.getX(), (i & 2) == 0 ? corner.getY() : far.getY(), (i & 4) == 0 ? corner.getZ() : far.getZ()))) return "far";
        for (int x = corner.getX() >> 4; x <= far.getX() >> 4; x++) for (int z = corner.getZ() >> 4; z <= far.getZ() >> 4; z++) if (!level.hasChunk(x, z)) return "far";
        BlockPos middle = corner.offset(h.size().getX() / 2, h.ground(), h.size().getZ() / 2);
        if (Ground.copied(level, middle)) return "story";
        if (Villages.inVillage(level, middle)) return "town";
        if (occupied(p, new AABB(Vec3.atLowerCornerOf(corner), Vec3.atLowerCornerOf(far.offset(1, 1, 1))))) return "people";
        // The lowest of each column: that is what it stands on.
        Map<Long, Integer> foot = new HashMap<>();
        for (Cell c : h.cells()) {
            BlockPos at = corner.offset(c.at());
            BlockState there = level.getBlockState(at);
            boolean clear = there.canBeReplaced() || there.getCollisionShape(level, at).isEmpty() && level.getBlockEntity(at) == null;
            if (PlayerBuilt.is(level, at) || TemporaryBlocks.isTemporary(level, at) || !clear && (c.at().getY() >= h.ground() || !Ground.comesUp(p, level, at, false))) return "blocks";
            foot.merge(BlockPos.asLong(at.getX(), 0, at.getZ()), at.getY(), Math::min);
        }
        int stood = 0;
        for (Map.Entry<Long, Integer> e : foot.entrySet()) {
            BlockPos under = new BlockPos(BlockPos.getX(e.getKey()), e.getValue() - 1, BlockPos.getZ(e.getKey()));
            if (!level.getBlockState(under).getCollisionShape(level, under).isEmpty()) stood++;
        }
        return stood >= foot.size() * STANDS ? null : "ground";
    }

    // ---- Down

    /** Every block of it, whole, with its lowest corner at {@code corner}. {@code p}: whose hands put it there, or null when it goes back by itself. */
    private static void put(ServerLevel level, ServerPlayer p, House h, BlockPos corner, boolean trade) {
        BlockPos moved = corner.subtract(h.corner());
        Map<BlockPos, BlockState> ground = new HashMap<>();
        for (Cell c : h.cells()) {
            BlockPos at = corner.offset(c.at());
            BlockState was = level.getBlockState(at);
            if (!was.canBeReplaced()) {
                if (trade && c.at().getY() < h.ground() && was.getFluidState().isEmpty() && level.getBlockEntity(at) == null) ground.put(h.corner().offset(c.at()), was);
                else if (!was.equals(c.state())) level.destroyBlock(at, true);
            }
            level.setBlock(at, c.state(), QUIET);
        }
        for (Cell c : h.cells()) {
            BlockPos at = corner.offset(c.at());
            PlayerBuilt.mark(level, at);
            if (c.tag() == null) continue;
            CompoundTag tag = c.tag().copy();
            tag.putInt("x", at.getX()); tag.putInt("y", at.getY()); tag.putInt("z", at.getZ());
            BlockEntity holds = BlockEntity.loadStatic(at, c.state(), tag, level.registryAccess());
            if (holds == null) continue;
            level.setBlockEntity(holds);
            holds.setChanged();
            level.sendBlockUpdated(at, c.state(), c.state(), Block.UPDATE_CLIENTS);
        }
        // The ground it stands in now has gone where it stood.
        Set<BlockPos> now = new HashSet<>();
        for (Cell c : h.cells()) now.add(corner.offset(c.at()));
        ground.forEach((at, state) -> { if (!now.contains(at) && level.hasChunkAt(at) && level.getBlockState(at).canBeReplaced()) level.setBlock(at, state, Block.UPDATE_ALL); });
        for (Cell c : h.cells()) runs(level, corner.offset(c.at()));
        for (CompoundTag body : h.bodies()) body(level, body.copy(), moved);
        beds(level, h, corner);
        if (p != null) joined(p);
        HouseStore store = HouseStore.get(level);
        store.houses.remove(h.id());
        store.setDirty();
    }
    private static void body(ServerLevel level, CompoundTag tag, BlockPos moved) {
        shift(tag, moved);
        Entity e = EntityType.loadEntityRecursive(tag, level, made -> made);
        if (e != null) level.tryAddFreshEntityWithPassengers(e);
    }
    /** Where a saved body stands, and what it hangs on, moved along with it, and whoever sits on it. */
    private static void shift(CompoundTag tag, BlockPos moved) {
        ListTag at = tag.getList("Pos", net.minecraft.nbt.Tag.TAG_DOUBLE), to = new ListTag();
        to.add(DoubleTag.valueOf(at.getDouble(0) + moved.getX())); to.add(DoubleTag.valueOf(at.getDouble(1) + moved.getY())); to.add(DoubleTag.valueOf(at.getDouble(2) + moved.getZ()));
        tag.put("Pos", to);
        if (tag.contains("TileX")) { tag.putInt("TileX", tag.getInt("TileX") + moved.getX()); tag.putInt("TileY", tag.getInt("TileY") + moved.getY()); tag.putInt("TileZ", tag.getInt("TileZ") + moved.getZ()); }
        for (net.minecraft.nbt.Tag rider : tag.getList("Passengers", net.minecraft.nbt.Tag.TAG_COMPOUND)) shift((CompoundTag) rider, moved);
    }
    /** Whoever wakes up in it still does; those who are away find out when they come back ({@link #joined}). */
    private static void beds(ServerLevel level, House h, BlockPos corner) {
        HouseStore store = HouseStore.get(level);
        for (Cell c : h.cells()) {
            if (!(c.state().getBlock() instanceof BedBlock || c.state().getBlock() instanceof RespawnAnchorBlock)) continue;
            long was = h.corner().offset(c.at()).asLong(), now = corner.offset(c.at()).asLong();
            if (was == now) continue;
            store.beds.remove(now);
            store.beds.put(was, now);
        }
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) joined(p);
    }
    /** Moves a respawn point whose bed was carried somewhere else. */
    static void joined(ServerPlayer p) {
        BlockPos bed = p.getRespawnPosition();
        ServerLevel level = bed == null ? null : p.server.getLevel(p.getRespawnDimension());
        if (level == null) return;
        Map<Long, Long> beds = HouseStore.get(level).beds;
        BlockPos now = bed;
        for (int i = 0; i < 64 && beds.containsKey(now.asLong()); i++) now = BlockPos.of(beds.get(now.asLong()));
        if (!now.equals(bed)) p.setRespawnPosition(level.dimension(), now, p.getRespawnAngle(), p.isRespawnForced(), false);
    }
    /** Back where it stood, whatever has been put there since. */
    private static void back(ServerLevel level, House h) { put(level, null, h, h.corner(), false); }

    /** What a crash or a stopped server left in nobody's hands goes back once its place is loaded. */
    static void tick(ServerLevel level) {
        if (level.getGameTime() % 40 != 0) return;
        HouseStore store = HouseStore.get(level);
        for (House h : List.copyOf(store.houses.values())) {
            if (HELD.contains(h.id())) continue;
            BlockPos far = h.corner().offset(h.size());
            if (level.hasChunksAt(h.corner(), far)) back(level, h);
        }
    }
    static void clear() { HELD.clear(); }

    // ---- For the admin console

    /** Whether any home is off its ground in any world: in somebody's hands, or on record and waiting for its place to load. */
    public static boolean anyUp(MinecraftServer server) { for (ServerLevel level : server.getAllLevels()) if (!HouseStore.get(level).houses.isEmpty()) return true; return false; }
    public static String status(MinecraftServer server) {
        StringBuilder out = new StringBuilder("The Whole House lifts a player's own home off the ground; it is written with the world while it is up, so a crash loses nothing.");
        int up = 0;
        for (Carry c : Casts.all(Carry.class)) { up++; out.append(' ').append(c.p.getName().getString()).append(" carries one of ").append(c.house.cells().size()).append(" blocks from ").append(c.house.corner().toShortString()).append('.'); }
        int waiting = 0;
        for (ServerLevel level : server.getAllLevels()) for (UUID id : HouseStore.get(level).houses.keySet()) if (!HELD.contains(id)) waiting++;
        if (waiting > 0) out.append(' ').append(waiting).append(" in nobody's hands, going back once their ground is loaded.");
        if (up + waiting == 0) out.append(" None is up now.");
        return out.toString();
    }
    /** Puts back what {@code p} carries, or with null every home there is, loading its ground if need be. How many. */
    public static int putBack(MinecraftServer server, ServerPlayer p) {
        int back = 0;
        for (Carry c : List.copyOf(Casts.all(Carry.class))) if (p == null || c.p == p) { Casts.stop(c.p, Carry.class); back++; }
        if (p == null) for (ServerLevel level : server.getAllLevels()) for (House h : List.copyOf(HouseStore.get(level).houses.values())) {
            BlockPos far = h.corner().offset(h.size());
            for (int x = h.corner().getX() >> 4; x <= far.getX() >> 4; x++) for (int z = h.corner().getZ() >> 4; z <= far.getZ() >> 4; z++) level.getChunk(x, z);
            HELD.remove(h.id());
            back(level, h);
            back++;
        }
        return back;
    }

    private static void sendAll(ServerLevel level, Vec3 at, HousePayload payload) { for (ServerPlayer near : level.getPlayers(o -> o.position().distanceToSqr(at) < SEEN * SEEN)) send(near, payload); }
    private static void send(ServerPlayer p, HousePayload payload) { if (p.connection != null) PacketDistributor.sendToPlayer(p, payload); }
}
