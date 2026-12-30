package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.gifted.GuardGeometry;
import com.jayptucker.heroesevolved.gifted.GuardGeometry.Kind;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Likewise: the last guard they saw. Whatever power it was, it's one of a few sorts (gifted/GuardGeometry): something solid in the way,
 * something all round them, a step aside, a hand that catches it, a burst that throws them back, or a wound that closes. Nothing to copy, and it's both their arms.
 */
public final class Likewise {
    /** How long it stands after a tap, how long at most, and how much it'll stop before it breaks. */
    public static final int STANDS = 50, STANDS_MOST = 300;
    /** What each second of holding it costs. */
    static final double HOLDING = 4;
    /** The most of a blow that's given back at once, and with Right Back all of them. */
    static final float BACK = 10, ALL_BACK = 30;
    /** How far in front of them it stands, and how near a friend has to be for there to be room for two. */
    public static final double OUT = 1.1, ROOM = 3;

    /** The last guard each of them saw: whose power it was, or null for a plain shield. */
    record Saw(ResourceLocation power, Entity who, long at) {}
    private static final Map<UUID, Saw> SAW = new HashMap<>();
    /** The last blow that got to them, or to a friend beside them. */
    private record Blow(LivingEntity by, float hard, DamageSource how, long at) {}
    private static final Map<UUID, Blow> BLOWS = new HashMap<>();
    private Likewise() {}

    /** What sort of guard {@code power}'s is, for a mimic: the gifted ones' own, and the new world's by what it's most like. */
    static Kind kind(ResourceLocation power) {
        if (power == null) return Kind.WALL;
        Kind known = GuardGeometry.kind(power);
        if (known != null) return known;
        if (power.equals(NewPowers.AURORA) || power.equals(NewPowers.HEAVYWEIGHT)) return Kind.CATCH;
        if (power.equals(NewPowers.SUNBORN) || power.equals(NewPowers.ENTROPY)) return Kind.BURST;
        if (power.equals(NewPowers.OVERGROWTH) || power.equals(NewPowers.MIRAGE)) return Kind.WALL;
        return Kind.ASIDE;
    }
    /** {@code who} has just put up a guard, of {@code power}'s or a plain one: whoever saw it can. */
    public static void guarded(LivingEntity who, ResourceLocation power) {
        if (who.level().isClientSide || who.level().getServer() == null) return;
        for (ServerPlayer p : who.level().getEntitiesOfClass(ServerPlayer.class, who.getBoundingBox().inflate(Glimpses.RANGE), q -> q != who && MimicMoves.mine(q) && MimicMoves.sees(q, who)))
            SAW.put(p.getUUID(), new Saw(power, who, Glimpses.now(p)));
    }
    static Saw saw(ServerPlayer p) { return SAW.get(p.getUUID()); }
    /** The guard they'd put up now: the last they saw; or whoever they were last's; or both their arms. */
    private static ResourceLocation which(ServerPlayer p) {
        Saw s = SAW.get(p.getUUID());
        if (s != null) return s.power;
        MimicryService.Imprint i = MimicryService.lendable(p);
        return i == null ? null : i.power();
    }

    static boolean can(ServerPlayer p, Press how) {
        if (how == Press.DODGE) return blow(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nothing_to_give_back");
        if (how == Press.SNEAK) return learnedFrom(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.no_friend");
        return true;
    }
    private static Blow blow(ServerPlayer p) { Blow b = BLOWS.get(p.getUUID()); return b != null && Glimpses.now(p) - b.at <= 100 && b.by.isAlive() && b.by.level() == p.level() ? b : null; }
    /** Whoever they learned it from, if they're a friend and near, or else the nearest friend there is. */
    private static LivingEntity learnedFrom(ServerPlayer p) {
        Saw s = SAW.get(p.getUUID());
        return s != null && s.who instanceof LivingEntity l && l.isAlive() && l.level() == p.level() && MimicMoves.friend(p, l) && l.distanceToSqr(p) < 400 ? l : MimicMoves.nearestFriend(p, 16);
    }
    /** Pressed again, it comes down (and with Right Back, whatever it stopped goes back). */
    static boolean again(ServerPlayer p) { Guard g = Casts.running(p, Guard.class); if (g == null || g.age < 8) return false; g.stop(); return true; }
    static boolean press(ServerPlayer p, Press how) {
        ResourceLocation power = which(p);
        boolean arms = power == null && SAW.get(p.getUUID()) == null;
        if (how == Press.DODGE) {
            Blow b = blow(p);
            if (b == null) return false;
            BLOWS.remove(p.getUUID());
            giveBack(p, b.by, Math.min(BACK, b.hard), b.how);
            return true;
        }
        Casts.stop(p, Guard.class);
        LivingEntity round = how == Press.SNEAK ? learnedFrom(p) : p;
        if (round == null) return false;
        Casts.start(new Guard(p, round, power, arms, how));
        MimicMoves.pose(p, arms ? ArmPose.MIMIC_BOTH_ARMS : ArmPose.MIMIC_GUARD, STANDS);
        MimicMoves.sound(p, round.position(), arms ? SoundEvents.ARMOR_EQUIP_LEATHER.value() : SoundEvents.SHIELD_BLOCK, 1, arms ? .9F : 1.3F);
        MetEveryone.did(p, .06);
        return true;
    }
    /** As whatever it was: an arrow goes back an arrow. */
    static void giveBack(ServerPlayer p, LivingEntity to, float hard, DamageSource how) {
        MimicMoves.pose(p, ArmPose.MIMIC_RETURN, 12);
        MimicMoves.show(p, Piece.MIMIC_RETURNS, MimicMoves.chest(p), Casts.centre(to), 1, p, to.getId());
        if (Casts.foe(p, to)) {
            StyleHits.hurt(p, to, hard);
            if (how != null && how.is(DamageTypeTags.IS_FIRE)) to.igniteForSeconds(3);
            if (how != null && how.is(DamageTypeTags.IS_FREEZING)) to.setTicksFrozen(Math.max(to.getTicksFrozen(), 200));
            StyleHits.away(to, p.position(), MimicMoves.forward(p), .6, .25);
        }
        MimicMoves.sound(p, to.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, .9F);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_HIT, 1, 1.5F);
    }

    /** One of them, up. */
    public static final class Guard extends Casts.Cast {
        final LivingEntity round;
        final ResourceLocation from;
        final Kind kind;
        final boolean arms;
        final Press how;
        private float left;
        private float stopped;
        private LivingEntity last;
        private DamageSource lastHow;
        private boolean held = true;
        private int until = STANDS;
        Guard(ServerPlayer p, LivingEntity round, ResourceLocation from, boolean arms, Press how) {
            super(p, ModAbilities.MIMICRY_ID);
            this.round = round; this.from = from; this.arms = arms; this.how = how;
            kind = arms ? Kind.WALL : kind(from);
            left = arms ? 6 + MimicMoves.tier(p) * 2 : 14 + MimicMoves.tier(p) * 6;
            draw();
        }
        /** Under their feet in the air, out ahead at a run, round whoever it's for, or in front. */
        private int where() { return how == Press.AIR ? 1 : how == Press.SPRINT ? 2 : kind == Kind.WALL && how != Press.SNEAK ? 0 : 3; }
        private void draw() { MimicMoves.show(p, Piece.MIMIC_GUARD, round.position(), round.position().add(round.getLookAngle()), arms ? .2 : 1 + MimicColors.index(from == null ? "empathic_mimicry" : from.getPath()), round, where() | kind.ordinal() << 4); }
        @Override protected boolean tick() {
            if (!round.isAlive() || round.level() != p.level()) return false;
            if (held && !Press.held(p, Move.LIKEWISE.key)) { held = false; until = Math.max(STANDS, age + 6); }
            if (held && age > Press.HOLD && !OverexertionService.drain(p, com.jayptucker.heroesevolved.ability.PowerBalance.drain("mimicry_likewise", HOLDING) / 20)) return false;
            if (age % 20 == 0) draw();
            if (age % 10 == 0 && (held || age + 10 < until)) MimicMoves.pose(p, arms ? ArmPose.MIMIC_BOTH_ARMS : ArmPose.MIMIC_GUARD, 14);
            if (how == Press.AIR && round == p) {
                // Something to stand on, for as long as it's there.
                if (p.getDeltaMovement().y < 0 || age < 3) StyleMotion.push(p, new Vec3(p.getDeltaMovement().x, p.isShiftKeyDown() ? -.15 : 0, p.getDeltaMovement().z));
                StyleMotion.cushion(p, 40);
                p.resetFallDistance();
                for (LivingEntity t : StyleHits.foes(p, p.position().add(0, -1, 0), 1.6)) if (age % 10 == 1) { StyleHits.hurt(p, t, 2 + MimicMoves.tier(p) * .5F); Casts.move(t, new Vec3(0, -.6, 0)); }
            }
            if (how == Press.SPRINT) for (LivingEntity t : StyleHits.foes(p, p.position().add(MimicMoves.forward(p).scale(OUT)).add(0, 1, 0), 1.5)) if (t.invulnerableTime <= 10) {
                StyleHits.hurt(p, t, 2 + MimicMoves.tier(p) * .6F);
                Casts.hurl(p, t, MimicMoves.forward(p).scale(1).add(0, .3, 0), 3);
            }
            for (Projectile shot : Shots.near(p, round.position().add(0, 1, 0), 2.6)) if (shot.tickCount > 1 && covers(round, shot.position())) {
                if (kind == Kind.CATCH || SkillTreeService.has(p, MimicSkills.RIGHT_BACK)) { Shots.turn(shot, shot.getOwner() != null ? shot.getOwner().getEyePosition().subtract(shot.position()) : shot.getDeltaMovement().scale(-1), p); Shots.counted(p, shot); }
                else { shot.setDeltaMovement(Vec3.ZERO); shot.discard(); }
                hit(3);
            }
            return age < STANDS_MOST && (held || age < until) && left > 0;
        }
        /** Whether something coming from {@code from} at {@code who} meets it first. */
        boolean covers(LivingEntity who, Vec3 from) {
            boolean theirs = who == round || SkillTreeService.has(p, MimicSkills.ROOM_FOR_TWO) && (who == p || MimicMoves.friend(p, who)) && who.distanceToSqr(round) <= ROOM * ROOM;
            if (!theirs) return false;
            if (where() == 3) return true;
            Vec3 d = from.subtract(who.position());
            if (where() == 1) return d.y < .8;
            Vec3 flat = d.multiply(1, 0, 1);
            return flat.lengthSqr() < 1e-4 || flat.normalize().dot(MimicMoves.forward(round)) > .15;
        }
        private void hit(float hard) {
            left -= hard;
            stopped += hard;
            MimicMoves.show(p, Piece.MIMIC_GUARDED, round.position(), round.position(), 1, round, where());
            MimicMoves.sound(p, round.position(), SoundEvents.SHIELD_BLOCK, 1, 1.2F);
        }
        /** What's left of a blow that has met it. */
        float stops(LivingEntity who, DamageSource source, float amount) {
            Vec3 from = source.getSourcePosition();
            if (from == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || left <= 0 || !covers(who, from)) return amount;
            float takes = Math.min(amount, left);
            if (arms) takes *= .5F;
            hit(takes);
            if (source.getEntity() instanceof LivingEntity by) { last = by; lastHow = source; }
            if (kind == Kind.BURST && source.getEntity() instanceof LivingEntity by && Casts.foe(p, by)) StyleHits.away(by, round.position(), MimicMoves.forward(p), 1, .35);
            if (kind == Kind.HEAL && !(who instanceof LivingEntity l && l.getHealth() >= l.getMaxHealth())) who.heal(takes * .4F);
            if (kind == Kind.ASIDE && who == p) StyleMotion.push(p, MimicMoves.forward(p).yRot((float) (p.getRandom().nextBoolean() ? Math.PI / 2 : -Math.PI / 2)).scale(.45));
            return amount - takes;
        }
        @Override protected void end() {
            MimicMoves.show(p, Piece.MIMIC_GUARD_OVER, round.position(), round.position(), left <= 0 ? 1 : .2, round, where());
            if (left <= 0) MimicMoves.sound(p, round.position(), SoundEvents.SHIELD_BREAK, 1, 1);
            if (last == null || !last.isAlive() || last.level() != p.level() || !p.isAlive()) return;
            // Caught, it goes back. Right Back: all of it does.
            boolean all = SkillTreeService.has(p, MimicSkills.RIGHT_BACK);
            if (all || kind == Kind.CATCH) giveBack(p, last, Math.min(all ? ALL_BACK : BACK, stopped), lastHow);
        }
    }

    /** Whatever's between {@code who} and this blow takes what it can of it. */
    static float stops(LivingEntity who, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return amount;
        for (Guard g : Casts.all(Guard.class)) if (g.level == who.level() && amount > 0) amount = g.stops(who, source, amount);
        return amount;
    }
    /** A blow has got to somebody: whoever has this power, and is it or is beside it, could give it back. */
    static void struck(LivingEntity who, DamageSource source, float hard) {
        if (!(source.getEntity() instanceof LivingEntity by) || by == who || hard <= 0) return;
        if (who instanceof ServerPlayer p && MimicryService.isMimic(p)) BLOWS.put(p.getUUID(), new Blow(by, hard, source, Glimpses.now(p)));
    }
    static void forget(ServerPlayer p) { SAW.remove(p.getUUID()); BLOWS.remove(p.getUUID()); }
    static void clear() { SAW.clear(); BLOWS.clear(); }
}
