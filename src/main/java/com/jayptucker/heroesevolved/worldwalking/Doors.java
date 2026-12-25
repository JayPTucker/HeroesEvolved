package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.OldLandPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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

/**
 * Doors cut in the world with the broken blade on its hilt (Worldcut) or for a whole team (Crossroads): one seam here and one there,
 * each showing the other place in depth ({@code setpiece/OldLandView}, as a land of its own numbered {@code -1 - seam}),
 * open to anybody for as long as they last. Across dimensions a body goes by the game's own way, so everything that
 * refuses a trip (the way back to the old world among them) still does.
 */
public final class Doors {
    private static final TicketType<UUID> TICKET = TicketType.create(HeroesEvolved.MOD_ID + ":worldcut", Comparator.<UUID>naturalOrder());
    private static final int TICKET_CHUNKS = 4;
    /** A waymark nearer than this is a walk, not a journey. */
    private static final double TOO_NEAR = 16;
    private static final int[] MARKS = {0xC7D4FF, 0x9CE89A, 0xFFD98A};

    /** A place a door may be cut to: {@code key} says which, {@code cracks} what it costs the blade. */
    public record Choice(String key, Component name, ResourceKey<Level> level, BlockPos at, int colour, int cracks) {}

    private static final class Door {
        final ServerPlayer owner;
        final Seams.Seam near, far;
        final long until;
        long closed = -1;
        final Mouth[] mouths;
        /** The ground held loaded at each end. */
        final BlockPos[] held;
        Door(ServerPlayer owner, Seams.Seam near, Seams.Seam far, BlockPos here, BlockPos there, int life) {
            held = new BlockPos[]{here, there};
            this.owner = owner; this.near = near; this.far = far; until = Reserve.now(owner) + life;
            mouths = new Mouth[]{new Mouth(near, far), new Mouth(far, near)};
        }
    }
    /** One side: the seam, what it looks on, and who has been sent that. */
    private static final class Mouth {
        final Seams.Seam seam, other;
        @Nullable BreachSnapshot view;
        final Set<UUID> seen = new HashSet<>();
        Mouth(Seams.Seam seam, Seams.Seam other) { this.seam = seam; this.other = other; }
    }

    private static final List<Door> DOORS = new ArrayList<>();
    /** Where each body near a door was last, and until when one that came through is left alone. */
    private static final Map<UUID, Vec3> WAS = new HashMap<>();
    private static final Map<UUID, Long> THROUGH = new HashMap<>();

    private Doors() {}

    // ---- Where one may lead

    /** The three dimensions of the side of the crossing {@code here} is on. */
    static List<ResourceKey<Level>> family(ResourceKey<Level> here) {
        return NewWorld.is(here) ? List.of(NewWorld.WORLD, NewWorld.NETHER, NewWorld.END)
                : here.equals(Level.OVERWORLD) || here.equals(Level.NETHER) || here.equals(Level.END) ? List.of(Level.OVERWORLD, Level.NETHER, Level.END) : List.of();
    }

    public static List<Choice> choices(ServerPlayer p) {
        List<Choice> out = new ArrayList<>();
        WalkerData.Walker w = WalkerData.get(p.getServer()).of(p.getUUID());
        List<ResourceKey<Level>> family = family(p.level().dimension());
        int i = 0;
        for (WalkerData.Mark m : w.marks) {
            int colour = MARKS[i++ % MARKS.length];
            if (!family.contains(m.level()) || m.level().equals(p.level().dimension()) && m.at().distToCenterSqr(p.position()) < TOO_NEAR * TOO_NEAR) continue;
            out.add(new Choice("mark:" + m.id(), Component.translatable(Util.makeDescriptionId("biome", m.biome())), m.level(), m.at(), colour, cracks(p, m.level(), m.at())));
        }
        for (int d = 0; d < family.size(); d++) {
            ResourceKey<Level> level = family.get(d);
            BlockPos at = w.places.get(level);
            if (level.equals(p.level().dimension()) || at == null) continue;
            out.add(new Choice("world:" + d, Component.translatable("worldwalking.heroesevolved.place." + new String[]{"world", "nether", "end"}[d]), level, at, new int[]{0x8FD8FF, 0xFF7E45, 0xD9B8FF}[d], cracks(p, level, at)));
        }
        return out.size() > WorldwalkingGeometry.MARK_CHOICES ? out.subList(0, WorldwalkingGeometry.MARK_CHOICES) : out;
    }
    private static final int[] ROADS = {0xFFC98A, 0x8FD8FF, 0x9CE89A, 0xD9B8FF, 0xFFA3B5, 0xC7D4FF};
    /** Crossroads: their marks, then what of today's places lie farthest from each other and from here; with nowhere yet, their bed. */
    static List<Choice> roads(ServerPlayer p) {
        List<Choice> out = new ArrayList<>();
        for (Choice c : choices(p)) out.add(new Choice(c.key, c.name, c.level, c.at, c.colour, 0));
        WalkerData.Walker w = WalkerData.get(p.getServer()).of(p.getUUID());
        List<ResourceKey<Level>> family = family(p.level().dimension());
        long now = p.getServer().overworld().getGameTime();
        List<WalkerData.Stood> left = new ArrayList<>(w.stood);
        left.removeIf(s -> !family.contains(s.level()) || now - s.when() > WalkerData.DAY || !apart(p, out, s));
        while (out.size() < WorldwalkingGeometry.MARK_CHOICES && !left.isEmpty()) {
            WalkerData.Stood far = left.stream().max(java.util.Comparator.comparingDouble(s -> clear(p, out, s.level(), s.at()))).get();
            left.remove(far);
            out.add(new Choice("stood:" + far.at().toShortString(), Component.translatable(Util.makeDescriptionId("biome", far.biome())), far.level(), far.at(), ROADS[out.size() % ROADS.length], 0));
            left.removeIf(s -> !apart(p, out, s));
        }
        if (out.isEmpty()) {
            BlockPos bed = p.getRespawnPosition();
            ResourceKey<Level> level = bed == null ? p.level().dimension() : p.getRespawnDimension();
            if (bed == null) bed = p.serverLevel().getSharedSpawnPos();
            if (family.contains(level) && (!level.equals(p.level().dimension()) || bed.distToCenterSqr(p.position()) > TOO_NEAR * TOO_NEAR))
                out.add(new Choice("home", Component.translatable("worldwalking.heroesevolved.place.home"), level, bed, ROADS[0], 0));
        }
        return out;
    }
    private static boolean apart(ServerPlayer p, List<Choice> out, WalkerData.Stood s) { return clear(p, out, s.level(), s.at()) > 40; }
    /** How far {@code at} is from here and from everywhere already chosen; another dimension is as far as can be. */
    private static double clear(ServerPlayer p, List<Choice> out, ResourceKey<Level> level, BlockPos at) {
        double least = level.equals(p.level().dimension()) ? Math.sqrt(at.distToCenterSqr(p.position())) : 1e5;
        for (Choice c : out) if (c.level.equals(level)) least = Math.min(least, Math.sqrt(c.at.distSqr(at)));
        return least;
    }
    /** The farther, the more it asks of the blade. */
    private static int cracks(ServerPlayer p, ResourceKey<Level> level, BlockPos at) {
        if (!level.equals(p.level().dimension())) return 4;
        double far = Math.sqrt(at.distToCenterSqr(p.position()));
        return far < 500 ? 2 : far < 2500 ? 3 : 4;
    }

    /** Has the far side's ground ready before the door is cut. */
    static void ready(ServerPlayer p, Choice c) { ServerLevel far = p.getServer().getLevel(c.level); if (far != null) hold(far, c.at, p.getUUID(), true); }
    static void unready(ServerPlayer p, Choice c) { ServerLevel far = p.getServer().getLevel(c.level); if (far != null && DOORS.stream().noneMatch(d -> d.owner == p && d.far.level == far)) hold(far, c.at, p.getUUID(), false); }
    private static void hold(ServerLevel level, BlockPos at, UUID id, boolean on) {
        ChunkPos chunk = new ChunkPos(at);
        if (on) level.getChunkSource().addRegionTicket(TICKET, chunk, TICKET_CHUNKS, id, true); else level.getChunkSource().removeRegionTicket(TICKET, chunk, TICKET_CHUNKS, id, true);
    }

    // ---- Opening

    /** Cuts a door from {@code at} here to {@code c}, open to anybody for {@code life} ticks. */
    static boolean open(ServerPlayer p, Choice c, Vec3 at, Vec3 along, double length, double width, int life) {
        ServerLevel far = p.getServer().getLevel(c.level);
        if (far == null) return false;
        BlockPos stand = room(far, c.at);
        if (stand == null) {
            // The island is gone, or the lava has come up: nobody is sent there.
            WorldwalkingService.say(p, "worldwalking.heroesevolved.door.nowhere");
            unready(p, c);
            return false;
        }
        close(p);
        hold(far, c.at, p.getUUID(), true);
        hold(p.serverLevel(), BlockPos.containing(at), p.getUUID(), true);
        // The same height over the ground on both sides, so a floor meets a floor.
        BlockPos under = floor(p.serverLevel(), BlockPos.containing(at));
        double up = under == null ? length * .46 : Math.clamp(at.y - under.getY(), 1, length * .6);
        // The same place in its block on both sides, so what is seen through it lies where it will be stood on.
        Vec3 there = new Vec3(stand.getX() + at.x - Math.floor(at.x), stand.getY() + up, stand.getZ() + at.z - Math.floor(at.z));
        Door door = new Door(p, Seams.door(p, p.serverLevel(), at, along, length, width, life), Seams.door(p, far, there, along, length, width, life), BlockPos.containing(at), c.at, life);
        DOORS.add(door);
        far.playSound(null, there.x, there.y, there.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.2F, .5F);
        return true;
    }

    private static @Nullable BlockPos floor(ServerLevel level, BlockPos at) {
        for (int i = 0; i < 6; i++) if (!level.getBlockState(at.below(i + 1)).getCollisionShape(level, at.below(i + 1)).isEmpty()) return at.below(i);
        return null;
    }
    /** Standing room nearest to where the point was driven in or they last stood: by it, or as far off as is still the same place. Null if there is none any more. */
    static @Nullable BlockPos room(ServerLevel level, BlockPos at) {
        BlockPos by = room(level, at, 3, 4, 6);
        return by != null ? by : room(level, at, 10, 12, 16);
    }
    private static @Nullable BlockPos room(ServerLevel level, BlockPos at, int wide, int down, int up) {
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (int dx = -wide; dx <= wide; dx++) for (int dz = -wide; dz <= wide; dz++) for (int dy = -down; dy <= up; dy++) {
            BlockPos b = at.offset(dx, dy, dz);
            double far = b.distSqr(at);
            if (far >= least || !level.getBlockState(b).getCollisionShape(level, b).isEmpty() || !level.getBlockState(b.above()).getCollisionShape(level, b.above()).isEmpty()
                    || !level.getFluidState(b).isEmpty() || level.getBlockState(b.below()).getCollisionShape(level, b.below()).isEmpty()) continue;
            best = b; least = far;
        }
        return best;
    }

    public static boolean any(ServerPlayer p) { return DOORS.stream().anyMatch(d -> d.owner == p && d.closed < 0); }

    /** Shuts whatever door {@code p} has open. */
    static void close(ServerPlayer p) { for (Door d : DOORS) if (d.owner == p) shut(d); }
    private static void shut(Door d) {
        if (d.closed >= 0) return;
        d.closed = Reserve.now(d.owner);
        Seams.shut(d.near, true); Seams.shut(d.far, true);
        for (Mouth m : d.mouths) {
            Vec3 at = m.seam.at();
            m.seam.level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1, .7F);
        }
        hold(d.near.level, d.held[0], d.owner.getUUID(), false); hold(d.far.level, d.held[1], d.owner.getUUID(), false);
    }

    // ---- Each tick

    static void tick(MinecraftServer server) {
        if (DOORS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Door d : List.copyOf(DOORS)) {
            if (d.closed >= 0) {
                // What was behind it is forgotten once it has shut.
                if (now - d.closed < 12) continue;
                for (Mouth m : d.mouths) for (ServerPlayer viewer : server.getPlayerList().getPlayers()) if (m.seen.contains(viewer.getUUID())) send(viewer, OldLandPayload.ended(-1 - m.seam.id));
                DOORS.remove(d);
                continue;
            }
            if (now >= d.until || d.owner.hasDisconnected()) { shut(d); continue; }
            for (Mouth m : d.mouths) {
                look(m, now);
                // Not before the ground behind it is there: unloaded, it looks like room anywhere.
                if (now - d.near.born >= 6 && m.view != null) walkers(m, now);
            }
        }
        if (DOORS.isEmpty()) { WAS.clear(); THROUGH.values().removeIf(t -> t < now); }
    }

    /** Takes the view of the other side once it is loaded, and sends it to whoever can see this one. */
    private static void look(Mouth m, long now) {
        if (m.view == null) {
            if (!BreachSnapshot.ready(m.other.level, m.other.at())) return;
            m.view = BreachSnapshot.capture(m.other.level, m.other.at());
        }
        if (now % 5 != 0 && !m.seen.isEmpty()) return;
        BlockPos here = BlockPos.containing(m.seam.at()), there = BlockPos.containing(m.other.at());
        for (ServerPlayer viewer : m.seam.level.players()) {
            if (m.seen.contains(viewer.getUUID()) || viewer.distanceToSqr(m.seam.at()) > 112 * 112) continue;
            m.seen.add(viewer.getUUID());
            send(viewer, new OldLandPayload(-1 - m.seam.id, 0, here, there.subtract(here), m.view));
        }
    }

    private static void walkers(Mouth m, long now) {
        Vec3 at = m.seam.at();
        for (LivingEntity t : m.seam.level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(m.seam.length / 2 + 1.5))) {
            Vec3 to = t.position().add(0, Math.min(1, t.getBbHeight() * .5), 0), from = WAS.put(t.getUUID(), to);
            if (from == null || from.distanceToSqr(to) > 16) from = new Vec3(t.xo, t.yo + to.y - t.getY(), t.zo);
            if (now < THROUGH.getOrDefault(t.getUUID(), -1L) || from.distanceToSqr(to) < .0009 || !passes(t)) continue;
            // Where it will be a tick on counts too: nobody bumps into a wall behind a door.
            Vec3 hit = WorldwalkingGeometry.crossing(from, to.add(to.subtract(from)), at, m.seam.along, m.seam.length, m.seam.width * .9, false);
            if (hit != null) cross(t, m, to.subtract(from), now);
        }
    }

    private static boolean passes(LivingEntity t) {
        return t.isAlive() && !t.isSpectator() && !t.isPassenger() && !t.isSleeping() && !Exile.is(t) && t.getBbWidth() <= 1.7 && t.getBbHeight() <= 3.3
                && (t instanceof ServerPlayer p ? !Walk.walking(p) && (!p.isVehicle() || EntityCarryService.isCarrying(p)) : !t.isVehicle());
    }

    private static void cross(LivingEntity t, Mouth m, Vec3 speed, long now) {
        ServerLevel to = m.other.level;
        Vec3 way = speed.multiply(1, 0, 1);
        way = way.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, t.getYRot()) : way.normalize();
        Vec3 at = stand(t, to, m.other.at(), way);
        // Nowhere to put them down on that side: it lets them by.
        if (at == null) return;
        THROUGH.put(t.getUUID(), now + 25);
        Vec3 left = m.seam.at();
        if (!carry(t, to, at, Vec3.ZERO.add(way.scale(Math.min(.6, speed.horizontalDistance()))))) return;
        WAS.remove(t.getUUID());
        for (int i = 0; i < 2; i++) {
            Seams.Seam s = i == 0 ? m.seam : m.other;
            SetPiecePayload.sendSeeded(s.level, Piece.WW_PASS, s.at(), s.at().add(s.along), (float) s.length, null, 0, i);
            s.level.playSound(null, s.at().x, s.at().y, s.at().z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, .9F, i == 0 ? .7F : 1.3F);
        }
    }

    /** Room by the far side of a door, on the way they are going or else before it, with something to come down on under it that doesn't burn. */
    static @Nullable Vec3 stand(LivingEntity t, ServerLevel to, Vec3 door, Vec3 way) {
        for (double along : new double[]{.9, .5, 0, 1.3, -.6, -1.2, -1.8, -2.4}) for (double down : new double[]{1.5, 1.2, 1.7, .9, 2, .5, 2.4}) {
            Vec3 feet = door.add(way.scale(along)).add(0, -down, 0);
            AABB body = t.getBoundingBox().move(feet.subtract(t.position()));
            if (!to.noCollision(t, body)) continue;
            Footing.Floor floor = Footing.under(to, body);
            if (floor != null && !floor.burns()) return feet;
        }
        return null;
    }

    private static boolean carry(LivingEntity t, ServerLevel to, Vec3 at, Vec3 speed) {
        float yaw = t.getYRot(), pitch = t.getXRot();
        if (t instanceof ServerPlayer p) {
            if (!EntityCarryService.travelWithCargo(p, to, at, yaw, () -> p.serverLevel() == to ? p.teleportTo(to, at.x, at.y, at.z, Set.of(), yaw, pitch)
                    : p.changeDimension(new DimensionTransition(to, at, Vec3.ZERO, yaw, pitch, DimensionTransition.DO_NOTHING)) == p)) return false;
            p.resetFallDistance();
            StyleMotion.push(p, speed);
            return true;
        }
        LivingEntity arrived = t;
        if (t.level() == to) t.moveTo(at.x, at.y, at.z, yaw, pitch);
        else if (!t.canChangeDimensions(t.level(), to) || !(t.changeDimension(new DimensionTransition(to, at, speed, yaw, pitch, DimensionTransition.DO_NOTHING)) instanceof LivingEntity moved)) return false;
        else arrived = moved;
        arrived.resetFallDistance();
        if (arrived instanceof Mob mob) mob.getNavigation().stop();
        StyleMotion.push(arrived, speed);
        return true;
    }

    private static void send(ServerPlayer viewer, OldLandPayload payload) { if (viewer.connection != null) PacketDistributor.sendToPlayer(viewer, payload); }

    /** A client that changes world forgets every land it was sent. */
    static void unseen(UUID viewer) { Glimpse.unseen(viewer); for (Door d : DOORS) for (Mouth m : d.mouths) m.seen.remove(viewer); }

    static void forget(ServerPlayer p) { close(p); }
    static void clear() { DOORS.clear(); WAS.clear(); THROUGH.clear(); }
}
