package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.PowerCombos.Run;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftService;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftTricks;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * Worst Fear (Telepathy and Shapeshifting): the telepath reaches into the foe's mind and pulls out what it fears most, and
 * it rises out of the foe's head, a figure the colour of a bruise: a cat for a creeper, a wolf for a skeleton. The figure
 * flies to the shapeshifter, who becomes it and pounces. Afterwards the foe runs from them, and the shapeshifter turns
 * back into themselves.
 *
 * <p>What a creature fears is {@link #fear}, the same on both sides, so the client draws the figure from the foe it sees.
 * The telepath's thread, the pull and the figure are {@code TelepathyArt}'s ({@code BodyCopies.figure} draws the figure
 * from its own model); the shapeshifter's change and pounce are {@code ShapeArt}'s.</p>
 */
public final class WorstFear implements PowerCombos.Combo {
    public static final WorstFear COMBO = new WorstFear();

    /**
     * The telepath's thread reaches the mind by READ; the fear has risen out of the head by PULL and flies to the
     * shapeshifter, who becomes it at SHIFT and pounces from POUNCE, landing at LAND; they turn back at BACK. The foe
     * runs for FLEE ticks after the blow.
     */
    public static final int READ = 8, PULL = 18, SHIFT = 25, POUNCE = SHIFT + 3, LAND = POUNCE + 8, BACK = LAND + 16,
            TICKS = BACK + 4, FLEE = 120;

    /** How high over the foe's head the fear hangs. */
    public static final float OVER = .5F;

    /** The fears vanilla gives its creatures, and a few it implies. */
    private static final Map<EntityType<?>, EntityType<?>> FEARS = Map.ofEntries(
            Map.entry(EntityType.CREEPER, EntityType.CAT), Map.entry(EntityType.PHANTOM, EntityType.CAT),
            Map.entry(EntityType.SKELETON, EntityType.WOLF), Map.entry(EntityType.STRAY, EntityType.WOLF),
            Map.entry(EntityType.BOGGED, EntityType.WOLF), Map.entry(EntityType.WITHER_SKELETON, EntityType.WOLF),
            Map.entry(EntityType.RABBIT, EntityType.WOLF), Map.entry(EntityType.SHEEP, EntityType.WOLF),
            Map.entry(EntityType.CHICKEN, EntityType.FOX),
            Map.entry(EntityType.PIGLIN, EntityType.ZOMBIFIED_PIGLIN), Map.entry(EntityType.PIGLIN_BRUTE, EntityType.ZOMBIFIED_PIGLIN),
            Map.entry(EntityType.HOGLIN, EntityType.PIGLIN),
            Map.entry(EntityType.VILLAGER, EntityType.ZOMBIE), Map.entry(EntityType.WANDERING_TRADER, EntityType.ZOMBIE));

    private WorstFear() {}

    /**
     * What a creature of {@code type} fears most: vanilla's own fears where it has them (a creeper flees a cat, a skeleton
     * a wolf, a villager a zombie), else an iron golem for a monster and a wolf for anything else.
     */
    public static EntityType<?> fear(EntityType<?> type) {
        EntityType<?> known = FEARS.get(type);
        if (known != null) return known;
        return type.getCategory() == MobCategory.MONSTER ? EntityType.IRON_GOLEM : EntityType.WOLF;
    }

    /** What the fear sounds like when it rises. */
    public static SoundEvent voice(EntityType<?> fear) {
        if (fear == EntityType.CAT) return SoundEvents.CAT_HISS;
        if (fear == EntityType.WOLF) return SoundEvents.WOLF_GROWL;
        if (fear == EntityType.FOX) return SoundEvents.FOX_SCREECH;
        if (fear == EntityType.ZOMBIE) return SoundEvents.ZOMBIE_AMBIENT;
        if (fear == EntityType.ZOMBIFIED_PIGLIN) return SoundEvents.ZOMBIFIED_PIGLIN_ANGRY;
        if (fear == EntityType.PIGLIN) return SoundEvents.PIGLIN_ANGRY;
        return SoundEvents.IRON_GOLEM_ATTACK;
    }

    /** How big the fear is drawn {@code t} ticks in (1 = its own size): growing out of the head, gone once worn. */
    public static float size(float t) {
        if (t < READ || t >= SHIFT) return 0;
        float u = Mth.clamp((t - READ) / (PULL - READ), 0, 1);
        return .15F + .85F * u * u * (3 - 2 * u);
    }

    /**
     * Where the fear's feet are {@code t} ticks in: rising out of the head of a foe {@code height} tall at {@code feet},
     * hanging over it, then flying on an arc to the shapeshifter standing at {@code shifter}.
     */
    public static Vec3 vision(Vec3 feet, float height, Vec3 shifter, float t) {
        Vec3 head = feet.add(0, height, 0), over = head.add(0, OVER, 0);
        if (t <= PULL) return head.lerp(over, Mth.clamp((t - READ) / (PULL - READ), 0, 1));
        float u = Mth.clamp((t - PULL) / (SHIFT - PULL), 0, 1), e = u * u * (3 - 2 * u);
        return over.lerp(shifter, e).add(0, Math.sin(u * Math.PI) * 1.2, 0);
    }

    /** Which side the shapeshifter lands on: the side they leapt from. */
    public static Vec3 side(Vec3 feet, Vec3 start) {
        Vec3 s = start.subtract(feet).multiply(1, 0, 1);
        return s.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : s.normalize();
    }

    /** Where the shapeshifter is {@code t} ticks in: still until POUNCE, then a leap onto a foe {@code width} across. */
    public static Vec3 leap(Vec3 feet, Vec3 start, float width, float t) {
        if (t <= POUNCE) return start;
        Vec3 spot = feet.add(side(feet, start).scale(width * .5 + .4));
        float u = Mth.clamp((t - POUNCE) / (LAND - POUNCE), 0, 1);
        return start.lerp(spot, u).add(0, Math.sin(u * Math.PI) * 1.6, 0);
    }

    @Override public String id() { return "worst_fear"; }
    @Override public ResourceLocation first() { return ModAbilities.TELEPATHY_ID; }
    @Override public ResourceLocation second() { return ModAbilities.SHAPESHIFTING_ID; }
    @Override public int ticks() { return TICKS; }
    @Override public int landAt() { return LAND; }

    /** What the run remembers: where the shapeshifter leapt from, and whether this combo changed them. */
    private static final class State {
        final Vec3 start;
        boolean changed;
        State(Vec3 start) { this.start = start; }
    }

    @Override public void start(Run run) {
        ServerPlayer tele = run.first, shifter = run.second;
        run.state = new State(shifter.position());
        ArmPosePayload.show(tele, ArmPose.TELE_READ, PULL + 2);
        ArmPosePayload.show(shifter, ArmPose.SHIFT_GUARD, SHIFT);
        int foe = run.target.getId();
        PowerCombos.show(run.level(), Piece.COMBO_FEAR_MIND, run.anchor, shifter.position(), run.height(), tele, foe);
        PowerCombos.show(run.level(), Piece.COMBO_FEAR_POUNCE, run.anchor, shifter.position(), run.height(), shifter, foe);
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, .6F);
    }

    @Override public void tick(Run run) {
        int age = run.age();
        State state = (State) run.state;
        EntityType<?> fear = fear(run.target.getType());
        if (age == READ) {
            PowerCombos.shudder(run.target);
            PowerCombos.sound(run.level(), run.foe(), SoundEvents.WARDEN_HEARTBEAT, 1F, 1.4F);
        }
        if (age == PULL - 4) PowerCombos.sound(run.level(), run.foe(), voice(fear), 1.2F, .8F);
        if (age == PULL) ArmPosePayload.show(run.first, ArmPose.TELE_COMMAND, SHIFT - PULL + 4);
        if (age == SHIFT) {
            // The fear flies into the shapeshifter and they are it, at once (the combo has paid for it and drawn the change);
            // with no room for it, they pounce as they are.
            state.changed = ShapeshiftService.become(run.second, fear);
            PowerCombos.sound(run.level(), run.second.position(), voice(fear), 1.4F, 1F);
        }
        if (age == POUNCE) {
            PowerCombos.hover(run.second, true);
            ArmPosePayload.show(run.second, ArmPose.SHIFT_LUNGE, LAND - POUNCE + 4);
        }
        if (age >= POUNCE && age <= LAND) {
            float w = run.width();
            PowerCombos.glide(run.second, leap(run.anchor, state.start, w, age), leap(run.anchor, state.start, w, Math.min(LAND, age + 1)));
        }
        if (age == LAND + 1) {
            PowerCombos.still(run.second);
            PowerCombos.hover(run.second, false);
            run.second.resetFallDistance();
        }
        if (age == BACK && state.changed) {
            ShapeshiftService.revert(run.second);
            state.changed = false;
        }
    }

    @Override public void land(Run run) {
        ServerPlayer tele = run.first, shifter = run.second;
        // The pounce is the shapeshifter's; the terror that froze the foe for it the telepath's.
        PowerCombos.strike(run, shifter, damage -> {
            StyleHits.hurt(shifter, run.target, damage * .65F);
            run.target.invulnerableTime = 0; // two hits on one tick: both land whole
            run.target.hurt(PowerDamage.of(tele), damage * .35F);
        });
        PowerCombos.sound(run.level(), run.foe(), SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, .7F);
        PowerCombos.sound(run.level(), run.foe(), voice(fear(run.target.getType())), 1.5F, .9F);
        CameraShakePayload.sendAround(run.level(), run.foe(), 16, .2F, 6);
        // Then it runs from them and can't fight, for a while: Shapeshifting's own fright (a boss never runs).
        if (run.held) ShapeshiftTricks.frighten(run.target, shifter.position(), FLEE);
    }

    @Override public void end(Run run, boolean broken) {
        PowerCombos.hover(run.second, false);
        run.second.resetFallDistance();
        if (run.state instanceof State state && state.changed) ShapeshiftService.revert(run.second);
    }
}
