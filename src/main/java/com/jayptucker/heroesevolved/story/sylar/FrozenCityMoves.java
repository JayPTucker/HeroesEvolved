package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Fight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Flight;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight.Slab;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity.Pose;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.*;

/**
 * Sylar's moves in the frozen city ({@code docs/time-travel-plan.md}, "The fight as designed for step 5"). The idea is the
 * Collection's, <b>he sees how it works</b>: every telegraph is his brass schematic assembling, exactly its windup long, and
 * the move lands as the last part seats. In stopped time he takes the moment itself apart: what hangs still in the air is
 * his to throw. Every spot is fixed when the windup starts, so moving beats it; area moves aim at every fighter.
 * <p>
 * The hall's own drawings (Hurl's ring, the lattice, the ice, the fault, the ring of sound, the hand of fire, Blur's dashes,
 * the light) are reused where they fit; the street's own are the Blade's wedge, the smoke, the shell, the line to the
 * holder, the throw's lane, the trembling wreckage and the lift ({@code SylarArt}). His sword's strings are
 * {@link FrozenCityBlade}'s, on the same {@link Move}.
 */
final class FrozenCityMoves {
    private FrozenCityMoves() {}

    interface Want { int of(Fight f, ServerPlayer target, double distance); }
    interface Start { boolean run(Fight f, ServerPlayer target); }
    interface Act { void run(Fight f); }

    /**
     * One move: its id (tests, the console, the docs), the pose he winds it up in, its windup (its mark's length), its
     * cooldown, whether it is a gift (an Ability Dampener switches those off) or his own, whether a charged hit breaks it,
     * when he wants it, and what it does when the windup starts, each tick of it, when it lands and if it is broken off.
     */
    record Move(String id, Pose pose, int windup, int cooldown, boolean gift, boolean breakable, Want want, Start start, Act pulse, Act land, Act cancel) {}

    private static final Act NOTHING = f -> {};

    /** The armour-piercing share of his blows: what he took from others, which no armour was made for. */
    static final ResourceKey<DamageType> GIFT = SylarEntity.GIFT;

    private static DamageSource gift(SylarEntity s) { return s.gift(); }

    /**
     * One of his blows: harder each phase and for a strong party, {@link FrozenCityGeometry#PIERCE} of it past armour. A
     * timed answer (a power used in the second before) takes all of it ({@code timed}) on a strong key, half on a good one.
     */
    static void hit(Fight f, LivingEntity t, float base, boolean timed) {
        if (!t.isAlive() || f.kneels(t)) return;
        float total = base * power(f.phase) * BossScaling.blowScale(f.average) * com.jayptucker.heroesevolved.combat.BossGear.hearts(t);
        if (timed && t instanceof ServerPlayer p) total *= dodged(p);
        if (total <= 0) {
            if (t instanceof ServerPlayer p) SetPiecePayload.send(f.level, Piece.SYLAR_STAGGER, p.getEyePosition(), p.getEyePosition().add(0, 1, 0), 0.6F, p);
            return;
        }
        float pierce = total * PIERCE;
        t.invulnerableTime = 0;
        t.hurt(f.sylar.damageSources().mobAttack(f.sylar), total - pierce);
        if (t.isAlive() && !f.kneels(t)) {
            t.invulnerableTime = 0;
            t.hurt(gift(f.sylar), pierce);
        }
    }

    /** What a timed answer leaves of an unblockable blow: none on a strong key, half on a good one, all with none. */
    static float dodged(ServerPlayer p) {
        BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.UNBLOCKABLE);
        if (key == null || !BossLocks.usedWithin(p, 20)) return 1;
        return key.strong() ? 0 : 0.5F;
    }

    private static Vec3 feet(Fight f) { return f.sylar.position(); }

    private static Vec3 floor(Fight f, Vec3 at) { return new Vec3(at.x, stand(f.level, at.x, at.y + 0.5, at.z), at.z); }

    private static int colour(ResourceLocation power) { return SylarEntity.colour(power); }

    /** Up to four fighters an area move rings: the one he chose first. */
    private static List<ServerPlayer> ringed(Fight f, ServerPlayer first) {
        List<ServerPlayer> out = new ArrayList<>();
        out.add(first);
        for (ServerPlayer p : f.fighters()) if (p != first && out.size() < 4) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------
    // The sword and the smoke
    // ------------------------------------------------------------------

    /** Hiro's Blade: a slash in a wedge in front of him, the wedge drawn on the road first. */
    static final Move BLADE = new Move("blade", Pose.ONE_HAND, BLADE_WINDUP, 40, false, true,
            (f, t, d) -> d <= CLOSE ? 2 : 0,
            (f, t) -> blade(f, t, BLADE_WINDUP),
            f -> FrozenCityBlade.face(f, f.facing),
            f -> {
                Vec3 at = f.mark;
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_BLADE, at, at.add(f.facing.scale(BLADE_REACH)), (float) BLADE_HALF, f.sylar, 0, 0);
                for (LivingEntity foe : f.foes(at, BLADE_REACH + 1)) {
                    Vec3 to = foe.position().subtract(at);
                    double flat = Math.hypot(to.x, to.z);
                    if (flat > BLADE_REACH + foe.getBbWidth() / 2 || Math.abs(foe.getY() - at.y) > 2.5) continue;
                    double angle = flat < 0.5 ? 0 : Math.acos(Math.clamp((to.x * f.facing.x + to.z * f.facing.z) / flat, -1, 1));
                    if (angle > BLADE_HALF) continue;
                    if (FrozenCityBlade.land(f, foe, FrozenCityGeometry.BLADE, false, at)) SylarEntity.push(foe, SylarEntity.flat(to).scale(0.5).add(0, 0.25, 0));
                }
                f.sound(at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.7F);
                f.sound(at, SoundEvents.TRIDENT_THROW.value(), 0.8F, 1.4F);
            },
            NOTHING);

    /** Starts the Blade toward {@code t} with a {@code windup}-tick wedge (shorter straight out of the smoke). */
    private static boolean blade(Fight f, ServerPlayer t, int windup) {
        f.facing = SylarEntity.flat(t.position().subtract(feet(f)));
        f.mark = feet(f);
        f.castWindup = windup;
        f.sylar.swing(com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing.RIGHT, windup);
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_BLADE_MARK, f.mark, f.mark.add(f.facing.scale(BLADE_REACH)), (float) BLADE_HALF, f.sylar, 0, windup);
        f.sound(f.mark, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.7F, 1.8F);
        return true;
    }

    /**
     * Black Smoke: smoke gathers behind someone (anyone lifting a friend, anyone standing still, anyone who keeps landing the
     * same trick), he steps out of it, and the Blade follows at once with its own shorter wedge.
     */
    static final Move SMOKE = new Move("smoke", Pose.CROUCH, SMOKE_WINDUP, 120, false, true,
            (f, t, d) -> FrozenCityFight.lifting(f, t) ? 20 : FrozenCityFight.stillFor(f, t) >= 60 ? 6 : t == f.punish ? 5 : d > MID ? 2 : 0,
            (f, t) -> {
                Vec3 behind = t.position().subtract(SylarEntity.flat(t.getLookAngle()).scale(SMOKE_BEHIND));
                f.mark = floor(f, behind);
                SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, f.mark, f.mark.add(0, 2, 0), 1, null);
                SetPiecePayload.send(f.level, Piece.SYLAR_SMOKE, feet(f), feet(f).add(0, 2, 0), 1, null);
                f.sound(f.mark, SoundEvents.FIRECHARGE_USE, 0.6F, 0.4F);
                return true;
            },
            NOTHING,
            f -> {
                FrozenCityFight.smokeStep(f, f.mark);
                ServerPlayer t = f.focus;
                if (t != null && t.isAlive() && !f.kneels(t)) {
                    f.sylar.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, t.getEyePosition());
                    f.casting = BLADE;
                    f.castAge = 0;
                    blade(f, t, SMOKE_BLADE);
                }
            },
            NOTHING);

    // ------------------------------------------------------------------
    // His telekinesis: what hangs in the air is his
    // ------------------------------------------------------------------

    /**
     * Torn from the Air, his signature in the first and last phases: slabs of the frozen blast fly in from all round and
     * orbit him. While they stand he takes a quarter of every blow; break them (the shell lock), or in ten seconds he throws
     * them at everyone.
     */
    static final Move TORN = new Move("torn", Pose.RAISED, SHELL_WINDUP, 420, false, true,
            (f, t, d) -> f.phase != 2 && f.shellAge < 0 && f.shell.isEmpty() ? 4 : 0,
            (f, t) -> {
                BlockState[] states = {Blocks.BRICKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(),
                        Blocks.SMOOTH_STONE.defaultBlockState(), Blocks.GRAY_CONCRETE.defaultBlockState()};
                f.shellFrom.clear();
                for (int i = 0; i < SHELL_PIECES; i++) {
                    double a = i * Math.PI * 2 / SHELL_PIECES + f.level.random.nextDouble() * 0.6;
                    double r = 9 + f.level.random.nextDouble() * 5;
                    Vec3 from = feet(f).add(Math.cos(a) * r, 4 + f.level.random.nextDouble() * 5, Math.sin(a) * r);
                    f.shell.add(new Slab(f.level, from, states[i % states.length], 1, 1, 1));
                    f.shellFrom.add(from);
                }
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_HURL_MARK, feet(f), f.sylar.hand(), (float) SHELL_RADIUS + 0.4F, null, 0, colour(ModAbilities.TELEKINESIS_ID));
                f.sound(feet(f), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.2F, 0.5F);
                f.sound(feet(f), SoundEvents.DEEPSLATE_BREAK, 1.2F, 0.4F);
                return true;
            },
            f -> orbit(f, f.castAge / (float) f.castWindup),
            f -> {
                f.shellAge = 0;
                f.shellBroken = 0;
                SetPiecePayload.send(f.level, Piece.SYLAR_SHELL, f.sylar.getBoundingBox().getCenter(), f.sylar.hand(), (float) SHELL_RADIUS, f.sylar);
                f.sound(feet(f), SoundEvents.ANVIL_PLACE, 0.8F, 0.5F);
                for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.shell");
                FrozenCityFight.spend(f);
            },
            f -> discardShell(f));

    /** The shell's slabs: arriving from where they hung ({@code arriving} from 0 to 1), then circling him. */
    private static void orbit(Fight f, float arriving) {
        int n = f.shell.size();
        double spin = f.ticks * 0.12;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / Math.max(1, n) + spin;
            Vec3 ring = feet(f).add(Math.cos(a) * SHELL_RADIUS, 1.1 + 0.4 * Math.sin(i * 1.7 + f.ticks * 0.2), Math.sin(a) * SHELL_RADIUS);
            if (arriving < 1 && i < f.shellFrom.size()) {
                float k = Mth.clamp(arriving * 1.15F - i * 0.03F, 0, 1);
                float e = k * k * (3 - 2 * k);
                ring = f.shellFrom.get(i).lerp(ring, e).add(0, Math.sin(e * Math.PI) * 1.5, 0);
            }
            f.shell.get(i).at(ring);
        }
    }

    private static void discardShell(Fight f) {
        f.shell.forEach(Slab::discard);
        f.shell.clear();
        f.shellFrom.clear();
        f.shellAge = -1;
    }

    /** The shell is broken: the slabs drop, and he reels (the holder's bar comes back a little). */
    static void breakShell(Fight f) {
        if (f.shellAge < 0) return;
        for (Slab slab : f.shell) {
            Vec3 at = slab.middle();
            SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, floor(f, at), floor(f, at).add(0, 1, 0), 1.2F, null);
        }
        discardShell(f);
        f.sound(feet(f), SoundEvents.GLASS_BREAK, 1.2F, 0.6F);
        f.sound(feet(f), SoundEvents.DEEPSLATE_BREAK, 1.4F, 0.6F);
        CameraShakePayload.sendAround(f.level, feet(f), 24, 0.4F, 8);
        FrozenCityFight.staggered(f, STAGGER_TICKS);
        SetPiecePayload.send(f.level, Piece.SYLAR_STAGGER, f.sylar.getEyePosition(), f.sylar.getEyePosition().add(f.sylar.getLookAngle()), 1, f.sylar);
        for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.shell_broken");
    }

    /** Ten seconds unbroken: he throws the shell's slabs, one at each fighter's feet in turn, each with its ring. */
    private static void throwShell(Fight f) {
        List<ServerPlayer> targets = f.fighters();
        List<Slab> slabs = List.copyOf(f.shell);
        f.shell.clear();
        f.shellFrom.clear();
        f.shellAge = -1;
        if (targets.isEmpty()) { slabs.forEach(Slab::discard); return; }
        for (int i = 0; i < slabs.size(); i++) {
            ServerPlayer p = targets.get(i % targets.size());
            Vec3 to = floor(f, p.position().add((i / targets.size()) * 1.5, 0, 0));
            Slab slab = slabs.get(i);
            SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_HURL_MARK, to, slab.middle(), 2, null, 0, colour(ModAbilities.TELEKINESIS_ID));
            Flight flight = new Flight(slab, slab.middle(), to.add(0, 0.5, 0), 4, HURL_WINDUP, () -> slam(f, to, 2, FrozenCityGeometry.HURL * 0.7F));
            flight.cast = false;
            f.flights.add(flight);
        }
        f.sound(feet(f), SoundEvents.ILLUSIONER_CAST_SPELL, 1.2F, 0.6F);
    }

    /** A slab lands at {@code at}: everyone within {@code radius} takes {@code damage} and is thrown out. */
    private static void slam(Fight f, Vec3 at, double radius, float damage) {
        SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, at, at.add(0, 1, 0), (float) radius, null);
        for (LivingEntity foe : f.foes(at, radius + 1)) {
            if (Math.hypot(foe.getX() - at.x, foe.getZ() - at.z) > radius + foe.getBbWidth() / 2 || foe.getY() > at.y + 3 || foe.getY() < at.y - 2) continue;
            hit(f, foe, damage, false);
            SylarEntity.push(foe, SylarEntity.flat(foe.position().subtract(at)).scale(0.6).add(0, 0.5, 0));
        }
        CameraShakePayload.sendAround(f.level, at, 40, 0.6F, 10);
        f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.6F);
        f.sound(at, SoundEvents.DEEPSLATE_BREAK, 1.6F, 0.5F);
    }

    /** Hurl: a slab of the blast tears loose from the air over him and comes down on every fighter's ring at once. */
    static final Move HURL = new Move("hurl", Pose.RAISED, HURL_WINDUP, 110, false, true,
            (f, t, d) -> d >= 8 ? 3 : 0,
            (f, t) -> {
                for (ServerPlayer p : ringed(f, t)) {
                    Vec3 to = floor(f, p.position());
                    Vec3 from = feet(f).add((f.level.random.nextDouble() - 0.5) * 8, 7 + f.level.random.nextDouble() * 3, (f.level.random.nextDouble() - 0.5) * 8);
                    Slab slab = new Slab(f.level, from, Blocks.STONE_BRICKS.defaultBlockState(), 3, 1, 3);
                    f.flights.add(new Flight(slab, from, to.add(0, 0.5, 0), HURL_WINDUP / 3, HURL_WINDUP, () -> slam(f, to, HURL_RADIUS, FrozenCityGeometry.HURL)));
                    SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_HURL_MARK, to, from, (float) HURL_RADIUS, null, 0, colour(ModAbilities.TELEKINESIS_ID));
                }
                f.sound(feet(f), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.0F, 0.6F);
                f.sound(feet(f), SoundEvents.ROOTED_DIRT_BREAK, 1.4F, 0.5F);
                return true;
            },
            NOTHING, NOTHING, NOTHING);

    /** Reel In: whoever climbs out of reach or keeps far off is hooked and pulled down in front of him. */
    static final Move REEL = new Move("reel", Pose.ONE_HAND, REEL_WINDUP, 100, false, true,
            (f, t, d) -> t.getY() - f.sylar.getY() >= HIGH ? 8 : d >= FAR ? 4 : 0,
            (f, t) -> {
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_REEL_MARK, t.position(), f.sylar.hand(), 1, t, 0, colour(ModAbilities.TELEKINESIS_ID));
                f.sound(t.position(), SoundEvents.CHAIN_PLACE, 1.4F, 0.5F);
                return true;
            },
            NOTHING,
            f -> {
                ServerPlayer t = f.focus;
                if (t == null || !t.isAlive() || t.level() != f.level || f.kneels(t)) return;
                f.reeled = t; f.reelFrom = t.position(); f.reelAge = 0;
                SetPiecePayload.send(f.level, Piece.SYLAR_REEL, f.sylar.hand(), t.getBoundingBox().getCenter(), 1, t);
                f.sound(t.position(), SoundEvents.CHAIN_BREAK, 1.2F, 0.6F);
            },
            NOTHING);

    /**
     * Reach for the Holder (phase 2): a brass line from his hand to whoever holds the moment, filling for three seconds. Cut
     * it (hits on him count by how well a power answers a shield; a charged hit breaks it; so does a wall between them or
     * dragging him more than forty blocks off) and he reels; if it lands, the holder's grip is wrenched (a fifth of the bar).
     */
    static final Move REACH = new Move("reach", Pose.ONE_HAND, REACH_WINDUP, 360, false, true,
            (f, t, d) -> {
                ServerPlayer holder = f.holder();
                return f.phase == 2 && holder != null && holder.distanceTo(f.sylar) <= LINE_REACH && reachable(f, holder) ? 5 : 0;
            },
            (f, t) -> {
                ServerPlayer holder = f.holder();
                if (holder == null || !reachable(f, holder)) return false;
                f.focus = holder;
                f.reaching = true;
                f.lineCut = 0;
                SetPiecePayload.send(f.level, Piece.SYLAR_REACH_MARK, f.sylar.hand(), holder.getBoundingBox().getCenter(), 0, f.sylar);
                f.sound(f.sylar.hand(), SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.6F);
                for (ServerPlayer p : f.party) SylarVoice.warn(p, p == holder ? "story.heroesevolved.sylar.city.warn.reach_you"
                        : "story.heroesevolved.sylar.city.warn.reach");
                return true;
            },
            f -> {
                ServerPlayer holder = f.holder();
                // A wall between them, or dragged too far off: the line can't hold, and he reels.
                if (holder == null || holder.distanceTo(f.sylar) > LINE_REACH || !reachable(f, holder)) cutLine(f);
                else if (f.castAge % 20 == 0) f.sound(holder.position(), SoundEvents.CHAIN_HIT, 0.8F, 0.5F + f.castAge / 120F);
            },
            f -> {
                f.reaching = false;
                ServerPlayer holder = f.holder();
                if (holder != null && f.level.getServer() != null) {
                    com.jayptucker.heroesevolved.time.wayback.WayBackHold.wrenched(f.level.getServer());
                    SetPiecePayload.send(f.level, Piece.SYLAR_REEL, f.sylar.hand(), holder.getBoundingBox().getCenter(), 1, holder);
                    for (ServerPlayer p : f.party) SylarVoice.say(p, "story.heroesevolved.sylar.city.wrenched");
                }
                FrozenCityFight.spend(f);
            },
            f -> f.reaching = false);

    private static boolean reachable(Fight f, ServerPlayer holder) {
        return FrozenCityFight.seen(f.level, f.sylar.getEyePosition(), holder.getEyePosition(), f.sylar)
                || FrozenCityFight.seen(f.level, f.sylar.getEyePosition(), holder.getBoundingBox().getCenter(), f.sylar);
    }

    /** The line to the holder is cut: he reels. */
    static void cutLine(Fight f) {
        if (!f.reaching) return;
        f.reaching = false;
        if (f.casting == REACH) { f.casting = null; f.castAge = 0; }
        FrozenCityFight.staggered(f, STAGGER_TICKS);
        SetPiecePayload.send(f.level, Piece.SYLAR_STAGGER, f.sylar.getEyePosition(), f.sylar.getEyePosition().add(f.sylar.getLookAngle()), 1, f.sylar);
        f.sound(f.sylar.hand(), SoundEvents.CHAIN_BREAK, 1.4F, 0.7F);
        for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.line_cut");
    }

    /** Up on the Roofs (phase 2): he crouches, the roof he means is marked, and he leaps to it. */
    static final Move ROOF = new Move("roof", Pose.CROUCH, ROOF_WINDUP, PERCH_EVERY, false, true,
            (f, t, d) -> {
                if (f.phase != 2 || f.perch != null) return 0;
                int near = 0;
                for (ServerPlayer p : f.fighters()) if (p.distanceTo(f.sylar) <= CLOSE) near++;
                return near >= 2 ? 9 : f.fighters().size() > 1 ? 3 : 1;
            },
            (f, t) -> {
                Vec3 roof = perchFor(f);
                if (roof == null) return false;
                f.mark = roof;
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_REEL_MARK, roof, f.sylar.hand(), 1, null, 0, colour(ModAbilities.TELEKINESIS_ID));
                f.sound(feet(f), SoundEvents.WARDEN_SONIC_CHARGE, 0.7F, 1.6F);
                return true;
            },
            NOTHING,
            f -> {
                f.leapFrom = feet(f);
                f.leapTo = f.mark;
                f.leap = 0;
                f.sylar.setNoGravity(true);
                SetPiecePayload.send(f.level, Piece.SYLAR_SHOVE, feet(f), f.mark, 1, f.sylar);
                f.sound(feet(f), SoundEvents.ENDER_DRAGON_FLAP, 1.2F, 0.8F);
            },
            NOTHING);

    /** The roof he leaps to: one he can see the holder from if he can, near him otherwise. */
    private static @Nullable Vec3 perchFor(Fight f) {
        if (f.perches.isEmpty()) FrozenCityFight.findPerchesNow(f);
        ServerPlayer holder = f.holder();
        Vec3 best = null;
        double score = Double.MAX_VALUE;
        for (Vec3 roof : f.perches) {
            double d = roof.distanceTo(feet(f));
            if (d > 30) continue;
            double s = d + (holder != null && FrozenCityFight.seen(f.level, roof.add(0, 1.6, 0), holder.getEyePosition(), f.sylar) ? 0 : 20)
                    + f.level.random.nextDouble() * 6;
            if (s < score) { score = s; best = roof; }
        }
        return best;
    }

    /** Brought down off his roof: he falls, and lands in a crash. */
    static void bringDown(Fight f) {
        if (f.perch == null) return;
        f.perch = null;
        f.perchAge = -1;
        f.perchDown = 0;
        cancel(f);
        f.sylar.setNoGravity(false);
        f.dropping = 0;
        Vec3 out = SylarEntity.flat(new Vec3(3.5 - f.sylar.getX(), 0, 0));
        SylarEntity.push(f.sylar, out.scale(0.5).add(0, 0.2, 0));
        f.sound(feet(f), SoundEvents.CHAIN_BREAK, 1.2F, 0.5F);
        for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.brought_down");
    }

    /**
     * Through the Wall (phase 2): a lane from him through someone, and if they are still in it when it seats they are thrown
     * fourteen blocks down it; a wall that stops them bursts, and hurts.
     */
    static final Move THROW = new Move("throw", Pose.ONE_HAND, THROW_WINDUP, 180, false, true,
            (f, t, d) -> f.phase >= 2 && d > CLOSE - 1 && d <= MID ? 3 : 0,
            (f, t) -> {
                Vec3 from = feet(f), dir = SylarEntity.flat(t.position().subtract(from));
                f.mark = from;
                f.throwDir = dir;
                Vec3 end = from.add(dir.scale(from.distanceTo(t.position()) + THROW_LENGTH));
                SetPiecePayload.send(f.level, Piece.SYLAR_THROW_MARK, from, end, 1.0F, null);
                f.sound(t.position(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 0.9F, 0.8F);
                return true;
            },
            NOTHING,
            f -> {
                ServerPlayer t = f.focus;
                Vec3 end = f.mark.add(f.throwDir.scale(64));
                if (t == null || !t.isAlive() || f.kneels(t) || FrozenCityGeometry.flatDistance(t.position(), f.mark, end) > 1.3) return;
                f.thrown = t;
                f.throwFrom = t.position();
                f.throwAge = 0;
                hit(f, t, FrozenCityGeometry.THROW, false);
                SetPiecePayload.send(f.level, Piece.SYLAR_SHOVE, f.sylar.hand(), t.getBoundingBox().getCenter(), 1, f.sylar);
                f.sound(t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.5F);
                FrozenCityFight.spend(f);
            },
            NOTHING);

    // ------------------------------------------------------------------
    // His gifts (an Ability Dampener switches these off)
    // ------------------------------------------------------------------

    /** Arc Lattice: a line of lightning across each fighter, strung where they stood. */
    static final Move LATTICE = new Move("lattice", Pose.ONE_HAND, LATTICE_WINDUP, 150, true, true,
            (f, t, d) -> d > CLOSE ? 3 : 0,
            (f, t) -> {
                f.lines.clear();
                for (ServerPlayer p : ringed(f, t)) {
                    Vec3 across = SylarEntity.flat(p.position().subtract(feet(f)));
                    double turn = (f.level.random.nextDouble() - 0.5) * 1.0;
                    Vec3 side = new Vec3(-across.z * Math.cos(turn) - across.x * Math.sin(turn), 0, across.x * Math.cos(turn) - across.z * Math.sin(turn));
                    Vec3 mid = floor(f, p.position()).add(0, 1, 0);
                    f.lines.add(new Vec3[] {mid.add(side.scale(LATTICE_LENGTH / 2)), mid.add(side.scale(-LATTICE_LENGTH / 2))});
                }
                for (Vec3[] line : f.lines)
                    SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_LATTICE_MARK, line[0], line[1], 1, null, 0, colour(ModAbilities.ELECTROKINESIS_ID));
                f.sound(feet(f), SoundEvents.BEACON_ACTIVATE, 0.8F, 2.0F);
                return true;
            },
            NOTHING,
            f -> {
                Set<UUID> struck = new HashSet<>();
                for (Vec3[] line : f.lines) {
                    SetPiecePayload.send(f.level, Piece.SYLAR_LATTICE, line[0], line[1], 1, null);
                    for (LivingEntity foe : f.foes(line[0].lerp(line[1], 0.5), LATTICE_LENGTH / 2 + 2)) {
                        if (struck.contains(foe.getUUID()) || Math.abs(foe.getY() + 1 - line[0].y) > 2.5
                                || FrozenCityGeometry.flatDistance(foe.position(), line[0], line[1]) > LATTICE_REACH) continue;
                        struck.add(foe.getUUID());
                        hit(f, foe, FrozenCityGeometry.LATTICE, false);
                        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                    }
                    f.sound(line[0].lerp(line[1], 0.5), SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1.4F);
                }
                f.lines.clear();
            },
            f -> f.lines.clear());

    /** Icefall: a ring under each fighter, then ice bursts up through it. */
    static final Move ICEFALL = new Move("icefall", Pose.TWO_HANDS, ICE_WINDUP, 170, true, true,
            (f, t, d) -> 3,
            (f, t) -> {
                f.marks.clear();
                for (ServerPlayer p : ringed(f, t)) f.marks.add(floor(f, p.position()));
                for (Vec3 at : f.marks)
                    SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_ICE_MARK, at, at.add(0, 1, 0), (float) ICE_RADIUS, null, 0, colour(ModAbilities.CRYOKINESIS_ID));
                f.sound(feet(f), SoundEvents.POWDER_SNOW_PLACE, 1.2F, 0.5F);
                return true;
            },
            NOTHING,
            f -> {
                Set<UUID> struck = new HashSet<>();
                for (Vec3 at : f.marks) {
                    SetPiecePayload.send(f.level, Piece.SYLAR_ICE, at, at.add(0, 1, 0), (float) ICE_RADIUS, null);
                    for (LivingEntity foe : f.foes(at, ICE_RADIUS + 1)) {
                        if (struck.contains(foe.getUUID()) || Math.hypot(foe.getX() - at.x, foe.getZ() - at.z) > ICE_RADIUS + foe.getBbWidth() / 2
                                || foe.getY() > at.y + 3 || foe.getY() < at.y - 2) continue;
                        struck.add(foe.getUUID());
                        hit(f, foe, FrozenCityGeometry.ICE, false);
                        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                        foe.setTicksFrozen(Math.max(foe.getTicksFrozen(), 140));
                    }
                    f.sound(at, SoundEvents.GLASS_BREAK, 1.2F, 0.5F);
                    f.sound(at, SoundEvents.POWDER_SNOW_BREAK, 1.2F, 0.6F);
                }
                f.marks.clear();
            },
            f -> f.marks.clear());

    /** Fault Line: a crack from his feet toward someone, then the road heaves along it. */
    static final Move FAULT = new Move("fault", Pose.CROUCH, FAULT_WINDUP, 130, true, true,
            (f, t, d) -> d > CLOSE - 1 && d <= MID ? 3 : d <= CLOSE ? 1 : 0,
            (f, t) -> {
                Vec3 a = feet(f), b = a.add(SylarEntity.flat(t.position().subtract(a)).scale(FAULT_LENGTH));
                f.lines.clear();
                f.lines.add(new Vec3[] {a, b});
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_FAULT_MARK, a, b, 1, null, 0, colour(ModAbilities.QUAKE_ID));
                f.sound(a, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, 0.4F);
                return true;
            },
            NOTHING,
            f -> {
                if (f.lines.isEmpty()) return;
                Vec3 a = f.lines.getFirst()[0], b = f.lines.getFirst()[1];
                SetPiecePayload.send(f.level, Piece.SYLAR_FAULT, a, b, 1, null);
                for (LivingEntity foe : f.foes(a.lerp(b, 0.5), FAULT_LENGTH / 2 + 2)) {
                    if (foe.getY() > a.y + 2 || FrozenCityGeometry.flatDistance(foe.position(), a, b) > FAULT_REACH) continue;
                    hit(f, foe, FrozenCityGeometry.FAULT, false);
                    SylarEntity.push(foe, new Vec3(0, 0.95, 0));
                }
                CameraShakePayload.sendAround(f.level, a, 40, 0.6F, 10);
                f.sound(a.lerp(b, 0.5), SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.5F);
                f.lines.clear();
            },
            f -> f.lines.clear());

    /** Resonance: a ring of sound rolls out from his feet to twelve blocks. Jump it, or answer it in time. */
    static final Move RESONANCE = new Move("resonance", Pose.TWO_HANDS, RING_WINDUP, 150, true, true,
            (f, t, d) -> d <= MID ? 3 : 0,
            (f, t) -> {
                f.ringCenter = feet(f);
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_RING_MARK, f.ringCenter, f.ringCenter.add(0, 1, 0), 1, f.sylar, 0, colour(ModAbilities.SONIC_RESONANCE_ID));
                f.sound(feet(f), SoundEvents.WARDEN_SONIC_CHARGE, 1.0F, 1.2F);
                return true;
            },
            NOTHING,
            f -> {
                f.ringAge = 0;
                f.hit.clear();
                SetPiecePayload.send(f.level, Piece.SYLAR_RING, f.ringCenter, f.ringCenter.add(0, 1, 0), (float) RING_MAX, null);
                f.sound(feet(f), SoundEvents.WARDEN_SONIC_BOOM, 1.0F, 1.1F);
            },
            NOTHING);

    /** The Second Hand (phase 2 on): a sheet of fire half a turn round him, from four blocks out to twelve. */
    static final Move HAND = new Move("second_hand", Pose.RAISED, HAND_WINDUP, 190, true, true,
            (f, t, d) -> f.phase >= 2 && d <= HAND_OUTER ? 3 : 0,
            (f, t) -> {
                f.handCenter = feet(f);
                f.handStart = SylarGeometry.angleOf(t.getX() - f.handCenter.x, t.getZ() - f.handCenter.z) - HAND_SWEEP * 0.35;
                Vec3 rim = f.handCenter.add(SylarGeometry.dx(f.handStart, HAND_OUTER), 0, SylarGeometry.dz(f.handStart, HAND_OUTER));
                SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_HAND_MARK, f.handCenter, rim, (float) HAND_SWEEP, null, 0, colour(ModAbilities.PYROKINESIS_ID));
                f.sound(feet(f), SoundEvents.BLAZE_AMBIENT, 1.0F, 0.5F);
                return true;
            },
            NOTHING,
            f -> {
                f.handAge = 0;
                f.hit.clear();
                Vec3 rim = f.handCenter.add(SylarGeometry.dx(f.handStart, HAND_OUTER), 0, SylarGeometry.dz(f.handStart, HAND_OUTER));
                SetPiecePayload.send(f.level, Piece.SYLAR_HAND, f.handCenter, rim, (float) HAND_SWEEP, null);
                f.sound(f.handCenter, SoundEvents.FIRECHARGE_USE, 1.4F, 0.5F);
            },
            NOTHING);

    /** Blur (phase 2 on): three dashes, each through one of you. */
    static final Move BLUR = new Move("blur", Pose.CROUCH, BLUR_WINDUP, 170, true, true,
            (f, t, d) -> f.phase >= 2 && d > CLOSE ? 2 : 0,
            (f, t) -> {
                List<ServerPlayer> through = ringed(f, t);
                f.blurPoints.clear();
                Vec3 from = feet(f);
                f.blurPoints.add(from);
                for (int k = 0; k < SylarGeometry.BLUR_LEGS; k++) {
                    Vec3 at = floor(f, through.get(k % through.size()).position());
                    Vec3 dir = SylarEntity.flat(at.subtract(from));
                    if (at.distanceToSqr(from) < 4) dir = new Vec3(-dir.z, 0, dir.x);
                    Vec3 end = at.add(dir.scale(3));
                    if (end.distanceTo(from) > BLUR_LENGTH) end = from.add(end.subtract(from).normalize().scale(BLUR_LENGTH));
                    end = floor(f, end);
                    f.blurPoints.add(end);
                    from = end;
                }
                for (int k = 0; k < SylarGeometry.BLUR_LEGS; k++)
                    SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_BLUR_MARK, f.blurPoints.get(k), f.blurPoints.get(k + 1), 1, null, 0, k);
                f.sound(feet(f), SoundEvents.TRIDENT_RIPTIDE_1.value(), 1.0F, 1.6F);
                return true;
            },
            NOTHING,
            f -> { f.blurLeg = 0; f.blurTick = 0; f.hit.clear(); },
            NOTHING);

    /**
     * The Light at 6:14 (phase 3): he rises and burns everyone who can see him; only a wall saves you. If he never saw Ted's
     * light, the frozen fireball over ground zero brightens instead, and its glare comes down the avenue onto Primatech's
     * forecourt: it burns everyone there it can see, so the cover is any wall between you and the fireball.
     */
    static final Move LIGHT = new Move("light", Pose.RAISED, LIGHT_WINDUP, 460, true, true,
            (f, t, d) -> f.phase == 3 ? 6 : 0,
            (f, t) -> {
                f.breath = f.level.getServer() == null || !SylarData.holds(f.level.getServer(), ModAbilities.RADIATION_ID);
                if (f.breath) {
                    Vec3 ball = fireball();
                    SetPiecePayload.send(f.level, Piece.SYLAR_LIGHT_MARK, FrozenCityGeometry.anchor(3), ball, 1, null);
                    f.sound(ball, SoundEvents.BLAZE_SHOOT, 2.0F, 0.4F);
                    for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.breath");
                } else {
                    Vec3 c = feet(f);
                    f.hoverY = c.y + LIGHT_RISE;
                    f.sylar.setNoGravity(true);
                    SetPiecePayload.send(f.level, Piece.SYLAR_LIGHT_MARK, c, c.add(0, LIGHT_RISE + 1.6, 0), 1, f.sylar);
                    f.sound(c, SoundEvents.BEACON_POWER_SELECT, 1.6F, 0.5F);
                    for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.warn.light");
                }
                return true;
            },
            NOTHING,
            f -> {
                Vec3 eye = f.breath ? fireball() : f.sylar.getEyePosition();
                Vec3 centre = f.breath ? FrozenCityGeometry.anchor(3) : feet(f);
                SetPiecePayload.send(f.level, Piece.SYLAR_LIGHT, eye, centre, 1, f.breath ? null : f.sylar);
                double reach = f.breath ? LIGHT_REACH + 30 : LIGHT_REACH + 8;
                for (LivingEntity foe : f.foes(centre, reach)) {
                    // The fireball is far off over ground zero: what counts is whether it can see you, not how near it is.
                    if (!f.breath && foe.distanceToSqr(eye) > reach * reach || !SylarMoves.seenFrom(f.level, f.sylar, eye, foe)) continue;
                    hit(f, foe, FrozenCityGeometry.LIGHT + foe.getMaxHealth() * LIGHT_SHARE / (power(f.phase) * BossScaling.blowScale(f.average)), true);
                    foe.igniteForSeconds(5);
                }
                CameraShakePayload.sendAround(f.level, centre, 64, 1.0F, 24);
                f.sound(centre, SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.4F);
                f.sound(centre, SoundEvents.BEACON_ACTIVATE, 2.0F, 0.5F);
                descend(f);
                FrozenCityFight.spend(f);
                for (ServerPlayer p : f.party) SylarVoice.say(p, f.breath ? "story.heroesevolved.sylar.city.breath" : "story.heroesevolved.sylar.city.light");
            },
            f -> descend(f));

    private static void descend(Fight f) { f.hoverY = Double.NaN; f.sylar.setNoGravity(false); }

    /** Every move, in the order the docs list them. */
    static final List<Move> ALL = java.util.stream.Stream.concat(FrozenCityBlade.ALL.stream(),
            java.util.stream.Stream.of(BLADE, SMOKE, TORN, HURL, REEL, LATTICE, ICEFALL, FAULT, RESONANCE, REACH, ROOF, HAND, BLUR, THROW, LIGHT)).toList();

    static @Nullable Move byId(String id) {
        for (Move m : ALL) if (m.id().equals(id)) return m;
        return null;
    }

    static List<String> ids() { return ALL.stream().map(Move::id).toList(); }

    /** Moves he can make from a roof: the far ones. */
    private static final Set<Move> FROM_A_ROOF = Set.of(HURL, LATTICE, ICEFALL, REEL);

    // ------------------------------------------------------------------
    // Choosing, winding up, landing
    // ------------------------------------------------------------------

    /**
     * His choice. Whom: anyone lifting a friend; whoever keeps landing the same trick; the holder, for the line; anyone
     * standing still; otherwise whoever is weakest, nearest first. What: by how far off they are (close, mid, far, high),
     * never the same move twice, each move's own cooldown, weighted. After two gifts running he wants his sword; out of a
     * string he cut short, or a hop back, he wants anything but.
     */
    static void choose(Fight f, List<ServerPlayer> fighters) {
        ServerPlayer target = target(f, fighters);
        if (target == null) return;
        double d = target.distanceTo(f.sylar);
        boolean dampened = Dampening.dampened(f.sylar);
        int sum = 0;
        int[] weights = new int[ALL.size()];
        for (int i = 0; i < ALL.size(); i++) {
            Move m = ALL.get(i);
            if (m.id().equals(f.last) || f.ready.getOrDefault(m.id(), 0) > f.ticks) continue;
            if (dampened && m.gift()) continue;
            if (f.perch != null && !FROM_A_ROOF.contains(m)) continue;
            int w = Math.max(0, m.want().of(f, target, d));
            boolean sword = FrozenCityBlade.owns(m) || m == BLADE;
            if (f.chained) w = sword && m != FrozenCityBlade.DRAWN && m != FrozenCityBlade.SECOND_CUT ? 0 : w * 2;
            else if (f.spells >= 2 && w > 0) w = sword ? w * 3 : Math.max(1, w / 2);
            weights[i] = w;
            sum += w;
        }
        f.chained = false;
        if (sum <= 0) { f.rest = 10; return; }
        int roll = f.level.random.nextInt(sum);
        for (int i = 0; i < ALL.size(); i++) {
            roll -= weights[i];
            if (roll < 0) {
                if (!start(f, ALL.get(i), target)) { f.ready.put(ALL.get(i).id(), f.ticks + 40); f.rest = 5; }
                return;
            }
        }
    }

    private static @Nullable ServerPlayer target(Fight f, List<ServerPlayer> fighters) {
        if (fighters.isEmpty()) return null;
        for (ServerPlayer p : fighters) if (FrozenCityFight.lifting(f, p)) return p;
        if (f.greedy != null && fighters.contains(f.greedy)) return f.greedy;
        if (f.punish != null && fighters.contains(f.punish)) return f.punish;
        for (ServerPlayer p : fighters) if (FrozenCityFight.stillFor(f, p) >= 60 && p.distanceTo(f.sylar) <= FAR) return p;
        ServerPlayer best = null;
        double score = Double.MAX_VALUE;
        for (ServerPlayer p : fighters) {
            double s = p.getHealth() / Math.max(1, p.getMaxHealth()) * 30 + p.distanceTo(f.sylar);
            if (s < score) { score = s; best = p; }
        }
        return best;
    }

    /** Starts {@code move} at {@code target}: its mark goes down now, fixed where it is. False if it couldn't. */
    static boolean start(Fight f, Move move, ServerPlayer target) {
        f.focus = target;
        f.castWindup = move.windup();
        f.casting = move;
        f.castAge = 0;
        f.sylar.getNavigation().stop();
        f.sylar.getLookControl().setLookAt(target, 30, 30);
        if (!move.start().run(f, target)) {
            f.casting = null;
            return false;
        }
        if (!FrozenCityBlade.owns(move)) {
            if (move == BLADE || move == SMOKE) f.spells = 0; else f.spells++;
            if (move != BLADE) f.sylar.swing(FrozenCityFight.shape(move.pose()), f.castWindup);
        }
        f.last = move.id();
        f.ready.put(move.id(), f.ticks + move.cooldown());
        FrozenCityFight.state(f);
        return true;
    }

    /** A tick of the windup: he holds still, facing whoever it is for, until the mark seats and the move lands. */
    static void tickCast(Fight f) {
        Move move = f.casting;
        if (move == null) return;
        if (move.gift() && Dampening.dampened(f.sylar)) {
            // An Ability Dampener round: the gift goes out of his hands mid-windup.
            cancel(f);
            f.rest = 10;
            f.sound(feet(f), SoundEvents.BEACON_DEACTIVATE, 1.2F, 0.8F);
            return;
        }
        f.sylar.getNavigation().stop();
        if (move != BLADE && !FrozenCityBlade.owns(move)) FrozenCityBlade.turn(f, f.focus, 14);
        f.castAge++;
        move.pulse().run(f);
        if (f.casting != move) return; // the pulse broke it off (a cut line)
        if (f.castAge < f.castWindup) return;
        f.casting = null;
        move.land().run(f);
        if (f.casting != null) return; // it chained into another (the Blade out of the smoke)
        if (f.focus == f.punish) f.punish = null;
        if (f.holdSwing < f.ticks) f.holdSwing = f.ticks + 9;
        f.rest = f.chained ? 3 : FrozenCityGeometry.rest(f.phase, f.level.random);
        // Cornered, he chains: two gifts in five are followed by another move after a quarter of a second.
        if (f.phase == 3 && !FrozenCityBlade.owns(move) && f.level.random.nextInt(5) < 2) f.rest = 5;
        FrozenCityFootwork.fresh(f);
    }

    /** The move winding up is broken off: whatever it started is put away. */
    static void cancel(Fight f) {
        Move move = f.casting;
        f.casting = null;
        f.castAge = 0;
        if (move != null) move.cancel().run(f);
        f.flights.removeIf(flight -> {
            if (!flight.cast) return false;
            flight.slab.discard();
            return true;
        });
        f.reaching = false;
        if (!Double.isNaN(f.hoverY)) descend(f);
    }

    // ------------------------------------------------------------------
    // What is still landing after a windup
    // ------------------------------------------------------------------

    static void tickLanding(Fight f) {
        FrozenCityBlade.tickWaiting(f);
        tickFlights(f);
        tickShell(f);
        tickRing(f);
        tickHand(f);
        tickBlur(f);
        tickReel(f);
        tickThrow(f);
        tickLeap(f);
        tickPerch(f);
        tickHover(f);
    }

    /** Everything still landing is put away (a phase change, the pin, the end). */
    static void clearLanding(Fight f) {
        FrozenCityBlade.clear(f);
        f.waiting.clear();
        f.recover = 0;
        f.chained = false;
        f.greedy = null;
        f.flights.forEach(flight -> flight.slab.discard());
        f.flights.clear();
        discardShell(f);
        f.ringAge = -1; f.handAge = -1; f.blurLeg = -1; f.throwAge = -1; f.thrown = null; f.reelAge = -1; f.reeled = null;
        f.leap = -1; f.perch = null; f.perchAge = -1; f.dropping = -1;
        f.reaching = false;
        descend(f);
    }

    private static void tickFlights(Fight f) {
        for (Flight flight : List.copyOf(f.flights)) {
            flight.age++;
            Vec3 middle;
            if (flight.age <= flight.lift) {
                // Torn loose: it shudders and turns where it hung.
                double k = flight.age / (double) Math.max(1, flight.lift);
                middle = flight.from.add(Math.sin(flight.age * 2.1) * 0.08, k * 0.8, Math.cos(flight.age * 1.7) * 0.08);
            } else {
                double k = Math.min(1, (flight.age - flight.lift) / (double) Math.max(1, flight.total - flight.lift));
                double e = k * k;
                Vec3 start = flight.from.add(0, flight.lift > 0 ? 0.8 : 0, 0);
                middle = start.lerp(flight.to, e).add(0, Math.sin(k * Math.PI) * 2.5, 0);
            }
            flight.slab.at(middle);
            if (flight.age >= flight.total) {
                f.flights.remove(flight);
                flight.slab.discard();
                flight.land.run();
            }
        }
    }

    private static void tickShell(Fight f) {
        if (f.casting == TORN) return; // its pulse moves them in
        if (f.shellAge < 0) {
            if (!f.shell.isEmpty()) discardShell(f);
            return;
        }
        f.shellAge++;
        orbit(f, 1);
        if (f.shellAge >= SHELL_TICKS) throwShell(f);
    }

    private static void tickRing(Fight f) {
        if (f.ringAge < 0) return;
        double before = SylarGeometry.ringRadius(f.ringAge), after = SylarGeometry.ringRadius(++f.ringAge);
        Vec3 c = f.ringCenter;
        for (LivingEntity foe : f.foes(c, after + 1)) {
            double d = Math.hypot(foe.getX() - c.x, foe.getZ() - c.z);
            if (f.hit.contains(foe.getUUID()) || d > after + 0.4 || d < before - 0.4) continue;
            f.hit.add(foe.getUUID());
            double up = foe.getY() - c.y;
            if (up > SylarGeometry.JUMP_CLEAR && up < SylarGeometry.REEL_HEIGHT) continue;
            hit(f, foe, FrozenCityGeometry.RING, true);
            SylarEntity.push(foe, SylarEntity.flat(foe.position().subtract(c)).scale(0.9).add(0, 0.3, 0));
        }
        if (before > RING_MAX) f.ringAge = -1;
    }

    private static void tickHand(Fight f) {
        if (f.handAge < 0) return;
        double prev = SylarGeometry.handAngle(f.handStart, f.handAge, HAND_SWEEP), cur = SylarGeometry.handAngle(f.handStart, ++f.handAge, HAND_SWEEP);
        Vec3 c = f.handCenter;
        for (LivingEntity foe : f.foes(c, HAND_OUTER + 1)) {
            if (f.hit.contains(foe.getUUID())) continue;
            double dx = foe.getX() - c.x, dz = foe.getZ() - c.z, r = Math.hypot(dx, dz);
            if (r < SylarGeometry.HAND_INNER - 0.3 || r > HAND_OUTER + 0.8 || foe.getY() - c.y > SylarGeometry.JUMP_CLEAR || foe.getY() < c.y - 2) continue;
            double margin = SylarGeometry.HAND_REACH / Math.max(1, r);
            double g = SylarGeometry.angleOf(dx, dz);
            double from = prev - margin, span = cur - prev + 2 * margin;
            double rel = ((g - from) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI);
            if (rel > span) continue;
            f.hit.add(foe.getUUID());
            hit(f, foe, FrozenCityGeometry.HAND, true);
            if (foe.isAlive() && !f.kneels(foe) && !(foe instanceof ServerPlayer p && dodged(p) == 0)) foe.igniteForSeconds(4);
        }
        if (f.handAge >= SylarGeometry.HAND_TICKS) f.handAge = -1;
    }

    private static void tickBlur(Fight f) {
        if (f.blurLeg < 0) return;
        Vec3 a = f.blurPoints.get(f.blurLeg), b = f.blurPoints.get(f.blurLeg + 1);
        if (f.blurTick == 0) SetPiecePayload.send(f.level, Piece.SYLAR_BLUR, a, b, 1, f.sylar);
        Vec3 before = feet(f);
        Vec3 want = a.lerp(b, (f.blurTick + 1) / (double) SylarGeometry.BLUR_LEG);
        Vec3 to = SpeedService.swept(f.sylar, want.subtract(before));
        f.sylar.teleportTo(to.x, to.y, to.z);
        f.sylar.getLookControl().setLookAt(b.x, b.y + 1.5, b.z);
        for (LivingEntity foe : f.foes(to, SylarGeometry.BLUR_REACH + 2)) {
            if (f.hit.contains(foe.getUUID()) || Math.abs(foe.getY() - to.y) > 2.5 || FrozenCityGeometry.flatDistance(foe.position(), before, to) > SylarGeometry.BLUR_REACH) continue;
            f.hit.add(foe.getUUID());
            hit(f, foe, FrozenCityGeometry.BLUR, false);
            SylarEntity.push(foe, SylarEntity.flat(b.subtract(a)).scale(0.7).add(0, 0.3, 0));
        }
        if (++f.blurTick >= SylarGeometry.BLUR_LEG) {
            f.blurTick = 0;
            f.hit.clear();
            if (++f.blurLeg >= SylarGeometry.BLUR_LEGS) f.blurLeg = -1;
            f.sound(to, SoundEvents.TRIDENT_RIPTIDE_2.value(), 0.9F, 1.5F);
        }
    }

    private static void tickReel(Fight f) {
        if (f.reelAge < 0) return;
        ServerPlayer t = f.reeled;
        if (t == null || !t.isAlive() || t.level() != f.level || f.kneels(t)) { f.reelAge = -1; f.reeled = null; return; }
        Vec3 front = floor(f, feet(f).add(SylarEntity.flat(t.position().subtract(feet(f))).scale(2.5)));
        double k = Math.min(1, ++f.reelAge / (double) SylarGeometry.REEL_PULL);
        Vec3 at = f.reelFrom.lerp(front, k).add(0, Math.sin(k * Math.PI) * 1.2, 0);
        SylarMoves.place(t, at);
        t.setDeltaMovement(Vec3.ZERO);
        if (f.reelAge >= SylarGeometry.REEL_PULL) {
            hit(f, t, FrozenCityGeometry.REEL, false);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
            CameraShakePayload.sendAround(f.level, at, 16, 0.4F, 6);
            f.sound(at, SoundEvents.ANVIL_LAND, 0.6F, 0.7F);
            f.reelAge = -1;
            f.reeled = null;
        }
    }

    /** Thrown down the lane: carried along it, and if a wall stops them, it bursts and they take the rest. */
    private static void tickThrow(Fight f) {
        if (f.throwAge < 0) return;
        ServerPlayer t = f.thrown;
        if (t == null || !t.isAlive() || t.level() != f.level || f.kneels(t)) { f.throwAge = -1; f.thrown = null; return; }
        double step = THROW_LENGTH / THROW_TICKS;
        Vec3 want = f.throwDir.scale(step).add(0, f.throwAge < THROW_TICKS / 2 ? 0.12 : -0.05, 0);
        Vec3 to = SpeedService.swept(t, want);
        double moved = Math.hypot(to.x - t.getX(), to.z - t.getZ());
        SylarMoves.place(t, to);
        t.setDeltaMovement(Vec3.ZERO);
        t.fallDistance = 0;
        f.throwAge++;
        if (moved < step * 0.5) {
            // A wall: it bursts, and they take the rest of the blow.
            Vec3 wall = to.add(f.throwDir.scale(0.9)).add(0, 1, 0);
            FrozenCityFight.breakWall(f, BlockPos.containing(wall), 1);
            hit(f, t, FrozenCityGeometry.THROWN_INTO_WALL, false);
            SetPiecePayload.send(f.level, Piece.SYLAR_IMPACT, wall, wall.add(0, 1, 0), 1.5F, null);
            CameraShakePayload.sendAround(f.level, wall, 24, 0.6F, 10);
            f.sound(wall, SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.7F);
            f.sound(wall, SoundEvents.DEEPSLATE_BREAK, 1.6F, 0.6F);
            f.throwAge = -1;
            f.thrown = null;
            return;
        }
        if (f.throwAge >= THROW_TICKS) { f.throwAge = -1; f.thrown = null; }
    }

    /** The leap to a roof: an arc through the air, then he stands up there. */
    private static void tickLeap(Fight f) {
        if (f.leap < 0) return;
        int total = 16;
        double k = Math.min(1, ++f.leap / (double) total);
        Vec3 at = f.leapFrom.lerp(f.leapTo, k).add(0, Math.sin(k * Math.PI) * 4, 0);
        f.sylar.teleportTo(at.x, at.y, at.z);
        f.sylar.setDeltaMovement(Vec3.ZERO);
        if (f.leap >= total) {
            f.leap = -1;
            f.perch = f.leapTo;
            f.perchAge = 0;
            f.perchDown = 0;
            f.sylar.setNoGravity(false);
            f.sound(at, SoundEvents.ANVIL_LAND, 0.5F, 0.8F);
            for (ServerPlayer p : f.party) SylarVoice.warn(p, "story.heroesevolved.sylar.city.warn.roof");
        }
    }

    /** Up on his roof: knocked off it is brought down; eight seconds up there and he steps down through the smoke. */
    private static void tickPerch(Fight f) {
        if (f.dropping >= 0) {
            // Falling from his roof: he crashes where he lands.
            if (f.sylar.onGround() || ++f.dropping > 60) {
                f.dropping = -1;
                FrozenCityFight.crash(f, null);
            }
            return;
        }
        if (f.perch == null) return;
        f.perchAge++;
        Vec3 at = feet(f);
        if (Math.hypot(at.x - f.perch.x, at.z - f.perch.z) > 2.5 || at.y < f.perch.y - 2) {
            bringDown(f);
            return;
        }
        if (f.perchAge >= PERCH_TICKS && f.casting == null) {
            f.perch = null;
            f.perchAge = -1;
            // Down on the avenue, at its end nearest the holder if one holds the moment.
            Vec3 down = FrozenCityGeometry.anchor(2);
            ServerPlayer holder = f.holder();
            if (holder != null) down = FrozenCityGeometry.edgeToward(2, holder.position());
            FrozenCityFight.smokeStep(f, floor(f, down.add(0, 3, 0)));
        }
    }

    /** Rising for the light, or settling after it. */
    private static void tickHover(Fight f) {
        if (Double.isNaN(f.hoverY)) return;
        double dy = f.hoverY - f.sylar.getY();
        f.sylar.setDeltaMovement(0, Math.clamp(dy * 0.25, -0.4, 0.4), 0);
        f.sylar.hurtMarked = true;
    }
}
