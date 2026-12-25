package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What leaves a viber's palm and how it travels: the ring of a tapped Vibe Blast, the steady blast of a held one, the waves both
 * are made of, and Prism Lock's floor. Everything that lands asks {@link Beats}. Also who is awake with this power at all, and
 * what being knocked out of step does to a speedster ({@link #desync}).
 */
public final class VibeService {
    private record Shot(ServerPlayer owner, ServerLevel level, Vec3 position, Vec3 aim, double range, int tier, long due, Beats.Moment moment) {}
    /** {@code bounces}: how many more surfaces it may come off (Off the Wall), and {@code left} how far it may still go. */
    private record Wave(ServerPlayer owner, ServerLevel level, Vec3 hand, Vec3 end, float scale, float damage, boolean heavy,
                        Set<UUID> struck, long start, double travel, Beats.Moment moment, int bounces, double left) {}
    /** Prism Lock's patch of floor: {@code rung} of its three rings have landed. */
    private static final class Lock {
        final ServerPlayer owner; final ServerLevel level; final Vec3 center; final double radius; final int tier; final long first;
        int rung;
        Lock(ServerPlayer owner, Vec3 center, double radius, int tier, long first) { this.owner = owner; this.level = owner.serverLevel(); this.center = center; this.radius = radius; this.tier = tier; this.first = first; }
    }
    private record Desync(ServerLevel level, long until) {}

    /** A held Vibe Blast: a steady blast from the palm for as long as the key is down and the stamina lasts. */
    private static final class Stream {
        final ServerPlayer owner;
        final ServerLevel level;
        final long started;
        final int tier;
        final Beats.Moment first;
        /** When the next pulse leaves the palm: the gather's end (at once after Slingshot), then every pulse. */
        long nextPulse;
        /** The ticks pulses still in the air left the palm on, oldest first: each lands when its ring arrives. */
        final java.util.ArrayDeque<Long> flying = new java.util.ArrayDeque<>();
        /** Whoever it is on, how many of its rings have landed on them running, and when one last counted. */
        LivingEntity on;
        int landed;
        long counted = -1000;
        Vec3 from, to;

        Stream(ServerPlayer owner, long started, int tier, Beats.Moment first) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.started = started;
            this.tier = tier;
            this.first = first;
            nextPulse = started + STREAM_GATHER;
        }
    }

    /** The balance table's entry for the stream's per-second drain. */
    static final String STREAM = "vibe_blast";
    /** Ticks before the blast's first pulse leaves the palm (none after Slingshot), and between its pulses while held. */
    public static final int STREAM_GATHER = VibeGeometry.STREAM_GATHER, STREAM_PULSE = VibeGeometry.STREAM_PULSE;
    /** The ring of a held blast that finds the beat: from there on it keeps time by itself. */
    public static final int FINDS = 3;
    private static final Map<UUID, Stream> STREAMS = new HashMap<>();
    private static final Map<UUID, Shot> SHOTS = new HashMap<>();
    private static final List<Wave> WAVES = new ArrayList<>();
    private static final Map<UUID, Lock> LOCKS = new HashMap<>();
    private static final Map<UUID, Desync> DESYNCED = new HashMap<>();
    /** Slingshot: the tick until which a viber's next blow is in time whatever its ring says. */
    private static final Map<UUID, Long> PRIMED = new HashMap<>();
    static final int SLINGSHOT_TICKS = 60;

    private VibeService() {}

    public static boolean nativePower(ServerPlayer player) {
        return PlayerAbilityService.getData(player).assignedPower()
                .filter(entry -> entry.getKey().equals(ModAbilities.VIBE_ID) && entry.getValue().isUnlocked()).isPresent();
    }

    static boolean active(ServerPlayer player) {
        return !player.isRemoved() && PowerRules.canAct(player) && (nativePower(player) || MimicryService.isBorrowingVibe(player));
    }

    public static boolean ready(ServerPlayer player) {
        return active(player) && !player.isPassenger() && !player.isVehicle() && !EntityCarryService.isCarrying(player);
    }

    static boolean hostile(ServerPlayer owner, LivingEntity target) { return StyleOps.isFoe(owner, target); }

    /** A tapped Vibe Blast: the note is found on the palm for a moment, then one ring leaves it. */
    public static boolean ring(ServerPlayer player, int tier, Beats.Moment m) {
        if (!ready(player) || SHOTS.containsKey(player.getUUID())) return false;
        Vec3 direction = player.getLookAngle();
        Vec3 hand = VibeGeometry.hand(player, direction, 1, false);
        Vec3 eye = player.getEyePosition();
        double range = Rings.range(player);
        Vec3 end = VibeGeometry.clip(player, eye, eye.add(direction.scale(range)));
        if (hand.distanceToSqr(end) < .2 || end.subtract(eye).dot(direction) < .8) return VibeBreaches.fail(player, "blocked");
        // Fresh out of a door the note is already found: it leaves at once, thrown like a blow in a fight.
        int windup = m.sure() ? VibeGeometry.GATHER_SLUNG : VibeGeometry.GATHER_PALM;
        ArmPosePayload.show(player, m.sure() ? ArmPose.VIBE_PALM : ArmPose.VIBE_BLAST, windup + 14);
        SetPiecePayload.send(player.serverLevel(), Piece.VIBE_GATHER, hand, end, windup, player);
        StyleOps.sound(player.serverLevel(), hand, SoundEvents.AMETHYST_BLOCK_CHIME, .6F, .75F);
        SHOTS.put(player.getUUID(), new Shot(player, player.serverLevel(), player.position(), direction, range, tier,
                player.serverLevel().getGameTime() + windup, m));
        return true;
    }

    /** What each hit of a held blast deals at a tier, before the beat's share. */
    public static float streamDamage(int tier) { return 1.2F + .35F * Math.clamp(tier, 1, 5); }

    /**
     * Vibe Blast, held: a steady blast pours from the palm and shoves whatever it reaches. It stops at the first foe or wall. A
     * pulse leaves the palm every {@link #STREAM_PULSE} ticks and flies at {@code VibeGeometry.PULSE_SPEED}; it hits whatever
     * the blast stops on when it arrives, as the ring the client draws does. By its {@link #FINDS}rd ring on one body it has found
     * the beat, and from then on one ring counts every time the beat comes round. It drains stamina every tick
     * ({@code StaminaDrain}) until the key comes up or the bar runs dry. Through the Seam carries it through one of your breaches
     * and on out of the other mouth.
     */
    public static boolean stream(ServerPlayer player, int tier) {
        if (!ready(player) || STREAMS.containsKey(player.getUUID())) return false;
        long now = player.serverLevel().getGameTime();
        boolean slung = takePrime(player);
        STREAMS.put(player.getUUID(), new Stream(player, slung ? now - STREAM_GATHER : now, tier, slung ? Beats.sure(player) : null));
        com.jayptucker.heroesevolved.energy.StaminaDrain.start(player, STREAM,
                com.jayptucker.heroesevolved.ability.PowerBalance.drain(STREAM, 9), false, () -> endStream(player));
        VibeMoves.flag(player, VibeMoves.STREAMING, true);
        ArmPosePayload.show(player, ArmPose.VIBE_STREAM, 6);
        StyleOps.sound(player.serverLevel(), player.getEyePosition(), ModSounds.VIBE_PULSE.get(), .9F, .66F);
        if (slung) flare(player, player.getLookAngle());
        return true;
    }

    /** A blast slung out of a breach leaves the palm ringing. */
    private static void flare(ServerPlayer player, Vec3 aim) {
        Vec3 hand = VibeGeometry.hand(player, aim, 1, false);
        SetPiecePayload.send(player.serverLevel(), Piece.VIBE_FLARE, hand, hand.add(aim), 1, player);
    }

    /** Lets go of a held blast. True if one was running. Left Humming: the wave it was goes on standing there. */
    public static boolean endStream(ServerPlayer player) {
        Stream stream = STREAMS.remove(player.getUUID());
        if (stream == null) return false;
        com.jayptucker.heroesevolved.energy.StaminaDrain.stop(player, STREAM);
        VibeMoves.flag(player, VibeMoves.STREAMING, false);
        ArmPosePayload.clearIf(player, ArmPose.VIBE_STREAM);
        StyleOps.sound(stream.level, player.getEyePosition(), ModSounds.VIBE_SHUT.get(), .45F, 1.7F);
        if (stream.from != null && stream.level.getGameTime() - stream.started >= 12 && VibeMoves.has(player, "left_humming"))
            Plates.hum(player, stream.from, stream.to, stream.tier);
        return true;
    }

    public static boolean streaming(ServerPlayer player) { return STREAMS.containsKey(player.getUUID()); }

    /** One leg of the blast: where it starts, where it stops, and the foe it stopped on (if any). */
    private record Leg(Vec3 from, Vec3 to, LivingEntity foe) {}

    private static Leg leg(ServerPlayer player, Vec3 from, Vec3 direction, double range) {
        Vec3 to = VibeGeometry.clip(player, from, from.add(direction.scale(range)));
        LivingEntity first = null;
        double nearest = Double.MAX_VALUE;
        for (LivingEntity target : player.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1),
                entity -> hostile(player, entity))) {
            var hit = target.getBoundingBox().inflate(.3).clip(from, to);
            if (hit.isEmpty()) continue;
            double distance = hit.get().distanceToSqr(from);
            if (distance < nearest) {
                nearest = distance;
                first = target;
            }
        }
        if (first != null) to = from.add(direction.scale(Math.sqrt(nearest) + .15));
        return new Leg(from, to, first);
    }

    private static void tickStream(Stream stream) {
        ServerPlayer player = stream.owner;
        if (!ready(player) || player.serverLevel() != stream.level) {
            endStream(player);
            return;
        }
        long age = stream.level.getGameTime() - stream.started;
        Vec3 aim = player.getLookAngle(), hand = VibeGeometry.hand(player, aim, 1, false);
        Leg first = leg(player, hand, aim, ProjectileRanges.VIBE_PALM);
        Leg second = null;
        // Through the Seam: the blast goes into one of your breaches and on out of the other.
        if (SkillTreeService.has(player, "vibe_0_0")) {
            VibeBreaches.Seam seam = VibeBreaches.seam(player, hand, first.to());
            if (seam != null) {
                first = new Leg(hand, seam.through(), null);
                double left = ProjectileRanges.VIBE_PALM - hand.distanceTo(seam.through());
                if (left > 1.5) second = leg(player, seam.out().add(seam.direction().scale(.35)), seam.direction(), left);
            }
        }
        stream.from = hand; stream.to = first.to();
        double firstLength = hand.distanceTo(first.to());
        if (age % 2 == 0) {
            // The seed is the stream's age: the client draws each pulse's ring where the server has it.
            int seed = (int) Math.min(age, 1 << 20);
            float width = (float) (1 + .3 * Bands.BANDS.share(player));
            SetPiecePayload.sendSeeded(stream.level, Piece.VIBE_STREAM, first.to(), first.to().add(aim), width, player, 0, seed);
            if (second != null) SetPiecePayload.sendSeeded(stream.level, Piece.VIBE_STREAM, second.from(), second.to(), width, null, 0,
                    seed - VibeGeometry.pulseTicks(firstLength));
        }
        if (age % 4 == 0) ArmPosePayload.show(player, ArmPose.VIBE_STREAM, 6);
        long now = stream.level.getGameTime();
        if (now >= stream.nextPulse) {
            stream.nextPulse = now + STREAM_PULSE;
            stream.flying.add(now);
            StyleOps.sound(stream.level, hand, ModSounds.VIBE_PULSE.get(), .4F, 1.3F);
        }
        // The oldest pulse lands once it has flown the blast's whole length as it stands now. One that had already
        // flown well past where the blast now ends (the aim swung onto something nearer) went by: it lands on nothing,
        // as its ring is no longer drawn, so swinging onto a near foe never lands a burst of old pulses at once.
        double reach = firstLength + (second == null ? 0 : second.from().distanceTo(second.to()));
        int flight = VibeGeometry.pulseTicks(reach);
        while (!stream.flying.isEmpty() && now - stream.flying.peekFirst() > flight + 2) stream.flying.removeFirst();
        if (stream.flying.isEmpty() || now - stream.flying.peekFirst() < flight) return;
        stream.flying.removeFirst();
        for (Leg leg : second == null ? List.of(first) : List.of(first, second)) {
            LivingEntity target = leg.foe();
            if (target != null) pulse(stream, leg, target, now);
        }
    }

    /** One of a held blast's rings lands. */
    private static void pulse(Stream stream, Leg leg, LivingEntity target, long now) {
        ServerPlayer player = stream.owner;
        if (stream.on != target) { stream.on = target; stream.landed = 0; }
        stream.landed++;
        // Its third ring finds the beat. Every one after that is in time, and one counts each time the beat comes round.
        boolean found = stream.landed >= FINDS || stream.first != null && stream.landed == 1;
        boolean counts = found && now - stream.counted >= Math.min(20, Beats.period(target)) - 1;
        // Each hit of a held blast lands, though they come faster than a mob's usual moment of invulnerability.
        target.invulnerableTime = 0;
        Beats.Blow blow;
        if (counts) {
            stream.counted = now;
            blow = Beats.strike(player, target, streamDamage(stream.tier), Beats.sure(player), true);
        } else {
            Beats.feel(player, target);
            com.jayptucker.heroesevolved.combat.StyleHits.hurt(player, target, streamDamage(stream.tier) * (found ? 1.25F : 1));
            blow = new Beats.Blow(true, found, false, false);
        }
        if (blow.through()) return;
        Vec3 direction = leg.to().subtract(leg.from()).normalize();
        double resistance = target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        StyleOps.push(target, direction.multiply(1, 0, 1).scale(.55).add(0, .12, 0).scale(1 - resistance));
        Vec3 center = target.getBoundingBox().getCenter();
        SetPiecePayload.send(stream.level, Piece.VIBE_HIT, center, center.add(direction), found ? .9F : .6F, target);
    }

    /** Slingshot: crossing your own breach makes your next blow land in time. */
    static void prime(ServerPlayer player) {
        if (SkillTreeService.has(player, "vibe_1_0"))
            PRIMED.put(player.getUUID(), player.serverLevel().getGameTime() + SLINGSHOT_TICKS);
    }

    static boolean primed(ServerPlayer player) {
        Long until = PRIMED.get(player.getUUID());
        return until != null && until > player.serverLevel().getGameTime();
    }
    /** The one blow Slingshot is good for: true if this is it. */
    static boolean takePrime(ServerPlayer player) {
        boolean primed = primed(player);
        PRIMED.remove(player.getUUID());
        return primed;
    }

    private static void release(Shot shot) {
        ServerPlayer player = shot.owner();
        Vec3 direction = shot.aim();
        Vec3 eye = player.getEyePosition();
        Vec3 hand = VibeGeometry.hand(player, direction, 1, false);
        Vec3 end = VibeGeometry.clip(player, eye, eye.add(direction.scale(shot.range())));
        if (end.subtract(eye).dot(direction) < .6) return;
        end = VibeGeometry.clip(player, hand, end);
        if (end.subtract(hand).dot(direction) < .2) return;
        float scale = (float) (.85 * (1 + .3 * Bands.BANDS.share(player)));
        Set<UUID> struck = new HashSet<>();
        float damage = Rings.damage(shot.tier());
        if (shot.moment().sure()) flare(player, direction);
        Vec3 through = SkillTreeService.has(player, "vibe_0_0") ? seam(player, hand, end, shot.range(), scale, damage, struck, shot.moment()) : null;
        int bounces = through == null && VibeMoves.has(player, "off_the_wall") ? 2 : 0;
        wave(player, hand, through != null ? through : end, scale, damage, false, struck, 0, shot.moment(), bounces, shot.range() - hand.distanceTo(end));
        if (through == null) Tunes.glass(player, end, direction, shot.moment());
        Plates.strikeAt(player, hand, end, direction);
    }

    /** Kickback's blast and Return Fire's: a heavy wave from {@code hand} to {@code end}, striking each foe on it once and throwing it. */
    static void heavyWave(ServerPlayer player, Vec3 hand, Vec3 end, float scale, float damage, int delay, Beats.Moment m) {
        wave(player, hand, end, scale, damage, true, new HashSet<>(), delay, m, 0, 0);
    }

    private static void wave(ServerPlayer player, Vec3 hand, Vec3 end, float scale, float damage, boolean heavy, Set<UUID> struck, int delay,
                             Beats.Moment m, int bounces, double left) {
        ServerLevel level = player.serverLevel();
        SetPiecePayload.send(level, Piece.VIBE_WAVE, hand, end, scale, player, delay);
        StyleOps.sound(level, hand, ModSounds.VIBE_PULSE.get(), heavy ? 1.15F : .8F, heavy ? .82F : 1.18F);
        WAVES.add(new Wave(player, level, hand, end, scale, damage, heavy, struck,
                level.getGameTime() + delay, VibeGeometry.waveTravel(hand.distanceTo(end)), m, bounces, left));
    }

    /**
     * Through the Seam: a wave that crosses one of the owner's open breach mouths carries on out of the other one,
     * with the range it had left, as soon as the front reaches the mouth. Both waves share one strike list.
     * Returns where the first wave should stop (the mouth it enters), or null if it crosses no mouth.
     */
    private static Vec3 seam(ServerPlayer player, Vec3 hand, Vec3 end, double range, float scale, float damage, Set<UUID> struck, Beats.Moment m) {
        VibeBreaches.Seam seam = VibeBreaches.seam(player, hand, end);
        if (seam == null) return null;
        double used = hand.distanceTo(seam.through());
        double left = range - used;
        if (left < 2) return null;
        Vec3 start = seam.out().add(seam.direction().scale(.35));
        Vec3 far = VibeGeometry.clip(player, start, start.add(seam.direction().scale(left)));
        if (far.subtract(start).dot(seam.direction()) < 1) return null;
        int delay = (int) Math.ceil(VibeGeometry.waveTravel(used));
        SetPiecePayload.send(player.serverLevel(), Piece.VIBE_HIT, seam.through(), seam.through().add(seam.direction()), .9F, null, delay);
        SetPiecePayload.send(player.serverLevel(), Piece.VIBE_HIT, start, start.add(seam.direction()), .9F, null, delay);
        wave(player, start, far, scale, damage, false, struck, delay, m, 0, 0);
        return seam.through();
    }

    private static boolean advance(Wave wave) {
        ServerPlayer player = wave.owner();
        ServerLevel level = wave.level();
        if (player.serverLevel() != level || !active(player)) return true;
        long age = level.getGameTime() - wave.start();
        if (age <= 0) return false;
        float scale = wave.scale();
        Vec3 hand = wave.hand(), end = wave.end(), line = end.subtract(hand);
        double previous = (age - 1) / wave.travel(), current = Math.min(1.06, age / wave.travel());
        Vec3 from = hand.add(line.scale(previous)), to = hand.add(line.scale(current));
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(scale + 1.5),
                entity -> hostile(player, entity)).stream()
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(hand))).limit(24).toList()) {
            Vec3 center = target.getBoundingBox().getCenter();
            double along = center.subtract(hand).dot(line) / Math.max(.01, line.lengthSqr());
            double radius = scale * (.45 + .55 * Mth.clamp(along, 0, 1)) + .17;
            if (wave.struck().contains(target.getUUID()) || along < previous || along > current
                    || target.getBoundingBox().inflate(radius).clip(hand, end).isEmpty()
                    || VibeGeometry.clip(player, hand, center).distanceToSqr(center) > .01) continue;
            wave.struck().add(target.getUUID());
            Beats.Blow blow = Beats.strike(player, target, wave.damage(), wave.moment(), true);
            if (!blow.landed()) continue;
            SetPiecePayload.send(level, Piece.VIBE_HIT, center, center.add(line.normalize()), blow.inTime() ? 1.05F : .7F, target);
            if (blow.through()) continue;
            // In time, it throws.
            Vec3 push = line.normalize().multiply(1, 0, 1).scale((wave.heavy() ? 1.2 : blow.inTime() ? 1.25 : .7) * VibeMoves.thrown(player));
            double resistance = target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            StyleOps.push(target, push.add(0, wave.heavy() || blow.inTime() ? .33 : .2, 0).scale(1 - resistance));
        }
        Doors.stuckStruck(player, from, to, scale, wave.damage(), wave.struck());
        if (age < Math.ceil(wave.travel() * 1.06)) return false;
        if (wave.bounces() > 0) bounce(wave);
        return true;
    }

    /** Off the Wall: it comes off whatever stopped it, still in time. */
    private static void bounce(Wave wave) {
        Vec3 way = wave.end().subtract(wave.hand()).normalize();
        var hit = wave.level().clip(new net.minecraft.world.level.ClipContext(wave.end().subtract(way.scale(.6)), wave.end().add(way.scale(.6)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, wave.owner()));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        Vec3 face = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 off = way.subtract(face.scale(2 * way.dot(face))).normalize(), from = hit.getLocation().add(face.scale(.15));
        double left = Math.max(12, wave.left());
        Vec3 to = VibeGeometry.clip(wave.owner(), from, from.add(off.scale(left)));
        SetPiecePayload.send(wave.level(), Piece.VIBE_HIT, from, from.add(face), 1, null);
        wave(wave.owner(), from, to, wave.scale(), wave.damage(), wave.heavy(), new HashSet<>(), 0, wave.moment().certain(), wave.bounces() - 1, left - from.distanceTo(to));
    }

    // ---- Prism Lock

    /** Three rings close on a patch of floor, one a second, and shake whoever is on it; the third opens whoever is left. */
    public static boolean lock(ServerPlayer player, int tier) {
        if (!ready(player) || LOCKS.containsKey(player.getUUID())) return false;
        Vec3 center = VibeBreaches.aimedGround(player, 23);
        if (center == null) center = StyleOps.ground(player.serverLevel(), player.position());
        ArmPosePayload.show(player, ArmPose.VIBE_LOCK, 25);
        StyleOps.sound(player.serverLevel(), center, SoundEvents.RESPAWN_ANCHOR_CHARGE, .82F, 1.35F);
        Lock lock = new Lock(player, center, VibeGeometry.PRISM_RADIUS, tier, player.serverLevel().getGameTime() + VibeGeometry.LOCK_WARNING_TICKS);
        SetPiecePayload.send(player.serverLevel(), Piece.VIBE_LOCK_WARN, center, center, (float) lock.radius, null);
        LOCKS.put(player.getUUID(), lock);
        return true;
    }
    static boolean locking(ServerPlayer player) { return LOCKS.containsKey(player.getUUID()); }

    private static void ringLock(Lock lock) {
        lock.rung++;
        ServerPlayer player = lock.owner;
        SetPiecePayload.sendSeeded(lock.level, Piece.VIBE_LOCK, lock.center, lock.center, (float) lock.radius, null, 0, lock.rung);
        StyleOps.sound(lock.level, lock.center, ModSounds.VIBE_COLLAPSE.get(), .72F, .62F + .15F * lock.rung);
        CameraShakePayload.sendAround(lock.level, lock.center, 27, .14F + .06F * lock.rung, 12);
        for (LivingEntity target : StyleOps.foes(player, lock.center, lock.radius)) {
            Vec3 body = target.getBoundingBox().getCenter();
            if (!hostile(player, target) || Math.abs(target.getY() - lock.center.y) > 3
                    || VibeGeometry.clip(player, lock.center.add(0, .65, 0), body).distanceToSqr(body) > .01) continue;
            target.invulnerableTime = 0;
            Beats.strike(player, target, 1.5 + lock.tier * .5, Beats.sure(player), false);
            desync(target, 24);
            if (lock.rung == 3 && target.isAlive()) Beats.force(player, target);
        }
        if (lock.rung < 3) SetPiecePayload.send(lock.level, Piece.VIBE_LOCK_WARN, lock.center, lock.center, (float) lock.radius, null);
    }

    /** Knocked out of step: slowed, and a speedster out of phase. Package-visible so tests can check the speedster rule: the test server never allows PvP. */
    static void desync(LivingEntity target, int duration) {
        StyleOps.effect(target, MobEffects.MOVEMENT_SLOWDOWN, duration, 2);
        if (target instanceof ServerPlayer player && SpeedService.awakened(player)) {
            var level = player.serverLevel();
            DESYNCED.merge(player.getUUID(), new Desync(level, level.getGameTime() + duration),
                    (old, next) -> old.level() == level && old.until() >= next.until() ? old : next);
            SpeedService.interrupt(player);
            Vec3 velocity = player.getDeltaMovement();
            StyleOps.push(player, velocity.multiply(.24, 1, .24));
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("vibe.heroesevolved.desynced"), true);
        }
    }

    public static boolean desynced(ServerPlayer player) {
        var lock = DESYNCED.get(player.getUUID());
        return lock != null && lock.level() == player.serverLevel() && lock.until() > lock.level().getGameTime();
    }

    public static void awaken(ServerPlayer owner, LivingEntity ward, List<LivingEntity> threats) {
        // The same held gesture the charge showed, so it keeps its age and tears open on its beat.
        ArmPosePayload.show(owner, ArmPose.VIBE_AWAKEN, 30);
        Vec3 at = ward.position();
        VibeBreaches.rescue(owner, ward, threats);
        SetPiecePayload.send(owner.serverLevel(), Piece.VIBE_LOCK, at, at, 4, null);
        // What stood round them is knocked out of step with the world as they leave.
        for (LivingEntity threat : threats) {
            if (!hostile(owner, threat) || threat.distanceToSqr(ward) > 49) continue;
            StyleOps.shove(threat, at, 1.12, .22);
            desync(threat, 45);
        }
        StyleOps.sound(owner.serverLevel(), at, ModSounds.VIBE_BREACH.get(), .8F, 1.45F);
    }

    public static void tick(MinecraftServer server) {
        for (Wave wave : List.copyOf(WAVES)) if (advance(wave)) WAVES.remove(wave);
        for (Stream stream : List.copyOf(STREAMS.values())) if (stream.owner.server == server) tickStream(stream);
        for (Shot shot : List.copyOf(SHOTS.values())) {
            if (!ready(shot.owner()) || shot.owner().serverLevel() != shot.level()
                    || shot.owner().position().distanceToSqr(shot.position()) > 16) SHOTS.remove(shot.owner().getUUID());
            else if (shot.level().getGameTime() >= shot.due()) {
                SHOTS.remove(shot.owner().getUUID());
                release(shot);
            }
        }
        for (Lock lock : List.copyOf(LOCKS.values())) {
            if (!active(lock.owner) || lock.owner.serverLevel() != lock.level) { LOCKS.remove(lock.owner.getUUID()); continue; }
            if (lock.level.getGameTime() < lock.first + 20L * lock.rung) continue;
            ringLock(lock);
            if (lock.rung >= 3) LOCKS.remove(lock.owner.getUUID());
        }
        PRIMED.entrySet().removeIf(entry -> entry.getValue() < server.overworld().getGameTime() - SLINGSHOT_TICKS);
        DESYNCED.values().removeIf(lock -> lock.level().getGameTime() >= lock.until());
        VibeMoves.tick(server);
        VibeBreaches.tick(server);
        RiftFall.tick(server);
        Drops.tick(server);
        VibeBeast.tick(server);
        VibeSight.tick(server);
        VibeVisions.tick(server);
        Kickback.tick(server);
        WrongDoor.tick(server);
        SameWavelength.tick(server);
    }

    public static void forget(ServerPlayer player) {
        endStream(player);
        SHOTS.remove(player.getUUID());
        WAVES.removeIf(wave -> wave.owner() == player);
        LOCKS.remove(player.getUUID());
        PRIMED.remove(player.getUUID());
        VibeBreaches.dropPress(player);
        if (!VibeBreaches.crossing(player)) VibeBreaches.close(player);
        VibeFrequencies.forget(player);
        VibeBeast.forget(player);
        VibeSight.forget(player);
        VibeVisions.forget(player);
        RiftFall.forget(player);
        Kickback.forget(player);
        WrongDoor.forget(player);
        SameWavelength.forget(player);
        VibeMoves.forget(player);
    }

    public static void clear() {
        STREAMS.clear();
        SHOTS.clear();
        WAVES.clear();
        LOCKS.clear();
        PRIMED.clear();
        DESYNCED.clear();
        VibeSight.clear();
        VibeVisions.clear();
        RiftFall.clear();
        VibeBeast.clear();
        VibeBreaches.clear();
        Kickback.clear();
        WrongDoor.clear();
        SameWavelength.clear();
        VibeMoves.clear();
    }
}
