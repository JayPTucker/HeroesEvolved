package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.combat.SuperMeter;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * An Offense Super played on a meteor ({@link MeteorStrikes}): the rock hangs still from the moment it is cast until the
 * blow lands, so the drawing ({@code MeteorStrikeArt}, piece {@link Piece#METEOR_STRIKE}) and the blow meet on the
 * timeline both read ({@link MeteorGeometry#strike}). Three ways to reach it:
 * <ul>
 *   <li><b>Rise:</b> the caster is carried up to it on their power (Rising Sun's jets, Stratosphere's wind, Apex
 *       Predator's leap), sets the blow beside or over it, strikes, and comes home to where they stood.</li>
 *   <li><b>Launch:</b> the power gathers in the hand and is thrown up at it (a bolt, a lance of ice or water, rings of
 *       sound, a beam, a built shell, a lance of force, a spear of stone, a torn-up boulder); it lands as the shot gets
 *       there.</li>
 *   <li><b>Grip:</b> the power closes on it where it hangs (two great hands, a clock face) and breaks it.</li>
 * </ul>
 * The blow takes {@link MeteorGeometry#STRIKE_SHARE} of a great meteor times the Super's rank boost, past every cap (so it
 * sheds pieces as it passes each quarter), or breaks a falling star outright; and it is a power's touch, so a firebender's
 * leaves the rock white-hot and a sonic one sets it ringing ({@link Meteors#answer}).
 */
public final class MeteorStrike extends Ultimates.Run {
    final Meteor meteor;
    final MeteorStrikes.Style style;
    /** The rock's middle where it hangs, its radius, and the Super's timeline. */
    final Vec3 target;
    final double rock;
    final MeteorGeometry.Strike time;
    private final Vec3 home, dir;
    private boolean holding, struck, lost;

    MeteorStrike(ServerPlayer p, int tier, MeteorStrikes.Style style, Meteor m) {
        super(p, tier, style.power(), style.mechanic(), null);
        this.meteor = m;
        this.style = style;
        this.target = m.body != null ? m.body.getBoundingBox().getCenter() : m.sky();
        this.rock = MeteorGeometry.rock(m.great, m.mass());
        this.home = p.position();
        Vec3 to = target.subtract(p.getEyePosition());
        this.dir = to.lengthSqr() < 1.0E-4 ? new Vec3(0, 1, 0) : to.normalize();
        this.time = MeteorGeometry.strike(style.approach().ordinal(), p.getEyePosition().distanceTo(target));
    }

    public Meteor meteor() { return meteor; }
    public MeteorStrikes.Style style() { return style; }
    public boolean struck() { return struck; }

    @Override protected int length() { return time.length(); }

    /** Where a rising caster sets the blow from: over it (the axe kick), under it (the drill), or before it (the claws). */
    public static Vec3 post(MeteorStrikes.Look look, Vec3 target, double rock, Vec3 facing) {
        return switch (look) {
            case FIRE_KICK -> target.add(0, rock + 2.6, 0).subtract(facing.scale(rock * 0.25));
            case WIND_DRILL -> target.subtract(0, rock + 3.2, 0);
            default -> target.subtract(facing.scale(rock + 1.6)).subtract(0, 0.9, 0);
        };
    }

    /** Where the rising caster is as the blow lands: on its top, out through its top (the drill), or before its face. */
    public static Vec3 set(MeteorStrikes.Look look, Vec3 target, double rock, Vec3 facing) {
        return switch (look) {
            case FIRE_KICK -> face(look, target, rock, facing);
            case WIND_DRILL -> target.add(0, rock + 1.8, 0);
            default -> face(look, target, rock, facing).subtract(facing.scale(0.6)).subtract(0, 0.9, 0);
        };
    }

    /** Where the rising caster's blow lands on the rock: its top, its bottom, or its near face. */
    public static Vec3 face(MeteorStrikes.Look look, Vec3 target, double rock, Vec3 facing) {
        return switch (look) {
            case FIRE_KICK -> target.add(0, rock * 0.85, 0);
            case WIND_DRILL -> target.subtract(0, rock * 0.85, 0);
            default -> target.subtract(facing.scale(rock * 0.85));
        };
    }

    @Override protected void open() {
        meteor.strikes++;
        holding = true;
        MeteorStrikes.began(this);
        Meteors.sync(meteor, false);
        cue();
        pose(style.wind(), time.wind() + 4);
        SetPiecePayload.sendSeeded(level, Piece.METEOR_STRIKE, player.position(), target, (float) rock, player, 0, style.look().ordinal());
        if (style.approach() == MeteorStrikes.Approach.RISE) {
            hover(true);
            sound(player.position(), SoundEvents.FIRECHARGE_USE, 1.2F, 0.6F);
        } else sound(player.position(), SoundEvents.BEACON_POWER_SELECT, 1.2F, 0.7F);
        cinema(camera());
    }

    /** The camera: over the shoulder, then the shot's way or the caster's climb, then beside the rock as the blow lands. */
    private Ultimates.Cam camera() {
        double r = rock * 3 + 7;
        Vec3 eye = player.getEyePosition();
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        flat = flat.lengthSqr() < 1.0E-4 ? facing : flat.normalize();
        Vec3 beside = target.add(side.scale(r)).subtract(flat.scale(r * 0.35)).add(0, -r * 0.2, 0);
        Ultimates.Cam cam = cam();
        switch (style.approach()) {
            case RISE -> cam.follow(0, -3.6, 2.2, 1.4, player)
                    .follow(time.arrive() - 4, -5.5, 4.5, 1.2, player)
                    .key(time.strike() - 6, beside.add(0, rock, 0), target.add(0, rock * 0.6, 0))
                    .key(time.strike() + 8, beside.add(side.scale(r * 0.15)).add(0, rock * 1.2, 0), target.add(0, rock * 0.4, 0))
                    .follow(time.home(), -4.5, 3.2, 2.2, player);
            case LAUNCH -> cam.key(0, eye.add(facing.scale(-2.6)).add(side.scale(1.3)).add(0, 0.5, 0), target)
                    .key(time.wind(), eye.add(facing.scale(-3.6)).add(side.scale(2.6)).add(0, 0.9, 0), eye.lerp(target, 0.5))
                    .key(time.strike() - 2, beside, target)
                    .key(time.strike() + 16, beside.add(side.scale(r * 0.2)).subtract(flat.scale(r * 0.3)), target);
            case GRIP -> cam.key(0, eye.add(facing.scale(-2.6)).add(side.scale(1.4)).add(0, 0.4, 0), target)
                    .key(time.arrive(), eye.add(facing.scale(-4)).add(side.scale(2.8)).add(0, 0.2, 0), target)
                    .key(time.strike() - 6, beside, target)
                    .key(time.strike() + 14, beside.add(side.scale(r * 0.25)).add(0, r * 0.15, 0), target);
        }
        return cam.until(time.length() - 2);
    }

    @Override protected void beat(int age) {
        switch (style.approach()) {
            case RISE -> rise(age);
            case LAUNCH -> {
                if (age == time.wind()) {
                    pose(style.strike(), 10);
                    sound(player.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1.3F, 0.6F);
                }
            }
            case GRIP -> {
                if (age == time.arrive()) {
                    pose(style.strike(), time.strike() - time.arrive() + 6);
                    sound(target, SoundEvents.BEACON_ACTIVATE, 4, 0.5F);
                }
            }
        }
        if (age == time.strike()) blow();
        // Struck, it falls again a moment later, for what is left of it.
        if (age == time.strike() + 3) let();
    }

    private void rise(int age) {
        Vec3 post = post(style.look(), target, rock, flatFacing());
        if (age > time.wind() && age <= time.arrive()) {
            if (age == time.wind() + 1) {
                pose(style.wind(), time.arrive() - time.wind() + 4);
                sound(player.position(), SoundEvents.BLAZE_SHOOT, 1.4F, 0.5F);
            }
            float k0 = (age - 1 - time.wind()) / (float) (time.arrive() - time.wind()), k1 = (age - time.wind()) / (float) (time.arrive() - time.wind());
            glide(climb(post, k0), climb(post, k1));
        }
        if (age == time.arrive()) { still(); face(target); }
        if (age == time.strike() - 6) {
            pose(style.look() == MeteorStrikes.Look.FIRE_KICK ? com.jayptucker.heroesevolved.ability.ArmPose.FIRE_FLIP : style.wind(), 6);
            sound(player.position(), SoundEvents.BLAZE_AMBIENT, 1.2F, 0.6F);
        }
        // The blow is set in its last ticks: down onto it, up through it, or in at it.
        boolean drill = style.look() == MeteorStrikes.Look.WIND_DRILL;
        int setTicks = drill ? MeteorGeometry.DRILL_SET : MeteorGeometry.SET;
        Vec3 set = set(style.look(), target, rock, flatFacing());
        if (age > time.strike() - setTicks && age <= time.strike()) {
            if (age == time.strike() - setTicks + 1) pose(style.strike(), 8);
            float k0 = (age - 1 - (time.strike() - setTicks)) / (float) setTicks, k1 = (age - (time.strike() - setTicks)) / (float) setTicks;
            glide(post.lerp(set, k0), post.lerp(set, k1));
        }
        // Thrown back off it, then home.
        Vec3 off = set.add(flatFacing().scale(-2)).add(0, 1.5, 0);
        int back = time.strike() + 6;
        if (age > time.strike() && age <= back) {
            float k0 = (age - 1 - time.strike()) / 6F, k1 = (age - time.strike()) / 6F;
            glide(set.lerp(off, k0), set.lerp(off, k1));
        }
        if (age > back && age <= time.home()) {
            float k0 = (age - 1 - back) / (float) (time.home() - back), k1 = (age - back) / (float) (time.home() - back);
            glide(fall(off, k0), fall(off, k1));
        }
        if (age == time.home()) { still(); hover(false); }
    }

    private Vec3 flatFacing() {
        Vec3 flat = new Vec3(dir.x, 0, dir.z);
        return flat.lengthSqr() < 1.0E-4 ? facing : flat.normalize();
    }

    /** The climb from home to the post: eased, bowed a little to the side so it reads as a flight, not a lift. */
    private Vec3 climb(Vec3 post, float k) {
        float e = k * k * (3 - 2 * k);
        double bow = Math.sin(Math.PI * k) * Math.min(4, home.distanceTo(post) * 0.08);
        return home.lerp(post, e).add(side.scale(bow));
    }

    /** The way home, eased, landing where the caster stood. */
    private Vec3 fall(Vec3 from, float k) {
        float e = k * k * (3 - 2 * k);
        return from.lerp(home, e);
    }

    /** The blow lands: a share of a great one (more at higher ranks), past every cap; a falling star breaks. */
    private void blow() {
        if (struck) return;
        struck = true;
        if (lost || Meteors.get(meteor.id) != meteor) return;
        Vec3 at = style.approach() == MeteorStrikes.Approach.RISE ? face(style.look(), target, rock, flatFacing())
                : target.subtract(dir.scale(rock * 0.85));
        float amount = meteor.great ? meteor.maxHealth * MeteorGeometry.STRIKE_SHARE * SuperMeter.boost(rank) : meteor.health + 1;
        shake(target, 48, meteor.great ? 1.2F : 0.6F, 14);
        sound(target, SoundEvents.GENERIC_EXPLODE.value(), meteor.great ? 4 : 2, 0.6F);
        Meteors.struck(meteor, amount, player, at, true, true);
    }

    /** The rock is let go: it falls on from where it hung. */
    private void let() {
        if (!holding) return;
        holding = false;
        meteor.strikes = Math.max(0, meteor.strikes - 1);
        if (Meteors.get(meteor.id) == meteor) Meteors.sync(meteor, false);
    }

    /** The meteor is gone (broken by someone else, landed): play out with nothing to strike. */
    void lost() {
        lost = true;
        let();
    }

    @Override protected void tidy(boolean broken) {
        let();
        hover(false);
        MeteorStrikes.ended(this);
    }
}
