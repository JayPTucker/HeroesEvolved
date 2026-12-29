package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.amplify.Amplification;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.network.WaterPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One body of water, and it is always somewhere: the one place that knows where. Round its owner's waist, lying where a move
 * left it, standing as a wall, wrapped round a friend, or on its way. Every move asks {@link #take} for it, starts from
 * {@link #from}, and says where it ended ({@link #lie}, {@link #home}). It is no entity and never a block: watchers are told each
 * time it changes ({@link WaterPayload}) and draw it from that.
 *
 * <p>How big it is comes from the world ({@link #size}): a dog in dry places, a cow, or a small whale in rain, a river or the sea.
 * It is written as a list, because Endless Tide gives a second one and a Breakwater half of one.
 */
public final class Waters {
    /** What it is doing. New ones go at the end: the client draws by the number. */
    public enum Shape { HOME, LYING, COMING, WAVE, WALL, ARMS, WHIRL, GUEST, GONE, HELD, FROZEN, CLIMB, POOL }

    public static final class Body {
        public final ServerPlayer owner; public final int which;
        public Shape shape = Shape.HOME;
        public ServerLevel level;
        /** Where it is, on the ground; its owner's or its guest's feet while it is round them. */
        public Vec3 at;
        public long since;
        long used, bottled;
        LivingEntity guest;
        /** The move that has hold of it now. */
        HydroMoves.Flow worker;
        /** Laid down on purpose: the next foe in it goes over. */
        boolean trap;
        /** It has been in a river long enough for something to have swum into it; the friend it is round has had their blow. */
        boolean fish, worn;
        /** Laid there by a strike or a step: left alone, it comes back by itself. */
        long idles = -1;
        /** The shots that sank in it, and the potion somebody threw in. */
        int shots;
        ItemStack potion = ItemStack.EMPTY;
        WaterPayload told;
        Body(ServerPlayer owner, int which) { this.owner = owner; this.which = which; level = owner.serverLevel(); at = owner.position(); }
        public boolean away() { return shape != Shape.HOME; }
        public LivingEntity guest() { return guest; }
    }

    private static final class Own {
        final ServerPlayer player; final List<Body> bodies = new ArrayList<>();
        long dried = -1000, ebbs = -1000, bottled = -1000, gone = -1000, sizedAt = -1000;
        int size = HydroGeometry.COW;
        Own(ServerPlayer player) { this.player = player; bodies.add(new Body(player, 0)); }
    }
    /** The way it went, still wet: friends run along it and foes slip. */
    record Wet(ServerPlayer owner, ServerLevel level, List<Vec3> road, long until, boolean slick) {}

    private static final Map<UUID, Own> OWNS = new HashMap<>();
    static final List<Wet> WETS = new ArrayList<>();

    private Waters() {}

    static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    private static Own own(ServerPlayer p) {
        Own own = OWNS.get(p.getUUID());
        if (own == null || own.player != p) {
            OWNS.put(p.getUUID(), own = new Own(p));
            // Everyone near sees it come round their waist, before it has ever been sent anywhere.
            Body first = own.bodies.getFirst();
            tell(first, p.position(), p.position(), 0, List.of());
        }
        return own;
    }

    /** All of theirs: one, or two with Endless Tide, or while a Breakwater stands. */
    public static List<Body> of(ServerPlayer p) {
        Own own = own(p);
        Body main = own.bodies.getFirst();
        boolean two = HydroMoves.has(p, "hydro_endless_tide") || HydroMoves.has(p, "hydro_breakwater") && main.shape == Shape.WALL;
        if (two && own.bodies.size() == 1) { Body b = new Body(p, 1); own.bodies.add(b); tell(b, p.position(), p.position(), 0, List.of()); }
        // A half that isn't wanted any more goes back in with the rest once it is home, or is let go where it is.
        else if (!two && own.bodies.size() == 2 && own.bodies.get(1).worker == null) { Body b = own.bodies.remove(1); set(b, Shape.GONE, b.at, b.at, 0, List.of()); }
        return own.bodies;
    }

    // ---- Where it is

    /** The one a move should use: whichever has waited longest. Null while there is none. */
    public static @Nullable Body pick(ServerPlayer p) {
        Body best = null;
        for (Body b : of(p)) if (b.shape != Shape.GONE && b.shape != Shape.FROZEN && (best == null || free(b) && !free(best) || free(b) == free(best) && b.used < best.used)) best = b;
        return best;
    }
    private static boolean free(Body b) { return b.worker == null && b.shape != Shape.WALL && b.shape != Shape.GUEST; }

    /** A move takes hold of it: whatever it was in the middle of stops there. */
    static @Nullable Body take(ServerPlayer p) {
        Body b = pick(p);
        if (b == null) return null;
        stopWork(b);
        b.used = now(p) * 4 + b.which; b.trap = false; b.idles = -1;
        return b;
    }
    static void stopWork(Body b) {
        HydroMoves.Flow was = b.worker;
        b.worker = null;
        if (was != null) was.stop();
    }

    public static boolean away(ServerPlayer p) { return of(p).stream().anyMatch(Body::away); }
    /** Whether any of it is round their waist: what softens a blow, and what the hands fight with. */
    public static boolean home(ServerPlayer p) { return of(p).stream().anyMatch(b -> b.shape == Shape.HOME); }
    public static @Nullable Body lying(ServerPlayer p) { return of(p).stream().filter(b -> b.away() && b.shape != Shape.GONE).findFirst().orElse(null); }

    /** Where a move that uses it starts. */
    public static Vec3 from(Body b) {
        return switch (b.shape) {
            case HOME, GONE -> HydroGeometry.waist(b.owner, 1);
            case GUEST -> b.guest != null ? Casts.centre(b.guest) : b.at.add(0, .5, 0);
            default -> b.at.add(0, .5, 0);
        };
    }

    /**
     * Where a move at {@code mark} starts. In High Tide the ground is all theirs, so it is just behind whoever it is for; a Child
     * of the Sea standing in water has all of that water; otherwise it is where the water is.
     */
    static Vec3 from(Body b, @Nullable Vec3 mark) {
        ServerPlayer p = b.owner;
        if (mark != null && Tides.TIDES.surging(p) && mark.distanceToSqr(p.position()) < HydroGeometry.TIDE_REACH * HydroGeometry.TIDE_REACH) {
            Vec3 past = mark.subtract(p.position()).multiply(1, 0, 1);
            Vec3 spot = HydroGeometry.ground(p.serverLevel(), mark.add((past.lengthSqr() < 1e-4 ? HydroGeometry.level(p.getLookAngle(), p.getYRot()) : past.normalize()).scale(2.2)), 2, 4);
            if (spot != null) return spot.add(0, .3, 0);
        }
        if (mark != null && HydroMoves.has(p, "hydro_1_2") && p.isInWater()) {
            Vec3 sea = sea(p, mark);
            if (sea != null && sea.distanceToSqr(mark) < from(b).distanceToSqr(mark)) return sea;
        }
        return from(b);
    }

    /** The nearest open water to {@code mark} within reach of a bather. */
    private static @Nullable Vec3 sea(ServerPlayer p, Vec3 mark) {
        Vec3 best = null;
        double least = 1e9;
        int y = p.getBlockY();
        for (int x = -16; x <= 16; x += 2) for (int z = -16; z <= 16; z += 2) for (int up = -1; up <= 1; up++) {
            BlockPos pos = new BlockPos(p.getBlockX() + x, y + up, p.getBlockZ() + z);
            if (x * x + z * z > 256 || !p.level().hasChunkAt(pos) || !p.level().getFluidState(pos).is(FluidTags.WATER)) continue;
            double d = Vec3.atCenterOf(pos).distanceToSqr(mark);
            if (d < least) { least = d; best = Vec3.atCenterOf(pos).add(0, .4, 0); }
        }
        return best;
    }

    // ---- Where it goes

    /** What it does now, told to everybody. */
    static void set(Body b, Shape shape, Vec3 at, Vec3 to, int life, List<Vec3> road) {
        b.shape = shape; b.at = at; b.since = now(b.owner); b.level = b.owner.serverLevel();
        if (shape != Shape.GUEST) b.guest = null;
        tell(b, at, to, life, road);
        Tides.TIDES.sync(b.owner, false);
    }

    /** It stops here and lies down, or is gathered up again if that is at their feet. */
    static void lie(Body b, Vec3 at) {
        Vec3 floor = HydroGeometry.ground(b.owner.serverLevel(), at.add(0, .3, 0), 2, 24);
        Vec3 spot = floor != null ? floor : at;
        if (spot.distanceToSqr(b.owner.position()) < 1.7 * 1.7) { home(b); return; }
        set(b, Shape.LYING, spot, spot, 0, List.of());
    }
    /** A friend's running off with it (Superspeed's Bow Wave), and then it's put down again where they left it. */
    public static void borrow(Body b) { stopWork(b); set(b, Shape.HELD, b.at, b.at, 0, List.of()); }
    public static void giveBack(Body b, Vec3 at) { if (b.shape == Shape.HELD && b.worker == null) { if (b.owner.level() == b.level) lie(b, at); else home(b); } }
    static void home(Body b) {
        b.shots = 0; b.trap = false;
        set(b, Shape.HOME, b.owner.position(), b.owner.position(), 0, List.of());
    }
    /** Round a friend until it is called. */
    static void guest(Body b, LivingEntity friend) {
        b.shape = Shape.GUEST; b.guest = friend; b.worn = false; b.at = friend.position(); b.since = now(b.owner);
        tell(b, b.at, b.at, 0, List.of());
        Tides.TIDES.sync(b.owner, false);
    }
    /** It is gone: boiled, spent, or run out in a High Tide. It comes back round the waist by itself. */
    static void lose(ServerPlayer p, int ticks) {
        Own own = own(p);
        own.gone = Math.max(own.gone, now(p) + ticks);
        for (Body b : List.copyOf(own.bodies)) { stopWork(b); set(b, Shape.GONE, b.at, b.at, 0, List.of()); }
    }
    /** After a High Tide it only drips back: a dog until then. */
    static void ebb(ServerPlayer p, int ticks) { Own own = own(p); own.dried = own.ebbs = now(p) + ticks; own.bottled = -1000; }
    static boolean gone(ServerPlayer p) { return now(p) < own(p).gone; }
    /** Back before its time: a friend has emptied a bucket over them. */
    static void restore(ServerPlayer p) {
        Own own = own(p);
        own.gone = own.dried = own.ebbs = -1000;
        for (Body b : own.bodies) if (b.shape == Shape.GONE) home(b);
    }

    /**
     * Ice stops it where it is. A friend's holds it there for as long as they like ({@code ticks}) as a wall or a ramp; a foe's for
     * three seconds. Called, or left, it breaks and is water again.
     */
    public static boolean freeze(Body b, int ticks) {
        if (!b.away() || b.shape == Shape.GONE || b.shape == Shape.GUEST || b.shape == Shape.FROZEN) return false;
        Vec3 at = b.at;
        boolean tall = b.shape == Shape.WALL || b.shape == Shape.WAVE;
        Vec3 way = b.told == null ? HydroGeometry.level(b.owner.getLookAngle(), b.owner.getYRot()) : b.told.to().subtract(b.told.at()).multiply(1, 0, 1);
        stopWork(b);
        set(b, Shape.FROZEN, at, at.add(way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : way.normalize().scale(tall ? 2 : 1)), ticks, List.of());
        b.level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_HURT_FREEZE, net.minecraft.sounds.SoundSource.PLAYERS, 1, .8F);
        return true;
    }
    /** Ice made here by {@code by}: water lying there stops where it is, for a friend as long as it takes and for a foe three seconds. */
    public static void iced(ServerLevel level, BlockPos pos, ServerPlayer by) {
        Body b = OWNS.isEmpty() || by == null ? null : near(level, Vec3.atCenterOf(pos), 1.8);
        if (b != null) freeze(b, b.owner == by || com.jayptucker.heroesevolved.team.Allies.allied(by, b.owner) ? HydroGeometry.HOLD_THAT : HydroGeometry.FROZEN);
    }
    /** The water {@code by} is looking at within {@code reach}, theirs to stop or to break: their own or a friend's. */
    private static @Nullable Body looked(ServerPlayer by, double reach, boolean frozen) {
        Vec3 eye = by.getEyePosition(), aim = by.getLookAngle();
        for (Own own : OWNS.values()) for (Body b : own.bodies) {
            if (!b.away() || b.level != by.level() || b.shape == Shape.GONE || b.shape == Shape.GUEST || b.shape == Shape.FROZEN != frozen || b.owner != by && !com.jayptucker.heroesevolved.team.Allies.allied(by, b.owner)) continue;
            Vec3 to = b.at.add(0, b.shape == Shape.WAVE || frozen ? 1 : .2, 0).subtract(eye);
            double along = Math.clamp(to.dot(aim), 0, reach);
            if (to.length() <= reach + 1 && to.subtract(aim.scale(along)).length() < 2) return b;
        }
        return null;
    }
    /** A cryokinetic's breath on a wave of theirs or a friend's: it stops as it breaks, and stands there. */
    public static boolean hold(ServerPlayer by, double reach) { Body b = looked(by, reach, false); return b != null && (b.shape == Shape.WAVE || b.shape == Shape.WALL || b.shape == Shape.CLIMB) && freeze(b, HydroGeometry.HOLD_THAT); }
    /** Whether they are looking at one they can crack. */
    public static boolean held(ServerPlayer by, double reach) { return looked(by, reach, true) != null; }
    /** Cracked, a frozen one goes on breaking, the way whoever cracked it is looking. */
    public static boolean crack(ServerPlayer by, double reach) {
        Body b = looked(by, reach, true);
        if (b == null) return false;
        HydroMoves.show(b.owner, com.jayptucker.heroesevolved.styles.Piece.HYDRO_SHATTER, b.at, b.at.add(0, 1, 0), HydroMoves.wide(b.owner), null);
        Swells.roll(b.owner, b, b.at, HydroGeometry.level(by.getLookAngle(), by.getYRot()), Swells.REACH, 1.3, Swells.BLOW * 1.3);
        return true;
    }
    /** Whoever's water lies within {@code reach} of a place. */
    public static @Nullable Body near(ServerLevel level, Vec3 at, double reach) {
        for (Own own : OWNS.values()) for (Body b : own.bodies)
            if (b.away() && b.shape != Shape.GONE && b.shape != Shape.GUEST && b.level == level && b.at.distanceToSqr(at) < reach * reach) return b;
        return null;
    }

    /** The water that is round this body, whoever's it is. */
    static @Nullable Body guarding(LivingEntity t) {
        for (Own own : OWNS.values()) for (Body b : own.bodies) if (b.shape == Shape.GUEST && b.guest == t) return b;
        return null;
    }

    // ---- How big it is

    /** A dog, a cow or a small whale ({@link HydroGeometry}). */
    public static int size(ServerPlayer p) {
        Own own = own(p);
        long now = now(p);
        if (now - own.sizedAt >= 20 || now < own.sizedAt) { own.sizedAt = now; own.size = world(p); }
        int size = own.size;
        if (Fishing.together(p)) size = HydroGeometry.WHALE;
        if (Amplification.surged(p) || Tides.TIDES.surging(p) || HydroNodes.raining(p)) size = HydroGeometry.WHALE;
        if (size == HydroGeometry.DOG && now < own.bottled && !Elements.dried(p)) size = HydroGeometry.COW;
        if (now < own.dried) size -= now < own.ebbs ? 2 : 1;
        return Math.clamp(size, HydroGeometry.DOG, HydroGeometry.WHALE);
    }

    private static int world(ServerPlayer p) {
        if (Elements.dried(p)) return HydroGeometry.DOG;
        if (p.isInWaterRainOrBubble() || beside(p)) return HydroGeometry.WHALE;
        ServerLevel level = p.serverLevel();
        // There is water in the air wherever it can rain, out of the ground.
        if (level.getBiome(p.blockPosition()).value().hasPrecipitation() && level.dimensionType().natural() && p.getY() > level.getSeaLevel() - 24) return HydroGeometry.COW;
        return within(p, 24) ? HydroGeometry.COW : HydroGeometry.DOG;
    }
    /** A river, a lake or the sea at their side: enough of it that a move takes nothing worth missing. */
    private static boolean beside(ServerPlayer p) {
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(p.blockPosition().offset(-3, -2, -3), p.blockPosition().offset(3, 0, 3)))
            if (p.level().getFluidState(pos).is(FluidTags.WATER) && ++found >= 9) return true;
        return false;
    }
    private static boolean within(ServerPlayer p, int reach) {
        ServerLevel level = p.serverLevel();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -reach; x <= reach; x += 3) for (int z = -reach; z <= reach; z += 3) {
            if (x * x + z * z > reach * reach) continue;
            pos.set(p.getBlockX() + x, p.getBlockY(), p.getBlockZ() + z);
            if (!level.hasChunkAt(pos)) continue;
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - 1;
            if (Math.abs(top - p.getBlockY()) <= reach && level.getFluidState(pos.setY(top)).is(FluidTags.WATER)) return true;
            for (int y = -4; y <= 3; y++) if (level.getFluidState(pos.setY(p.getBlockY() + y)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** Fire has dried it by one size for a while. */
    public static void dry(ServerPlayer p) {
        Own own = own(p);
        if (now(p) < own.dried - HydroGeometry.DRIED + 20) return;
        own.dried = now(p) + HydroGeometry.DRIED;
        Tides.TIDES.sync(p, true);
        HydroGeometry.show(p.serverLevel(), Piece.HYDRO_STEAM, p.position().add(0, .9, 0), p.position().add(0, 2.4, 0), 1, p);
        HydroMoves.sound(p, p.position(), SoundEvents.FIRE_EXTINGUISH, .8F, 1.1F);
    }

    /**
     * A bottle or a bucket of water from the pack, poured in when a move wants more than there is: a cow again at once. A bottle
     * goes first. Never in the Nether, where it boils.
     */
    static boolean pour(ServerPlayer p) {
        Own own = own(p);
        if (size(p) != HydroGeometry.DOG || Elements.dried(p)) return false;
        var pack = p.getInventory();
        int bucket = -1, bottle = -1;
        for (int i = 0; i < pack.getContainerSize(); i++) {
            ItemStack stack = pack.getItem(i);
            if (bucket < 0 && stack.is(Items.WATER_BUCKET)) bucket = i;
            else if (bottle < 0 && bottle(stack)) bottle = i;
        }
        int slot = bottle >= 0 ? bottle : bucket;
        if (slot < 0) return false;
        boolean sip = slot == bottle;
        if (!p.getAbilities().instabuild) pack.setItem(slot, new ItemStack(sip ? Items.GLASS_BOTTLE : Items.BUCKET));
        own.dried = -1000;
        own.bottled = now(p) + (sip ? HydroGeometry.BOTTLED : HydroGeometry.POURED);
        poured(p, sip);
        return true;
    }
    static void poured(ServerPlayer p, boolean sip) {
        HydroMoves.sound(p, p.position(), sip ? SoundEvents.BOTTLE_EMPTY : SoundEvents.BUCKET_EMPTY, .8F, 1.1F);
        HydroGeometry.show(p.serverLevel(), Piece.HYDRO_POUR, HydroGeometry.hand(p, 1, true), HydroGeometry.waist(p, 1), sip ? 1 : 2, p);
        Tides.TIDES.sync(p, true);
    }
    /** A plain water bottle, not a brewed potion. */
    static boolean bottle(ItemStack stack) {
        var contents = stack.is(Items.POTION) ? stack.get(DataComponents.POTION_CONTENTS) : null;
        return contents != null && contents.is(Potions.WATER);
    }

    // ---- Ticking

    static void wet(ServerPlayer p, List<Vec3> road) {
        if (road.size() < 2) return;
        boolean slick = HydroMoves.has(p, "hydro_1_0");
        WETS.add(new Wet(p, p.serverLevel(), List.copyOf(road), p.serverLevel().getGameTime() + (slick ? HydroGeometry.WET : 40), slick));
        if (WETS.size() > 64) WETS.removeFirst();
        if (slick) HydroGeometry.show(p.serverLevel(), Piece.HYDRO_SLICK, road.getFirst(), road.getLast(), 1, null);
    }
    static boolean onWet(LivingEntity body, Wet wet) {
        for (int i = 1; i < wet.road.size(); i++) if (HydroGeometry.nearest(wet.road.get(i - 1), wet.road.get(i), body.position()).distanceToSqr(body.position()) < 1.44) return true;
        return false;
    }

    public static void tick(MinecraftServer server) {
        for (Own own : List.copyOf(OWNS.values())) {
            ServerPlayer p = own.player;
            if (p.isRemoved() && !p.isAlive() || !HydroMoves.mine(p)) { drop(own); OWNS.remove(p.getUUID(), own); continue; }
            long now = now(p);
            for (Body b : List.copyOf(of(p))) {
                switch (b.shape) {
                    case GONE -> { if (now >= own.gone) { home(b); HydroMoves.sound(p, p.position(), SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 1, 1); } }
                    case HOME -> { }
                    case GUEST -> {
                        if (b.guest == null || !b.guest.isAlive() || b.guest.level() != p.level()) lie(b, b.at);
                        else b.at = b.guest.position();
                    }
                    case FROZEN -> { if (b.told != null && now - b.since > b.told.life()) lie(b, b.at); }
                    default -> settled(p, own, b, now);
                }
            }
        }
        if (server.getTickCount() % 5 == 0) for (Wet w : List.copyOf(WETS)) if (w.slick) Undertows.slick(w);
        WETS.removeIf(w -> w.level.getGameTime() > w.until || w.owner.isRemoved());
    }

    /** What happens to it while it is away from them. */
    private static void settled(ServerPlayer p, Own own, Body b, long now) {
        if (b.level != p.serverLevel()) { home(b); return; }
        // The Nether boils it if it is left out.
        if (Elements.dried(p) && b.shape == Shape.LYING && now - b.since > HydroGeometry.BOILS) {
            HydroGeometry.show(b.level, Piece.HYDRO_STEAM, b.at, b.at.add(0, 3, 0), 2, null);
            HydroMoves.sound(p, b.at, SoundEvents.FIRE_EXTINGUISH, 1.2F, .7F);
            HydroMoves.say(p, "hydro.heroesevolved.boiled");
            lose(p, HydroGeometry.BOILED);
            return;
        }
        if (b.shape != Shape.LYING) return;
        // Left behind, it gets up and comes after them.
        if (b.at.distanceToSqr(p.position()) > HydroGeometry.LEASH * HydroGeometry.LEASH && b.worker == null) { Homeward.follow(p, b); return; }
        if (b.idles >= 0 && now >= b.idles && b.worker == null) { b.idles = -1; Homeward.follow(p, b); return; }
        if ((now - b.since) % 5 != 0) return;
        if (!b.level.hasChunkAt(BlockPos.containing(b.at))) return;
        if (b.level.getFluidState(BlockPos.containing(b.at)).is(FluidTags.LAVA)) dry(p);
        Undertows.pool(p, b, now);
    }

    /** Everyone who can see them hears where it is. */
    private static void tell(Body b, Vec3 at, Vec3 to, int life, List<Vec3> road) {
        b.told = new WaterPayload(b.owner.getId(), b.which, b.shape.ordinal(), at, to, life, size(b.owner), b.guest == null ? -1 : b.guest.getId(), road);
        send(b, b.told);
    }
    private static void send(Body b, WaterPayload told) {
        if (b.owner.connection == null) return;
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(b.owner, told); }
        catch (RuntimeException ignored) { /* A test's player is tracked by nobody; the water still lives here. */ }
    }
    /** Someone has just come into view of them. */
    public static void tellAgain(ServerPlayer p, ServerPlayer viewer) {
        Own own = OWNS.get(p.getUUID());
        if (own == null) return;
        for (Body b : own.bodies) if (b.told != null) {
            // Half way through a run is over before they could follow it: they are shown where it ends.
            WaterPayload t = b.told;
            if (!t.road().isEmpty()) t = new WaterPayload(t.owner(), t.which(), Shape.LYING.ordinal(), t.road().getLast(), t.road().getLast(), 0, t.size(), -1, List.of());
            PacketDistributor.sendToPlayer(viewer, t);
        }
    }

    private static void drop(Own own) {
        for (Body b : own.bodies) { stopWork(b); b.shape = Shape.GONE; send(b, new WaterPayload(own.player.getId(), b.which, -1, b.at, b.at, 0, 0, -1, List.of())); }
    }
    public static void forget(ServerPlayer p) {
        Own own = OWNS.remove(p.getUUID());
        if (own != null) drop(own);
        WETS.removeIf(w -> w.owner == p);
    }
    public static void clear() { OWNS.clear(); WETS.clear(); }

    /** For the console and tests: how many of theirs are away. */
    public static int out() { return (int) OWNS.values().stream().flatMap(o -> o.bodies.stream()).filter(Body::away).count(); }
    static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.HYDROKINESIS_ID); }
    static boolean burning(ServerLevel level, BlockPos pos) { return level.getBlockState(pos).is(BlockTags.FIRE); }
}
