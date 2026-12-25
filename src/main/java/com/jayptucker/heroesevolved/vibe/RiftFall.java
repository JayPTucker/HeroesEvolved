package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Rift Fall, Vibe's last core move (the action keeps Frequency Lock's id, {@code vibe_frequency_lock}). Both hands go up and tear
 * a great breach open in the sky over a zone marked on the ground. The ring fills for {@link #WARNING} ticks, time to get out.
 * Then a tear opens under every foe still in it, and one after another they drop through and plummet out of the sky breach, for
 * {@code 6 + 2 per tier}, and come up out of step. Anyone already open falls twice. Anything too big for a breach (a boss, a
 * ravager, someone frozen or held in stopped time) takes the slam where it stands.
 *
 * <p>Still held as it opens, the floor stays open ({@link #FLOOR}). Pressed in the air the viber goes through too and lands on
 * them; at a run each foe passed gets a door of its own; sneaking, it is turned over and the ground throws them up; and after a
 * dodge only the attacker goes, onto its own friends. Higher and Somewhere Else are Rift Fall's two versions.
 *
 * <p>The fall is driven here, a few blocks a tick on a fixed path, so it lands the same for mobs with no AI and for
 * players, and no vanilla fall damage is added on top.
 */
public final class RiftFall {
    public static final int WARNING = 20, STEP = 2, FALL = 9, MOST = 12, AFTER = 14;
    public static final int LIFE = WARNING + MOST * STEP + FALL + AFTER;
    public static final double RADIUS = 5, SKY = 15;
    /** How long a held floor stays open; how high the sky door is with Higher, and how long the fall from it; how long a run opens doors. */
    public static final int FLOOR = 100, LONG_FALL = 13, RUN = 50;
    public static final double HIGHER = 30;
    /** Marks a monster sent away for good: what it had was left behind, so it never drops it again. */
    static final String ELSEWHERE = "heroesevolved_elsewhere";

    private enum Mode { ZONE, DIVE, UP, LOOSE }

    private static final class Drop {
        final LivingEntity foe;
        final int index;
        /** The tick its tear opens, the ground it comes down on if not the zone's, and whether it goes round once more. */
        final long due;
        final Vec3 over;
        boolean again, second, thrown, done;
        Vec3 top, ground;
        long start = -1;
        Drop(LivingEntity foe, int index, long due, Vec3 over) { this.foe = foe; this.index = index; this.due = due; this.over = over; }
    }

    private static final class Cast {
        final ServerPlayer owner;
        final ServerLevel level;
        final Mode mode;
        final Vec3 center, sky;
        final double radius;
        final int tier, fall;
        final long start;
        final Beats.Moment moment;
        final Map<UUID, Integer> fallen = new HashMap<>();
        List<Drop> drops;
        long floor = -1, life = LIFE;
        Cast(ServerPlayer owner, Mode mode, Vec3 center, Vec3 sky, double radius, int tier) {
            this.owner = owner; this.level = owner.serverLevel(); this.mode = mode; this.center = center; this.sky = sky; this.radius = radius; this.tier = tier;
            fall = sky.y - center.y > SKY + 1 ? LONG_FALL : FALL;
            start = level.getGameTime();
            moment = Beats.moment(owner);
        }
    }

    private static final List<Cast> CASTS = new ArrayList<>();

    private RiftFall() {}

    static boolean press(ServerPlayer p, Press how, int tier) {
        return switch (how) {
            case TAP -> cast(p, Mode.ZONE, tier);
            case AIR -> cast(p, Mode.DIVE, tier);
            case SNEAK -> cast(p, Mode.UP, tier);
            case SPRINT -> { VibeMoves.pose(p, ArmPose.VIBE_SCATTER, 14); Casts.start(new Run(p, tier)); yield true; }
            case DODGE -> onto(p, tier);
        };
    }

    public static boolean cast(AbilityUseContext context) { return cast(context.player(), Mode.ZONE, context.abilityLevel()); }

    private static boolean cast(ServerPlayer player, Mode mode, int tier) {
        if (!VibeService.ready(player) || zone(player) != null) return false;
        ServerLevel level = player.serverLevel();
        Vec3 center = VibeBreaches.aimedGround(player, 18);
        if (center == null) center = StyleOps.ground(level, player.position());
        Vec3 sky = center.add(0, headroom(level, center, VibeMoves.has(player, "higher") ? HIGHER : SKY), 0);
        Cast cast = new Cast(player, mode, center, sky, RADIUS, tier);
        CASTS.add(cast);
        ArmPosePayload.show(player, mode == Mode.UP ? ArmPose.VIBE_UPTURN : ArmPose.VIBE_RIFT, WARNING + 10);
        SetPiecePayload.send(level, Piece.VIBE_RIFT_ZONE, center, center, (float) RADIUS, null);
        StyleOps.sound(level, center, SoundEvents.RESPAWN_ANCHOR_CHARGE, .9F, mode == Mode.UP ? .7F : 1.1F);
        if (mode == Mode.UP) return true;
        // The sky breach: bound to the caster, whose palms feed it while the ring fills. Its seed is how long it stays.
        far(cast, Piece.VIBE_RIFT_SKY, sky, center, (float) mouth(), player.getId(), LIFE);
        StyleOps.sound(level, sky, ModSounds.VIBE_BREACH.get(), 1.4F, .55F);
        return true;
    }

    /** A piece as tall as the sky, for everyone who can see that far. */
    private static void far(Cast cast, Piece piece, Vec3 from, Vec3 to, float scale, int bound, int seed) {
        var payload = new SetPiecePayload(piece.ordinal(), from, to, scale, bound, seed, 0);
        for (ServerPlayer viewer : cast.level.players())
            if (viewer.distanceToSqr(cast.center) < 160 * 160 && !com.jayptucker.heroesevolved.time.TimeVeil.masks(viewer, cast.center))
                PacketDistributor.sendToPlayer(viewer, payload);
    }

    /** A door under each foe they run past. Each opens a moment before it takes anyone. */
    private static final class Run extends VibeMoves.Shake {
        private final Cast cast;
        private int index;
        Run(ServerPlayer p, int tier) {
            super(p);
            Vec3 ground = StyleOps.ground(p.serverLevel(), p.position());
            cast = new Cast(p, Mode.LOOSE, ground, ground.add(0, headroom(p.serverLevel(), ground, VibeMoves.has(p, "higher") ? HIGHER : SKY), 0), 0, tier);
            cast.drops = new ArrayList<>();
            CASTS.add(cast);
        }
        @Override protected boolean tick() {
            if (age <= RUN) for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 2.8)) {
                if (index >= MOST || cast.fallen.putIfAbsent(t.getUUID(), 1) != null) continue;
                Vec3 at = StyleOps.ground(cast.level, t.position());
                cast.drops.add(new Drop(t, index++, cast.level.getGameTime() + 6, at));
                VibeMoves.show(p, Piece.VIBE_QUICK, at.add(0, .06, 0), at.add(0, 1, 0), Math.max(.7, t.getBbWidth()), null);
                VibeMoves.sound(p, at, ModSounds.VIBE_BREACH.get(), .8F, 1.4F);
            }
            cast.life = cast.level.getGameTime() - cast.start + LIFE;
            return age <= RUN;
        }
    }

    /** Only whoever just missed, and it comes down on whoever it came with. */
    private static boolean onto(ServerPlayer p, int tier) {
        LivingEntity foe = VibeMoves.attacker(p, 24);
        if (foe == null) return cast(p, Mode.ZONE, tier);
        LivingEntity friend = StyleHits.foes(p, foe.position(), 14).stream().filter(t -> t != foe)
                .min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(foe))).orElse(null);
        Vec3 over = StyleOps.ground(p.serverLevel(), friend == null ? foe.position() : friend.position());
        Cast cast = new Cast(p, Mode.LOOSE, over, over.add(0, headroom(p.serverLevel(), over, VibeMoves.has(p, "higher") ? HIGHER : SKY), 0), 0, tier);
        cast.drops = new ArrayList<>(List.of(new Drop(foe, 0, cast.start + 3, over)));
        CASTS.add(cast);
        VibeMoves.pose(p, ArmPose.VIBE_SCATTER, 14);
        VibeMoves.show(p, Piece.VIBE_QUICK, foe.position().add(0, .06, 0), foe.position().add(0, 1, 0), Math.max(.7, foe.getBbWidth()), null);
        VibeMoves.show(p, Piece.VIBE_QUICK, cast.sky, cast.sky.subtract(0, 1, 0), 1.4, null);
        VibeMoves.sound(p, foe.position(), ModSounds.VIBE_BREACH.get(), 1, 1.3F);
        return true;
    }

    /** How wide the sky breach is. */
    static double mouth() { return 1.6 + RADIUS * .3; }

    /** Clear air over the zone, up to {@code most}: a breach in a cave or a hall opens just under the ceiling. */
    static double headroom(ServerLevel level, Vec3 center, double most) {
        for (double up = 2; up <= most; up += 1) {
            BlockPos cell = BlockPos.containing(center.add(0, up, 0));
            if (!level.getBlockState(cell).getCollisionShape(level, cell).isEmpty()) return Math.max(3.2, up - 2.4);
        }
        return most;
    }

    /** Whether a breach can take this body: not a boss, nothing too big, nothing held still by another power. */
    static boolean fits(LivingEntity foe) {
        return foe.isAlive() && !foe.isPassenger() && !foe.isVehicle() && foe.getBbWidth() <= 1.6 && foe.getBbHeight() <= 2.6
                && !foe.getType().is(Tags.EntityTypes.BOSSES)
                && !com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(foe)
                && !com.jayptucker.heroesevolved.time.TimeStopService.isStopped(foe);
    }

    static void tick(MinecraftServer server) {
        for (Cast cast : List.copyOf(CASTS)) {
            if (cast.owner.server != server) continue;
            long now = cast.level.getGameTime(), age = now - cast.start;
            if (cast.drops == null) {
                if (!VibeService.active(cast.owner) || cast.owner.serverLevel() != cast.level) {
                    // The caster was stopped before the rift opened: nothing falls.
                    end(cast);
                    continue;
                }
                if (age >= WARNING) open(cast);
                continue;
            }
            if (now < cast.floor && age % 4 == 0) gather(cast, now);
            for (Drop drop : List.copyOf(cast.drops)) {
                if (drop.done) continue;
                if (drop.thrown) thrown(cast, drop);
                else if (drop.start < 0) {
                    if (now >= drop.due) swallow(cast, drop);
                } else fall(cast, drop);
            }
            if (age >= cast.life && now >= cast.floor && cast.drops.stream().allMatch(drop -> drop.done)) end(cast);
        }
    }

    /** The ring is full: everyone still in it is taken, nearest first. Still held, the floor stays open for whoever walks in. */
    private static void open(Cast cast) {
        long now = cast.level.getGameTime();
        cast.drops = new ArrayList<>();
        if (cast.mode == Mode.ZONE && com.jayptucker.heroesevolved.newpower.Press.held(cast.owner, VibeMoves.Move.FALL.key)) {
            cast.floor = now + FLOOR;
            cast.life = WARNING + FLOOR + AFTER;
            far(cast, Piece.VIBE_RIFT_FLOOR, cast.center, cast.sky, (float) cast.radius, -1, FLOOR);
        }
        gather(cast, now);
        CameraShakePayload.sendAround(cast.level, cast.center, 30, .18F, 8);
        StyleOps.sound(cast.level, cast.center, ModSounds.VIBE_COLLAPSE.get(), .8F, .6F);
        if (cast.mode == Mode.UP) VibeMoves.show(cast.owner, Piece.VIBE_RIFT_UP, cast.center, cast.center.add(0, 6, 0), cast.radius, null);
        if (cast.mode == Mode.DIVE && VibeService.ready(cast.owner)) Casts.start(new Dive(cast));
    }
    private static void gather(Cast cast, long now) {
        int index = (int) cast.drops.stream().filter(drop -> !drop.done).count();
        for (LivingEntity foe : StyleOps.foes(cast.owner, cast.center, cast.radius + 1.5)) {
            if (index >= MOST) break;
            if (!VibeService.hostile(cast.owner, foe) || Math.abs(foe.getY() - cast.center.y) > 3) continue;
            Vec3 offset = foe.position().subtract(cast.center).multiply(1, 0, 1);
            if (offset.length() > cast.radius + foe.getBbWidth() * .5 || cast.fallen.putIfAbsent(foe.getUUID(), 1) != null) continue;
            if (cast.mode == Mode.UP) toss(cast, foe, index++);
            else cast.drops.add(new Drop(foe, index, now + (long) index++ * STEP, null));
        }
    }

    /** Turned over: the ground throws it up, and it comes down again the hard way. */
    private static void toss(Cast cast, LivingEntity foe, int index) {
        Drop drop = new Drop(foe, index, cast.level.getGameTime(), null);
        drop.start = drop.due; drop.ground = foe.position();
        cast.drops.add(drop);
        boolean goes = fits(foe);
        Beats.strike(cast.owner, foe, damage(cast, false) * .5, cast.moment, false);
        StyleOps.sound(cast.level, foe.position(), ModSounds.VIBE_SHUT.get(), .8F, .7F);
        if (!goes || !foe.isAlive()) { drop.done = true; return; }
        drop.thrown = true;
        if (foe instanceof Mob mob) mob.getNavigation().stop();
        Casts.move(foe, new Vec3(0, 1.3, 0));
        VibeService.desync(foe, 55);
    }
    private static void thrown(Cast cast, Drop drop) {
        long up = cast.level.getGameTime() - drop.start;
        if (!drop.foe.isAlive() || drop.foe.level() != cast.level) { drop.done = true; return; }
        if (up < 8 || !drop.foe.onGround() && up < 70) return;
        land(cast, drop, drop.foe.position(), true, .5);
    }

    /** The viber goes through as well, and comes down on top of them. */
    private static final class Dive extends VibeMoves.Shake {
        private final Cast cast;
        Dive(Cast cast) { super(cast.owner); this.cast = cast; }
        @Override protected boolean tick() {
            if (age == 1) {
                Vec3 top = cast.sky.subtract(0, p.getBbHeight() + .4, 0);
                if (!VibeBreaches.clear(p, cast.level, VibeBreaches.dimensions(p).makeBoundingBox(top))) return false;
                StyleMotion.cushion(p, 120);
                VibeMoves.show(p, Piece.VIBE_QUICK, p.position().add(0, .06, 0), p.position().add(0, 1, 0), 1, null);
                VibeMoves.pose(p, ArmPose.VIBE_DIVE, 60);
                VibeBreaches.slip(p, top, new Vec3(0, -.9, 0), 4);
                return true;
            }
            if (!p.onGround() && !p.isInWater() && age < 70) return true;
            VibeMoves.unpose(p, ArmPose.VIBE_DIVE);
            if (age >= 70) return false;
            VibeMoves.pose(p, ArmPose.VIBE_SLAM, 14);
            Vec3 at = p.position();
            VibeMoves.show(p, Piece.VIBE_WIDE, at.add(0, .3, 0), at.add(StyleHits.level(p)), 3.8, p);
            CameraShakePayload.sendAround(cast.level, at, 16, .35F, 7);
            VibeMoves.sound(p, at, ModSounds.VIBE_COLLAPSE.get(), 1.1F, .8F);
            for (LivingEntity t : StyleHits.foes(p, at, 3.8)) {
                Beats.strike(p, t, damage(cast, false) * .6, Beats.sure(p), false);
                StyleHits.away(t, at, StyleHits.level(p), .7, .4);
            }
            Plates.strike(p, at);
            return false;
        }
    }

    /** A tear opens under the foe and it drops through, to come out of the sky breach. */
    private static void swallow(Cast cast, Drop drop) {
        LivingEntity foe = drop.foe;
        if (!foe.isAlive() || foe.level() != cast.level) {
            drop.done = true;
            return;
        }
        Vec3 feet = foe.position();
        if (Beats.open(foe) && !drop.second) drop.again = true;
        SetPiecePayload.send(cast.level, Piece.VIBE_BREACH_ARRIVE, feet.add(0, .06, 0), feet.add(0, 1.06, 0), 1, null);
        SetPiecePayload.send(cast.level, Piece.VIBE_BREACH_CLOSE, feet.add(0, .06, 0), feet.add(0, 1.06, 0), 1, null, 3);
        StyleOps.sound(cast.level, feet, ModSounds.VIBE_SHUT.get(), .8F, .8F);
        if (!fits(foe)) {
            drop.again = false;
            land(cast, drop, feet, false, .8);
            return;
        }
        if (elsewhere(cast, foe)) { drop.done = true; return; }
        // Out of the sky breach in a loose spiral, so a crowd doesn't land in one heap.
        Vec3 sky = drop.over == null ? cast.sky : drop.over.add(0, cast.sky.y - cast.center.y, 0);
        double angle = drop.index * 2.39996, ring = drop.over != null || drop.index == 0 ? 0 : Math.min(cast.radius * .55, .7 + .28 * drop.index);
        Vec3 top = sky.add(Math.cos(angle) * ring, -foe.getBbHeight() - .3, Math.sin(angle) * ring);
        if (!cast.level.noCollision(foe, foe.getDimensions(foe.getPose()).makeBoundingBox(top)))
            top = sky.add(0, -foe.getBbHeight() - .3, 0);
        if (!cast.level.noCollision(foe, foe.getDimensions(foe.getPose()).makeBoundingBox(top))) { land(cast, drop, feet, false, .8); return; }
        Vec3 ground = StyleOps.ground(cast.level, top);
        if (ground.equals(top) || ground.y > top.y) ground = drop.over != null ? drop.over : new Vec3(top.x, cast.center.y, top.z);
        drop.top = top;
        drop.ground = ground;
        drop.start = cast.level.getGameTime();
        if (foe instanceof Mob mob) mob.getNavigation().stop();
        move(cast.level, foe, top);
        // Out of the sky at once, not sliding up to it.
        com.jayptucker.heroesevolved.network.SnapBodyPayload.send(foe);
        SetPiecePayload.send(cast.level, Piece.VIBE_TRANSIT, sky, sky.add(0, -1, 0), 1.2F, null);
        SetPiecePayload.sendSeeded(cast.level, Piece.VIBE_RIFT_FALL, top, ground, Math.max(.6F, foe.getBbHeight()), foe, 0, cast.fall);
    }

    /** Down out of the sky, faster and faster, on a fixed line. */
    private static void fall(Cast cast, Drop drop) {
        LivingEntity foe = drop.foe;
        if (!foe.isAlive() || foe.level() != cast.level) {
            drop.done = true;
            return;
        }
        double f = Math.min(1, (cast.level.getGameTime() - drop.start) / (double) cast.fall);
        if (f >= 1) {
            move(cast.level, foe, drop.ground);
            land(cast, drop, drop.ground, true, drop.second ? .7 : 1);
            return;
        }
        move(cast.level, foe, new Vec3(drop.top.x, drop.top.y + (drop.ground.y - drop.top.y) * f * f, drop.top.z));
    }

    private static double damage(Cast cast, boolean fell) { return (6 + 2 * cast.tier) * (fell && cast.fall == LONG_FALL ? 1.4 : 1); }

    private static void land(Cast cast, Drop drop, Vec3 at, boolean fell, double share) {
        drop.done = true;
        LivingEntity foe = drop.foe;
        ServerPlayer owner = cast.owner;
        foe.resetFallDistance();
        foe.setDeltaMovement(Vec3.ZERO);
        foe.invulnerableTime = 0;
        Beats.strike(owner, foe, damage(cast, fell) * share, cast.moment, false);
        VibeService.desync(foe, 55);
        Vec3 away = foe.position().subtract(cast.center).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-3 ? new Vec3(0, 0, 0) : away.normalize();
        double resistance = foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        StyleOps.push(foe, away.scale(.3).add(0, .28, 0).scale(1 - resistance));
        Vec3 body = foe.getBoundingBox().getCenter();
        SetPiecePayload.send(cast.level, Piece.VIBE_HIT, body, body.add(0, 1, 0), 1.2F, foe);
        SetPiecePayload.send(cast.level, Piece.VIBE_LOCK, at, at, 1.8F, null);
        CameraShakePayload.sendAround(cast.level, at, 18, fell ? .22F : .14F, 6);
        StyleOps.sound(cast.level, at, ModSounds.VIBE_COLLAPSE.get(), .9F, fell ? .8F : 1F);
        StyleOps.sound(cast.level, at, SoundEvents.GENERIC_EXPLODE.value(), .35F, 1.5F);
        // It came down on its own friends.
        if (drop.over != null && fell) for (LivingEntity under : StyleHits.foes(owner, at, 1.8)) {
            if (under == foe) continue;
            Beats.strike(owner, under, damage(cast, true) * .7, cast.moment, false);
            StyleHits.away(under, at, StyleHits.level(owner), .6, .35);
        }
        // Open, it falls twice: the floor opens under it again before it's up.
        if (drop.again && foe.isAlive()) {
            Beats.closed(foe);
            Drop second = new Drop(foe, drop.index, cast.level.getGameTime() + 5, drop.over);
            second.second = true;
            cast.drops.add(second);
        }
    }

    // ---- Somewhere Else

    /**
     * Rift Fall's other version: a monster goes through to the place picked on the wheel, and stays there. What it was carrying is
     * left behind where it stood. Never a player, a boss, anyone with a name, or anyone another system is keeping.
     */
    private static boolean elsewhere(Cast cast, LivingEntity foe) {
        ServerPlayer p = cast.owner;
        if (!VibeMoves.has(p, "somewhere_else") || !leaves(foe)) return false;
        VibeFrequencies.Frequency place = place(p);
        ServerLevel there = place == null ? null : VibeFrequencies.world(p, place);
        if (there == null) return false;
        Vec3 feet = foe.position();
        belongings(p, (Mob) foe);
        foe.getPersistentData().putBoolean(ELSEWHERE, true);
        ((Mob) foe).setTarget(null);
        SetPiecePayload.send(cast.level, Piece.VIBE_TRANSIT, feet.add(0, .4, 0), feet.add(0, -1, 0), 1.2F, null);
        there.getChunkSource().addRegionTicket(AWAY, new ChunkPos(BlockPos.containing(place.feet())), 2, p.getUUID());
        Vec3 at = place.feet().add((foe.getRandom().nextDouble() - .5) * 2.4, .1, (foe.getRandom().nextDouble() - .5) * 2.4);
        if (there == cast.level) { foe.teleportTo(at.x, at.y, at.z); foe.resetFallDistance(); }
        else if (!foe.canChangeDimensions(cast.level, there)
                || foe.changeDimension(new DimensionTransition(there, at, Vec3.ZERO, foe.getYRot(), 0, DimensionTransition.DO_NOTHING)) == null) foe.discard();
        return true;
    }
    static boolean leaves(LivingEntity t) {
        return t instanceof Mob mob && t instanceof net.minecraft.world.entity.monster.Enemy && !Casts.boss(t) && !WrongDoor.immovable(t) && !mob.hasCustomName()
                && !mob.isPersistenceRequired() && !com.jayptucker.heroesevolved.gifted.GiftedMobs.isGifted(mob);
    }
    /** The place picked on the wheel, else the first of theirs that can be reached. */
    static VibeFrequencies.Frequency place(ServerPlayer p) {
        int last = VibeFrequencies.last(p);
        for (int i = -1; i < VibeFrequencies.slots(p); i++) {
            VibeFrequencies.Frequency f = VibeFrequencies.get(p, i < 0 ? last : i);
            String refused = VibeFrequencies.refusal(p, f);
            if (f != null && (i >= 0 || last >= 0) && (refused == null || refused.equals("at_frequency"))) return f;
        }
        return null;
    }
    private static void belongings(ServerPlayer p, Mob t) {
        ServerLevel level = p.serverLevel();
        if (t.isBaby() || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT) || t.getPersistentData().getBoolean(ELSEWHERE)) return;
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, t).withParameter(LootContextParams.ORIGIN, t.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, PowerDamage.of(p)).withParameter(LootContextParams.ATTACKING_ENTITY, p)
                .withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, p).withParameter(LootContextParams.LAST_DAMAGE_PLAYER, p)
                .withLuck(p.getLuck()).create(LootContextParamSets.ENTITY);
        level.getServer().reloadableRegistries().getLootTable(t.getLootTable()).getRandomItems(params, t.getLootTableSeed(), t::spawnAtLocation);
        ExperienceOrb.award(level, t.position(), t.getExperienceReward(level, p));
    }
    private static final TicketType<UUID> AWAY = TicketType.create("heroesevolved_elsewhere", java.util.Comparator.<UUID>naturalOrder(), 60);
    /** Whether this one was sent away and has nothing left to drop. */
    public static boolean sentAway(net.minecraft.world.entity.Entity t) { return t.getPersistentData().getBoolean(ELSEWHERE); }

    /** Moves a falling body, and tells every client at once (a mob's position otherwise goes out every few ticks). */
    static void move(ServerLevel level, LivingEntity foe, Vec3 at) {
        if (foe instanceof ServerPlayer player) {
            player.teleportTo(level, at.x, at.y, at.z, player.getYRot(), player.getXRot());
            player.absMoveTo(at.x, at.y, at.z);
        } else {
            foe.teleportTo(at.x, at.y, at.z);
            level.getChunkSource().broadcast(foe, new ClientboundTeleportEntityPacket(foe));
        }
        foe.resetFallDistance();
        foe.setDeltaMovement(0, -.4, 0);
    }

    private static void end(Cast cast) {
        CASTS.remove(cast);
        if (cast.mode != Mode.LOOSE && cast.mode != Mode.UP) StyleOps.sound(cast.level, cast.sky, ModSounds.VIBE_SHUT.get(), 1.2F, .6F);
    }

    private static Cast zone(ServerPlayer player) {
        for (Cast cast : CASTS) if (cast.owner == player && cast.mode != Mode.LOOSE) return cast;
        return null;
    }

    /** Package-visible for tests: whether a rift is open over this caster's zone. */
    static boolean open(ServerPlayer player) { return zone(player) != null; }
    static boolean floor(ServerPlayer player) { Cast cast = zone(player); return cast != null && cast.level.getGameTime() < cast.floor; }

    /** Package-visible for tests: the sky breach's centre. */
    static Vec3 sky(ServerPlayer player) {
        Cast cast = zone(player);
        return cast == null ? null : cast.sky;
    }

    static void forget(ServerPlayer player) {
        for (Cast cast : List.copyOf(CASTS)) {
            if (cast.owner != player) continue;
            // Bodies already falling are put down where they would land; nothing is left hanging in the air.
            if (cast.drops != null) for (Drop drop : cast.drops) if (!drop.done && !drop.thrown && drop.start >= 0) move(cast.level, drop.foe, drop.ground);
            CASTS.remove(cast);
        }
    }

    static void clear() {
        for (Cast cast : List.copyOf(CASTS)) forget(cast.owner);
        CASTS.clear();
    }
}
