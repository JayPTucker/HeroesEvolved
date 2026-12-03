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
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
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
final class LastDayBreach {
    Rescue rescue = Rescue.NONE;
    Finale finale = Finale.NONE;
    /** Where each traveler was last tick, for the crossing test. */
    private final Map<UUID, Vec3> last = new HashMap<>();
    /** Where each member stands in the hall while the cinematic plays (held there until they're thrown). */
    private final Map<UUID, Vec3> holdAt = new HashMap<>();
    boolean freed, thrown;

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
        // Over the stone he turns to them and tells them what happens next, face to face in the box, everyone turned to him.
        if (u == Rescue.TALK) talk(city, members);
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
     * face is the client's stand-in): they're turned to him where he hangs over the stone, as Guynorman's talks turn them,
     * and the pages go on by themselves, because the stone comes off on its own tick whether or not they click.
     */
    private void talk(ServerLevel city, List<ServerPlayer> members) {
        Vec3 face = rescue.peter(rescue.start() + Rescue.TALK + 4).add(0, 1.5, 0);
        Component name = Component.literal(com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.PETER.display)
                .withStyle(com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role.PETER.color);
        for (ServerPlayer p : members) {
            if (p.isPassenger() || p.isSleeping() || p.level() != city || p.distanceToSqr(face) > 64 * 64) continue;
            float[] look = facing(p.getEyePosition(), face);
            p.teleportTo(city, p.getX(), p.getY(), p.getZ(), look[0], look[1]);
            p.setYHeadRot(look[0]);
            p.setDeltaMovement(Vec3.ZERO);
            Dialogue.Script s = new Dialogue.Script()
                    .timed(PETER_LINES[0], null, Rescue.FIRST)
                    .timed(PETER_LINES[1], null, Rescue.SECOND);
            Dialogue.start(p, p, Rescue.PORTRAIT, name, PETER_VOICE, s, null);
        }
    }

    /** What he tells them from over the stone. */
    static final String[] PETER_LINES = {
            "I'm going to get this debris off him!",
            "Once I do, jump through the portal I open, and bring him with you, if you want to live!"};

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

    /**
     * The last of them is through: the cinematic starts at light tick {@code t}, with the shop window it'll look into up
     * the avenue (found in the city now, before anything else breaks).
     */
    void finale(ServerLevel city, int t, List<ServerPlayer> members) {
        if (finale.on() || !rescue.on()) return;
        Vec3[] window = window(city);
        finale = new Finale(t, rescue.entry(), rescue.exit(), window[0], window[1]);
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
    static Vec3 watching(Vec3 exit, int i) {
        double side = i % 2 == 0 ? -4.5 : 4.5, back = 5 + 1.5 * (i / 2 % 4);
        return new Vec3(exit.x + side, exit.y, exit.z + back);
    }

    /** The yaw and pitch that look from {@code eye} at {@code at}. */
    static float[] facing(Vec3 eye, Vec3 at) {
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
     * A shop window up the avenue between the crash and the market, its glass at head height and room behind it for two
     * people: on the west side, or the east, nearest the middle of that stretch. Returns {the glass's centre, which way it
     * faces out}; a fallback on the west sidewalk if there's none.
     */
    static Vec3[] window(ServerLevel city) {
        Vec3[] best = null;
        double bestScore = Double.MAX_VALUE;
        int y = CityGrid.STREET_Y + 2;
        for (int z = 33; z <= 41; z++)
            for (int side : new int[] {-1, 1}) {
                // From the middle of the road out to the first thing in the way: a window, or the wall (no use).
                for (int x0 = 0; x0 < 12; x0++) {
                    int x = side < 0 ? 1 - x0 : 8 + x0;
                    BlockPos glass = new BlockPos(x, y, z);
                    BlockState state = city.getBlockState(glass);
                    if (state.isAir()) continue;
                    if (!(state.getBlock() instanceof IronBarsBlock) && !state.is(net.minecraft.tags.BlockTags.IMPERMEABLE)) break;
                    // Street air in front of it, and air for two people behind it.
                    BlockPos front = glass.relative(side < 0 ? Direction.EAST : Direction.WEST);
                    BlockPos back = glass.relative(side < 0 ? Direction.WEST : Direction.EAST);
                    if (!city.getBlockState(front).isAir() || !city.getBlockState(back).isAir() || !city.getBlockState(back.below()).isAir()
                            || !city.getBlockState(back.north()).isAir() && !city.getBlockState(back.south()).isAir()) break;
                    double score = Math.abs(z - 36);
                    if (score < bestScore) {
                        bestScore = score;
                        best = new Vec3[] {Vec3.atCenterOf(glass), new Vec3(side < 0 ? 1 : -1, 0, 0)};
                    }
                    break;
                }
            }
        return best != null ? best : new Vec3[] {new Vec3(-2.5, CityGrid.STREET_Y + 2.5, 35.5), new Vec3(1, 0, 0)};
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
                    VIEW_TICKS, hallSeen));
            PacketDistributor.sendToPlayer(p, new BreachViewPayload(LastDayFinale.HALL_VIEW, hall, 0, normal, street, 0, normal,
                    VIEW_TICKS, streetSeen));
        }
        if (u % BreachActorsPayload.UPDATE_TICKS == 0) {
            actors(city, LastDayFinale.STREET_VIEW, hall, members);
            actors(city, LastDayFinale.HALL_VIEW, street, members);
        }
    }

    /** Who stands near a mouth's far side, for everyone looking through it (both sides of it, as a viber's breach shares them). */
    private static void actors(ServerLevel city, int view, Vec3 far, List<ServerPlayer> members) {
        if (members.isEmpty()) return;
        double reach = BreachSnapshot.REACH;
        List<Entity> near = city.getEntities((Entity) null, new AABB(far, far).inflate(reach),
                e -> e.isAlive() && !e.isSpectator() && !e.isInvisible() && e.distanceToSqr(far) <= reach * reach);
        near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(far)));
        int ahead = 0, behind = 0;
        List<BreachActorsPayload.Actor> shown = new ArrayList<>();
        for (Entity e : near) {
            boolean front = e.getBoundingBox().getCenter().z >= far.z;
            if (front ? ahead >= BreachActorsPayload.LIMIT / 2 : behind >= BreachActorsPayload.LIMIT / 2) continue;
            shown.add(BreachActorsPayload.Actor.capture(city, e));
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
