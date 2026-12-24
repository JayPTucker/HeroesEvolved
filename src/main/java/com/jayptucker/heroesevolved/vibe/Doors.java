package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.Gate;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.Mouth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What a door does in a fight and on the move. {@link VibeBreaches} keeps the ones that stand open; these are the quick ones:
 * under the viber's own feet as they leap ({@link Falls} has the one that saves them), ahead of them as they run ({@link #stride}), under the fist that just missed them
 * ({@link #fist}), and the one an open foe goes through ({@link #away}). Also what happens in a doorway: a foe caught in it as
 * it shuts, a friend's knock on the other side, and room for a wide one.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Doors {
    /** Ticks a dodged foe's further blows come out behind its own head; and one caught in a shut door is stuck. */
    static final int FIST = 30, STUCK = 60, KNOCK = 60;
    /** Stride: the first door's length, the longest at Level 20, what each costs, and the least ticks between two. */
    public static final double STRIDE = 6, LONGEST = 18;
    static final int STRIDE_COST = 2, STRIDE_GAP = 8;

    private record Turned(ServerPlayer owner, LivingEntity foe, long until) {}
    /** Half in one mouth and half in the other: {@code far} is where the other half of it is. */
    private record Stuck(ServerPlayer owner, LivingEntity body, Vec3 far, long until) {}
    private record Knock(ServerPlayer who, Gate gate, Mouth at, long when) {}
    private record Run(long at, int streak) {}
    private static final Map<UUID, Turned> TURNED = new HashMap<>();
    private static final List<Stuck> STUCKS = new ArrayList<>();
    private static final Map<UUID, Knock> KNOCKS = new HashMap<>();
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Doors() {}

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

    // ---- The Breach key

    /** How the key was pressed, for a door: a dodge that nobody was near is no dodge. */
    static Press how(ServerPlayer p) {
        Press how = Press.of(p);
        if (how != Press.DODGE || VibeMoves.attacker(p, 6) != null) return how;
        return p.isShiftKeyDown() ? Press.SNEAK : Press.airborne(p) ? Press.AIR : p.isSprinting() ? Press.SPRINT : Press.TAP;
    }

    /** Free: everything that marks, waits or shuts. What opens a quick door goes on to be paid for ({@link #press}). */
    static boolean followUp(AbilityUseContext c) {
        ServerPlayer p = c.player();
        if (VibeFrequencies.picked(p, false) != null) return false;
        if (Falls.save(p)) return true;
        Press how = how(p);
        if (!c.modifierHeld() && (how == Press.AIR || how == Press.SPRINT || how == Press.DODGE)) return false;
        return VibeBreaches.breachFollowUp(c);
    }

    static boolean press(ServerPlayer p, Press asked) {
        Press how = asked == Press.DODGE && VibeMoves.attacker(p, 6) == null ? how(p) : asked;
        boolean opened = switch (how) {
            case TAP, DODGE -> how == Press.DODGE ? fist(p) : VibeBreaches.mark(p);
            case SNEAK -> VibeBreaches.reaches(p) && VibeFrequencies.wheel(p, com.jayptucker.heroesevolved.network.FrequencyListPayload.BREACH);
            case AIR -> leap(p);
            case SPRINT -> VibeBreaches.run(p);
        };
        if (opened && how != Press.TAP && how != Press.SNEAK && Bands.BANDS.surging(p)) VibeMoves.after(p, 1, () -> VibeBreaches.giveBack(p));
        return opened;
    }

    /** Under their own feet as they fall, and out where they look at the pace they fell. */
    static boolean leap(ServerPlayer p) {
        Vec3 look = p.getLookAngle(), at = ahead(p, look, VibeBreaches.aimRange(p), 4);
        if (at == null) return VibeBreaches.fail(p, "no_exit");
        double pace = Math.clamp(VibeMoves.pace(p).length(), .6, 3);
        Vec3 from = p.position();
        VibeMoves.pose(p, ArmPose.VIBE_LEAP, 16);
        quick(p, from, new Vec3(0, -1, 0), at.add(0, p.getBbHeight() * .5, 0), look);
        VibeBreaches.slip(p, at, look.scale(pace), 4);
        StyleMotion.cushion(p, 100);
        return true;
    }

    /** A pair of tears that open for one body and shut behind it. */
    static void quick(ServerPlayer p, Vec3 in, Vec3 inWay, Vec3 out, Vec3 outWay) { quick(p, in, inWay, out, outWay, 1); }
    /** {@code wide}: how much bigger than a plain one the first is. */
    static void quick(ServerPlayer p, Vec3 in, Vec3 inWay, Vec3 out, Vec3 outWay, double wide) {
        ServerLevel level = p.serverLevel();
        VibeMoves.show(p, Piece.VIBE_QUICK, in, in.add(inWay), wide, null);
        VibeMoves.show(p, Piece.VIBE_QUICK, out, out.add(outWay), 1, null);
        level.playSound(null, in.x, in.y, in.z, ModSounds.VIBE_BREACH.get(), net.minecraft.sounds.SoundSource.PLAYERS, .55F, 1.75F);
        level.playSound(null, out.x, out.y, out.z, ModSounds.VIBE_SHUT.get(), net.minecraft.sounds.SoundSource.PLAYERS, .55F, 1.5F);
    }

    /** The furthest place along {@code way} they fit and can see, from {@code reach} down to {@code least} blocks; or null. */
    static Vec3 ahead(ServerPlayer p, Vec3 way, double reach, double least) {
        Vec3 eye = p.getEyePosition();
        var hit = p.level().clip(new ClipContext(eye, eye.add(way.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double open = hit.getLocation().distanceTo(eye);
        AABB body = VibeBreaches.dimensions(p).makeBoundingBox(Vec3.ZERO);
        if (hit.getType() == HitResult.Type.BLOCK && hit.getDirection() == net.minecraft.core.Direction.UP && open >= least) {
            Vec3 on = hit.getLocation().add(0, .01, 0);
            if (VibeBreaches.clear(p, p.serverLevel(), body.move(on))) return on;
        }
        for (double d = hit.getType() == HitResult.Type.BLOCK ? open - .4 : open; d >= least; d -= .5) {
            Vec3 middle = eye.add(way.scale(d));
            for (double down : new double[]{p.getBbHeight() * .5, p.getEyeHeight(), .1}) {
                Vec3 at = middle.subtract(0, down, 0);
                if (VibeBreaches.clear(p, p.serverLevel(), body.move(at))) return at;
            }
        }
        return null;
    }

    /** Their own fist: a tear in front of the blow, and the other behind the head it came from. */
    static boolean fist(ServerPlayer p) {
        LivingEntity foe = VibeMoves.attacker(p, 6);
        if (foe == null) return false;
        TURNED.put(p.getUUID(), new Turned(p, foe, now(p) + FIST));
        VibeMoves.pose(p, ArmPose.VIBE_FIST, 15);
        own(p, foe, blow(foe) * 1.5 + VibeMoves.tier(p));
        return true;
    }
    private static double blow(LivingEntity foe) { return foe.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : Math.clamp(foe.getAttributeValue(Attributes.ATTACK_DAMAGE), 2, 16); }

    private static void own(ServerPlayer p, LivingEntity foe, double damage) {
        Vec3 toward = p.position().subtract(foe.position()).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1e-4 ? StyleHits.level(p).reverse() : toward.normalize();
        Vec3 front = foe.getEyePosition().add(toward.scale(foe.getBbWidth() * .5 + .55)).subtract(0, .25, 0);
        Vec3 behind = foe.getEyePosition().subtract(toward.scale(foe.getBbWidth() * .5 + .5));
        VibeMoves.show(p, Piece.VIBE_FIST, front, behind, 1, foe);
        VibeMoves.sound(p, behind, ModSounds.VIBE_SHUT.get(), .9F, 1.2F);
        VibeMoves.sound(p, behind, net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG, 1, .8F);
        Beats.Blow blow = Beats.strike(p, foe, damage, Beats.sure(p), true);
        if (blow.landed() && !blow.through()) StyleHits.shove(foe, toward.scale(.7).add(0, .2, 0));
        CameraShakePayload.sendAround(p.serverLevel(), behind, 10, .22F, 5);
    }

    /** As long as that tear stands, whatever else it throws goes the same way. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void turned(LivingIncomingDamageEvent event) {
        if (TURNED.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || event.isCanceled()) return;
        Turned t = TURNED.get(p.getUUID());
        if (t == null || t.owner != p || now(p) > t.until || event.getSource().getDirectEntity() != t.foe || !t.foe.isAlive()) return;
        event.setCanceled(true);
        own(p, t.foe, event.getAmount() * 1.2);
    }

    // ---- An open foe goes through one

    /**
     * Where an open foe comes out: at the viber's marker, else where they look past it, else (looked straight at) out of the air
     * above where it stood. Null when none of them has room.
     */
    static Vec3 away(ServerPlayer p, LivingEntity t) {
        AABB body = t.getDimensions(t.getPose()).makeBoundingBox(Vec3.ZERO);
        Vec3 marker = VibeBreaches.markerAt(p);
        if (marker != null && t.level() == p.level()) for (double lift : new double[]{.02, .5, 1})
            if (VibeBreaches.clear(t, p.serverLevel(), body.move(marker.add(0, lift, 0)))) return marker.add(0, lift, 0);
        Vec3 eye = p.getEyePosition();
        boolean at = t.getBoundingBox().inflate(.45).clip(eye, eye.add(p.getLookAngle().scale(64))).isPresent() || t.getBoundingBox().inflate(.45).contains(eye);
        if (!at) {
            Vec3 there = WrongDoor.aimedExit(p, t);
            if (there != null) return there;
        }
        for (double up = 9; up >= 3; up -= 1) {
            Vec3 above = t.position().add(0, up, 0);
            if (VibeBreaches.clear(t, (ServerLevel) t.level(), body.move(above))
                    && t.level().clip(new ClipContext(Casts.centre(t), above.add(0, .5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, t)).getType() == HitResult.Type.MISS) return above;
        }
        return at ? null : WrongDoor.away(p, t);
    }

    static void send(ServerPlayer p, LivingEntity t, Vec3 out) {
        Vec3 from = Casts.centre(t);
        if (t.isPassenger()) t.stopRiding();
        VibeMoves.show(p, Piece.VIBE_DOOR_OUT, from, out.add(0, t.getBbHeight() * .5, 0), 1, t);
        WrongDoor.place(t, out);
        t.resetFallDistance();
        Casts.move(t, new Vec3(0, -.25, 0));
        VibeService.desync(t, VibeGeometry.DOOR_DAZE);
        VibeMoves.sound(p, from, ModSounds.VIBE_SHUT.get(), .8F, 1.2F);
        VibeMoves.sound(p, out, ModSounds.VIBE_BREACH.get(), .9F, 1.5F);
    }

    // ---- Stride

    /** A jump that caught the ring round their own running feet, by their client's word ({@code hit}), or one that missed it. */
    public static void stride(ServerPlayer p, boolean hit) {
        Run run = RUNS.get(p.getUUID());
        long now = now(p);
        if (!hit) { RUNS.remove(p.getUUID()); return; }
        if (!VibeMoves.wields(p) || !VibeService.ready(p) || !p.isSprinting() || EntityCarryService.isCarrying(p) || Bands.BANDS.spent(p)
                || Casts.running(p, VibeMoves.Busy.class) != null || run != null && now - run.at < STRIDE_GAP) return;
        int streak = run == null || now - run.at > 50 ? 0 : run.streak + 1;
        double reach = Math.min(STRIDE + 2.4 * streak, longest(VibeMoves.level(p)));
        Vec3 look = p.getLookAngle(), level = StyleHits.level(p), way = level;
        // From Level 6 any way they look: over a gap, up onto a roof, straight down.
        if (VibeMoves.level(p) >= 6 && Math.abs(p.getXRot()) > 24) way = look;
        Vec3 at = ahead(p, way, reach, 2.5);
        if (at == null || !PlayerEnergyService.tryConsume(p, STRIDE_COST)) { RUNS.remove(p.getUUID()); return; }
        RUNS.put(p.getUUID(), new Run(now, streak));
        double half = p.getBbHeight() * .5;
        quick(p, p.position().add(level.scale(.7)).add(0, half + .2, 0), way, at.subtract(way.scale(.6)).add(0, half + .2, 0), way);
        Vec3 pace = VibeMoves.pace(p);
        VibeBreaches.slip(p, at, way.scale(Math.clamp(pace.horizontalDistance(), .3, .9)).add(0, way == level ? .16 : .1, 0), 3);
        VibeMoves.pose(p, ArmPose.VIBE_STRIDE, 12);
        StyleMotion.cushion(p, 30);
        com.jayptucker.heroesevolved.progression.MasteryService.markPowerUse(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID);
    }
    /** How long a stride can grow to at a Level. */
    public static double longest(int level) { return STRIDE + (LONGEST - STRIDE) * Math.clamp((level - 1) / 19.0, 0, 1); }

    // ---- In a doorway

    /** A door has opened: the wind remembers it ({@link Listening}). */
    static void opened(ServerPlayer owner, Mouth mouth) { DoorMemory.note(owner, mouth); }

    /** Whether seven blocks of door fit here: open air from edge to edge, and tall enough for a rider. */
    static boolean roomy(ServerPlayer owner, Mouth mouth) {
        if (mouth.flat() || Math.abs(mouth.direction().y) > .5) return false;
        Vec3 across = VibeGeometry.side(mouth.direction()), c = mouth.center();
        double w = VibeGeometry.PORTAL_WIDTH * VibeGeometry.WIDE, h = VibeGeometry.PORTAL_HEIGHT * VibeGeometry.WIDE_TALL;
        for (int i = -3; i <= 3; i++) for (double y : new double[]{-.55, 0, .7}) {
            Vec3 at = c.add(across.scale(i / 3.0 * w * .85)).add(0, y * h * (Math.abs(i) == 3 ? .3 : 1), 0);
            BlockPos cell = BlockPos.containing(at);
            if (!mouth.level().hasChunkAt(cell) || !mouth.level().getBlockState(cell).getCollisionShape(mouth.level(), cell).isEmpty()) return false;
        }
        return true;
    }

    /** Mind the Gap: a foe halfway through as it shuts stays so, and either half of it can be hit. */
    static void shut(Gate gate) {
        if (gate.kind == VibeBreaches.Kind.GLIMPSE || gate.flat()) return;
        ServerPlayer p = gate.owner;
        for (Mouth from : gate.mouths()) {
            Mouth to = gate.next(from);
            for (LivingEntity t : from.level().getEntitiesOfClass(LivingEntity.class, new AABB(from.center(), from.center()).inflate(3), e -> StyleHits.hostile(p, e))) {
                Vec3 off = Casts.centre(t).subtract(from.center());
                if (Casts.boss(t) || SpaceTimeService.holder(t) != null || Math.abs(off.dot(from.direction())) > t.getBbWidth() * .5 + .3
                        || !VibeGeometry.inside(off, from.direction(), gate.width(), gate.height()) || stuck(t)) continue;
                Vec3 far = from.level() == to.level() ? to.center().add(from.rotate(off, to)) : Casts.centre(t);
                STUCKS.add(new Stuck(p, t, far, t.level().getGameTime() + STUCK));
                Captives.hold(p, t, Captives.How.HELD, STUCK);
                Tunes.find(p, "mind_the_gap");
                VibeMoves.show(p, Piece.VIBE_STUCK, Casts.centre(t), Casts.centre(t).add(from.direction()), 1, t);
                com.jayptucker.heroesevolved.network.SetPiecePayload.send(to.level(), Piece.VIBE_STUCK, far, far.add(to.direction()), 2, t);
                StyleHits.hurt(p, t, 4);
            }
        }
    }
    static boolean stuck(LivingEntity t) { return STUCKS.stream().anyMatch(s -> s.body == t); }

    /** A ring that passes the other half of somebody caught in a shut door. */
    static void stuckStruck(ServerPlayer p, Vec3 from, Vec3 to, double wide, double damage, Set<UUID> struck) {
        for (Stuck s : STUCKS) {
            if (s.owner != p && !Allies.allied(p, s.owner) || s.body.level() != p.level() || struck.contains(s.body.getUUID())) continue;
            AABB half = new AABB(s.far, s.far).inflate(s.body.getBbWidth() * .5 + wide * .4, s.body.getBbHeight() * .5, s.body.getBbWidth() * .5 + wide * .4);
            if (!half.contains(from) && half.clip(from, to).isEmpty()) continue;
            struck.add(s.body.getUUID());
            Beats.strike(p, s.body, damage, Beats.moment(p), false);
        }
    }

    /**
     * Handshake: a friend with Vibe raps on a door from one side and whoever opened it on the other, and it stands for as long
     * as they are both about. True if the press was a knock.
     */
    static boolean knock(ServerPlayer p) {
        for (Gate gate : List.copyOf(VibeBreaches.GATES.values())) {
            if (gate.opened < 0 || gate.kind == VibeBreaches.Kind.GLIMPSE || gate.shaken() || gate.owner != p && !Allies.allied(p, gate.owner)) continue;
            for (Mouth mouth : gate.mouths()) {
                Vec3 to = mouth.center().subtract(p.getEyePosition());
                if (mouth.level() != p.level() || to.lengthSqr() > 3.4 * 3.4 || to.normalize().dot(p.getLookAngle()) < .75) continue;
                Knock other = KNOCKS.values().stream().filter(k -> k.gate == gate && k.who != p && k.at != mouth && now(p) - k.when <= KNOCK).findFirst().orElse(null);
                if (gate.owner == p && other == null) return false;
                KNOCKS.put(p.getUUID(), new Knock(p, gate, mouth, now(p)));
                VibeMoves.pose(p, ArmPose.VIBE_KNOCK, 12);
                VibeMoves.sound(p, mouth.center(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, .8F);
                for (Mouth heard : gate.mouths()) heard.level().playSound(null, BlockPos.containing(heard.center()), net.minecraft.sounds.SoundEvents.WOOD_HIT, net.minecraft.sounds.SoundSource.PLAYERS, 1.2F, .7F);
                if (other == null) { VibeMoves.say(gate.owner, "vibe.heroesevolved.knock", p.getDisplayName()); return true; }
                gate.shaken = gate.owner == p ? other.who : p;
                for (ServerPlayer both : List.of(gate.owner, gate.shaken)) { Tunes.find(both, "handshake"); VibeMoves.say(both, "vibe.heroesevolved.shaken"); }
                for (Mouth m : gate.mouths()) com.jayptucker.heroesevolved.network.SetPiecePayload.send(m.level(), Piece.VIBE_LOCK, m.center(), m.center().add(m.direction()), 1.4F, null);
                return true;
            }
        }
        return false;
    }

    /** An empty hand put through a door: whatever it touches on the other side ({@link Tunes#reach}). */
    public static void reachThrough(ServerPlayer p) { Tunes.reach(p); }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        TURNED.values().removeIf(t -> t.owner.isRemoved() || now(t.owner) > t.until);
        STUCKS.removeIf(s -> !s.body.isAlive() || s.body.isRemoved() || s.body.level().getGameTime() >= s.until);
        KNOCKS.values().removeIf(k -> k.who.isRemoved() || now(k.who) - k.when > KNOCK);
        RUNS.values().removeIf(r -> server.overworld().getGameTime() - r.at > 200);
        Passage.tick(server);
    }
    static void forget(ServerPlayer p) { TURNED.remove(p.getUUID()); STUCKS.removeIf(s -> s.owner == p || s.body == p); KNOCKS.remove(p.getUUID()); RUNS.remove(p.getUUID()); }
    static void clear() { TURNED.clear(); STUCKS.clear(); KNOCKS.clear(); RUNS.clear(); }
}
