package com.jayptucker.heroesevolved.sunborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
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
 * Sunshot: a gunslinger. Quick shots from the hip, hand after hand, then one with both; low, a crescent kick that leaves
 * its arc in the air and a flash step out of it. The dodge is light: gone from here, there an instant later, and an
 * afterimage of you hangs where you were. Whoever strikes at that is shot by it.
 */
public final class SunshotStyle extends ComboStyle {
    public static final SunshotStyle STYLE = new SunshotStyle();
    public static final double REACH = 18;
    /** Ticks an afterimage hangs. */
    public static final int IMAGE = 24;

    private record Image(Vec3 at, long until) {}
    private final Map<UUID, Image> images = new HashMap<>();

    private SunshotStyle() { super(NewPowers.SUNBORN, "sunborn.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && Casts.running(p, BurningGlass.Held.class) == null; }

    /** Where this player's afterimage still hangs, or null. */
    Vec3 afterimage(ServerPlayer p) { Image i = images.get(p.getUUID()); return i != null && now(p) < i.until ? i.at : null; }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        switch (move) {
            case LEAD, REAR -> hip(p, f, level, move == Move.LEAD, loaded);
            case FINISHER -> both(p, level);
            case LOW -> crescent(p, level);
        }
    }

    private void hip(ServerPlayer p, Fighter f, int level, boolean main, boolean loaded) {
        pose(p, main ? ArmPose.SUN_DRAW : ArmPose.SUN_DRAW_OFF, 9);
        shot(p, StyleHits.hand(p, 1, main), loaded ? f.marked() : null, (.65 + .1 * level) * (loaded ? 2 : 1), loaded);
        StyleHits.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, .4F, main ? 2 : 1.8F);
    }

    /** Both hands together: heavier, and it goes through the first. */
    private void both(ServerPlayer p, int level) {
        pose(p, ArmPose.SUN_BLAST, 13);
        Vec3 from = StyleHits.hand(p, 1, true).lerp(StyleHits.hand(p, 1, false), .5);
        shot(p, from, null, 1.2 + .2 * level, true);
        StyleHits.sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, .6F, 1.6F);
    }

    private void shot(ServerPlayer p, Vec3 from, LivingEntity at, double damage, boolean heavy) {
        SunbornService.show(p, Piece.SUN_MUZZLE, from, from.add(p.getLookAngle()), heavy ? 1.2 : .7, p);
        // A style's strike is not grown by Level the way a move is: divide out what the shot's own hit multiplies in.
        double base = damage / SunbornService.damage(p, 1);
        Light.Shot shot = new Light.Shot(base, REACH, heavy ? 1 : 0, .3, SunbornService.has(p, "halo_rounds"), false, heavy);
        LivingEntity foe = at != null ? at : StyleHits.aimed(p, REACH, .6);
        if (foe != null) Light.fire(p, from, foe, shot); else Light.fire(p, from, StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), REACH), shot);
    }

    /** Up close: a crescent of light off the heel, then light out of reach. */
    private void crescent(ServerPlayer p, int level) {
        Vec3 aim = StyleHits.level(p);
        pose(p, ArmPose.SUN_CRESCENT, 14);
        SunbornService.show(p, Piece.SUN_CRESCENT, p.position().add(0, 1, 0), p.position().add(aim.scale(2.6)).add(0, 1, 0), 1, p);
        boolean struck = false;
        for (LivingEntity foe : StyleHits.foes(p, p.position().add(aim.scale(1.4)).add(0, 1, 0), 2.4)) {
            struck = true;
            StyleHits.hurt(p, foe, 1 + .2F * level);
            Casts.move(foe, aim.scale(.6).add(0, .32, 0));
            Light.strike(p, Casts.centre(foe), aim.scale(-1), 1, foe);
        }
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, 1.5F);
        if (struck) Casts.start(Flash.later(p, 6, () -> step(p, StyleHits.level(p).scale(-1), 4)));
    }

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        step(p, direction, special ? 6 : 5);
        Press.dodge(p, null);
    }

    /** A flash step: there at once, never through a wall. */
    Vec3 step(ServerPlayer p, Vec3 way, double reach) {
        Vec3 from = p.position();
        Vec3 to = SpeedService.swept(p, way.normalize().scale(reach), at -> true, true);
        images.put(p.getUUID(), new Image(from, now(p) + IMAGE));
        SunbornService.show(p, Piece.SUN_AFTERIMAGE, from, to, 1, p, IMAGE);
        SunbornService.show(p, Piece.SUN_STEP, from.add(0, 1, 0), to.add(0, 1, 0), 1, p);
        StyleHits.blink(p, to);
        StyleMotion.push(p, way.normalize().scale(.22).add(0, p.onGround() ? 0 : .12, 0));
        pose(p, ArmPose.SUN_STEP, 9);
        StyleHits.sound(p, SoundEvents.AMETHYST_CLUSTER_BREAK, .8F, 1.9F);
        StyleHits.sound(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, .5F, 1.9F);
        return to;
    }

    /** They struck at where you were: it answers. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        Vec3 from = afterimage(p);
        // They turn from the step already aiming, as their afterimage does.
        pose(p, ArmPose.SUN_DRAW, 10);
        if (foe != null) {
            Vec3 hand = (from == null ? p.position() : from).add(0, 1.3, 0);
            SunbornService.show(p, Piece.SUN_MUZZLE, hand, Casts.centre(foe), 1.2, null);
            Light.fire(p, hand, foe, new Light.Shot(1.2 / SunbornService.damage(p, 1), REACH, 0, .4, SunbornService.has(p, "halo_rounds"), false, true));
        }
        StyleHits.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, .8F, 1.4F);
        say(p, "sunborn.heroesevolved.counter");
    }

    @Override public void forget(ServerPlayer p) { super.forget(p); images.remove(p.getUUID()); Sunshot.forget(p); }
    @Override public void clear() { super.clear(); images.clear(); }
}
