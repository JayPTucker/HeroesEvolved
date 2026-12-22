package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Open Hand: every strike is a touch, and never a fist. The heel of the palm, the back of the hand across the jaw, then
 * both palms low with everything behind them, which leave a print for nothing. The dodge is Inside: everyone else steps
 * back from a blade; this steps in along the arm that is swinging it, and out behind. The counter is a hand trailed all
 * the way down that arm.
 */
public final class OpenHandStyle extends ComboStyle {
    public static final OpenHandStyle STYLE = new OpenHandStyle();
    /** A blow met within this many ticks of slipping in counts as a full print. */
    private static final int WELL_TIMED = 5;
    private final Map<UUID, Long> slipped = new HashMap<>();

    private OpenHandStyle() { super(NewPowers.ENTROPY, "entropy.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && !TakenApart.waiting(p) && Casts.running(p, HandItOn.Walk.class) == null; }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        Dust.stir(p);
        boolean scrap = EntropyService.flagged(p, EntropyService.SCRAP);
        Spoils.Spoil piece = move == Move.FINISHER || loaded ? Spoils.spend(p) : null;
        double reach = scrap || piece != null ? 4.2 : 3.2;
        LivingEntity foe = loaded && f.marked() != null && f.marked().distanceTo(p) < 6 ? f.marked() : StyleHits.aimed(p, reach, .7);
        ArmPose pose = switch (move) { case LEAD -> ArmPose.ENT_HEEL; case REAR -> ArmPose.ENT_BACKHAND; case FINISHER -> ArmPose.ENT_PALMS; case LOW -> ArmPose.ENT_LOW; };
        pose(p, scrap && move != Move.LOW ? move == Move.LEAD ? ArmPose.ENT_CUT : ArmPose.ENT_BACKHAND : pose, move == Move.FINISHER ? 14 : 10);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .6F, move == Move.FINISHER ? .6F : .9F);
        if (foe == null) return;
        Vec3 c = Casts.centre(foe), at = c.add(p.getEyePosition().subtract(c).normalize().scale(foe.getBbWidth() * .5));
        double damage = switch (move) { case LEAD -> .7 + .1 * level; case REAR -> .75 + .12 * level; case FINISHER -> 1.2 + .2 * level; case LOW -> 1.2 + .2 * level; };
        if (loaded) damage *= 1.8;
        if (scrap) damage += 1.5 + .2 * level;
        if (piece != null) { damage += 3 + .4 * level; StyleHits.sound(p, at, SoundEvents.ITEM_BREAK, 1, .7F); }
        EntropyService.show(p, Piece.ENT_KNOCK, at, c, move == Move.FINISHER ? 1.1 : .6, foe);
        // A touch hurries whatever is already going on there.
        Places.Body b = Places.of(foe);
        if (b != null) for (int i = 0; i < 4; i++) if (b.state[i] == Places.GOING) b.done[i] = Math.min(1, b.done[i] + .12);
        if (scrap && Places.ages(p, foe) && (b == null || b.count(Places.GOING) == 0)) Places.print(p, foe, EntropyService.on(foe, p.getEyePosition(), p.getLookAngle()).place(), Places.How.TOUCH);
        if (move == Move.FINISHER) { Handprint.print(p, foe, Place.CHEST, at, Places.How.TOUCH); Casts.move(foe, StyleHits.level(p).scale(.75).add(0, .22, 0)); }
        if (move == Move.LOW) {
            if (Places.ages(p, foe) && b != null && b.state[Place.LEGS.ordinal()] < Places.OLD) { b.done[Place.LEGS.ordinal()] = Math.min(1, b.done[Place.LEGS.ordinal()] + .3); }
            Casts.move(foe, StyleHits.right(StyleHits.level(p)).scale(-.25).add(0, .08, 0));
        }
        Vec3 stood = foe.getDeltaMovement();
        StyleHits.hurt(p, foe, (float) damage);
        // A hand laid on, not a blow: they are still there for the next one. Only the last of them sends anyone back.
        if (move != Move.FINISHER) Casts.move(foe, new Vec3(stood.x * .5 + StyleHits.level(p).x * .06, Math.min(.06, Math.max(0, stood.y)), stood.z * .5 + StyleHits.level(p).z * .06));
        StyleHits.sound(p, at, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, .7F);
    }

    /** Whoever is in front, near enough to slip inside of. */
    private static LivingEntity ahead(ServerPlayer p) {
        LivingEntity best = null; double least = 4.6 * 4.6;
        Vec3 way = StyleHits.level(p);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 4.8)) {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.lengthSqr() < least && to.normalize().dot(way) > .35) { least = to.lengthSqr(); best = t; }
        }
        return best;
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        Dust.stir(p);
        slipped.put(p.getUUID(), now(p));
        LivingEntity foe = dodge == Dodge.BACK ? null : ahead(p);
        Press.dodge(p, null);
        if (foe == null) {
            StyleMotion.dash(p, direction.scale(special ? .62 : .56), .1, 5, 8, false, false);
            pose(p, ArmPose.ENT_INSIDE, 10);
        } else {
            Casts.start(new Inside(p, foe, dodge == Dodge.LEFT ? -1 : dodge == Dodge.RIGHT ? 1 : p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 1 : -1));
            pose(p, ArmPose.ENT_INSIDE, 14);
        }
        StyleHits.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), .9F, .7F);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, .5F, .7F);
    }

    /** Toward the blow, under the arm, and out behind it: a bend round one shoulder, up to four blocks. */
    static final class Inside extends Casts.Cast {
        private static final int TICKS = 7;
        private final Vec3 from, by, to;
        Inside(ServerPlayer p, LivingEntity foe, double side) {
            super(p, NewPowers.ENTROPY);
            from = p.position();
            Vec3 way = foe.position().subtract(from).multiply(1, 0, 1);
            way = way.lengthSqr() < 1e-3 ? StyleHits.level(p) : way.normalize();
            double wide = foe.getBbWidth() * .5;
            by = foe.position().add(StyleHits.right(way).scale(side * (wide + .62)));
            to = foe.position().add(way.scale(wide + 1.1)).add(StyleHits.right(way).scale(side * .35));
        }
        private Vec3 along(double t) { double u = 1 - t; return from.scale(u * u).add(by.scale(2 * u * t)).add(to.scale(t * t)); }
        @Override protected boolean tick() {
            double a = (age - 1) / (double) TICKS, b = age / (double) TICKS;
            Vec3 step = along(b).subtract(along(a));
            StyleMotion.push(p, new Vec3(step.x, p.onGround() ? -.08 : Math.min(0, p.getDeltaMovement().y), step.z));
            p.resetFallDistance();
            if (age < TICKS) return true;
            StyleMotion.push(p, step.scale(.3));
            return false;
        }
    }

    @Override protected int evadeTicks(boolean special) { return EVADE_TICKS + 1; }

    /** A hand trailed all the way along that arm. The next thing it does with it is the last. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        pose(p, ArmPose.ENT_ALONG, 14);
        if (foe != null && foe.distanceTo(p) < 7) {
            boolean well = now(p) - slipped.getOrDefault(p.getUUID(), -1000L) <= WELL_TIMED;
            Vec3 at = Casts.centre(foe).add(0, foe.getBbHeight() * .15, 0);
            EntropyService.show(p, Piece.ENT_PRINT, at, p.getEyePosition(), 1, foe);
            EntropyService.after(p, 2, () -> {
                if (!foe.isAlive() || !Places.ages(p, foe)) return;
                if (well) { Places.print(p, foe, Place.HOLDS, Places.How.TOUCH); Places.ripen(p, foe, Place.HOLDS); }
                else if (!Places.any(foe)) { Places.print(p, foe, Place.HOLDS, Places.How.FINGERTIP); }
                EntropyNodes.brittle(foe);
            });
            StyleHits.sound(p, at, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1, .6F);
            if (well) { say(p, "entropy.heroesevolved.counter_well"); return; }
        }
        say(p, "entropy.heroesevolved.counter");
    }

    @Override public void forget(ServerPlayer p) { super.forget(p); slipped.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); slipped.clear(); }
}
