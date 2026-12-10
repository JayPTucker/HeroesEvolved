package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Railgun (Matter Assembly and Electrokinesis): the engineer frames a plan in the air before them, two long rails
 * aimed at the foe, and builds it piece by piece, each segment thrown from the hand and snapping in with a seam; a
 * slug of Matter is set at the breech. The electrokinetic raises a hand and charges the rails until lightning ladders
 * between them, then snaps it down: the slug fires down the rails, through the foe and on through every foe behind it
 * on the line, until it meets a wall. The rails come apart and fly home.
 *
 * <p>The rails stand where they were built ({@link #breech} from the engineer's start, aimed at where the foe stood),
 * and both halves of the drawing read their shape and beats from here.</p>
 */
public final class Railgun implements PowerCombos.Combo {
    public static final Railgun COMBO = new Railgun();

    /**
     * The plan is drawn by PLAN; rail segment {@code k} of SEGMENTS lands at {@link #segmentAt}; the slug is set at SLUG;
     * the charge builds from CHARGE; the slug fires at FIRE, leaves the muzzle a tick later and strikes at LAND; the
     * rails leave for home from HOME.
     */
    public static final int PLAN = 5, SEGMENTS = 5, FIRST_SEGMENT = 7, EVERY = 3,
            BUILT = FIRST_SEGMENT + (SEGMENTS - 1) * EVERY, SLUG = BUILT + 2, CHARGE = BUILT + 1, FIRE = 34, LAND = FIRE + 2,
            HOME = LAND + 8, TICKS = LAND + 26;
    /** How far apart the rails stand from the line between them, and the longest they are built. */
    public static final double GAP = .3, LONGEST = 4.8;
    /** How far the slug flies on past the foe, through anyone on the line, if no wall stops it first. */
    public static final double PIERCE = 12, PIERCE_WIDTH = 1.2;
    /** The share of the blow each foe behind takes, and at most how many. */
    static final float PIERCED = .5F;
    static final int PIERCE_COUNT = 4;

    private Railgun() {}

    /** The tick segment {@code k} (0 at the breech) lands on both rails. */
    public static int segmentAt(int k) { return FIRST_SEGMENT + k * EVERY; }

    /** The point the rails aim at: the chest of a foe this tall standing at {@code feet}. */
    public static Vec3 aim(Vec3 feet, float height) { return feet.add(0, height * .55, 0); }

    /** The breech, where the rails begin: in front of the engineer's chest, toward the foe. */
    public static Vec3 breech(Vec3 engineer, Vec3 foeFeet) {
        Vec3 flat = foeFeet.subtract(engineer).multiply(1, 0, 1);
        flat = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        return engineer.add(flat.scale(.8)).add(0, 1.15, 0);
    }

    /** Along the rails, from the breech to the aim. */
    public static Vec3 along(Vec3 breech, Vec3 aim) {
        Vec3 d = aim.subtract(breech);
        return d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
    }

    /** Across the rails: level, at right angles to them. */
    public static Vec3 across(Vec3 along) {
        Vec3 s = along.cross(new Vec3(0, 1, 0));
        return s.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : s.normalize();
    }

    /** How long the rails are: most of the way to the foe, never into it. */
    public static double length(Vec3 breech, Vec3 aim) { return Mth.clamp(breech.distanceTo(aim) - 1.1, .8, LONGEST); }

    /** Where the slug stops: {@link #PIERCE} past the aim, or the first wall on the way. Read by the server and the art. */
    public static Vec3 far(Level level, Vec3 aim, Vec3 along) {
        Vec3 end = aim.add(along.scale(PIERCE));
        HitResult hit = level.clip(new ClipContext(aim.add(along.scale(.6)), end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    @Override public String id() { return "railgun"; }
    @Override public ResourceLocation first() { return ModAbilities.MATTER_ASSEMBLY_ID; }
    @Override public ResourceLocation second() { return ModAbilities.ELECTROKINESIS_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    @Override public void start(Run run) {
        ServerPlayer engineer = run.first, electro = run.second;
        Vec3 breech = breech(engineer.position(), run.anchor);
        run.state = breech;
        PowerCombos.face(engineer, aim(run.anchor, run.target.getBbHeight()));
        ArmPosePayload.show(engineer, ArmPose.MATTER_FORM, FIRE - 2);
        ArmPosePayload.show(electro, ArmPose.ELECTRO_CUP, FIRE - ElectroGeometry.STRIKE_DELAY);
        float h = run.target.getBbHeight();
        int foe = run.target.getId();
        PowerCombos.show(run.level(), Piece.COMBO_RAILGUN_RAILS, run.anchor, breech, h, engineer, foe);
        PowerCombos.show(run.level(), Piece.COMBO_RAILGUN_CHARGE, run.anchor, breech, h, electro, foe);
        PowerCombos.sound(run.level(), breech, SoundEvents.AMETHYST_BLOCK_CHIME, 1F, .7F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        Vec3 breech = (Vec3) run.state;
        for (int k = 0; k < SEGMENTS; k++)
            if (age == segmentAt(k)) {
                PowerCombos.sound(run.level(), breech, SoundEvents.AMETHYST_BLOCK_PLACE, 1F, .7F + k * .08F);
                PowerCombos.sound(run.level(), breech, SoundEvents.ANVIL_PLACE, .25F, 1.4F + k * .1F);
            }
        if (age == SLUG) PowerCombos.sound(run.level(), breech, SoundEvents.AMETHYST_CLUSTER_PLACE, 1F, .6F);
        if (age == CHARGE) PowerCombos.sound(run.level(), breech, ModSounds.ELECTRO_POWER_UP.get(), 1.2F, .8F);
        if (age > CHARGE && age < FIRE && age % 3 == 0)
            PowerCombos.sound(run.level(), breech, ModSounds.ELECTRO_ARC.get(), .7F, .8F + (age - CHARGE) * .05F);
        if (age == FIRE - ElectroGeometry.STRIKE_DELAY)
            ArmPosePayload.show(run.second, ArmPose.ELECTRO_CALL, ElectroGeometry.STRIKE_DELAY + 8);
        if (age == FIRE - 2) ArmPosePayload.show(run.first, ArmPose.MATTER_FLICK, 12);
        if (age == FIRE) {
            PowerCombos.sound(run.level(), breech, ModSounds.ELECTRO_THUNDER.get(), 1.4F, 1.4F);
            PowerCombos.sound(run.level(), breech, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, 1.4F, .5F);
        }
        if (age == HOME) PowerCombos.sound(run.level(), breech, SoundEvents.AMETHYST_BLOCK_BREAK, .9F, 1.2F);
    }

    @Override public void land(Run run) {
        ServerPlayer engineer = run.first, electro = run.second;
        Vec3 breech = (Vec3) run.state, aim = aim(run.anchor, run.target.getBbHeight()), along = along(breech, aim);
        // Half the slug's impact (the engineer's Matter), half the charge it carried (the electrokinetic's).
        PowerCombos.strike(run, engineer, damage -> {
            StyleHits.hurt(engineer, run.target, damage * .5F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            ElectroService.shock(electro, run.target, damage * .5F);
        });
        // On through everyone behind it on the line, up to the first wall.
        for (LivingEntity other : pierced(run, engineer, aim, along)) {
            other.invulnerableTime = 0;
            StyleHits.hurt(engineer, other, run.damage * PIERCED);
        }
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.ANVIL_LAND, 1F, .6F);
        PowerCombos.sound(run.level(), run.foe(), ModSounds.ELECTRO_BOLT.get(), 1.3F, 1.2F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 28, .32F, 8);
    }

    /** The foes on the line behind the struck one, nearest first, up to the first wall. */
    static List<LivingEntity> pierced(Run run, ServerPlayer by, Vec3 aim, Vec3 along) {
        Vec3 far = far(run.level(), aim, along);
        double reach = far.distanceTo(aim);
        List<LivingEntity> hit = new ArrayList<>();
        for (LivingEntity other : PowerCombos.others(run, by, PIERCE + 2, 16)) {
            Vec3 mid = other.position().add(0, other.getBbHeight() * .5, 0);
            double ahead = mid.subtract(aim).dot(along);
            if (ahead <= 0 || ahead > reach + other.getBbWidth()) continue;
            if (mid.distanceTo(aim.add(along.scale(ahead))) <= PIERCE_WIDTH + other.getBbWidth() * .5) hit.add(other);
        }
        hit.sort(Comparator.comparingDouble(e -> e.position().subtract(aim).dot(along)));
        return hit.size() > PIERCE_COUNT ? hit.subList(0, PIERCE_COUNT) : hit;
    }
}
