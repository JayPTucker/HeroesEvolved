package com.jayptucker.heroesevolved.story.prologue;

import com.jayptucker.heroesevolved.ability.Airborne;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.BreachActorsPayload;
import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Finale;
import com.jayptucker.heroesevolved.story.prologue.LastDayFinale.Rescue;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.jayptucker.heroesevolved.vibe.VibeGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import net.minecraft.network.chat.Component;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The server's side of the Last Day's ending ({@link LastDayFinale} has the timing and the places, shared with the
 * drawing): Peter coming for Guynorman once the fight is over, the stone thrown off him on the drawing's tick, the breach
 * he opens into the stasis hall and who crosses it, and the cinematic once the last of them is through: everyone held
 * still for it, the shockwave through the breach throwing them against the walls, and the dark.
 */
public final class LastDayBreach {
    Rescue rescue = Rescue.NONE;
    Finale finale = Finale.NONE;
    /** Where each traveler was last tick, for the crossing test. */
    private final Map<UUID, Vec3> last = new HashMap<>();
    /** Where each member stands in the hall while the cinematic plays (held there until they're thrown). */
    private final Map<UUID, Vec3> holdAt = new HashMap<>();
    boolean freed, thrown;
    /** Whether Peter has spoken to them, and each of their talks with him (to know when they have all read on). */
    private boolean talked;
    private final List<Dialogue.Talk> heard = new ArrayList<>();
    /** Set when the rescue's clock was moved on: everyone's client must be sent the new one ({@code PrologueService}). */
    boolean moved;

    /** The street mouth for a slab at {@code pinned}: on the road beside it, its face along the avenue. */
    static Vec3 entry(Vec3 pinned) { return new Vec3(4.5, CityGrid.STREET_Y + 1, Math.floor(pinned.z) + 3.5); }

    /** The hall mouth: in the aisle of the stasis hall, its face down the hall. */
    static Vec3 exit(BlockPos origin) {
        return new Vec3(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 49.5);
    }

    /** Peter comes now: the rescue's timeline starts at light tick {@code t}. */
    void begin(int t, Vec3 pinned, BlockPos origin, List<net.minecraft.core.BlockPos> slab) {
        if (rescue.on()) return;
        Vec3 middle = pinned.add(0, 0.5, 1.2);
        if (!slab.isEmpty()) {
            double x = 0, y = 0, z = 0;
            for (BlockPos p : slab) { x += p.getX() + .5; y += p.getY() + .5; z += p.getZ() + .5; }
            middle = new Vec3(x / slab.size(), y / slab.size(), z / slab.size());
        }
        rescue = new Rescue(t, LastDayFinale.peterAfterFight(), middle, entry(pinned), exit(origin));
    }

    /** Whether the breach is open and can be crossed at light tick {@code t}. */
    boolean open(int t) { return rescue.on() && rescue.crossable(t) && !finale.on(); }

    /**
     * Every tick of the light once Peter has come: the stone off Guynorman on the drawing's tick, then the breach. A
     * member (and whoever they carry) who passes through the street mouth comes out of the hall's. {@code through} is
     * told of each who crossed.
     */
    void tick(ServerLevel city, int t, LastDayFamily family, List<ServerPlayer> members, Consumer<ServerPlayer> through) {
        if (!rescue.on()) return;
        int u = t - rescue.start();
        // Settled over the stone, he turns to them and tells them what happens next, face to face in the box.
        if (!talked && u >= Rescue.TALK && u < Rescue.TALK + 20) { talked = true; talk(city, members); }
        // Everyone has read on before the box would have shut by itself: he goes straight on to the stone rather than
        // hanging there in silence. He's hovering still until TALKED, so moving the clock on can't be seen.
        if (talked && u > Rescue.TALK && u < Rescue.TALKED && heard.stream().allMatch(Dialogue.Talk::over)) {
            rescue = rescue.startingAt(t - Rescue.TALKED);
            moved = true;
            u = Rescue.TALKED;
        }
        if (!freed && u >= Rescue.LIFT && family != null) {
            freed = true;
            family.free(city);
            city.playSound(null, BlockPos.containing(rescue.slab()), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.4F, 0.6F);
        }
        if (u == Rescue.OPEN_FROM) city.playSound(null, BlockPos.containing(LastDayFinale.mouth(rescue.entry())),
                com.jayptucker.heroesevolved.sounds.ModSounds.VIBE_BREACH.get(), SoundSource.HOSTILE, 1.4F, 0.8F);
        if (!open(t)) { for (ServerPlayer p : members) last.put(p.getUUID(), p.position()); return; }
        Vec3 center = LastDayFinale.mouth(rescue.entry()), normal = new Vec3(0, 0, 1);
        for (ServerPlayer p : members) {
            Vec3 before = last.put(p.getUUID(), p.position());
            if (before == null || p.isPassenger()) continue;
            Vec3 mid = p.position().add(0, 0.9, 0), was = before.add(0, 0.9, 0);
            if (VibeGeometry.crossing(was, mid, center, normal, LastDayFinale.BREACH_W, LastDayFinale.BREACH_H) == null) continue;
            arrive(city, p);
            through.accept(p);
        }
    }

    /**
     * Peter talks to them, each in their own box (he's only in the drawing, so each of them anchors their own talk, and his
     * face is the client's stand-in). The box turns their view to him (smoothly: he may be behind them). Each line goes on
     * by itself once it has been typed and left up long enough to read ({@link Rescue#FIRST}, {@link Rescue#SECOND}), so
     * nobody who looks away holds the day up; the stone comes off only after the box has shut.
     */
    private void talk(ServerLevel city, List<ServerPlayer> members) {
        Vec3 face = rescue.peter(rescue.start() + Rescue.TALK).add(0, 1.5, 0);
        Component name = Component.literal(com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.PETER.display)
                .withStyle(com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.PETER.color);
        for (ServerPlayer p : members) {
            if (p.isPassenger() || p.isSleeping() || p.level() != city || p.distanceToSqr(face) > 64 * 64) continue;
            Dialogue.Script s = new Dialogue.Script()
                    .timed(Rescue.LINES[0], null, Rescue.FIRST)
                    .timed(Rescue.LINES[1], null, Rescue.SECOND);
            heard.add(Dialogue.start(p, p, Rescue.PORTRAIT, name, PETER_VOICE, s, null));
        }
    }

    /** His typing blips, a little higher than Guynorman's. */
    private static final int PETER_VOICE = 95;

    /** Out of the hall's mouth, a step into the hall, facing down it; whoever they carry comes with them. */
    void arrive(ServerLevel city, ServerPlayer p) {
        Vec3 out = rescue.exit().add(0, 0, 1.8);
        p.teleportTo(city, out.x, out.y, out.z, 0, 0);
        p.absMoveTo(out.x, out.y, out.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        last.put(p.getUUID(), p.position());
        city.playSound(null, BlockPos.containing(out), com.jayptucker.heroesevolved.sounds.ModSounds.VIBE_BREACH.get(), SoundSource.PLAYERS, 0.8F, 1.4F);
    }

    // ------------------------------------------------------------------
    // The cinematic
    // ------------------------------------------------------------------

    /** The last of them is through: the cinematic starts at light tick {@code t}. */
    void finale(ServerLevel city, int t, List<ServerPlayer> members) {
        if (finale.on() || !rescue.on()) return;
        // A world where the way back took Peter remembers who did: they take him in the film (the butterfly effect); and
        // a world where Sylar took Claire remembers that.
        finale = new Finale(t, rescue.entry(), rescue.exit(), LastDayFinale.takers(city.getServer()), LastDayFinale.stolen(city.getServer()));
        holdAt.clear();
        Vec3 mouth = LastDayFinale.mouth(finale.exit());
        int i = 0;
        for (ServerPlayer p : members) {
            // Back from the breach, off the aisle and turned to it: they watch it from the first frame, and the blast has
            // the hall to cross before it reaches them (from right by the mouth it was on them before they saw it).
            Vec3 at = watching(finale.exit(), i++);
            holdAt.put(p.getUUID(), at);
            float[] look = facing(at.add(0, p.getEyeHeight(), 0), mouth);
            p.teleportTo(city, at.x, at.y, at.z, look[0], look[1]);
            p.setYHeadRot(look[0]);
            p.setYBodyRot(look[0]);
        }
    }

    /**
     * Where the {@code i}th member watches the film from: either side of the aisle, about seven blocks down the hall from
     * its mouth (the burst reaches {@link Finale#BURST} before the cut to their eyes, so they must stand well beyond it),
     * the rest a row further back.
     */
    public static Vec3 watching(Vec3 exit, int i) {
        double side = i % 2 == 0 ? -4.5 : 4.5, back = 5 + 1.5 * (i / 2 % 4);
        return new Vec3(exit.x + side, exit.y, exit.z + back);
    }

    /** The yaw and pitch that look from {@code eye} at {@code at}. */
    public static float[] facing(Vec3 eye, Vec3 at) {
        Vec3 d = at.subtract(eye);
        return new float[] {(float) (Math.atan2(-d.x, d.z) * 180 / Math.PI),
                (float) (-Math.atan2(d.y, d.horizontalDistance()) * 180 / Math.PI)};
    }

    /**
     * Every tick of the cinematic: everyone held where they stood in the hall (they're watching), until the shockwave
     * comes through the breach and throws them back against the walls, and then the dark. True once it's over.
     */
    boolean cinematic(ServerLevel city, int t, List<ServerPlayer> members) {
        if (!finale.on()) return true;
        int c = t - finale.start();
        Vec3 mouth = LastDayFinale.mouth(finale.exit());
        for (ServerPlayer p : members) {
            Vec3 at = holdAt.computeIfAbsent(p.getUUID(), id -> p.position());
            if (c < Finale.THROWN) {
                if (p.position().distanceToSqr(at) > 0.04) { p.teleportTo(city, at.x, at.y, at.z, p.getYRot(), p.getXRot()); p.absMoveTo(at.x, at.y, at.z); }
                p.setDeltaMovement(Vec3.ZERO);
                p.fallDistance = 0;
            }
        }
        if (c == Finale.DETONATE) for (ServerPlayer p : members) PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.15F, 30));
        if (c == Finale.SHOCK) {
            // It bursts through: a flash light enough to see the fire pour out behind it, and the hall shaking.
            for (ServerPlayer p : members) {
                ScreenTintPayload.send(p, 0x80FFF0DC, 8, ScreenTintPayload.Style.FLASH);
                PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.5F, 30));
            }
            city.playSound(null, BlockPos.containing(mouth), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4, 0.5F);
            city.playSound(null, BlockPos.containing(mouth), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5F, 0.6F);
        }
        if (c == Finale.THROWN && !thrown) {
            thrown = true;
            // The blast reaches them (each sees it come down the hall at them in their own eyes): blown back off their
            // feet, away from the breach, into the nearest wall behind them. Each client plays the blow against the wall
            // as it really lands.
            for (ServerPlayer p : members) {
                if (EntityCarryService.isCarrying(p)) EntityCarryService.release(p);
                ScreenTintPayload.send(p, 0xE0FFE2B8, 12, ScreenTintPayload.Style.FLASH);
                PacketDistributor.sendToPlayer(p, new CameraShakePayload(0.7F, 16));
                Vec3 back = intoTheWall(city, p, mouth);
                p.setDeltaMovement(back);
                p.hurtMarked = true;
                p.fallDistance = 0;
                Airborne.moved(p);
            }
            city.playSound(null, BlockPos.containing(mouth), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 0.7F);
        }
        if (c > Finale.THROWN && c < Finale.THROWN + 40) for (ServerPlayer p : members) p.fallDistance = 0;
        // Against the wall, they slide down it and lie on the floor, out cold (their eyes sink with them as they go
        // under), and stay there in the dark; the pods take it from here (PrologueService.pods).
        if (c >= KNOCKED_DOWN) for (ServerPlayer p : members) down(p);
        // Out: the world swims, darkens from the edges, and goes black (held into the pods).
        if (c == Finale.THROWN + 20) for (ServerPlayer p : members) ScreenTintPayload.send(p, 0xB0000000, Finale.BLACK - c + 10, ScreenTintPayload.Style.EDGE);
        if (c == Finale.BLACK) for (ServerPlayer p : members) ScreenTintPayload.send(p, 0xFF000000, 600, ScreenTintPayload.Style.HOLD);
        return c >= Finale.LENGTH;
    }

    /**
     * How hard {@code p} is thrown so the blast puts them into the wall behind them: along the shortest clear run in a fan
     * away from the breach (straight back counts for a little more), fast enough to get there while still in the air,
     * and hard however near it is.
     */
    static Vec3 intoTheWall(ServerLevel city, ServerPlayer p, Vec3 mouth) {
        Vec3 away = p.position().subtract(mouth).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
        Vec3 from = p.position().add(0, 1.0, 0), best = away;
        double nearest = WALL_SEARCH * 1.2;
        for (int i = -3; i <= 3; i++) {
            Vec3 way = away.yRot(i * 0.28F);
            var hit = city.clip(new net.minecraft.world.level.ClipContext(from, from.add(way.scale(WALL_SEARCH)),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) continue;
            double run = hit.getLocation().distanceTo(from) * (1 + 0.08 * Math.abs(i));
            if (run < nearest) { nearest = run; best = way; }
        }
        // In the air a throw travels about eleven times its speed; get there in four or five ticks.
        double speed = nearest > WALL_SEARCH ? 2.2 : net.minecraft.util.Mth.clamp(nearest * 0.24, 1.2, 2.4);
        return new Vec3(best.x * speed, 0.42, best.z * speed);
    }

    /** When everyone, thrown into the wall, is down on the floor: just after the client's own blow lands. */
    static final int KNOCKED_DOWN = Finale.THROWN + 14;

    /** Out cold on the floor: lying, still, and nothing they can do about it. */
    static void down(ServerPlayer p) {
        if (p.isPassenger()) p.stopRiding();
        p.setForcedPose(net.minecraft.world.entity.Pose.SLEEPING);
        p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        p.fallDistance = 0;
    }

    /** How far behind someone a wall is looked for. */
    private static final double WALL_SEARCH = 10;

    /** Whether {@code p} is being held still for the cinematic. */
    boolean holding(ServerPlayer p) { return finale.on() && !thrown && holdAt.containsKey(p.getUUID()); }

    // ------------------------------------------------------------------
    // Seeing through it
    // ------------------------------------------------------------------

    /** How long a sent view lasts on a client if nothing ends it (the breach shutting ends it). */
    private static final int VIEW_TICKS = 20 * 60 * 30;
    /** What each mouth shows: the terrain round the other one (the hall's, seen from the street; the street's, from the hall). */
    private BreachSnapshot hallSeen, streetSeen;
    /** Who has been sent the views, to end them for when it shuts. */
    private final Map<UUID, ServerPlayer> sent = new HashMap<>();
    private boolean viewsShut;

    /**
     * Every tick once Peter is tearing it open, as a viber's breach does ({@code VibeBreaches}): each of them is sent both
     * mouths' views (the street's shows the hall and the hall's the street, captured as it opens), and who stands near
     * each far side every few ticks, until it shuts in the film. The client opens and shuts the views on the scene's own
     * clock and draws the film's stand-ins through them ({@code LastDayCinematic}).
     */
    void views(ServerLevel city, int t, List<ServerPlayer> members) {
        if (!rescue.on() || viewsShut) return;
        int u = t - rescue.start();
        if (u < Rescue.OPEN_FROM) return;
        if (finale.on() && t - finale.start() >= Finale.SHUT) { close(); return; }
        Vec3 street = LastDayFinale.mouth(rescue.entry()), hall = LastDayFinale.mouth(rescue.exit()), normal = new Vec3(0, 0, 1);
        if (hallSeen == null) {
            if (!BreachSnapshot.ready(city, hall) || !BreachSnapshot.ready(city, street)) return;
            hallSeen = BreachSnapshot.capture(city, hall);
            streetSeen = BreachSnapshot.capture(city, street);
        }
        for (ServerPlayer p : members) {
            if (sent.containsKey(p.getUUID())) continue;
            sent.put(p.getUUID(), p);
            PacketDistributor.sendToPlayer(p, new BreachViewPayload(LastDayFinale.STREET_VIEW, street, 0, normal, hall, 0, normal,
                    VIEW_TICKS, BreachViewPayload.ROUTE_NONE, hallSeen));
            PacketDistributor.sendToPlayer(p, new BreachViewPayload(LastDayFinale.HALL_VIEW, hall, 0, normal, street, 0, normal,
                    VIEW_TICKS, BreachViewPayload.ROUTE_NONE, streetSeen));
        }
        if (u % BreachActorsPayload.UPDATE_TICKS == 0) {
            actors(city, LastDayFinale.STREET_VIEW, hall, members);
            actors(city, LastDayFinale.HALL_VIEW, street, members);
        }
    }

    /** Who stands near a mouth's far side, for everyone looking through it (both sides of it, as a viber's breach shares them). */
    public static void actors(ServerLevel city, int view, Vec3 far, List<ServerPlayer> members) {
        if (members.isEmpty()) return;
        double reach = BreachSnapshot.REACH;
        List<Entity> near = city.getEntities((Entity) null, new AABB(far, far).inflate(reach),
                e -> e.isAlive() && !e.isSpectator() && !e.isInvisible() && BreachActorsPayload.Actor.showable(e) && e.distanceToSqr(far) <= reach * reach);
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(far)));
        int ahead = 0, behind = 0;
        List<BreachActorsPayload.Actor> shown = new ArrayList<>();
        for (Entity e : near) {
            boolean front = e.getBoundingBox().getCenter().z >= far.z;
            if (front ? ahead >= BreachActorsPayload.LIMIT / 2 : behind >= BreachActorsPayload.LIMIT / 2) continue;
            var actor = BreachActorsPayload.Actor.capture(city, e);
            if (actor == null) continue;
            shown.add(actor);
            if (front) ahead++; else behind++;
        }
        BreachActorsPayload payload = new BreachActorsPayload(view, shown);
        for (ServerPlayer p : members) PacketDistributor.sendToPlayer(p, payload);
    }

    /** The breach has shut, or the day is over: its views end for everyone who was sent them. */
    void close() {
        if (viewsShut) return;
        viewsShut = true;
        for (ServerPlayer p : sent.values()) {
            if (p.hasDisconnected()) continue;
            PacketDistributor.sendToPlayer(p, BreachViewPayload.ended(LastDayFinale.STREET_VIEW));
            PacketDistributor.sendToPlayer(p, BreachViewPayload.ended(LastDayFinale.HALL_VIEW));
        }
        sent.clear();
    }

    /** Package-visible for tests: who has been sent the breach's views. */
    int viewers() { return sent.size(); }
}
