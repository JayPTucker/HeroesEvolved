package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;

/**
 * Grappler style: every strike ends with your hands on somebody. A forearm across the chest, a shoulder in under the
 * ribs, and both arms round, up, over and down. Loaded, it is fought with whatever is on your shoulder. The dodge goes
 * down beneath the blow and up behind whoever threw it; past four weights nobody dodges, they lean in and take it.
 */
public final class GrapplerStyle extends ComboStyle {
    public static final GrapplerStyle STYLE = new GrapplerStyle();
    /** Asked for a dodge that is about to be a lean. */
    private boolean leaning;

    private GrapplerStyle() { super(NewPowers.HEAVYWEIGHT, "heavyweight.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) {
        return super.canFight(p) && !WholeHouse.busy(p) && !Weights.WEIGHTS.spent(p) && (Load.heldBy(p) == null || Load.heldBy(p).kind == Load.Kind.FRIEND)
                && Casts.running(p, Barge.Charge.class) == null && Casts.running(p, Hurl.Whirl.class) == null;
    }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        Load.Held tool = Load.tool(p);
        double weight = Load.weight(p), strong = (loaded ? 2 : 1) * (1 + BLOW * weight);
        if (tool != null) { club(p, tool, move, level, strong, weight); return; }
        switch (move) {
            case LEAD -> blow(p, ArmPose.HEAVY_FOREARM, 10, (.75 + .12 * level) * strong, StyleHits.level(p).scale(.3 * HeavyweightService.shove(weight)).add(0, .08, 0), weight, false);
            case REAR -> blow(p, ArmPose.HEAVY_RIBS, 11, (.85 + .13 * level) * strong, StyleHits.level(p).scale(.16).add(0, .3, 0), weight, false);
            case FINISHER -> over(p, (1.4 + .22 * level) * strong, weight);
            case LOW -> blow(p, ArmPose.HEAVY_BOOT, 13, (1.3 + .16 * level) * strong, StyleHits.level(p).scale(.85 * HeavyweightService.shove(weight)).add(0, .2, 0), weight, true);
        }
    }
    /** Whoever is in front, close: one of them, whole. */
    private static LivingEntity front(ServerPlayer p, double reach) {
        LivingEntity best = null;
        Vec3 look = StyleHits.level(p), eye = p.getEyePosition();
        for (LivingEntity t : HeavyweightService.foes(p, p.position().add(look.scale(reach * .55)).add(0, 1, 0), reach * .8)) {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() > .9 && to.normalize().dot(look) < .5 || !StyleHits.exposed(p, eye, Casts.centre(t))) continue;
            if (best == null || t.distanceToSqr(p) < best.distanceToSqr(p)) best = t;
        }
        return best;
    }
    private static void blow(ServerPlayer p, ArmPose pose, int ticks, double damage, Vec3 push, double weight, boolean wide) {
        pose(p, pose, ticks);
        StyleMotion.skid(p, StyleHits.level(p).scale(.2), 3);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_WEAK, .8F, .75F);
        LivingEntity one = front(p, STRIKE_REACH);
        if (one == null) return;
        for (LivingEntity t : wide ? HeavyweightService.foes(p, one.position().add(0, .8, 0), 1.3) : java.util.List.of(one)) {
            StyleHits.hurt(p, t, (float) damage);
            HeavyweightService.show(p, Piece.HEAVY_SMACK, Casts.centre(t), Casts.centre(t).add(push.normalize()), .8, null, (int) Math.min(16, 1 + weight));
            Casts.move(t, push);
        }
        HeavyweightService.sound(p, one.position(), HeavyweightService.cue(PowerCue.IMPACT), .7F, 1.3F);
        if (weight > 0) HeavyweightService.shake(p, one.position(), 4, .2F, 3);
    }
    /** Both arms round them, up, over and down: they are on their back at your feet. */
    private static void over(ServerPlayer p, double damage, double weight) {
        pose(p, ArmPose.HEAVY_OVER, 18);
        LivingEntity foe = front(p, STRIKE_REACH + .4);
        StyleHits.sound(p, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .7F);
        if (foe == null) return;
        boolean boss = Casts.boss(foe);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            @Override protected boolean tick() {
                if (!foe.isAlive() || foe.distanceTo(p) > 5) return false;
                Vec3 dir = StyleHits.level(p);
                if (!boss && age < 6) {
                    // Up to the shoulder, over, and down in front.
                    Captives.hold(p, foe, Captives.How.HELD, 8);
                    Vec3 want = p.position().add(dir.scale(.95)).add(0, age < 3 ? .5 * age : age == 3 ? 1.15 : .3, 0);
                    StyleMotion.push(foe, want.subtract(foe.position()).scale(.6));
                    return true;
                }
                if (boss && age < 5) return true;
                Vec3 at = boss ? Casts.centre(foe) : foe.position();
                StyleHits.hurt(p, foe, (float) damage);
                HeavyweightService.show(p, Piece.HEAVY_SMACK, Casts.centre(foe), Casts.centre(foe).add(0, -1, 0), 1.1, null, (int) Math.min(16, 2 + weight));
                if (!boss) HeavyweightService.show(p, Piece.HEAVY_DENT, at, at, 1.6, null, (int) Math.min(15, 1 + weight));
                HeavyweightService.thud(p, at, 2 + weight);
                HeavyweightService.shake(p, at, 7, .4F, 6);
                OneMore.down(p, foe, foe instanceof ServerPlayer ? 14 : 30);
                Throws.pockets(p, foe);
                return false;
            }
        });
    }

    /** A log is a club. A zombie is a club too: across, back across, and a boot. */
    private static void club(ServerPlayer p, Load.Held tool, Move move, int level, double strong, double weight) {
        if (move == Move.FINISHER || move == Move.LOW) {
            blow(p, ArmPose.HEAVY_BOOT, 13, (move == Move.LOW ? .9 + .13 * level : 1.3 + .2 * level) * strong, StyleHits.level(p).scale(1.05 * HeavyweightService.shove(weight)).add(0, .28, 0), weight, true);
            return;
        }
        boolean back = move == Move.REAR;
        pose(p, back ? ArmPose.HEAVY_CLUB_BACK : ArmPose.HEAVY_CLUB, 12);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .6F);
        Vec3 dir = StyleHits.level(p), side = StyleHits.right(dir).scale(back ? 1 : -1);
        double reach = STRIKE_REACH + Math.min(1.6, tool.reach() * .55);
        HeavyweightService.show(p, Piece.HEAVY_WHIRL, p.position(), p.position().add(dir), reach, p, back ? -2 : -1);
        boolean any = false;
        for (LivingEntity t : HeavyweightService.foes(p, p.position().add(dir.scale(reach * .5)).add(0, 1, 0), reach * .85)) {
            Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
            if (to.length() > 1 && to.normalize().dot(dir) < .1 || to.length() > reach + t.getBbWidth() / 2 || !StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t))) continue;
            StyleHits.hurt(p, t, (float) ((.85 + .13 * level) * strong));
            HeavyweightService.show(p, Piece.HEAVY_SMACK, Casts.centre(t), Casts.centre(t).add(side), .9, null, (int) Math.min(16, 1 + weight));
            Casts.move(t, side.scale(.5 * HeavyweightService.shove(weight)).add(dir.scale(.15)).add(0, .16, 0));
            any = true;
        }
        if (!any) return;
        HeavyweightService.thud(p, p.position().add(dir).add(0, 1, 0), weight);
        HeavyweightService.shake(p, p.position(), 5, .3F, 4);
        // Being the club hurts too.
        if (tool.living() != null && tool.kind == Load.Kind.FOE) StyleHits.hurt(p, tool.living(), .6F);
    }

    // ---- Slip Under, and leaning in

    private static boolean leans(ServerPlayer p) { return Load.weight(p) > LEANS && !Weights.WEIGHTS.surging(p); }
    @Override protected int evadeTicks(boolean special) { return leaning ? 0 : EVADE_TICKS; }
    @Override public boolean dodge(ServerPlayer p, Dodge dodge) {
        leaning = leans(p);
        try { return super.dodge(p, dodge); } finally { leaning = false; }
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        if (leans(p)) {
            pose(p, ArmPose.HEAVY_LEAN, 14);
            StyleMotion.brace(p, 14);
            HeavyweightService.show(p, Piece.HEAVY_SLIP, p.position(), p.position().add(StyleHits.level(p)), 1, p, 1);
            StyleHits.sound(p, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), .8F, .7F);
            return;
        }
        double far = SLIP_RANGE * leaps(Burden.slows(p));
        LivingEntity foe = dodge == Dodge.BACK ? null : front(p, 4.2);
        boolean under = foe != null && (dodge == Dodge.FORWARD || foe.distanceTo(p) < 3.4) && !foe.isInWall();
        Vec3 to = direction.normalize().scale(far);
        if (under) {
            // Down beneath it and up at their back.
            Vec3 past = foe.position().subtract(p.position()).multiply(1, 0, 1);
            past = past.normalize().scale(Math.min(far + 1, past.length() + foe.getBbWidth() / 2 + .9));
            to = dodge == Dodge.FORWARD ? past : past.add(direction.normalize().scale(.6));
        }
        pose(p, under ? ArmPose.HEAVY_SLIP : ArmPose.HEAVY_TUCK, 13);
        HeavyweightService.show(p, Piece.HEAVY_SLIP, p.position(), p.position().add(to), 1, p, 0);
        if (under) {
            Vec3 end = com.jayptucker.heroesevolved.speed.SpeedService.swept(p, to, at -> true, true);
            StyleHits.blink(p, end);
            // Turned to their back as they come up.
            Vec3 look = foe.position().subtract(end);
            p.connection.teleport(end.x, end.y, end.z, (float) Math.toDegrees(Math.atan2(-look.x, look.z)), p.getXRot());
            Press.dodge(p, foe);
        } else {
            StyleMotion.dash(p, direction.normalize().scale(far / 6.5), 0, 5, 9, false, false);
            Press.dodge(p, null);
        }
        StyleHits.sound(p, HeavyweightService.cue(PowerCue.DODGE), .8F, 1);
    }

    @Override public float braced(ServerPlayer p, DamageSource source, float amount) {
        HeavyweightService.show(p, Piece.HEAVY_KNOCK, StyleHits.chest(p).add(StyleHits.level(p).scale(.6)), StyleHits.chest(p), 1, null, (int) Math.min(9, Load.weight(p)));
        HeavyweightService.sound(p, p.position(), HeavyweightService.cue(PowerCue.IMPACT), .8F, 1.1F);
        return amount * .5F;
    }

    // ---- Over We Go

    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        if (foe == null || foe.distanceTo(p) > 7) return;
        say(p, "heavyweight.heroesevolved.counter");
        int level = Math.max(1, com.jayptucker.heroesevolved.progression.PlayerProgressionService.getLevel(p));
        Casts.start(new OverWeGo(p, foe, (.8 + .15 * level) * (1 + BLOW * Load.weight(p))));
    }

    /** Up behind them, arms round the waist, and over backwards: you land on your shoulders, they land on their head. */
    static final class OverWeGo extends Casts.Cast {
        private static final int TAKES = 3, LANDS = 11;
        private final LivingEntity foe;
        private final double damage;
        private Vec3 at, back;
        OverWeGo(ServerPlayer p, LivingEntity foe, double damage) { super(p, NewPowers.HEAVYWEIGHT); this.foe = foe; this.damage = damage; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level) return false;
            boolean boss = Casts.boss(foe);
            if (age == 1) {
                Vec3 facing = foe.getViewVector(1).multiply(1, 0, 1);
                facing = facing.lengthSqr() < .01 ? StyleHits.level(p) : facing.normalize();
                Vec3 behind = foe.position().subtract(facing.scale(foe.getBbWidth() / 2 + .7));
                Vec3 end = com.jayptucker.heroesevolved.speed.SpeedService.swept(p, behind.subtract(p.position()), spot -> true, true);
                Vec3 look = foe.position().subtract(end);
                p.connection.teleport(end.x, end.y, end.z, (float) Math.toDegrees(Math.atan2(-look.x, look.z)), 5);
                at = end; back = look.multiply(1, 0, 1).lengthSqr() < 1e-3 ? facing.scale(-1) : look.multiply(1, 0, 1).normalize().scale(-1);
                pose(p, ArmPose.HEAVY_SUPLEX, 22);
                HeavyweightService.sound(p, end, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1, .7F);
                StyleMotion.evade(p, LANDS);
            }
            if (age < TAKES) return true;
            if (!boss && age < LANDS) {
                double k = (age - TAKES + 1) / (double) (LANDS - TAKES);
                Captives.hold(p, foe, Captives.How.HELD, 8);
                // Over the top of you, and down behind.
                double a = Math.PI * k;
                Vec3 want = at.add(back.scale(-Math.cos(a) * 1.15 + .35 * k)).add(0, Math.sin(a) * 1.9, 0);
                StyleMotion.push(foe, want.subtract(foe.position()));
                foe.resetFallDistance();
                return true;
            }
            if (age < LANDS) return true;
            StyleHits.hurt(p, foe, (float) damage);
            Vec3 where = foe.position();
            HeavyweightService.show(p, Piece.HEAVY_SMACK, Casts.centre(foe), Casts.centre(foe).add(0, -1, 0), 1.2, null, (int) Math.min(16, 3 + Load.weight(p)));
            HeavyweightService.dent(p, where, 2.2, 2 + Load.weight(p));
            OneMore.down(p, foe, foe instanceof ServerPlayer ? 16 : 40);
            Throws.pockets(p, foe);
            return false;
        }
    }
}
